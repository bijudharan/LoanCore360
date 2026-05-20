package com.loancore360.m22.service;

import com.loancore360.m22.constant.*;
import com.loancore360.m22.dto.request.*;
import com.loancore360.m22.dto.response.*;
import com.loancore360.m22.entity.Customer;
import com.loancore360.m22.entity.LoanApplication;
import com.loancore360.m22.exception.BusinessException;
import com.loancore360.m22.exception.ResourceNotFoundException;
import com.loancore360.m22.repository.CustomerRepository;
import com.loancore360.m22.repository.LoanApplicationRepository;
import com.loancore360.m22.repository.LoanDocumentRepository;
import com.loancore360.m22.service.impl.LoanApplicationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("LoanApplicationServiceImpl Unit Tests")
class LoanApplicationServiceImplTest {

    @Mock private LoanApplicationRepository applicationRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private LoanDocumentRepository documentRepository;

    @InjectMocks
    private LoanApplicationServiceImpl applicationService;

    private Customer activeCustomer;
    private LoanApplication draftApplication;
    private LoanApplicationRequest createRequest;

    @BeforeEach
    void setUp() {
        activeCustomer = Customer.builder()
                .customerId(1L)
                .name("Akash Raj")
                .dob(LocalDate.of(1990, 5, 15))
                .contactInfo("akash@email.com")
                .kycStatus(KYCStatus.VERIFIED)
                .segment(CustomerSegment.RETAIL)
                .customerStatus(CustomerStatus.ACTIVE)
                .build();

        draftApplication = LoanApplication.builder()
                .applicationId(10L)
                .customer(activeCustomer)
                .productId(3L)
                .requestedAmount(BigDecimal.valueOf(500000))
                .tenureMonths(60)
                .applicationDate(LocalDateTime.now())
                .status(LoanApplicationStatus.DRAFT)
                .build();

        createRequest = new LoanApplicationRequest(1L, 3L, BigDecimal.valueOf(500000), 60, null);
    }

    // ─── CREATE ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("createApplication()")
    class Create {

