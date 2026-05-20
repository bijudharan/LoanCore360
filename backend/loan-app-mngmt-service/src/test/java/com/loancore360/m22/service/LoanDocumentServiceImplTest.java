package com.loancore360.m22.service;

import com.loancore360.m22.constant.*;
import com.loancore360.m22.dto.request.DocumentVerificationRequest;
import com.loancore360.m22.dto.response.LoanDocumentResponse;
import com.loancore360.m22.entity.Customer;
import com.loancore360.m22.entity.LoanApplication;
import com.loancore360.m22.entity.LoanDocument;
import com.loancore360.m22.exception.ResourceNotFoundException;
import com.loancore360.m22.repository.LoanApplicationRepository;
import com.loancore360.m22.repository.LoanDocumentRepository;
import com.loancore360.m22.service.impl.LoanDocumentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("LoanDocumentServiceImpl Unit Tests")
class LoanDocumentServiceImplTest {

    @Mock private LoanDocumentRepository documentRepository;
    @Mock private LoanApplicationRepository applicationRepository;
    @Mock private FileStorageService fileStorageService;

    @InjectMocks
    private LoanDocumentServiceImpl documentService;

    private LoanApplication sampleApplication;
    private LoanDocument sampleDocument;

    @BeforeEach
    void setUp() {
        Customer customer = Customer.builder()
                .customerId(1L).name("Akash Raj").dob(LocalDate.of(1990, 5, 15))
                .contactInfo("akash@email.com").kycStatus(KYCStatus.VERIFIED)
                .segment(CustomerSegment.RETAIL).customerStatus(CustomerStatus.ACTIVE)
                .build();

        sampleApplication = LoanApplication.builder()
                .applicationId(10L).customer(customer).productId(3L)
                .requestedAmount(BigDecimal.valueOf(500000)).tenureMonths(60)
                .applicationDate(LocalDateTime.now()).status(LoanApplicationStatus.DRAFT)
                .build();

        sampleDocument = LoanDocument.builder()
                .documentId(100L)
                .loanApplication(sampleApplication)
                .documentType(DocumentType.IDENTITY_PROOF)
                .fileUri("uploads/documents/10/uuid.pdf")
                .originalFileName("aadhaar.pdf")
                .contentType("application/pdf")
                .fileSize(102400L)
                .uploadedDate(LocalDateTime.now())
                .verificationStatus(VerificationStatus.PENDING)
                .build();
    }

    // ─── UPLOAD ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("uploadDocument()")
    class Upload {

        @Test
        @DisplayName("should upload document and persist with PENDING status")
        void success() {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "aadhaar.pdf", "application/pdf", "content".getBytes());

            when(applicationRepository.findById(10L)).thenReturn(Optional.of(sampleApplication));
            when(fileStorageService.store(file, 10L)).thenReturn("uploads/documents/10/uuid.pdf");
            when(documentRepository.save(any(LoanDocument.class))).thenReturn(sampleDocument);

            LoanDocumentResponse response = documentService.uploadDocument(10L, DocumentType.IDENTITY_PROOF, file);

            assertThat(response.documentId()).isEqualTo(100L);
            assertThat(response.documentType()).isEqualTo("IDENTITY_PROOF");
            assertThat(response.verificationStatus()).isEqualTo("PENDING");
            assertThat(response.originalFileName()).isEqualTo("aadhaar.pdf");

            verify(fileStorageService).store(file, 10L);
            verify(documentRepository).save(argThat(d ->
                    d.getVerificationStatus() == VerificationStatus.PENDING &&
                    d.getDocumentType() == DocumentType.IDENTITY_PROOF
            ));
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException when application does not exist")
        void applicationNotFound() {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "doc.pdf", "application/pdf", "content".getBytes());
            when(applicationRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> documentService.uploadDocument(99L, DocumentType.IDENTITY_PROOF, file))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("99");

