package com.loancore360.m22.repository;

import com.loancore360.m22.constant.*;
import com.loancore360.m22.entity.Customer;
import com.loancore360.m22.entity.LoanApplication;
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

import static org.assertj.core.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@DisplayName("LoanApplicationRepository Integration Tests")
class LoanApplicationRepositoryTest {

    @Autowired private TestEntityManager entityManager;
    @Autowired private LoanApplicationRepository applicationRepository;

    private Customer customer;
    private LoanApplication draftApp;
    private LoanApplication submittedApp;

    @BeforeEach
    void setUp() {
        customer = entityManager.persistAndFlush(Customer.builder()
                .name("Akash Raj").dob(LocalDate.of(1990, 5, 15))
                .contactInfo("akash@email.com").kycStatus(KYCStatus.VERIFIED)
                .segment(CustomerSegment.RETAIL).customerStatus(CustomerStatus.ACTIVE)
                .build());

        draftApp = entityManager.persistAndFlush(LoanApplication.builder()
                .customer(customer).productId(1L)
                .requestedAmount(BigDecimal.valueOf(300000)).tenureMonths(36)
                .applicationDate(LocalDateTime.of(2025, 1, 10, 9, 0))
                .status(LoanApplicationStatus.DRAFT)
                .build());

        submittedApp = entityManager.persistAndFlush(LoanApplication.builder()
                .customer(customer).productId(2L)
                .requestedAmount(BigDecimal.valueOf(700000)).tenureMonths(84)
                .applicationDate(LocalDateTime.of(2025, 3, 15, 14, 30))
                .status(LoanApplicationStatus.SUBMITTED)
                .build());
    }

    @Test
    @DisplayName("findByCustomerCustomerId() should return all applications for a customer")
    void findByCustomerCustomerId() {
        List<LoanApplication> result = applicationRepository.findByCustomerCustomerId(customer.getCustomerId());

        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("findByStatus() should return only DRAFT applications")
    void findByStatus_draft() {
        List<LoanApplication> result = applicationRepository.findByStatus(LoanApplicationStatus.DRAFT);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getRequestedAmount()).isEqualByComparingTo(BigDecimal.valueOf(300000));
    }

    @Test
    @DisplayName("findByStatus() should return only SUBMITTED applications")
    void findByStatus_submitted() {
        List<LoanApplication> result = applicationRepository.findByStatus(LoanApplicationStatus.SUBMITTED);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTenureMonths()).isEqualTo(84);
    }

    @Test
    @DisplayName("findByProductId() should return applications for that product")
    void findByProductId() {
        List<LoanApplication> result = applicationRepository.findByProductId(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProductId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("findByApplicationDateBetween() should return apps within range")
    void findByDateBetween() {
        LocalDateTime from = LocalDateTime.of(2025, 1, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2025, 2, 28, 23, 59);

        List<LoanApplication> result = applicationRepository.findByApplicationDateBetween(from, to);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo(LoanApplicationStatus.DRAFT);
    }

    @Test
    @DisplayName("findByRequestedAmountBetween() should return applications in amount range")
    void findByAmountBetween() {
        List<LoanApplication> result = applicationRepository.findByRequestedAmountBetween(
                BigDecimal.valueOf(200000), BigDecimal.valueOf(400000));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getRequestedAmount()).isEqualByComparingTo(BigDecimal.valueOf(300000));
    }

    @Test
    @DisplayName("countByStatus() should return correct count")
    void countByStatus() {
        long draftCount = applicationRepository.countByStatus(LoanApplicationStatus.DRAFT);
        long submittedCount = applicationRepository.countByStatus(LoanApplicationStatus.SUBMITTED);

        assertThat(draftCount).isEqualTo(1L);
        assertThat(submittedCount).isEqualTo(1L);
    }

    @Test
    @DisplayName("findByCustomerOrderByDateDesc() JPQL should return ordered list")
    void findByCustomerOrderByDateDesc() {
        List<LoanApplication> result = applicationRepository
                .findByCustomerOrderByDateDesc(customer.getCustomerId());

        assertThat(result).hasSize(2);
        // submittedApp was on 2025-03-15, draftApp on 2025-01-10 → submitted comes first
        assertThat(result.get(0).getStatus()).isEqualTo(LoanApplicationStatus.SUBMITTED);
        assertThat(result.get(1).getStatus()).isEqualTo(LoanApplicationStatus.DRAFT);
    }

    @Test
    @DisplayName("countByCustomerId() JPQL should return count for customer")
    void countByCustomerId() {
        long count = applicationRepository.countByCustomerId(customer.getCustomerId());

        assertThat(count).isEqualTo(2L);
    }
}
