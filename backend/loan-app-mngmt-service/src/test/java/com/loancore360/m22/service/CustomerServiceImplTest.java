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
import com.loancore360.m22.service.impl.CustomerServiceImpl;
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
@DisplayName("CustomerServiceImpl Unit Tests")
class CustomerServiceImplTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private LoanApplicationRepository loanApplicationRepository;

    @InjectMocks
    private CustomerServiceImpl customerService;

    private Customer sampleCustomer;
    private CustomerRequest sampleRequest;

    @BeforeEach
    void setUp() {
        sampleCustomer = Customer.builder()
                .customerId(1L)
                .name("Akash Raj")
                .dob(LocalDate.of(1990, 5, 15))
                .contactInfo("akash@email.com")
                .kycStatus(KYCStatus.VERIFIED)
                .segment(CustomerSegment.RETAIL)
                .customerStatus(CustomerStatus.ACTIVE)
                .build();

        sampleRequest = new CustomerRequest(
                "Akash Raj",
                LocalDate.of(1990, 5, 15),
                "akash@email.com",
                KYCStatus.VERIFIED,
                CustomerSegment.RETAIL,
                null
        );
    }

    // ─── CREATE ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("createCustomer()")
    class CreateCustomer {

        @Test
        @DisplayName("should create and return customer when contact is unique")
        void success() {
            when(customerRepository.existsByContactInfo("akash@email.com")).thenReturn(false);
            when(customerRepository.save(any(Customer.class))).thenReturn(sampleCustomer);
            when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(0L);

            CustomerResponse response = customerService.createCustomer(sampleRequest);

            assertThat(response.customerId()).isEqualTo(1L);
            assertThat(response.name()).isEqualTo("Akash Raj");
            assertThat(response.kycStatus()).isEqualTo("VERIFIED");
            assertThat(response.customerStatus()).isEqualTo("ACTIVE");
            assertThat(response.applicationCount()).isZero();
            verify(customerRepository).save(any(Customer.class));
        }

        @Test
        @DisplayName("should throw BusinessException when contact info already exists")
        void duplicateContact_throwsBusinessException() {
            when(customerRepository.existsByContactInfo("akash@email.com")).thenReturn(true);

            assertThatThrownBy(() -> customerService.createCustomer(sampleRequest))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("already exists");

            verify(customerRepository, never()).save(any());
        }
    }

    // ─── READ ─────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("getCustomerById()")
    class GetById {

        @Test
        @DisplayName("should return customer response when found")
        void found() {
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));
            when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(3L);

            CustomerResponse response = customerService.getCustomerById(1L);

            assertThat(response.customerId()).isEqualTo(1L);
            assertThat(response.applicationCount()).isEqualTo(3L);
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException when not found")
        void notFound() {
            when(customerRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> customerService.getCustomerById(99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("99");
        }
    }

    @Nested
    @DisplayName("getCustomerByContactInfo()")
    class GetByContactInfo {

        @Test
        @DisplayName("should return customer when contact info matches")
        void found() {
            when(customerRepository.findByContactInfo("akash@email.com"))
                    .thenReturn(Optional.of(sampleCustomer));
            when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(0L);

            CustomerResponse response = customerService.getCustomerByContactInfo("akash@email.com");

            assertThat(response.contactInfo()).isEqualTo("akash@email.com");
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException when contact not found")
        void notFound() {
            when(customerRepository.findByContactInfo("unknown@email.com"))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> customerService.getCustomerByContactInfo("unknown@email.com"))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("searchCustomersByName()")
    class SearchByName {

        @Test
        @DisplayName("should return list of matching customers")
        void returnsMatchingList() {
            when(customerRepository.findByNameContainingIgnoreCase("akash"))
                    .thenReturn(List.of(sampleCustomer));
            when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(0L);

            List<CustomerResponse> result = customerService.searchCustomersByName("akash");

            assertThat(result).hasSize(1);
            assertThat(result.get(0).name()).isEqualTo("Akash Raj");
        }

        @Test
        @DisplayName("should return empty list when no match")
        void noMatch() {
            when(customerRepository.findByNameContainingIgnoreCase("xyz"))
                    .thenReturn(List.of());

            List<CustomerResponse> result = customerService.searchCustomersByName("xyz");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("getAllCustomers()")
    class GetAll {

        @Test
        @DisplayName("should return all customers")
        void returnsAll() {
            Customer second = Customer.builder()
                    .customerId(2L).name("Riya Sen").dob(LocalDate.of(1995, 3, 10))
                    .contactInfo("riya@email.com").kycStatus(KYCStatus.PENDING)
                    .segment(CustomerSegment.CORPORATE).customerStatus(CustomerStatus.ACTIVE)
                    .build();

            when(customerRepository.findAll()).thenReturn(List.of(sampleCustomer, second));
            when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(0L);
            when(loanApplicationRepository.countByCustomerId(2L)).thenReturn(0L);

            List<CustomerResponse> result = customerService.getAllCustomers();

            assertThat(result).hasSize(2);
        }
    }

    // ─── FILTER ───────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getCustomersBySegment() should filter by segment")
    void getBySegment() {
        when(customerRepository.findBySegment(CustomerSegment.RETAIL))
                .thenReturn(List.of(sampleCustomer));
        when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(0L);

        List<CustomerResponse> result = customerService.getCustomersBySegment(CustomerSegment.RETAIL);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).segment()).isEqualTo("RETAIL");
    }

    @Test
    @DisplayName("getCustomersByKYCStatus() should filter by KYC status")
    void getByKYCStatus() {
        when(customerRepository.findByKycStatus(KYCStatus.VERIFIED))
                .thenReturn(List.of(sampleCustomer));
        when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(0L);

        List<CustomerResponse> result = customerService.getCustomersByKYCStatus(KYCStatus.VERIFIED);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).kycStatus()).isEqualTo("VERIFIED");
    }

    // ─── UPDATE ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("updateCustomer()")
    class UpdateCustomer {

        @Test
        @DisplayName("should update all fields successfully")
        void success() {
            CustomerRequest updateReq = new CustomerRequest(
                    "Akash Kumar", LocalDate.of(1990, 5, 15),
                    "akash@email.com", KYCStatus.VERIFIED, CustomerSegment.CORPORATE, null);

            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));
            when(customerRepository.save(any(Customer.class))).thenReturn(sampleCustomer);
            when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(0L);

            customerService.updateCustomer(1L, updateReq);

            verify(customerRepository).save(argThat(c ->
                    c.getName().equals("Akash Kumar") && c.getSegment() == CustomerSegment.CORPORATE
            ));
        }

        @Test
        @DisplayName("should throw BusinessException when new contact info is taken by another customer")
        void contactTaken_throwsException() {
            CustomerRequest updateReq = new CustomerRequest(
                    "Akash Kumar", LocalDate.of(1990, 5, 15),
                    "other@email.com", KYCStatus.VERIFIED, CustomerSegment.RETAIL, null);

            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));
            when(customerRepository.existsByContactInfo("other@email.com")).thenReturn(true);

            assertThatThrownBy(() -> customerService.updateCustomer(1L, updateReq))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("taken");

            verify(customerRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("updateKYCStatus()")
    class UpdateKYC {

        @Test
        @DisplayName("should update KYC status and save")
        void success() {
            KYCUpdateRequest req = new KYCUpdateRequest(KYCStatus.REJECTED, "Documents invalid");
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));
            when(customerRepository.save(any())).thenReturn(sampleCustomer);
            when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(0L);

            customerService.updateKYCStatus(1L, req);

            verify(customerRepository).save(argThat(c -> c.getKycStatus() == KYCStatus.REJECTED));
        }
    }

    @Nested
    @DisplayName("updateCustomerStatus()")
    class UpdateStatus {

        @Test
        @DisplayName("should change customer status to BLACKLISTED")
        void toBlacklisted() {
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));
            when(customerRepository.save(any())).thenReturn(sampleCustomer);
            when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(0L);

            customerService.updateCustomerStatus(1L, CustomerStatus.BLACKLISTED);

            verify(customerRepository).save(argThat(c -> c.getCustomerStatus() == CustomerStatus.BLACKLISTED));
        }
    }

    // ─── DELETE ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("deleteCustomer()")
    class DeleteCustomer {

        @Test
        @DisplayName("should delete when no applications exist")
        void success_noApplications() {
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));
            when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(0L);

            customerService.deleteCustomer(1L);

            verify(customerRepository).delete(sampleCustomer);
        }

        @Test
        @DisplayName("should throw BusinessException when applications exist")
        void hasApplications_throwsException() {
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));
            when(loanApplicationRepository.countByCustomerId(1L)).thenReturn(2L);

            assertThatThrownBy(() -> customerService.deleteCustomer(1L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("2");

            verify(customerRepository, never()).delete(any());
        }
    }

    // ─── ELIGIBILITY ──────────────────────────────────────────────────────────

    @Nested
    @DisplayName("checkCustomerEligibility()")
    class Eligibility {

        @Test
        @DisplayName("should return eligible when customer passes all checks")
        void eligible() {
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));

            EligibilityResponse response = customerService.checkCustomerEligibility(1L);

            assertThat(response.eligible()).isTrue();
            assertThat(response.failureReasons()).isEmpty();
        }

        @Test
        @DisplayName("should fail when customer is BLACKLISTED")
        void blacklisted_notEligible() {
            sampleCustomer.setCustomerStatus(CustomerStatus.BLACKLISTED);
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));

            EligibilityResponse response = customerService.checkCustomerEligibility(1L);

            assertThat(response.eligible()).isFalse();
            assertThat(response.failureReasons()).anyMatch(r -> r.toLowerCase().contains("blacklist"));
        }

        @Test
        @DisplayName("should fail when customer is CLOSED")
        void closed_notEligible() {
            sampleCustomer.setCustomerStatus(CustomerStatus.CLOSED);
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));

            EligibilityResponse response = customerService.checkCustomerEligibility(1L);

            assertThat(response.eligible()).isFalse();
            assertThat(response.failureReasons()).anyMatch(r -> r.toLowerCase().contains("closed"));
        }

        @Test
        @DisplayName("should fail when KYC is PENDING")
        void kycPending_notEligible() {
            sampleCustomer.setKycStatus(KYCStatus.PENDING);
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));

            EligibilityResponse response = customerService.checkCustomerEligibility(1L);

            assertThat(response.eligible()).isFalse();
            assertThat(response.failureReasons()).anyMatch(r -> r.contains("KYC"));
        }

        @Test
        @DisplayName("should fail when customer age is below 18")
        void underage_notEligible() {
            sampleCustomer.setDob(LocalDate.now().minusYears(16));
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));

            EligibilityResponse response = customerService.checkCustomerEligibility(1L);

            assertThat(response.eligible()).isFalse();
            assertThat(response.failureReasons()).anyMatch(r -> r.contains("18"));
        }

        @Test
        @DisplayName("should fail when customer age is above 70")
        void overage_notEligible() {
            sampleCustomer.setDob(LocalDate.now().minusYears(72));
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));

            EligibilityResponse response = customerService.checkCustomerEligibility(1L);

            assertThat(response.eligible()).isFalse();
            assertThat(response.failureReasons()).anyMatch(r -> r.contains("70"));
        }

        @Test
        @DisplayName("should accumulate multiple failure reasons")
        void multipleFailures() {
            sampleCustomer.setCustomerStatus(CustomerStatus.BLACKLISTED);
            sampleCustomer.setKycStatus(KYCStatus.PENDING);
            when(customerRepository.findById(1L)).thenReturn(Optional.of(sampleCustomer));

            EligibilityResponse response = customerService.checkCustomerEligibility(1L);

            assertThat(response.eligible()).isFalse();
            assertThat(response.failureReasons()).hasSizeGreaterThanOrEqualTo(2);
        }
    }

    // ─── STATISTICS ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("getCustomerStatistics() should return aggregated stats")
    void getStatistics() {
        when(customerRepository.count()).thenReturn(10L);
        when(customerRepository.countByCustomerStatus(CustomerStatus.ACTIVE)).thenReturn(8L);
        when(customerRepository.countByCustomerStatus(CustomerStatus.BLACKLISTED)).thenReturn(1L);
        when(customerRepository.countByCustomerStatus(CustomerStatus.CLOSED)).thenReturn(1L);
        when(customerRepository.countBySegment(CustomerSegment.RETAIL)).thenReturn(7L);
        when(customerRepository.countBySegment(CustomerSegment.CORPORATE)).thenReturn(3L);

        var stats = customerService.getCustomerStatistics();

        assertThat(stats).containsKey("totalCustomers");
        assertThat(stats).containsKey("byStatus");
        assertThat(stats).containsKey("bySegment");
        assertThat(stats.get("totalCustomers")).isEqualTo(10L);
    }

    @Test
    @DisplayName("countCustomers() should return total count")
    void countCustomers() {
        when(customerRepository.count()).thenReturn(5L);

        long count = customerService.countCustomers();

        assertThat(count).isEqualTo(5L);
    }
}
