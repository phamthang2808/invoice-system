package com.accounting.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import com.accounting.entities.OcrResultEntity;

@Repository
public interface OcrResultRepository extends MongoRepository<OcrResultEntity, String> {

    List<OcrResultEntity> findByDocumentIdOrderByExtractedAtDesc(Long documentId);

    List<OcrResultEntity> findByUserIdOrderByExtractedAtDesc(Long userId);

    Optional<OcrResultEntity> findTopByDocumentIdOrderByExtractedAtDesc(Long documentId);

    List<OcrResultEntity> findByStatus(String status);
}