        @Test
        @DisplayName("should create application in DRAFT status for active customer")
        void success() {
            when(customerRepository.findById(1L)).thenReturn(Optional.of(activeCustomer));
            when(applicationRepository.save(any(LoanApplication.class))).thenReturn(draftApplication);

            LoanApplicationResponse response = applicationService.createApplication(createRequest);

            assertThat(response.applicationId()).isEqualTo(10L);
            assertThat(response.status()).isEqualTo("DRAFT");
            assertThat(response.customerId()).isEqualTo(1L);
            verify(applicationRepository).save(argThat(a ->
                    a.getStatus() == LoanApplicationStatus.DRAFT &&
                    a.getProductId().equals(3L)
            ));
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException when customer does not exist")
        void customerNotFound() {
            when(customerRepository.findById(99L)).thenReturn(Optional.empty());
            LoanApplicationRequest req = new LoanApplicationRequest(99L, 3L, BigDecimal.valueOf(500000), 60, null);

            assertThatThrownBy(() -> applicationService.createApplication(req))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("99");

            verify(applicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw BusinessException for BLACKLISTED customer")
        void blacklistedCustomer() {
            activeCustomer.setCustomerStatus(CustomerStatus.BLACKLISTED);
            when(customerRepository.findById(1L)).thenReturn(Optional.of(activeCustomer));

            assertThatThrownBy(() -> applicationService.createApplication(createRequest))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Blacklisted");

            verify(applicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw BusinessException for CLOSED customer")
        void closedCustomer() {
            activeCustomer.setCustomerStatus(CustomerStatus.CLOSED);
            when(customerRepository.findById(1L)).thenReturn(Optional.of(activeCustomer));

            assertThatThrownBy(() -> applicationService.createApplication(createRequest))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Closed");

            verify(applicationRepository, never()).save(any());
        }
    }

    // ─── READ ─────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("getApplicationById()")
    class GetById {

        @Test
        @DisplayName("should return application when found")
        void found() {
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));

            LoanApplicationResponse response = applicationService.getApplicationById(10L);

            assertThat(response.applicationId()).isEqualTo(10L);
            assertThat(response.requestedAmount()).isEqualByComparingTo(BigDecimal.valueOf(500000));
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException when not found")
        void notFound() {
            when(applicationRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> applicationService.getApplicationById(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("999");
        }
    }

    @Test
    @DisplayName("getAllApplications() should return all applications")
    void getAllApplications() {
        when(applicationRepository.findAll()).thenReturn(List.of(draftApplication));

        List<LoanApplicationResponse> result = applicationService.getAllApplications();

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("getApplicationsByCustomer() should validate customer exists")
    void getByCustomer_customerNotFound() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> applicationService.getApplicationsByCustomer(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("getApplicationsByStatus() should filter by status")
    void getByStatus() {
        when(applicationRepository.findByStatus(LoanApplicationStatus.DRAFT))
                .thenReturn(List.of(draftApplication));

        List<LoanApplicationResponse> result = applicationService.getApplicationsByStatus(LoanApplicationStatus.DRAFT);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).status()).isEqualTo("DRAFT");
    }

    @Test
    @DisplayName("getApplicationsByDateRange() should throw when from is after to")
    void dateRange_fromAfterTo() {
        LocalDate from = LocalDate.of(2025, 5, 1);
        LocalDate to = LocalDate.of(2025, 4, 1);

        assertThatThrownBy(() -> applicationService.getApplicationsByDateRange(from, to))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("date");
    }

    @Test
    @DisplayName("getApplicationsByDateRange() should return applications within range")
    void dateRange_valid() {
        LocalDate from = LocalDate.of(2025, 1, 1);
        LocalDate to = LocalDate.of(2025, 12, 31);
        when(applicationRepository.findByApplicationDateBetween(any(), any()))
                .thenReturn(List.of(draftApplication));

        List<LoanApplicationResponse> result = applicationService.getApplicationsByDateRange(from, to);

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("getApplicationsByAmountRange() should throw when min > max")
    void amountRange_minExceedsMax() {
        assertThatThrownBy(() ->
                applicationService.getApplicationsByAmountRange(BigDecimal.valueOf(100000), BigDecimal.valueOf(50000)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("min");
    }

    // ─── UPDATE ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("updateApplication()")
    class Update {

        @Test
        @DisplayName("should update amount and tenure when status is DRAFT")
        void draft_success() {
            LoanApplicationUpdateRequest req = new LoanApplicationUpdateRequest(null, BigDecimal.valueOf(750000), 84, "Updated");
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));
            when(applicationRepository.save(any())).thenReturn(draftApplication);

            applicationService.updateApplication(10L, req);

            verify(applicationRepository).save(argThat(a ->
                    a.getRequestedAmount().compareTo(BigDecimal.valueOf(750000)) == 0 &&
                    a.getTenureMonths().equals(84)
            ));
        }

        @Test
        @DisplayName("should throw BusinessException when status is not DRAFT")
        void nonDraft_throwsException() {
            draftApplication.setStatus(LoanApplicationStatus.SUBMITTED);
            LoanApplicationUpdateRequest req = new LoanApplicationUpdateRequest(null, BigDecimal.valueOf(750000), 84, null);
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));

            assertThatThrownBy(() -> applicationService.updateApplication(10L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("DRAFT");
        }
    }

    // ─── STATUS TRANSITIONS ───────────────────────────────────────────────────

    @Nested
    @DisplayName("submitApplication()")
    class Submit {

        @Test
        @DisplayName("should transition DRAFT to SUBMITTED")
        void draft_toSubmitted() {
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));
            when(applicationRepository.save(any())).thenReturn(draftApplication);

            applicationService.submitApplication(10L);

            verify(applicationRepository).save(argThat(a -> a.getStatus() == LoanApplicationStatus.SUBMITTED));
        }

        @Test
        @DisplayName("should throw BusinessException when not in DRAFT status")
        void alreadySubmitted_throwsException() {
            draftApplication.setStatus(LoanApplicationStatus.SUBMITTED);
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));

            assertThatThrownBy(() -> applicationService.submitApplication(10L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("DRAFT");
        }
    }

    @Nested
    @DisplayName("updateApplicationStatus()")
    class StatusTransition {

        @Test
        @DisplayName("should allow SUBMITTED to UNDER_REVIEW transition")
        void submittedToUnderReview() {
            draftApplication.setStatus(LoanApplicationStatus.SUBMITTED);
            StatusUpdateRequest req = new StatusUpdateRequest(LoanApplicationStatus.UNDER_REVIEW, "Moving to review");
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));
            when(applicationRepository.save(any())).thenReturn(draftApplication);

            applicationService.updateApplicationStatus(10L, req);

            verify(applicationRepository).save(argThat(a -> a.getStatus() == LoanApplicationStatus.UNDER_REVIEW));
        }

        @Test
        @DisplayName("should allow UNDER_REVIEW to APPROVED transition")
        void underReviewToApproved() {
            draftApplication.setStatus(LoanApplicationStatus.UNDER_REVIEW);
            StatusUpdateRequest req = new StatusUpdateRequest(LoanApplicationStatus.APPROVED, "Approved");
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));
            when(applicationRepository.save(any())).thenReturn(draftApplication);

            applicationService.updateApplicationStatus(10L, req);

            verify(applicationRepository).save(argThat(a -> a.getStatus() == LoanApplicationStatus.APPROVED));
        }

        @Test
        @DisplayName("should throw BusinessException for invalid transition DRAFT to APPROVED")
        void invalidTransition_draftToApproved() {
            StatusUpdateRequest req = new StatusUpdateRequest(LoanApplicationStatus.APPROVED, null);
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));

