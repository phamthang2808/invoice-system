package com.accounting.controllers;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.accounting.exceptions.PermissionDenyException;
import com.accounting.models.dto.DocumentDTO;
import com.accounting.models.request.UploadDocumentRequest;
import com.accounting.models.response.ApiResponse;
import com.accounting.services.AuditLogService;
import com.accounting.services.DocumentService;
import com.accounting.utils.UserUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"})
public class DocumentController {

    private final DocumentService documentService;
    private final UserUtils userUtils;
    private final AuditLogService auditLogService;

    /**
     * Upload a new document
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<DocumentDTO>> uploadDocument(
            @ModelAttribute UploadDocumentRequest request) {
        log.info("Uploading document: {}", request.getFile().getOriginalFilename());
        
        DocumentDTO result = documentService.uploadDocument(request);
        
        // Ghi nhật ký audit logs vào MongoDB
        auditLogService.logAction(
                userUtils.getCurrentUserId(),
                userUtils.getCurrentUserEmail(),
                "upload_document",
                "",
                "Uploaded document: " + result.getFileName(),
                "success"
        );
        
        return ResponseEntity.ok(ApiResponse.success("Document uploaded successfully", result));
    }

    /**
     * Get all documents for a user
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<DocumentDTO>>> getUserDocuments(
            @RequestParam(value = "companyId", required = false) Long companyId) {
        Long userId = userUtils.getCurrentUserId();
        log.info("Fetching documents for user: {}", userId);
        
        List<DocumentDTO> documents;
        if (companyId != null) {
            documents = documentService.getDocumentsByCompanyId(companyId);
        } else {
            documents = documentService.getUserDocuments(userId);
        }
        
        return ResponseEntity.ok(ApiResponse.success("Get documents successfully", documents));
    }

    @GetMapping("/{documentId}")
    public ResponseEntity<ApiResponse<DocumentDTO>> getDocument(
            @PathVariable Long documentId) {
        Long userId = userUtils.getCurrentUserId();
        log.info("Fetching document: {} for user: {}", documentId, userId);
        DocumentDTO document = documentService.getDocumentById(documentId);
        
        // Check if user has access to this document
        if (!document.getUserId().equals(userId)) {
            throw new PermissionDenyException("Access denied");
        }
        
        return ResponseEntity.ok(ApiResponse.success("Get document successfully", document));
    }

    /**
     * Get document file content
     */
    @GetMapping("/{documentId}/file")
    public ResponseEntity<org.springframework.core.io.Resource> getDocumentFile(
            @PathVariable Long documentId) {
        Long userId = userUtils.getCurrentUserId();
        log.info("Fetching document file: {} for user: {}", documentId, userId);
        
        com.accounting.entities.DocumentEntity document = documentService.getDocumentEntityById(documentId);
        if (!document.getUploadedBy().getId().equals(userId)) {
            throw new PermissionDenyException("Access denied");
        }
        
        try {
            java.nio.file.Path filePath = java.nio.file.Paths.get(document.getStoragePath());
            org.springframework.core.io.Resource resource = new org.springframework.core.io.UrlResource(filePath.toUri());
            
            if (resource.exists() || resource.isReadable()) {
                String contentType = document.getMimeType();
                if (contentType == null) {
                    contentType = "application/octet-stream";
                }
                return ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(contentType))
                        .body(resource);
            } else {
                throw new RuntimeException("Could not read file: " + document.getFileName());
            }
        } catch (java.net.MalformedURLException e) {
            throw new RuntimeException("Could not read file: " + document.getFileName(), e);
        }
    }

    /**
     * Delete a document
     */
    @DeleteMapping("/{documentId}")
    public ResponseEntity<ApiResponse<String>> deleteDocument(
            @PathVariable Long documentId) {
        Long userId = userUtils.getCurrentUserId();
        log.info("Deleting document: {} for user: {}", documentId, userId);
        documentService.deleteDocument(documentId, userId);
        
        // Ghi nhật ký audit logs vào MongoDB
        auditLogService.logAction(
                userId,
                userUtils.getCurrentUserEmail(),
                "delete_document",
                "",
                "Deleted document with ID: " + documentId,
                "success"
        );
        
        return ResponseEntity.ok(ApiResponse.success("Document deleted successfully", "Success"));
    }
}
