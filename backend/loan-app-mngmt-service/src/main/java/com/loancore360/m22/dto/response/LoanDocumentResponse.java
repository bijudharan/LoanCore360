package com.loancore360.m22.dto.response;

import java.time.LocalDateTime;

public record LoanDocumentResponse(
        Long documentId,
        Long applicationId,
        String documentType,
        String fileUri,
        String originalFileName,
        String contentType,
        Long fileSize,
        LocalDateTime uploadedDate,
        String verificationStatus,
        String verificationRemarks,
        LocalDateTime verifiedDate
) {}
