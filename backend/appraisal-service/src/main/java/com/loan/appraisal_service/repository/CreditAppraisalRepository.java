package com.loan.appraisal_service.repository;

import com.loan.appraisal_service.entity.CreditAppraisal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CreditAppraisalRepository extends JpaRepository<CreditAppraisal, Long> {
    Optional<CreditAppraisal> findByApplicationId(Long applicationId);
}
