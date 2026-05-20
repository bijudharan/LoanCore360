package com.loan.appraisal_service.repository;

import com.loan.appraisal_service.entity.ApprovalStage;
import com.loan.appraisal_service.enums.Decision;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApprovalStageRepository extends JpaRepository<ApprovalStage, Long> {
    List<ApprovalStage> findByApplicationId(Long applicationId);
    Optional<ApprovalStage> findByApplicationIdAndStageName(Long applicationId, String stageName);
    boolean existsByApplicationIdAndDecision(Long applicationId, Decision decision);
}
