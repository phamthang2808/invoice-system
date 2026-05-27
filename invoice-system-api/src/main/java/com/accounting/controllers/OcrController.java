package com.accounting.controllers;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.accounting.models.dto.OcrResultDTO;
import com.accounting.models.request.OcrRegionRequest;
import com.accounting.models.response.ApiResponse;
import com.accounting.services.ExtractionService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/ocr")
@RequiredArgsConstructor
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000", "chrome-extension://*"})
public class OcrController {

    private final ExtractionService extractionService;

    /**
     * Bắt đầu trích xuất OCR cho tài liệu đã tải lên
     */
    @PostMapping("/extract/{documentId}")
    public ResponseEntity<ApiResponse<OcrResultDTO>> extractDocument(
            @PathVariable Long documentId) {
        log.info("Bắt đầu OCR cho tài liệu: {}", documentId);
        OcrResultDTO result = extractionService.extractDocumentData(documentId);
        return ResponseEntity.ok(ApiResponse.success("Trích xuất OCR hoàn thành", result));
    }

    /**
     * Trích xuất văn bản từ một vùng ảnh cụ thể (dùng bởi Chrome Extension)
     * Nhận ảnh base64, gọi Google Vision API, trả về text + bounding boxes
     */
    @PostMapping("/extract-region")
    public ResponseEntity<ApiResponse<OcrResultDTO>> extractRegion(
            @RequestBody OcrRegionRequest request) {
        log.info("Trích xuất OCR từ vùng ảnh, nguồn: {}", request.getSourceUrl());

        if (request.getImageBase64() == null || request.getImageBase64().isEmpty()) {
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("imageBase64 là bắt buộc", 400));
        }

        OcrResultDTO result = extractionService.extractFromRegion(
            request.getImageBase64(),
            request.getSourceUrl(),
            request.getDocumentId()
        );
        return ResponseEntity.ok(ApiResponse.success("Trích xuất vùng OCR hoàn thành", result));
    }

    /**
     * Lấy kết quả OCR theo MongoDB ID
     */
    @GetMapping("/result/{resultId}")
    public ResponseEntity<ApiResponse<OcrResultDTO>> getResult(
            @PathVariable String resultId) {
        log.info("Lấy kết quả OCR: {}", resultId);
        OcrResultDTO result = extractionService.getExtractionData(resultId);
        return ResponseEntity.ok(ApiResponse.success("Lấy kết quả OCR thành công", result));
    }

    /**
     * Lấy kết quả OCR mới nhất của một tài liệu
     */
    @GetMapping("/document/{documentId}/latest")
    public ResponseEntity<ApiResponse<OcrResultDTO>> getLatestForDocument(
            @PathVariable Long documentId) {
        OcrResultDTO result = extractionService.getLatestResultForDocument(documentId);
        return ResponseEntity.ok(ApiResponse.success("Lấy kết quả OCR thành công", result));
    }

    /**
     * Lấy tất cả kết quả OCR của user hiện tại
     */
    @GetMapping("/my-results")
    public ResponseEntity<ApiResponse<List<OcrResultDTO>>> getMyResults() {
        List<OcrResultDTO> results = extractionService.getMyOcrResults();
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách kết quả OCR thành công", results));
    }

    /**
     * Phê duyệt kết quả OCR
     */
    @PutMapping("/result/{resultId}/approve")
    public ResponseEntity<ApiResponse<OcrResultDTO>> approveResult(
            @PathVariable String resultId) {
        log.info("Phê duyệt kết quả OCR: {}", resultId);
        OcrResultDTO result = extractionService.approveExtraction(resultId);
        return ResponseEntity.ok(ApiResponse.success("Kết quả OCR đã được phê duyệt", result));
    }

    /**
     * Sửa giá trị một trường cụ thể trong kết quả OCR
     */
    @PutMapping("/result/{resultId}/correct/{fieldName}")
    public ResponseEntity<ApiResponse<OcrResultDTO>> correctField(
            @PathVariable String resultId,
            @PathVariable String fieldName,
            @RequestBody FieldCorrectionRequest request) {
        log.info("Sửa trường '{}' trong kết quả: {}", fieldName, resultId);
        OcrResultDTO result = extractionService.correctField(resultId, fieldName, request.getCorrectedValue());
        return ResponseEntity.ok(ApiResponse.success("Đã sửa trường thành công", result));
    }

    /**
     * Kiểm tra trạng thái dịch vụ OCR
     */
    @GetMapping("/health")
    public ResponseEntity<ApiResponse<String>> health() {
        return ResponseEntity.ok(ApiResponse.success("Dịch vụ OCR đang hoạt động", "Google Vision API sẵn sàng"));
    }

    // ============ ENDPOINT CŨ (tương thích ngược) ============

    @GetMapping("/extraction/{extractionId}")
    public ResponseEntity<ApiResponse<Object>> getExtractionDataLegacy(
            @PathVariable Long extractionId) {
        return ResponseEntity.ok(ApiResponse.success("Endpoint cũ",
            extractionService.getExtractionDataLegacy(extractionId)));
    }

    @PutMapping("/extraction/{extractionId}/approve")
    public ResponseEntity<ApiResponse<Object>> approveExtractionLegacy(
            @PathVariable Long extractionId) {
        return ResponseEntity.ok(ApiResponse.success("Đã phê duyệt",
            extractionService.approveExtractionLegacy(extractionId)));
    }

    @PutMapping("/field/{fieldId}/correct")
    public ResponseEntity<ApiResponse<String>> correctFieldLegacy(
            @PathVariable Long fieldId,
            @RequestBody FieldCorrectionRequest request) {
        extractionService.updateExtractedField(fieldId, request.getCorrectedValue());
        return ResponseEntity.ok(ApiResponse.success("Đã sửa trường thành công", "OK"));
    }

    @lombok.Data
    public static class FieldCorrectionRequest {
        private String correctedValue;
    }
}
