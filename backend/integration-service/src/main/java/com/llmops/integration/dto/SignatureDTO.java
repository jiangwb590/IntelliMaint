package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 签字确认DTO
 */
public class SignatureDTO {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SignRequest {
        private String signerType; // TECHNICIAN / SUPERVISOR
        private String signatureBase64;
        private String signerName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SignatureInfo {
        private String technicianSignature;
        private String supervisorSignature;
        private String technicianSignedAt;
        private String supervisorSignedAt;
        private String technicianSignedBy;
        private String supervisorSignedBy;
    }
}
