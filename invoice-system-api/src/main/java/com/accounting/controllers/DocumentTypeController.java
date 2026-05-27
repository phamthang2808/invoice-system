package com.accounting.controllers;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.accounting.models.dto.DocumentTypeDTO;
import com.accounting.models.response.ApiResponse;
import com.accounting.services.DocumentTypeService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/document-types")
@RequiredArgsConstructor
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"})
public class DocumentTypeController {
    private final DocumentTypeService documentTypeService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<DocumentTypeDTO>>> getAllDocumentTypes() {
        List<DocumentTypeDTO> documentTypes = documentTypeService.getAllActiveDocumentTypes();
        return ResponseEntity.ok(ApiResponse.success("Get all document types successfully", documentTypes));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DocumentTypeDTO>> getDocumentTypeById(@PathVariable Long id) {
        DocumentTypeDTO documentType = documentTypeService.getDocumentTypeById(id);
        return ResponseEntity.ok(ApiResponse.success("Get document type successfully", documentType));
    }

    @GetMapping("/code/{code}")
    public ResponseEntity<ApiResponse<DocumentTypeDTO>> getDocumentTypeByCode(@PathVariable String code) {
        DocumentTypeDTO documentType = documentTypeService.getDocumentTypeByCode(code);
        return ResponseEntity.ok(ApiResponse.success("Get document type successfully", documentType));
    }
}
