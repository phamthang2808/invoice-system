package com.accounting.services;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.accounting.entities.CompanyEntity;
import com.accounting.entities.DocumentEntity;
import com.accounting.entities.DocumentType;
import com.accounting.entities.UserEntity;
import com.accounting.models.dto.DocumentDTO;
import com.accounting.models.request.UploadDocumentRequest;
import com.accounting.repositories.CompanyRepository;
import com.accounting.repositories.DocumentRepository;
import com.accounting.repositories.DocumentTypeRepository;
import com.accounting.repositories.UserRepository;
import com.accounting.utils.UserUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final DocumentTypeRepository documentTypeRepository;
    private final UserUtils userUtils;
    private final ModelMapper modelMapper;

    @Value("${app.file.upload-dir:uploads}")
    private String uploadDir;

    @Value("${app.file.max-size:52428800}")
    private long maxFileSize;

    /**
     * Upload a new document (auto-get userId from JWT)
     */
    public DocumentDTO uploadDocument(UploadDocumentRequest request) {
        Long userId = userUtils.getCurrentUserId();
        log.info("Uploading document for user: {}", userId);
        return uploadDocumentInternal(
                request.getFile(),
                userId,
                request.getCompanyId(),
                request.getDocumentTypeId()
        );
    }

    /**
     * Internal upload document with userId
     */
    private DocumentDTO uploadDocumentInternal(
            MultipartFile file,
            Long userId,
            Long companyId,
            Long documentTypeId) {

        // Validate file
        if (file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }

        if (file.getSize() > maxFileSize) {
            throw new IllegalArgumentException("File size exceeds maximum allowed size");
        }

        // Get user
        UserEntity userEntity = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Get company if provided
        CompanyEntity company = null;
        if (companyId != null) {
            company = companyRepository.findById(companyId)
                    .orElseThrow(() -> new RuntimeException("Company not found"));
        }

        // Get document type
        DocumentType docType = documentTypeRepository.findById(documentTypeId)
                .orElseThrow(() -> new RuntimeException("Document type not found with ID: " + documentTypeId));

        try {
            // Save file to disk
            String fileName = UUID.randomUUID() + "_" + file.getOriginalFilename();
            Path uploadPath = Paths.get(uploadDir);
            Files.createDirectories(uploadPath);
            Files.write(uploadPath.resolve(fileName), file.getBytes());

            // Create document entity using builder pattern
            DocumentEntity documentEntity = DocumentEntity.builder()
                    .fileName(file.getOriginalFilename())
                    .fileUrl(fileName)
                    .storagePath(uploadPath.resolve(fileName).toString())
                    .fileSize(file.getSize())
                    .mimeType(file.getContentType())
                    .fileType(getFileExtension(file.getOriginalFilename()))
                    .uploadedBy(userEntity)
                    .company(company)
                    .documentType(docType)
                    .active(true)
                    .build();

            DocumentEntity saved = documentRepository.save(documentEntity);
            log.info("Document uploaded: {} for user: {}", fileName, userId);

            return convertToDTO(saved);
        } catch (IOException e) {
            log.error("Error uploading file", e);
            throw new RuntimeException("Error uploading file: " + e.getMessage(), e);
        }
    }

    /**
     * Get all documents for a company
     */
    public List<DocumentDTO> getDocumentsByCompanyId(Long companyId) {
        return documentRepository.findByCompanyIdAndActiveTrue(companyId)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Get all documents for a user
     */
    public List<DocumentDTO> getUserDocuments(Long userId) {
        return documentRepository.findByUploadedByIdAndActiveTrue(userId)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Get document by ID
     */
    public DocumentDTO getDocumentById(Long documentId) {
        DocumentEntity documentEntity = documentRepository.findById(documentId)
                .orElseThrow(() -> new RuntimeException("Document not found"));
        return convertToDTO(documentEntity);
    }

    /**
     * Get DocumentEntity by ID for internal use (file serving)
     */
    public DocumentEntity getDocumentEntityById(Long documentId) {
        return documentRepository.findById(documentId)
                .orElseThrow(() -> new RuntimeException("Document not found"));
    }

    /**
     * Delete document (soft delete)
     */
    public void deleteDocument(Long documentId, Long userId) {
        DocumentEntity documentEntity = documentRepository.findById(documentId)
                .orElseThrow(() -> new RuntimeException("Document not found"));

        // Check if user owns this document
        if (!documentEntity.getUploadedBy().getId().equals(userId)) {
            throw new RuntimeException("Unauthorized to delete this document");
        }

        // Soft delete
        documentEntity.setActive(false);
        documentRepository.save(documentEntity);
        log.info("Document deleted: {} for user: {}", documentId, userId);
    }

    /**
     * Convert entity to DTO using ModelMapper with custom mappings
     */
    private DocumentDTO convertToDTO(DocumentEntity documentEntity) {
        DocumentDTO dto = modelMapper.map(documentEntity, DocumentDTO.class);
        
        // Handle custom mappings for nested relationships
        dto.setFileType(documentEntity.getFileType() != null ? 
            documentEntity.getFileType() : documentEntity.getMimeType());
        dto.setDocumentTypeName(documentEntity.getDocumentType().getName());
        dto.setDocumentTypeId(documentEntity.getDocumentType().getId());
        dto.setUserId(documentEntity.getUploadedBy().getId());
        dto.setUserEmail(documentEntity.getUploadedBy().getEmail());
        
        if (documentEntity.getCompany() != null) {
            dto.setCompanyId(documentEntity.getCompany().getId());
            dto.setCompanyName(documentEntity.getCompany().getName());
        } else {
            dto.setCompanyId(null);
            dto.setCompanyName(null);
        }
        
        return dto;
    }

    /**
     * Get file extension from filename
     */
    private String getFileExtension(String fileName) {
        if (fileName != null && fileName.contains(".")) {
            return fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
        }
        return "unknown";
    }
}
