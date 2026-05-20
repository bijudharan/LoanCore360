package com.loancore360.m22.repository;

import com.loancore360.m22.constant.LoanApplicationStatus;
import com.loancore360.m22.entity.LoanApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface LoanApplicationRepository extends JpaRepository<LoanApplication, Long> {
    List<LoanApplication> findByCustomerCustomerId(Long customerId);
    List<LoanApplication> findByStatus(LoanApplicationStatus status);
    List<LoanApplication> findByProductId(Long productId);
    List<LoanApplication> findByApplicationDateBetween(LocalDateTime from, LocalDateTime to);
    List<LoanApplication> findByRequestedAmountBetween(BigDecimal min, BigDecimal max);
    List<LoanApplication> findByCustomerCustomerIdAndStatus(Long customerId, LoanApplicationStatus status);
    long countByStatus(LoanApplicationStatus status);

    @Query("SELECT a FROM LoanApplication a WHERE a.customer.customerId = :customerId ORDER BY a.applicationDate DESC")
    List<LoanApplication> findByCustomerOrderByDateDesc(@Param("customerId") Long customerId);

    @Query("SELECT COUNT(a) FROM LoanApplication a WHERE a.customer.customerId = :customerId")
    long countByCustomerId(@Param("customerId") Long customerId);
}