            verify(fileStorageService, never()).store(any(), anyLong());
        }
    }

    // ─── READ ─────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("getDocumentsByApplication()")
    class GetByApplication {

        @Test
        @DisplayName("should return all documents for application")
        void success() {
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(sampleApplication));
            when(documentRepository.findByLoanApplicationApplicationId(10L))
                    .thenReturn(List.of(sampleDocument));

            List<LoanDocumentResponse> result = documentService.getDocumentsByApplication(10L);

            assertThat(result).hasSize(1);
            assertThat(result.get(0).documentId()).isEqualTo(100L);
        }

        @Test
        @DisplayName("should throw when application not found")
        void applicationNotFound() {
            when(applicationRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> documentService.getDocumentsByApplication(99L))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("getDocumentById()")
    class GetById {

        @Test
        @DisplayName("should return document when both applicationId and documentId match")
        void found() {
            when(documentRepository.findByDocumentIdAndLoanApplicationApplicationId(100L, 10L))
                    .thenReturn(Optional.of(sampleDocument));

            LoanDocumentResponse response = documentService.getDocumentById(10L, 100L);

            assertThat(response.documentId()).isEqualTo(100L);
            assertThat(response.applicationId()).isEqualTo(10L);
        }

        @Test
        @DisplayName("should throw when document not found for that application")
        void notFound() {
            when(documentRepository.findByDocumentIdAndLoanApplicationApplicationId(999L, 10L))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> documentService.getDocumentById(10L, 999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("999");
        }
    }

    // ─── VERIFY ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("verifyDocument()")
    class Verify {

        @Test
        @DisplayName("should set status to VERIFIED with remarks and verifiedDate")
        void verifySuccess() {
            DocumentVerificationRequest req = new DocumentVerificationRequest(
                    VerificationStatus.VERIFIED, "Documents look genuine");
            when(documentRepository.findByDocumentIdAndLoanApplicationApplicationId(100L, 10L))
                    .thenReturn(Optional.of(sampleDocument));
            when(documentRepository.save(any())).thenReturn(sampleDocument);

            documentService.verifyDocument(10L, 100L, req);

            verify(documentRepository).save(argThat(d ->
                    d.getVerificationStatus() == VerificationStatus.VERIFIED &&
                    d.getVerificationRemarks().equals("Documents look genuine") &&
                    d.getVerifiedDate() != null
            ));
        }

        @Test
        @DisplayName("should set status to REJECTED")
        void rejectDocument() {
            DocumentVerificationRequest req = new DocumentVerificationRequest(
                    VerificationStatus.REJECTED, "Document is expired");
            when(documentRepository.findByDocumentIdAndLoanApplicationApplicationId(100L, 10L))
                    .thenReturn(Optional.of(sampleDocument));
            when(documentRepository.save(any())).thenReturn(sampleDocument);

            documentService.verifyDocument(10L, 100L, req);

            verify(documentRepository).save(argThat(d ->
                    d.getVerificationStatus() == VerificationStatus.REJECTED
            ));
        }
    }

    // ─── DELETE ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("deleteDocument()")
    class Delete {

        @Test
        @DisplayName("should delete physical file first then DB record")
        void success() {
            when(documentRepository.findByDocumentIdAndLoanApplicationApplicationId(100L, 10L))
                    .thenReturn(Optional.of(sampleDocument));

            documentService.deleteDocument(10L, 100L);

            // File must be deleted before DB record
            var order = inOrder(fileStorageService, documentRepository);
            order.verify(fileStorageService).delete("uploads/documents/10/uuid.pdf");
            order.verify(documentRepository).delete(sampleDocument);
        }
    }

    // ─── FILTER ───────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getDocumentsByType() should return only matching type")
    void getByType() {
        when(applicationRepository.findById(10L)).thenReturn(Optional.of(sampleApplication));
        when(documentRepository.findByLoanApplicationApplicationIdAndDocumentType(10L, DocumentType.IDENTITY_PROOF))
                .thenReturn(List.of(sampleDocument));

        List<LoanDocumentResponse> result = documentService.getDocumentsByType(10L, DocumentType.IDENTITY_PROOF);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).documentType()).isEqualTo("IDENTITY_PROOF");
    }

    @Test
    @DisplayName("getPendingDocuments() should return only PENDING documents")
    void getPending() {
        when(applicationRepository.findById(10L)).thenReturn(Optional.of(sampleApplication));
        when(documentRepository.findByLoanApplicationApplicationIdAndVerificationStatus(
                10L, VerificationStatus.PENDING)).thenReturn(List.of(sampleDocument));

        List<LoanDocumentResponse> result = documentService.getPendingDocuments(10L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).verificationStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("getAllDocuments() should return all documents")
    void getAllDocuments() {
        when(documentRepository.findAll()).thenReturn(List.of(sampleDocument));

        List<LoanDocumentResponse> result = documentService.getAllDocuments();

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("getAllPendingDocuments() should return all pending across applications")
    void getAllPending() {
        when(documentRepository.findByVerificationStatus(VerificationStatus.PENDING))
                .thenReturn(List.of(sampleDocument));

        List<LoanDocumentResponse> result = documentService.getAllPendingDocuments();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).verificationStatus()).isEqualTo("PENDING");
    }
}
