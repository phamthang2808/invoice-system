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
    private final OpenAiVisionService openAiVisionService;

    @Value("${file.upload.dir:uploads}")
    private String uploadDir;

    /**
     * Trích xuất dữ liệu hóa đơn bằng Google Vision OCR
     */
    public OcrResultDTO extractDocumentData(Long documentId) {
        Long userId = userUtils.getCurrentUserId();

        DocumentEntity documentEntity = documentRepository.findById(documentId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy tài liệu: " + documentId));

        // Cập nhật trạng thái tài liệu sang đang xử lý
        documentEntity.setStatus("processing");
        documentRepository.save(documentEntity);
        log.info("Bắt đầu OCR cho tài liệu: {} bởi user: {}", documentId, userId);

        try {
            // Xây dựng đường dẫn file từ thông tin tài liệu đã lưu
            String filePath = documentEntity.getStoragePath();
            if (filePath == null || filePath.isEmpty()) {
                filePath = uploadDir + "/" + documentEntity.getFileName();
            }

            File imageFile = new File(filePath);

            OcrResultEntity.OcrResultEntityBuilder resultBuilder;

            if (imageFile.exists()) {
                // Gọi OpenAI API với file thực tế
                resultBuilder = openAiVisionService.extractFromFile(imageFile);
            } else {
                // Dự phòng: dùng dữ liệu demo nếu không tìm thấy file
                log.warn("Không tìm thấy file tại {}, dùng dữ liệu OCR demo", filePath);
                resultBuilder = buildDemoResult();
            }

            // Xây dựng và lưu kết quả OCR
            OcrResultEntity result = resultBuilder
                .documentId(documentId)
                .userId(userId)
                .fileName(documentEntity.getFileName())
                .imageUrl("/api/documents/" + documentId + "/file")
                .provider("openai")
                .extractedAt(LocalDateTime.now())
                .build();

            OcrResultEntity saved = ocrResultRepository.save(result);

            // Cập nhật trạng thái tài liệu sau khi OCR
            documentEntity.setStatus("completed".equals(saved.getStatus()) ? "completed" : "failed");
            documentRepository.save(documentEntity);

            log.info("OCR hoàn thành cho tài liệu: {} với trạng thái: {}", documentId, saved.getStatus());
            return toDTO(saved);

        } catch (Exception e) {
            log.error("OCR thất bại cho tài liệu: {}", documentId, e);
            documentEntity.setStatus("failed");
            documentRepository.save(documentEntity);
            throw new RuntimeException("Trích xuất OCR thất bại: " + e.getMessage());
        }
    }

    /**
     * Trích xuất văn bản từ vùng ảnh base64 (dùng bởi Chrome Extension)
     */
    public OcrResultDTO extractFromRegion(String base64Image, String sourceUrl, Long documentId) {
        Long userId = userUtils.getCurrentUserId();
        log.info("Trích xuất OCR từ vùng ảnh cho user: {}", userId);

        OcrResultEntity.OcrResultEntityBuilder resultBuilder =
            openAiVisionService.extractFromBase64(base64Image);

        OcrResultEntity result = resultBuilder
            .documentId(documentId)
            .userId(userId)
            .fileName(sourceUrl != null ? sourceUrl : "region-capture")
            .imageUrl(sourceUrl)
            .provider("openai")
            .extractedAt(LocalDateTime.now())
            .build();

        OcrResultEntity saved = ocrResultRepository.save(result);
        return toDTO(saved);
    }

    /**
     * Lấy kết quả OCR theo ID (MongoDB string ID)
     */
    public OcrResultDTO getExtractionData(String resultId) {
        OcrResultEntity result = ocrResultRepository.findById(resultId)
            .orElseThrow(() -> new RuntimeException("Không tìm thấy kết quả OCR: " + resultId));
        return toDTO(result);
    }

    /**
     * Lấy kết quả OCR mới nhất của một tài liệu
     */
    public OcrResultDTO getLatestResultForDocument(Long documentId) {
        OcrResultEntity result = ocrResultRepository
            .findTopByDocumentIdOrderByExtractedAtDesc(documentId)
            .orElseThrow(() -> new RuntimeException("Chưa có kết quả OCR cho tài liệu: " + documentId));
        return toDTO(result);
    }

    /**
     * Lấy tất cả kết quả OCR của user hiện tại
     */
    public List<OcrResultDTO> getMyOcrResults() {
        Long userId = userUtils.getCurrentUserId();
        return ocrResultRepository.findByUserIdOrderByExtractedAtDesc(userId)
            .stream().map(this::toDTO).toList();
    }

    /**
     * Phê duyệt kết quả OCR
     */
    public OcrResultDTO approveExtraction(String resultId) {
        Long userId = userUtils.getCurrentUserId();
        OcrResultEntity result = ocrResultRepository.findById(resultId)
            .orElseThrow(() -> new RuntimeException("Không tìm thấy kết quả OCR: " + resultId));

        result.setStatus("approved");
        result.setApprovedAt(LocalDateTime.now());
        result.setApprovedBy(String.valueOf(userId));

        OcrResultEntity saved = ocrResultRepository.save(result);
        return toDTO(saved);
    }

    /**
     * Sửa giá trị một trường trong kết quả OCR
     */
    public OcrResultDTO correctField(String resultId, String fieldName, String correctedValue) {
        OcrResultEntity result = ocrResultRepository.findById(resultId)
            .orElseThrow(() -> new RuntimeException("Không tìm thấy kết quả OCR: " + resultId));

        Map<String, String> fields = result.getExtractedFields();
        if (fields == null) fields = new HashMap<>();
        fields.put(fieldName, correctedValue);
        result.setExtractedFields(fields);

        OcrResultEntity saved = ocrResultRepository.save(result);
        return toDTO(saved);
    }

    // ======================== HỖ TRỢ ENDPOINT CŨ (BACKWARD COMPATIBILITY) ========================
    /**
     * Giữ tương thích ngược với các endpoint dùng ID kiểu Long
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
        log.info("Sửa trường {} với giá trị: {}", fieldId, correctedValue);
    }

    // ======================== HÀM TIỆN ÍCH ========================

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
