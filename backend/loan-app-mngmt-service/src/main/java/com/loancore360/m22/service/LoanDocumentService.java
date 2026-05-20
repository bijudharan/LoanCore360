package com.loancore360.m22.service;

import com.loancore360.m22.constant.DocumentType;
import com.loancore360.m22.dto.request.DocumentVerificationRequest;
import com.loancore360.m22.dto.response.LoanDocumentResponse;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface LoanDocumentService {
    LoanDocumentResponse uploadDocument(Long applicationId, DocumentType documentType, MultipartFile file);
    List<LoanDocumentResponse> getDocumentsByApplication(Long applicationId);
    LoanDocumentResponse getDocumentById(Long applicationId, Long documentId);
    Resource downloadDocument(Long applicationId, Long documentId);
    LoanDocumentResponse verifyDocument(Long applicationId, Long documentId, DocumentVerificationRequest request);
    void deleteDocument(Long applicationId, Long documentId);
    List<LoanDocumentResponse> getDocumentsByType(Long applicationId, DocumentType documentType);
    List<LoanDocumentResponse> getPendingDocuments(Long applicationId);
    List<LoanDocumentResponse> getAllDocuments();
    List<LoanDocumentResponse> getAllPendingDocuments();
}
