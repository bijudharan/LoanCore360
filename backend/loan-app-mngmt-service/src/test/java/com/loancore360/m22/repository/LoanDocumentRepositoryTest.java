package com.loancore360.m22.repository;

import com.loancore360.m22.constant.*;
import com.loancore360.m22.entity.Customer;
import com.loancore360.m22.entity.LoanApplication;
import com.loancore360.m22.entity.LoanDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@DisplayName("LoanDocumentRepository Integration Tests")
class LoanDocumentRepositoryTest {

    @Autowired private TestEntityManager entityManager;
    @Autowired private LoanDocumentRepository documentRepository;

    private LoanApplication application;
    private LoanDocument identityDoc;
    private LoanDocument incomeDocVerified;

    @BeforeEach
    void setUp() {
        Customer customer = entityManager.persistAndFlush(Customer.builder()
                .name("Akash Raj").dob(LocalDate.of(1990, 5, 15))
                .contactInfo("akash@email.com").kycStatus(KYCStatus.VERIFIED)
                .segment(CustomerSegment.RETAIL).customerStatus(CustomerStatus.ACTIVE)
                .build());

        application = entityManager.persistAndFlush(LoanApplication.builder()
                .customer(customer).productId(1L)
                .requestedAmount(BigDecimal.valueOf(500000)).tenureMonths(60)
                .applicationDate(LocalDateTime.now()).status(LoanApplicationStatus.DRAFT)
                .build());

        identityDoc = entityManager.persistAndFlush(LoanDocument.builder()
                .loanApplication(application)
                .documentType(DocumentType.IDENTITY_PROOF)
                .fileUri("uploads/10/identity.pdf")
                .originalFileName("aadhaar.pdf")
                .contentType("application/pdf")
                .fileSize(102400L)
                .uploadedDate(LocalDateTime.now())
                .verificationStatus(VerificationStatus.PENDING)
                .build());

        incomeDocVerified = entityManager.persistAndFlush(LoanDocument.builder()
                .loanApplication(application)
                .documentType(DocumentType.INCOME_PROOF)
                .fileUri("uploads/10/income.pdf")
                .originalFileName("salary-slip.pdf")
                .contentType("application/pdf")
                .fileSize(51200L)
                .uploadedDate(LocalDateTime.now())
                .verificationStatus(VerificationStatus.VERIFIED)
                .build());
    }

    @Test
    @DisplayName("findByLoanApplicationApplicationId() should return all documents for application")
    void findByApplicationId() {
        List<LoanDocument> docs = documentRepository
                .findByLoanApplicationApplicationId(application.getApplicationId());

        assertThat(docs).hasSize(2);
    }

    @Test
    @DisplayName("findByLoanApplicationApplicationIdAndDocumentType() should filter by type")
    void findByApplicationIdAndType() {
        List<LoanDocument> docs = documentRepository
                .findByLoanApplicationApplicationIdAndDocumentType(
                        application.getApplicationId(), DocumentType.IDENTITY_PROOF);

        assertThat(docs).hasSize(1);
        assertThat(docs.get(0).getOriginalFileName()).isEqualTo("aadhaar.pdf");
    }

    @Test
    @DisplayName("findByLoanApplicationApplicationIdAndVerificationStatus() should return PENDING docs")
    void findByApplicationIdAndVerificationStatus_pending() {
        List<LoanDocument> docs = documentRepository
                .findByLoanApplicationApplicationIdAndVerificationStatus(
                        application.getApplicationId(), VerificationStatus.PENDING);

        assertThat(docs).hasSize(1);
        assertThat(docs.get(0).getDocumentType()).isEqualTo(DocumentType.IDENTITY_PROOF);
    }

    @Test
    @DisplayName("findByLoanApplicationApplicationIdAndVerificationStatus() should return VERIFIED docs")
    void findByApplicationIdAndVerificationStatus_verified() {
        List<LoanDocument> docs = documentRepository
                .findByLoanApplicationApplicationIdAndVerificationStatus(
                        application.getApplicationId(), VerificationStatus.VERIFIED);

        assertThat(docs).hasSize(1);
        assertThat(docs.get(0).getDocumentType()).isEqualTo(DocumentType.INCOME_PROOF);
    }

    @Test
    @DisplayName("findByVerificationStatus() should return all PENDING docs globally")
    void findByVerificationStatus_global() {
        List<LoanDocument> pending = documentRepository.findByVerificationStatus(VerificationStatus.PENDING);

        assertThat(pending).hasSize(1);
    }

    @Test
    @DisplayName("findByDocumentIdAndLoanApplicationApplicationId() should return matching document")
    void findByDocumentIdAndApplicationId_found() {
        Optional<LoanDocument> doc = documentRepository
                .findByDocumentIdAndLoanApplicationApplicationId(
                        identityDoc.getDocumentId(), application.getApplicationId());

        assertThat(doc).isPresent();
        assertThat(doc.get().getDocumentType()).isEqualTo(DocumentType.IDENTITY_PROOF);
    }

    @Test
    @DisplayName("findByDocumentIdAndLoanApplicationApplicationId() should return empty for wrong application")
    void findByDocumentIdAndApplicationId_wrongApp() {
        Optional<LoanDocument> doc = documentRepository
                .findByDocumentIdAndLoanApplicationApplicationId(
                        identityDoc.getDocumentId(), 9999L);

        assertThat(doc).isEmpty();
    }

    @Test
    @DisplayName("countByLoanApplicationApplicationId() should return total document count")
    void countByApplicationId() {
        long count = documentRepository.countByLoanApplicationApplicationId(application.getApplicationId());

        assertThat(count).isEqualTo(2L);
    }

    @Test
    @DisplayName("existsByLoanApplicationApplicationIdAndDocumentType() should return true when type exists")
    void existsByApplicationIdAndType_true() {
        boolean exists = documentRepository.existsByLoanApplicationApplicationIdAndDocumentType(
                application.getApplicationId(), DocumentType.IDENTITY_PROOF);

        assertThat(exists).isTrue();
    }

    @Test
    @DisplayName("existsByLoanApplicationApplicationIdAndDocumentType() should return false for missing type")
    void existsByApplicationIdAndType_false() {
        boolean exists = documentRepository.existsByLoanApplicationApplicationIdAndDocumentType(
                application.getApplicationId(), DocumentType.PROPERTY_DOCUMENT);

        assertThat(exists).isFalse();
    }
}
