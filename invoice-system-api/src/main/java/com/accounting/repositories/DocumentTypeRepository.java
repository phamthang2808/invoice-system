package com.accounting.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.accounting.entities.DocumentType;

@Repository
public interface DocumentTypeRepository extends JpaRepository<DocumentType, Long> {
    Optional<DocumentType> findByCode(String code);

    Optional<DocumentType> findByName(String name);

    Optional<DocumentType> findByNameIgnoreCase(String name);

    List<DocumentType> findByActiveTrue();
}
