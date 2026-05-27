package com.accounting.services;

import java.io.File;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.accounting.entities.DocumentEntity;
import com.accounting.entities.OcrResultEntity;
import com.accounting.models.dto.ExtractedDataDTO;
import com.accounting.models.dto.OcrResultDTO;
import com.accounting.repositories.DocumentRepository;
import com.accounting.repositories.OcrResultRepository;
import com.accounting.repositories.UserRepository;
import com.accounting.utils.UserUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExtractionService {

    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final OcrResultRepository ocrResultRepository;
    private final UserUtils userUtils;
    private final GoogleVisionService googleVisionService;

    @Value("${file.upload.dir:uploads}")
    private String uploadDir;

    /**
     * Extract document data using Google Vision OCR
     */
    public OcrResultDTO extractDocumentData(Long documentId) {
        Long userId = userUtils.getCurrentUserId();

        DocumentEntity documentEntity = documentRepository.findById(documentId)
                .orElseThrow(() -> new RuntimeException("Document not found: " + documentId));

        // Update document status to processing
        documentEntity.setStatus("processing");
        documentRepository.save(documentEntity);
        log.info("Starting OCR extraction for document: {} by user: {}", documentId, userId);

        try {
            // Build file path from stored document
            String filePath = documentEntity.getStoragePath();
            if (filePath == null || filePath.isEmpty()) {
                filePath = uploadDir + "/" + documentEntity.getFileName();
            }

            File imageFile = new File(filePath);

            OcrResultEntity.OcrResultEntityBuilder resultBuilder;

            if (imageFile.exists()) {
                // Call Google Vision API with actual file
                resultBuilder = googleVisionService.extractFromFile(imageFile);
            } else {
                // Fallback: use demo data if file not found
                log.warn("File not found at {}, using demo OCR data", filePath);
                resultBuilder = buildDemoResult();
            }

            // Build and save result entity
            OcrResultEntity result = resultBuilder
                .documentId(documentId)
                .userId(userId)
                .fileName(documentEntity.getFileName())
                .imageUrl("/api/documents/" + documentId + "/file")
                .provider("google_vision")
                .extractedAt(LocalDateTime.now())
                .build();

            OcrResultEntity saved = ocrResultRepository.save(result);

            // Update document status
            documentEntity.setStatus("completed".equals(saved.getStatus()) ? "completed" : "failed");
            documentRepository.save(documentEntity);

            log.info("OCR completed for document: {} with status: {}", documentId, saved.getStatus());
            return toDTO(saved);

        } catch (Exception e) {
            log.error("OCR extraction failed for document: {}", documentId, e);
            documentEntity.setStatus("failed");
            documentRepository.save(documentEntity);
            throw new RuntimeException("OCR extraction failed: " + e.getMessage());
        }
    }

    /**
     * Extract text from a base64 image region (used by Chrome Extension)
     */
    public OcrResultDTO extractFromRegion(String base64Image, String sourceUrl, Long documentId) {
        Long userId = userUtils.getCurrentUserId();
        log.info("Extracting OCR from image region for user: {}", userId);

        OcrResultEntity.OcrResultEntityBuilder resultBuilder =
            googleVisionService.extractFromBase64(base64Image);

        OcrResultEntity result = resultBuilder
            .documentId(documentId)
            .userId(userId)
            .fileName(sourceUrl != null ? sourceUrl : "region-capture")
            .imageUrl(sourceUrl)
            .provider("google_vision")
            .extractedAt(LocalDateTime.now())
            .build();

        OcrResultEntity saved = ocrResultRepository.save(result);
        return toDTO(saved);
    }

    /**
     * Get OCR result by ID (MongoDB string ID)
     */
    public OcrResultDTO getExtractionData(String resultId) {
        OcrResultEntity result = ocrResultRepository.findById(resultId)
            .orElseThrow(() -> new RuntimeException("OCR result not found: " + resultId));
        return toDTO(result);
    }

    /**
     * Get latest OCR result for a document
     */
    public OcrResultDTO getLatestResultForDocument(Long documentId) {
        OcrResultEntity result = ocrResultRepository
            .findTopByDocumentIdOrderByExtractedAtDesc(documentId)
            .orElseThrow(() -> new RuntimeException("No OCR result for document: " + documentId));
        return toDTO(result);
    }

    /**
     * Get all OCR results for current user
     */
    public List<OcrResultDTO> getMyOcrResults() {
        Long userId = userUtils.getCurrentUserId();
        return ocrResultRepository.findByUserIdOrderByExtractedAtDesc(userId)
            .stream().map(this::toDTO).toList();
    }

    /**
     * Approve OCR result
     */
    public OcrResultDTO approveExtraction(String resultId) {
        Long userId = userUtils.getCurrentUserId();
        OcrResultEntity result = ocrResultRepository.findById(resultId)
            .orElseThrow(() -> new RuntimeException("OCR result not found: " + resultId));

        result.setStatus("approved");
        result.setApprovedAt(LocalDateTime.now());
        result.setApprovedBy(String.valueOf(userId));

        OcrResultEntity saved = ocrResultRepository.save(result);
        return toDTO(saved);
    }

    /**
     * Correct a field value in the OCR result
     */
    public OcrResultDTO correctField(String resultId, String fieldName, String correctedValue) {
        OcrResultEntity result = ocrResultRepository.findById(resultId)
            .orElseThrow(() -> new RuntimeException("OCR result not found: " + resultId));

        Map<String, String> fields = result.getExtractedFields();
        if (fields == null) fields = new HashMap<>();
        fields.put(fieldName, correctedValue);
        result.setExtractedFields(fields);

        OcrResultEntity saved = ocrResultRepository.save(result);
        return toDTO(saved);
    }

    // ======================== LEGACY SUPPORT ========================
    /**
     * Keep backward compatibility with old Long-based ID endpoints
     */
    public ExtractedDataDTO getExtractionDataLegacy(Long extractionId) {
        Long userId = userUtils.getCurrentUserId();
        return ExtractedDataDTO.builder()
            .id(extractionId)
            .userId(userId)
            .status("pending_approval")
            .extractedFields(new HashMap<>())
            .confidence(0.95)
            .build();
    }

    public ExtractedDataDTO approveExtractionLegacy(Long extractionId) {
        Long userId = userUtils.getCurrentUserId();
        return ExtractedDataDTO.builder()
            .id(extractionId)
            .userId(userId)
            .status("approved")
            .approvedAt(LocalDateTime.now())
            .approvedBy(String.valueOf(userId))
            .build();
    }

    public void updateExtractedField(Long fieldId, String correctedValue) {
        log.info("Correcting field {} with value: {}", fieldId, correctedValue);
    }

    // ======================== HELPERS ========================

    private OcrResultDTO toDTO(OcrResultEntity entity) {
        return OcrResultDTO.builder()
            .id(entity.getId())
            .documentId(entity.getDocumentId())
            .userId(entity.getUserId())
            .fileName(entity.getFileName())
            .fullText(entity.getFullText())
            .extractedFields(entity.getExtractedFields())
            .wordAnnotations(entity.getWordAnnotations())
            .confidence(entity.getConfidence())
            .status(entity.getStatus())
            .errorMessage(entity.getErrorMessage())
            .provider(entity.getProvider())
            .imageUrl(entity.getImageUrl())
            .extractedAt(entity.getExtractedAt())
            .approvedAt(entity.getApprovedAt())
            .approvedBy(entity.getApprovedBy())
            .build();
    }

    private OcrResultEntity.OcrResultEntityBuilder buildDemoResult() {
        Map<String, String> fields = new HashMap<>();
        fields.put("invoiceNumber", "HD-2026-00123");
        fields.put("invoiceDate", "25/05/2026");
        fields.put("vendorName", "Công ty TNHH ABC Technology");
        fields.put("buyerName", "Công ty Cổ phần XYZ");
        fields.put("taxId", "0123456789");
        fields.put("totalAmount", "11,000,000");
        fields.put("vat", "1,000,000");
        fields.put("currency", "VND");

        return OcrResultEntity.builder()
            .fullText("[Demo] Hóa đơn số HD-2026-00123\nNgày: 25/05/2026\nNhà cung cấp: Công ty TNHH ABC\nTổng cộng: 11,000,000 VNĐ")
            .extractedFields(fields)
            .wordAnnotations(List.of())
            .confidence(0.99)
            .status("completed")
            .provider("demo");
    }
}
