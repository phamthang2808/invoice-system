package com.accounting.services;

import java.util.List;
import java.util.stream.Collectors;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import com.accounting.entities.DocumentType;
import com.accounting.models.dto.DocumentTypeDTO;
import com.accounting.repositories.DocumentTypeRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentTypeService {
    private final DocumentTypeRepository documentTypeRepository;
    private final ModelMapper modelMapper;

    public List<DocumentTypeDTO> getAllActiveDocumentTypes() {
        return documentTypeRepository.findByActiveTrue().stream()
                .map(docType -> modelMapper.map(docType, DocumentTypeDTO.class))
                .collect(Collectors.toList());
    }

    public DocumentTypeDTO getDocumentTypeById(Long id) {
        DocumentType docType = documentTypeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Document Type not found"));
        return modelMapper.map(docType, DocumentTypeDTO.class);
    }

    public DocumentTypeDTO getDocumentTypeByCode(String code) {
        DocumentType docType = documentTypeRepository.findByCode(code)
                .orElseThrow(() -> new IllegalArgumentException("Document Type not found with code: " + code));
        return modelMapper.map(docType, DocumentTypeDTO.class);
    }
}
