package com.accounting.models.dto;

import java.time.LocalDateTime;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExtractedDataDTO {
    private Long id;
    private Long documentId;
    private Long userId;
    private String status; // pending, processing, completed, failed, approved
    private Map<String, String> extractedFields; // e.g., invoiceNumber, total, date, etc.
    private Double confidence;
    private LocalDateTime extractedAt;
    private LocalDateTime approvedAt;
    private String errorMessage;
    private String approvedBy;
}