            assertThatThrownBy(() -> applicationService.updateApplicationStatus(10L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Invalid status transition");
        }

        @Test
        @DisplayName("should throw BusinessException for transition from terminal APPROVED state")
        void terminalState_throwsException() {
            draftApplication.setStatus(LoanApplicationStatus.APPROVED);
            StatusUpdateRequest req = new StatusUpdateRequest(LoanApplicationStatus.REJECTED, null);
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));

            assertThatThrownBy(() -> applicationService.updateApplicationStatus(10L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Invalid status transition");
        }
    }

    // ─── DELETE ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("deleteApplication()")
    class Delete {

        @Test
        @DisplayName("should delete when status is DRAFT")
        void draft_success() {
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));

            applicationService.deleteApplication(10L);

            verify(applicationRepository).delete(draftApplication);
        }

        @Test
        @DisplayName("should throw BusinessException when not DRAFT")
        void nonDraft_throwsException() {
            draftApplication.setStatus(LoanApplicationStatus.SUBMITTED);
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));

            assertThatThrownBy(() -> applicationService.deleteApplication(10L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("DRAFT");

            verify(applicationRepository, never()).delete(any());
        }
    }

    // ─── ELIGIBILITY ──────────────────────────────────────────────────────────

    @Nested
    @DisplayName("checkEligibility()")
    class Eligibility {

        @Test
        @DisplayName("should return eligible when all checks pass and documents exist")
        void allPass_eligible() {
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));
            when(documentRepository.countByLoanApplicationApplicationId(10L)).thenReturn(2L);

            EligibilityResponse response = applicationService.checkEligibility(10L);

            assertThat(response.eligible()).isTrue();
            assertThat(response.failureReasons()).isEmpty();
        }

        @Test
        @DisplayName("should fail when no documents are uploaded")
        void noDocuments_notEligible() {
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));
            when(documentRepository.countByLoanApplicationApplicationId(10L)).thenReturn(0L);

            EligibilityResponse response = applicationService.checkEligibility(10L);

            assertThat(response.eligible()).isFalse();
            assertThat(response.failureReasons()).anyMatch(r -> r.toLowerCase().contains("document"));
        }

        @Test
        @DisplayName("should fail when customer KYC is not verified")
        void kycFailed_notEligible() {
            activeCustomer.setKycStatus(KYCStatus.PENDING);
            when(applicationRepository.findById(10L)).thenReturn(Optional.of(draftApplication));
            when(documentRepository.countByLoanApplicationApplicationId(10L)).thenReturn(1L);

            EligibilityResponse response = applicationService.checkEligibility(10L);

            assertThat(response.eligible()).isFalse();
            assertThat(response.failureReasons()).anyMatch(r -> r.contains("KYC"));
        }
    }

    // ─── STATISTICS ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("getApplicationStatistics() should return count by status")
    void statistics() {
        when(applicationRepository.count()).thenReturn(20L);
        for (LoanApplicationStatus s : LoanApplicationStatus.values()) {
            when(applicationRepository.countByStatus(s)).thenReturn(4L);
        }

        var stats = applicationService.getApplicationStatistics();

        assertThat(stats).containsKey("total");
        assertThat(stats).containsKey("byStatus");
        assertThat(stats.get("total")).isEqualTo(20L);
    }
}
