package com.accounting.services;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.accounting.entities.OcrResultEntity;
import com.accounting.entities.OcrResultEntity.BoundingBox;
import com.accounting.entities.OcrResultEntity.WordAnnotation;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class GoogleVisionService {

    @Value("${google.vision.api-key}")
    private String apiKey;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    private static final String VISION_API_URL =
        "https://vision.googleapis.com/v1/images:annotate?key=";

    /**
     * OCR a file using Google Vision API DOCUMENT_TEXT_DETECTION
     * Returns structured result with bounding boxes and confidence
     */
    public OcrResultEntity.OcrResultEntityBuilder extractFromFile(File imageFile) {
        try {
            byte[] imageBytes = Files.readAllBytes(imageFile.toPath());
            String base64Image = Base64.getEncoder().encodeToString(imageBytes);
            return extractFromBase64(base64Image);
        } catch (Exception e) {
            log.error("Error reading file for OCR: {}", imageFile.getAbsolutePath(), e);
            return OcrResultEntity.builder()
                .status("failed")
                .errorMessage("Cannot read file: " + e.getMessage());
        }
    }

    /**
     * OCR a base64-encoded image (used by Chrome Extension)
     */
    public OcrResultEntity.OcrResultEntityBuilder extractFromBase64(String base64Image) {
        try {
            // Remove data:image/...;base64, prefix if present
            String cleanBase64 = base64Image.contains(",")
                ? base64Image.substring(base64Image.indexOf(",") + 1)
                : base64Image;

            // Build Vision API request body
            Map<String, Object> requestBody = buildVisionRequest(cleanBase64);

            // Call Vision API
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

            String url = VISION_API_URL + apiKey;
            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

            // Parse response
            return parseVisionResponse(response.getBody());

        } catch (Exception e) {
            log.error("Google Vision API call failed", e);
            return OcrResultEntity.builder()
                .status("failed")
                .errorMessage("Vision API error: " + e.getMessage());
        }
    }

    private Map<String, Object> buildVisionRequest(String base64Image) {
        Map<String, Object> imageSource = new HashMap<>();
        imageSource.put("content", base64Image);

        Map<String, Object> image = new HashMap<>();
        image.put("content", base64Image);

        Map<String, Object> feature = new HashMap<>();
        feature.put("type", "DOCUMENT_TEXT_DETECTION");
        feature.put("maxResults", 1);

        Map<String, Object> request = new HashMap<>();
        request.put("image", image);
        request.put("features", List.of(feature));

        // Add image context for better Vietnamese text recognition
        Map<String, Object> imageContext = new HashMap<>();
        imageContext.put("languageHints", List.of("vi", "en"));
        request.put("imageContext", imageContext);

        Map<String, Object> body = new HashMap<>();
        body.put("requests", List.of(request));
        return body;
    }

    private OcrResultEntity.OcrResultEntityBuilder parseVisionResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode responses = root.path("responses");

            if (!responses.isArray() || responses.isEmpty()) {
                return OcrResultEntity.builder().status("failed").errorMessage("Empty Vision API response");
            }

            JsonNode firstResponse = responses.get(0);

            // Check for errors
            if (firstResponse.has("error")) {
                String errorMsg = firstResponse.path("error").path("message").asText();
                log.error("Vision API returned error: {}", errorMsg);
                return OcrResultEntity.builder().status("failed").errorMessage(errorMsg);
            }

            // Extract full text
            String fullText = firstResponse.path("fullTextAnnotation").path("text").asText("");
            log.info("Vision API extracted {} characters", fullText.length());

            // Extract word-level annotations with bounding boxes
            List<WordAnnotation> wordAnnotations = new ArrayList<>();
            double totalConfidence = 0.0;
            int wordCount = 0;

            JsonNode pages = firstResponse.path("fullTextAnnotation").path("pages");
            for (JsonNode page : pages) {
                for (JsonNode block : page.path("blocks")) {
                    for (JsonNode paragraph : block.path("paragraphs")) {
                        for (JsonNode word : paragraph.path("words")) {
                            // Build word text from symbols
                            StringBuilder wordText = new StringBuilder();
                            for (JsonNode symbol : word.path("symbols")) {
                                wordText.append(symbol.path("text").asText(""));
                                // Check for space after symbol
                                String detectedBreak = symbol.path("property")
                                    .path("detectedBreak").path("type").asText("");
                                if ("SPACE".equals(detectedBreak) || "EOL_SURE_SPACE".equals(detectedBreak)) {
                                    wordText.append(" ");
                                }
                            }

                            double confidence = word.path("confidence").asDouble(0.8);
                            totalConfidence += confidence;
                            wordCount++;

                            // Extract bounding box (normalized vertices)
                            BoundingBox bbox = extractBoundingBox(word.path("boundingBox"));

                            wordAnnotations.add(WordAnnotation.builder()
                                .text(wordText.toString().trim())
                                .confidence(confidence)
                                .boundingBox(bbox)
                                .build());
                        }
                    }
                }
            }

            double avgConfidence = wordCount > 0 ? totalConfidence / wordCount : 0.0;

            // Extract structured invoice fields from full text
            Map<String, String> extractedFields = extractInvoiceFields(fullText);

            return OcrResultEntity.builder()
                .fullText(fullText)
                .extractedFields(extractedFields)
                .wordAnnotations(wordAnnotations)
                .confidence(avgConfidence)
                .status("completed");

        } catch (Exception e) {
            log.error("Error parsing Vision API response", e);
            return OcrResultEntity.builder()
                .status("failed")
                .errorMessage("Parse error: " + e.getMessage());
        }
    }

    private BoundingBox extractBoundingBox(JsonNode boundingBoxNode) {
        JsonNode vertices = boundingBoxNode.path("normalizedVertices");
        if (!vertices.isArray() || vertices.isEmpty()) {
            // Try non-normalized vertices
            vertices = boundingBoxNode.path("vertices");
        }

        if (vertices.isArray() && vertices.size() >= 2) {
            double x1 = vertices.get(0).path("x").asDouble(0);
            double y1 = vertices.get(0).path("y").asDouble(0);
            double x2 = vertices.size() >= 3 ? vertices.get(2).path("x").asDouble(x1) : x1;
            double y2 = vertices.size() >= 3 ? vertices.get(2).path("y").asDouble(y1) : y1;

            return BoundingBox.builder()
                .x(Math.min(x1, x2))
                .y(Math.min(y1, y2))
                .width(Math.abs(x2 - x1))
                .height(Math.abs(y2 - y1))
                .build();
        }

        return BoundingBox.builder().x(0.0).y(0.0).width(0.0).height(0.0).build();
    }

    /**
     * Parse invoice fields from raw OCR text using regex patterns
     */
    private Map<String, String> extractInvoiceFields(String text) {
        Map<String, String> fields = new HashMap<>();
        if (text == null || text.isEmpty()) return fields;

        String upperText = text.toUpperCase();

        // Invoice Number — e.g., "Số: 0001234" / "No: INV-001" / "Invoice No: 12345"
        extractByPatterns(text, fields, "invoiceNumber",
            "(?i)(?:số hóa đơn|invoice\\s*no\\.?|number|no\\.?|hóa đơn số)[:\\s#]*(\\S+)",
            "(?i)(?:INV|HD|HDGT|HDBH)[-/]?([0-9]+)",
            "(?m)^\\s*(?:Số|No)[\\.:]?\\s*([A-Z0-9/-]+)"
        );

        // Date — e.g., "Ngày: 25/05/2026" / "Date: 2026-05-25"
        extractByPatterns(text, fields, "invoiceDate",
            "(?i)(?:ngày|date|issued)[:\\s]*(\\d{1,2}[/\\-.]\\d{1,2}[/\\-.]\\d{2,4})",
            "(?i)(?:ngày)[\\s]+(\\d{1,2})\\s+tháng\\s+(\\d{1,2})\\s+năm\\s+(\\d{4})"
        );

        // Total amount
        extractByPatterns(text, fields, "totalAmount",
            "(?i)(?:tổng\\s*cộng|total\\s*amount|tổng\\s*tiền|grand\\s*total)[:\\s]*([\\d,\\.]+(?:\\s*(?:VND|VNĐ|đ|USD))?)",
            "(?i)(?:thành\\s*tiền|amount\\s*due)[:\\s]*([\\d,\\.]+)"
        );

        // Vendor / Seller
        extractByPatterns(text, fields, "vendorName",
            "(?i)(?:đơn\\s*vị\\s*bán|seller|vendor|công\\s*ty\\s*bán|bên\\s*bán)[:\\s]*([^\\n]{3,60})",
            "(?i)(?:tên\\s*đơn\\s*vị|company\\s*name)[:\\s]*([^\\n]{3,60})"
        );

        // Tax ID
        extractByPatterns(text, fields, "taxId",
            "(?i)(?:mã\\s*số\\s*thuế|MST|tax\\s*(?:id|code|number))[:\\s]*([0-9-]{10,14})"
        );

        // VAT
        extractByPatterns(text, fields, "vat",
            "(?i)(?:thuế\\s*GTGT|VAT|thuế)[:\\s]*([\\d,\\.]+(?:\\s*%)?)"
        );

        // Currency
        if (upperText.contains("VND") || upperText.contains("VNĐ") || text.contains("đồng")) {
            fields.put("currency", "VND");
        } else if (upperText.contains("USD") || upperText.contains("$")) {
            fields.put("currency", "USD");
        }

        // Buyer
        extractByPatterns(text, fields, "buyerName",
            "(?i)(?:đơn\\s*vị\\s*mua|buyer|purchaser|bên\\s*mua|khách\\s*hàng)[:\\s]*([^\\n]{3,60})"
        );

        log.info("Extracted {} invoice fields from OCR text", fields.size());
        return fields;
    }

    private void extractByPatterns(String text, Map<String, String> fields, String fieldName, String... patterns) {
        if (fields.containsKey(fieldName)) return;
        for (String pattern : patterns) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(pattern).matcher(text);
            if (m.find()) {
                String value = m.groupCount() >= 3
                    ? m.group(1) + "/" + m.group(2) + "/" + m.group(3)  // date parts
                    : m.group(1);
                if (value != null && !value.isBlank()) {
                    fields.put(fieldName, value.trim());
                    return;
                }
            }
        }
    }
}
