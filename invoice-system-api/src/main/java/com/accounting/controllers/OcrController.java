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
     * Start OCR extraction for an uploaded document
     */
    @PostMapping("/extract/{documentId}")
    public ResponseEntity<ApiResponse<OcrResultDTO>> extractDocument(
            @PathVariable Long documentId) {
        log.info("Starting OCR extraction for document: {}", documentId);
        OcrResultDTO result = extractionService.extractDocumentData(documentId);
        return ResponseEntity.ok(ApiResponse.success("OCR extraction completed", result));
    }

    /**
     * Extract text from a specific image region (used by Chrome Extension)
     * Accepts base64 image, calls Google Vision API, returns text + bboxes
     */
    @PostMapping("/extract-region")
    public ResponseEntity<ApiResponse<OcrResultDTO>> extractRegion(
            @RequestBody OcrRegionRequest request) {
        log.info("Extracting OCR from image region, source: {}", request.getSourceUrl());

        if (request.getImageBase64() == null || request.getImageBase64().isEmpty()) {
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("imageBase64 is required", 400));
        }

        OcrResultDTO result = extractionService.extractFromRegion(
            request.getImageBase64(),
            request.getSourceUrl(),
            request.getDocumentId()
        );
        return ResponseEntity.ok(ApiResponse.success("Region OCR completed", result));
    }

    /**
     * Get OCR result by MongoDB ID
     */
    @GetMapping("/result/{resultId}")
    public ResponseEntity<ApiResponse<OcrResultDTO>> getResult(
            @PathVariable String resultId) {
        log.info("Fetching OCR result: {}", resultId);
        OcrResultDTO result = extractionService.getExtractionData(resultId);
        return ResponseEntity.ok(ApiResponse.success("OCR result retrieved", result));
    }

    /**
     * Get latest OCR result for a document
     */
    @GetMapping("/document/{documentId}/latest")
    public ResponseEntity<ApiResponse<OcrResultDTO>> getLatestForDocument(
            @PathVariable Long documentId) {
        OcrResultDTO result = extractionService.getLatestResultForDocument(documentId);
        return ResponseEntity.ok(ApiResponse.success("OCR result retrieved", result));
    }

    /**
     * Get all OCR results for current user
     */
    @GetMapping("/my-results")
    public ResponseEntity<ApiResponse<List<OcrResultDTO>>> getMyResults() {
        List<OcrResultDTO> results = extractionService.getMyOcrResults();
        return ResponseEntity.ok(ApiResponse.success("OCR results retrieved", results));
    }

    /**
     * Approve an OCR result
     */
    @PutMapping("/result/{resultId}/approve")
    public ResponseEntity<ApiResponse<OcrResultDTO>> approveResult(
            @PathVariable String resultId) {
        log.info("Approving OCR result: {}", resultId);
        OcrResultDTO result = extractionService.approveExtraction(resultId);
        return ResponseEntity.ok(ApiResponse.success("OCR result approved", result));
    }

    /**
     * Correct a specific field in OCR result
     */
    @PutMapping("/result/{resultId}/correct/{fieldName}")
    public ResponseEntity<ApiResponse<OcrResultDTO>> correctField(
            @PathVariable String resultId,
            @PathVariable String fieldName,
            @RequestBody FieldCorrectionRequest request) {
        log.info("Correcting field '{}' in result: {}", fieldName, resultId);
        OcrResultDTO result = extractionService.correctField(resultId, fieldName, request.getCorrectedValue());
        return ResponseEntity.ok(ApiResponse.success("Field corrected", result));
    }

    /**
     * Health check
     */
    @GetMapping("/health")
    public ResponseEntity<ApiResponse<String>> health() {
        return ResponseEntity.ok(ApiResponse.success("OCR Service is UP", "Google Vision API ready"));
    }

    // ============ LEGACY ENDPOINTS (backward compatibility) ============

    @GetMapping("/extraction/{extractionId}")
    public ResponseEntity<ApiResponse<Object>> getExtractionDataLegacy(
            @PathVariable Long extractionId) {
        return ResponseEntity.ok(ApiResponse.success("Legacy endpoint",
            extractionService.getExtractionDataLegacy(extractionId)));
    }

    @PutMapping("/extraction/{extractionId}/approve")
    public ResponseEntity<ApiResponse<Object>> approveExtractionLegacy(
            @PathVariable Long extractionId) {
        return ResponseEntity.ok(ApiResponse.success("Approved",
            extractionService.approveExtractionLegacy(extractionId)));
    }

    @PutMapping("/field/{fieldId}/correct")
    public ResponseEntity<ApiResponse<String>> correctFieldLegacy(
            @PathVariable Long fieldId,
            @RequestBody FieldCorrectionRequest request) {
        extractionService.updateExtractedField(fieldId, request.getCorrectedValue());
        return ResponseEntity.ok(ApiResponse.success("Field corrected successfully", "OK"));
    }

    @lombok.Data
    public static class FieldCorrectionRequest {
        private String correctedValue;
    }
}
