package com.loancore360.m22.service.impl;

import com.loancore360.m22.client.NotificationClient;
import com.loancore360.m22.constant.DocumentType;
import com.loancore360.m22.constant.LoanApplicationStatus;
import com.loancore360.m22.constant.VerificationStatus;
import com.loancore360.m22.dto.request.DocumentVerificationRequest;
import com.loancore360.m22.dto.request.NotificationRequest;
import com.loancore360.m22.dto.response.LoanDocumentResponse;
import com.loancore360.m22.entity.LoanApplication;
import com.loancore360.m22.entity.LoanDocument;
import com.loancore360.m22.exception.BusinessException;
import com.loancore360.m22.exception.ResourceNotFoundException;
import com.loancore360.m22.repository.LoanApplicationRepository;
import com.loancore360.m22.repository.LoanDocumentRepository;
import com.loancore360.m22.service.FileStorageService;
import com.loancore360.m22.service.LoanDocumentService;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoanDocumentServiceImpl implements LoanDocumentService {

    private static final String SERVICE_NAME = "loanDocumentService";

    private final LoanDocumentRepository documentRepository;
    private final LoanApplicationRepository applicationRepository;
    private final FileStorageService fileStorageService;
    private final NotificationClient notificationClient;

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "uploadDocumentFallback")
    public LoanDocumentResponse uploadDocument(Long applicationId, DocumentType documentType, MultipartFile file) {
        LoanApplication application = findApplicationById(applicationId);
        String fileUri = fileStorageService.store(file, applicationId);

        LoanDocument doc = LoanDocument.builder()
                .loanApplication(application)
                .documentType(documentType)
                .fileUri(fileUri)
                .originalFileName(file.getOriginalFilename())
                .contentType(file.getContentType())
                .fileSize(file.getSize())
                .uploadedDate(LocalDateTime.now())
                .verificationStatus(VerificationStatus.PENDING)
                .build();

        LoanDocument saved = documentRepository.save(doc);
        log.info("Uploaded document {} for application {}", saved.getDocumentId(), applicationId);

        // Uploading a single document is NOT a reliable "I'm done" signal -
        // the branch officer may have asked for multiple things. The
        // awaitingCustomerResponse flag stays set until the customer
        // explicitly hits "Mark as Ready for Review" on their side.

        return toResponse(saved);
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getDocumentsByApplicationFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanDocumentResponse> getDocumentsByApplication(Long applicationId) {
        findApplicationById(applicationId);
        return documentRepository.findByLoanApplicationApplicationId(applicationId).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getDocumentByIdFallback")
    @Retry(name = SERVICE_NAME)
    public LoanDocumentResponse getDocumentById(Long applicationId, Long documentId) {
        return toResponse(findDocumentById(applicationId, documentId));
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "downloadDocumentFallback")
    public Resource downloadDocument(Long applicationId, Long documentId) {
        LoanDocument doc = findDocumentById(applicationId, documentId);
        return fileStorageService.loadAsResource(doc.getFileUri());
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "verifyDocumentFallback")
    public LoanDocumentResponse verifyDocument(Long applicationId, Long documentId, DocumentVerificationRequest request) {
        LoanDocument doc = findDocumentById(applicationId, documentId);
        doc.setVerificationStatus(request.verificationStatus());
        doc.setVerificationRemarks(request.verificationRemarks());
        doc.setVerifiedDate(LocalDateTime.now());
        LoanDocument saved = documentRepository.save(doc);
        log.info("Document {} verification status set to {}", documentId, request.verificationStatus());

        // Rejecting any document means the customer has to re-upload it before
        // the application can move forward. Flip the parent application's
        // awaitingCustomerResponse flag so the app leaves the branch officer's
        // active Draft queue and shows the "Awaiting your response" banner on
        // the customer side. Verifying a document does NOT touch the flag -
        // the customer might still have other rejected docs to fix.
        if (saved.getVerificationStatus() == VerificationStatus.REJECTED
                && saved.getLoanApplication().getStatus() == LoanApplicationStatus.DRAFT) {
            LoanApplication app = saved.getLoanApplication();
            app.setAwaitingCustomerResponse(Boolean.TRUE);
            String docType = saved.getDocumentType().name();
            String reason = (request.verificationRemarks() != null && !request.verificationRemarks().isBlank())
                    ? request.verificationRemarks()
                    : "no reason given";
            app.setRemarks(docType + " document was rejected: " + reason
                    + ". Please re-upload it from the My Documents page.");
            applicationRepository.save(app);
            log.info("Application {} flipped to awaitingCustomerResponse after document {} rejection",
                    applicationId, documentId);
        }

        notifyCustomerOfVerificationDecision(saved, request.verificationRemarks());

        return toResponse(saved);
    }

    /**
     * Branch-officer-level document decisions must reach the customer too.
     * VERIFIED   -> "your document was accepted"
     * REJECTED   -> "your document was rejected, here's why, please re-upload"
     * PENDING    -> nothing (status reset, no actionable change for the customer)
     *
     * If the customer record has no portal user attached, log loudly so the
     * branch officer follows up out of band instead of silently failing.
     */
    private void notifyCustomerOfVerificationDecision(LoanDocument doc, String remarks) {
        VerificationStatus status = doc.getVerificationStatus();
        if (status != VerificationStatus.VERIFIED && status != VerificationStatus.REJECTED) {
            return;
        }

        LoanApplication app = doc.getLoanApplication();
        Long customerUserId = app.getCustomer().getUserId();
        Long applicationId  = app.getApplicationId();
        Long documentId     = doc.getDocumentId();
        String docType      = doc.getDocumentType().name();

        if (customerUserId == null) {
            log.warn("Document {} marked {} on application {}, but customer {} has no portal "
                            + "account (userId is null). Notification was NOT sent.",
                    documentId, status, applicationId, app.getCustomer().getCustomerId());
            return;
        }

        String message;
        if (status == VerificationStatus.VERIFIED) {
            message = "Your " + docType + " document for application #" + applicationId
                    + " has been verified by the branch officer.";
        } else {
            String reason = (remarks != null && !remarks.isBlank())
                    ? " Reason: " + remarks
                    : "";
            message = "Your " + docType + " document for application #" + applicationId
                    + " was rejected by the branch officer." + reason
                    + " Please re-upload it from the My Documents page.";
        }

        try {
            notificationClient.sendNotification(new NotificationRequest(
                    customerUserId,
                    applicationId,
                    message,
                    "APPLICATION_STATUS",
                    app.getStatus().name()
            ));
        } catch (Exception e) {
            log.warn("Notification failed for document {} {} on application {}: {}",
                    documentId, status, applicationId, e.getMessage());
        }
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "deleteDocumentFallback")
    public void deleteDocument(Long applicationId, Long documentId) {
        LoanDocument doc = findDocumentById(applicationId, documentId);
        // Documents can only be removed while the parent application is still
        // editable (DRAFT). Once it's been pushed to the bank (SUBMITTED /
        // UNDER_REVIEW / APPROVED / REJECTED) the docs become part of the
        // audit trail and must not disappear.
        LoanApplicationStatus status = doc.getLoanApplication().getStatus();
        if (status != LoanApplicationStatus.DRAFT) {
            throw new BusinessException(
                    "Documents can only be deleted while the application is in DRAFT. " +
                            "Current status: " + status);
        }
        fileStorageService.delete(doc.getFileUri());
        documentRepository.delete(doc);
        log.info("Deleted document {} from application {}", documentId, applicationId);
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getDocumentsByTypeFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanDocumentResponse> getDocumentsByType(Long applicationId, DocumentType documentType) {
        findApplicationById(applicationId);
        return documentRepository.findByLoanApplicationApplicationIdAndDocumentType(applicationId, documentType)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getPendingDocumentsFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanDocumentResponse> getPendingDocuments(Long applicationId) {
        findApplicationById(applicationId);
        return documentRepository.findByLoanApplicationApplicationIdAndVerificationStatus(
                        applicationId, VerificationStatus.PENDING)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getAllDocumentsFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanDocumentResponse> getAllDocuments() {
        return documentRepository.findAll().stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getAllPendingDocumentsFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanDocumentResponse> getAllPendingDocuments() {
        return documentRepository.findByVerificationStatus(VerificationStatus.PENDING)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    private LoanApplication findApplicationById(Long applicationId) {
        return applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan application not found: " + applicationId));
    }

    private LoanDocument findDocumentById(Long applicationId, Long documentId) {
        return documentRepository.findByDocumentIdAndLoanApplicationApplicationId(documentId, applicationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Document " + documentId + " not found for application " + applicationId));
    }

    private LoanDocumentResponse toResponse(LoanDocument doc) {
        return new LoanDocumentResponse(
                doc.getDocumentId(),
                doc.getLoanApplication().getApplicationId(),
                doc.getDocumentType().name(),
                doc.getFileUri(),
                doc.getOriginalFileName(),
                doc.getContentType(),
                doc.getFileSize(),
                doc.getUploadedDate(),
                doc.getVerificationStatus().name(),
                doc.getVerificationRemarks(),
                doc.getVerifiedDate()
        );
    }

    // ─── CIRCUIT BREAKER FALLBACK METHODS ────────────────────────────────────

    private LoanDocumentResponse uploadDocumentFallback(Long applicationId, DocumentType documentType, MultipartFile file, Throwable t) {
        log.error("Circuit breaker triggered for uploadDocument [app={}]: {}", applicationId, t.getMessage());
        throw new BusinessException("Document service is temporarily unavailable. Please try again later.");
    }

    private List<LoanDocumentResponse> getDocumentsByApplicationFallback(Long applicationId, Throwable t) {
        log.error("Circuit breaker triggered for getDocumentsByApplication [{}]: {}", applicationId, t.getMessage());
        return Collections.emptyList();
    }

    private LoanDocumentResponse getDocumentByIdFallback(Long applicationId, Long documentId, Throwable t) {
        log.error("Circuit breaker triggered for getDocumentById [app={}, doc={}]: {}", applicationId, documentId, t.getMessage());
        throw new BusinessException("Document service is temporarily unavailable. Please try again later.");
    }

    private Resource downloadDocumentFallback(Long applicationId, Long documentId, Throwable t) {
        log.error("Circuit breaker triggered for downloadDocument [app={}, doc={}]: {}", applicationId, documentId, t.getMessage());
        throw new BusinessException("Document download service is temporarily unavailable. Please try again later.");
    }

    private LoanDocumentResponse verifyDocumentFallback(Long applicationId, Long documentId, DocumentVerificationRequest request, Throwable t) {
        log.error("Circuit breaker triggered for verifyDocument [app={}, doc={}]: {}", applicationId, documentId, t.getMessage());
        throw new BusinessException("Document service is temporarily unavailable. Please try again later.");
    }

    private void deleteDocumentFallback(Long applicationId, Long documentId, Throwable t) {
        log.error("Circuit breaker triggered for deleteDocument [app={}, doc={}]: {}", applicationId, documentId, t.getMessage());
        throw new BusinessException("Document service is temporarily unavailable. Please try again later.");
    }

    private List<LoanDocumentResponse> getDocumentsByTypeFallback(Long applicationId, DocumentType documentType, Throwable t) {
        log.error("Circuit breaker triggered for getDocumentsByType [app={}, type={}]: {}", applicationId, documentType, t.getMessage());
        return Collections.emptyList();
    }

    private List<LoanDocumentResponse> getPendingDocumentsFallback(Long applicationId, Throwable t) {
        log.error("Circuit breaker triggered for getPendingDocuments [{}]: {}", applicationId, t.getMessage());
        return Collections.emptyList();
    }

    private List<LoanDocumentResponse> getAllDocumentsFallback(Throwable t) {
        log.error("Circuit breaker triggered for getAllDocuments: {}", t.getMessage());
        return Collections.emptyList();
    }

    private List<LoanDocumentResponse> getAllPendingDocumentsFallback(Throwable t) {
        log.error("Circuit breaker triggered for getAllPendingDocuments: {}", t.getMessage());
        return Collections.emptyList();
    }
}
