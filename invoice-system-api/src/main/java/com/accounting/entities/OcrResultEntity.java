package com.accounting.entities;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Document(collection = "ocr_results")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OcrResultEntity {

    @Id
    private String id;

    private Long documentId;
    private Long userId;
    private String fileName;

    // Full text extracted
    private String fullText;

    // Structured fields extracted
    private Map<String, String> extractedFields;

    // Word-level annotations with bounding boxes
    private List<WordAnnotation> wordAnnotations;

    // Overall confidence score (0.0 - 1.0)
    private Double confidence;

    // Status: processing, completed, failed, approved
    private String status;

    // Error message if failed
    private String errorMessage;

    // Which OCR provider was used
    private String provider; // "google_vision", "openai", "manual"

    // Image URL for display in frontend
    private String imageUrl;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime extractedAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime approvedAt;

    private String approvedBy;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WordAnnotation {
        private String text;
        private Double confidence;
        // Normalized bounding box (0.0 to 1.0 relative to image size)
        private BoundingBox boundingBox;
        private String fieldType; // e.g., "invoiceNumber", "date", "total", etc.
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BoundingBox {
        private Double x;      // top-left x (normalized)
        private Double y;      // top-left y (normalized)
        private Double width;
        private Double height;
    }
}
