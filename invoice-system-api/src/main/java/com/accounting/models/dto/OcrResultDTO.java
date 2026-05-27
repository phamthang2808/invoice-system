package com.accounting.models.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.accounting.entities.OcrResultEntity.WordAnnotation;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OcrResultDTO {
    private String id;
    private Long documentId;
    private Long userId;
    private String fileName;

    // Full raw text from OCR
    private String fullText;

    // Parsed invoice fields
    private Map<String, String> extractedFields;

    // Word-level bounding boxes for overlay rendering
    private List<WordAnnotation> wordAnnotations;

    private Double confidence;
    private String status;   // completed, failed, approved
    private String errorMessage;
    private String provider; // google_vision, demo
    private String imageUrl;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime extractedAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime approvedAt;

    private String approvedBy;
}
