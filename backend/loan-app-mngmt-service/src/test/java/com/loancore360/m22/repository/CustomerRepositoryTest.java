package com.loancore360.m22.repository;

import com.loancore360.m22.constant.*;
import com.loancore360.m22.entity.Customer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@DisplayName("CustomerRepository Integration Tests")
class CustomerRepositoryTest {

    @Autowired private TestEntityManager entityManager;
    @Autowired private CustomerRepository customerRepository;

    private Customer activeRetail;
    private Customer blacklistedCorporate;

    @BeforeEach
    void setUp() {
        activeRetail = entityManager.persistAndFlush(Customer.builder()
                .name("Akash Raj").dob(LocalDate.of(1990, 5, 15))
                .contactInfo("akash@email.com").kycStatus(KYCStatus.VERIFIED)
                .segment(CustomerSegment.RETAIL).customerStatus(CustomerStatus.ACTIVE)
                .build());

        blacklistedCorporate = entityManager.persistAndFlush(Customer.builder()
                .name("Riya Sen").dob(LocalDate.of(1985, 3, 10))
                .contactInfo("riya@corp.com").kycStatus(KYCStatus.PENDING)
                .segment(CustomerSegment.CORPORATE).customerStatus(CustomerStatus.BLACKLISTED)
                .build());
    }

    @Test
    @DisplayName("findByContactInfo() should return customer when contact matches")
    void findByContactInfo_found() {
        Optional<Customer> result = customerRepository.findByContactInfo("akash@email.com");

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("Akash Raj");
    }

    @Test
    @DisplayName("findByContactInfo() should return empty when not found")
    void findByContactInfo_notFound() {
        Optional<Customer> result = customerRepository.findByContactInfo("unknown@email.com");

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("findByNameContainingIgnoreCase() should return partial matches case-insensitively")
    void findByName_partialMatch() {
        List<Customer> result = customerRepository.findByNameContainingIgnoreCase("akash");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Akash Raj");
    }

    @Test
    @DisplayName("findByNameContainingIgnoreCase() should be case-insensitive")
    void findByName_caseInsensitive() {
        List<Customer> result = customerRepository.findByNameContainingIgnoreCase("AKASH");

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("findBySegment() should return only RETAIL customers")
    void findBySegment_retail() {
        List<Customer> result = customerRepository.findBySegment(CustomerSegment.RETAIL);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getContactInfo()).isEqualTo("akash@email.com");
    }

    @Test
    @DisplayName("findBySegment() should return only CORPORATE customers")
    void findBySegment_corporate() {
        List<Customer> result = customerRepository.findBySegment(CustomerSegment.CORPORATE);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getContactInfo()).isEqualTo("riya@corp.com");
    }

    @Test
    @DisplayName("findByKycStatus() should return VERIFIED customers")
    void findByKycStatus_verified() {
        List<Customer> result = customerRepository.findByKycStatus(KYCStatus.VERIFIED);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Akash Raj");
    }

    @Test
    @DisplayName("findByCustomerStatus() should return BLACKLISTED customers")
    void findByCustomerStatus_blacklisted() {
        List<Customer> result = customerRepository.findByCustomerStatus(CustomerStatus.BLACKLISTED);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Riya Sen");
    }

    @Test
    @DisplayName("existsByContactInfo() should return true for existing contact")
    void existsByContactInfo_true() {
        boolean exists = customerRepository.existsByContactInfo("akash@email.com");

        assertThat(exists).isTrue();
    }

    @Test
    @DisplayName("existsByContactInfo() should return false for non-existing contact")
    void existsByContactInfo_false() {
        boolean exists = customerRepository.existsByContactInfo("nobody@email.com");

        assertThat(exists).isFalse();
    }

    @Test
    @DisplayName("countBySegment() should return correct count")
    void countBySegment() {
        long retailCount = customerRepository.countBySegment(CustomerSegment.RETAIL);
        long corpCount = customerRepository.countBySegment(CustomerSegment.CORPORATE);

        assertThat(retailCount).isEqualTo(1L);
        assertThat(corpCount).isEqualTo(1L);
    }

    @Test
    @DisplayName("countByCustomerStatus() should return correct count")
    void countByCustomerStatus() {
        long activeCount = customerRepository.countByCustomerStatus(CustomerStatus.ACTIVE);
        long blacklistCount = customerRepository.countByCustomerStatus(CustomerStatus.BLACKLISTED);

        assertThat(activeCount).isEqualTo(1L);
        assertThat(blacklistCount).isEqualTo(1L);
    }

    @Test
    @DisplayName("save() should persist customer with ACTIVE default status")
    void save_withDefaultStatus() {
        Customer newCustomer = Customer.builder()
                .name("New User").dob(LocalDate.of(2000, 1, 1))
                .contactInfo("new@email.com").kycStatus(KYCStatus.PENDING)
                .segment(CustomerSegment.RETAIL)
                .build();

        Customer saved = customerRepository.save(newCustomer);

        assertThat(saved.getCustomerId()).isNotNull();
        assertThat(saved.getCustomerStatus()).isEqualTo(CustomerStatus.ACTIVE);
    }
}
