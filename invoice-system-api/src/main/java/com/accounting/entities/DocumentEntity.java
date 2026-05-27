package com.accounting.entities;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "documents")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "company_id", nullable = false)
    private CompanyEntity company;

    @ManyToOne
    @JoinColumn(name = "document_type_id", nullable = false)
    private DocumentType documentType;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity uploadedBy;

    @Column(nullable = false)
    private String fileName;

    @Column(nullable = false)
    private String fileUrl;

    private String storagePath; // Actual file path on disk

    private Long fileSize;

    private String mimeType; // pdf, jpg, png, xlsx, csv
    private String fileType; // pdf, jpg, png, xlsx, csv

    @Column(columnDefinition = "VARCHAR(20) DEFAULT 'pending'")
    private String status; // pending, processing, completed, failed

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    @Column(name = "uploaded_at")
    private LocalDateTime uploadedAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    private String errorMessage;

    @Column(columnDefinition = "BOOLEAN DEFAULT true")
    private Boolean active = true; // For soft deletes

    @PrePersist
    protected void onCreate() {
        uploadedAt = LocalDateTime.now();
        status = "pending";
        if (active == null) {
            active = true;
        }
    }

    // Alias for compatibility
    public UserEntity getUser() {
        return uploadedBy;
    }

    public void setUser(UserEntity userEntity) {
        this.uploadedBy = userEntity;
    }

    public LocalDateTime getCreatedAt() {
        return uploadedAt;
    }
}
