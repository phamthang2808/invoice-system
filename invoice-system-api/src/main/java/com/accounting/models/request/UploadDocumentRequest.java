package com.accounting.models.request;

import org.springframework.web.multipart.MultipartFile;

import lombok.Data;

@Data
public class UploadDocumentRequest {
    private MultipartFile file;
    private Long companyId;
    private Long documentTypeId;
}
