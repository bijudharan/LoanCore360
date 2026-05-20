package com.loancore360.m22.repository;

import com.loancore360.m22.constant.CustomerSegment;
import com.loancore360.m22.constant.CustomerStatus;
import com.loancore360.m22.constant.KYCStatus;
import com.loancore360.m22.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    boolean existsByContactInfo(String contactInfo);
    Optional<Customer> findByContactInfo(String contactInfo);
    List<Customer> findByNameContainingIgnoreCase(String name);
    List<Customer> findBySegment(CustomerSegment segment);
    List<Customer> findByKycStatus(KYCStatus kycStatus);
    List<Customer> findByCustomerStatus(CustomerStatus status);
    long countByCustomerStatus(CustomerStatus status);
    long countBySegment(CustomerSegment segment);
    // ── userId linkage ────────────────────────────────────────────────────
    Optional<Customer> findByUserId(Long userId);
    boolean existsByUserId(Long userId);
}