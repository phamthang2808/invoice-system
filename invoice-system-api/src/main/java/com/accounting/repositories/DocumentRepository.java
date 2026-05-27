 package com.accounting.repositories;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.accounting.entities.DocumentEntity;

@Repository
public interface DocumentRepository extends JpaRepository<DocumentEntity, Long> {
    
    // Find by company
    List<DocumentEntity> findByCompanyId(Long companyId);
    List<DocumentEntity> findByCompanyIdAndActiveTrue(Long companyId);
    
    // Find by user
    List<DocumentEntity> findByUploadedById(Long userId);
    List<DocumentEntity> findByUploadedByIdAndActiveTrue(Long userId);
    
    // Find by upload info
    List<DocumentEntity> findByUploadedByIdAndUploadedAtBetween(Long userId, LocalDateTime start, LocalDateTime end);
    
    // Find by status
    List<DocumentEntity> findByStatus(String status);
    
    // Count methods
    long countByCompanyId(Long companyId);
    long countByStatus(String status);
    long countByUploadedById(Long userId);
    long countByUploadedByIdAndActiveTrue(Long userId);
}
