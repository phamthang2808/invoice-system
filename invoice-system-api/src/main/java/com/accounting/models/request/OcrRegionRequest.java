package com.accounting.models.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OcrRegionRequest {
    /** Base64-encoded image (with or without data:image/...;base64, prefix) */
    private String imageBase64;

    /** Source URL or file name (optional, for reference) */
    private String sourceUrl;

    /** Associated document ID (optional) */
    private Long documentId;

    /** Bounding box within the original page (optional, for metadata) */
    private BboxInfo bbox;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BboxInfo {
        private Double x;
        private Double y;
        private Double width;
        private Double height;
    }
}
