package com.accounting.entities;

import java.time.LocalDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Document(collection = "audit_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLogEntity {
    @Id
    private String id;

    private Long userId;

    private String userEmail;

    private String action; // login, upload, view, download, delete, etc.

    private LocalDateTime timestamp;

    private String ipAddress;

    private String details; // JSON string of additional details

    private String status; // success, failed

    private String errorMessage;
}
