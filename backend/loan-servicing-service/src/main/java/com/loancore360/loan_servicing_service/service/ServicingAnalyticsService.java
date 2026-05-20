package com.loancore360.loan_servicing_service.service;

import com.loancore360.loan_servicing_service.enums.ScheduleStatus;
import com.loancore360.loan_servicing_service.repository.InterestAccrualRepository;
import com.loancore360.loan_servicing_service.repository.RepaymentRepository;
import com.loancore360.loan_servicing_service.repository.RepaymentScheduleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ServicingAnalyticsService {

    private final RepaymentRepository repaymentRepository;
    private final RepaymentScheduleRepository scheduleRepository;
    private final InterestAccrualRepository accrualRepository;

    public Map<String, Object> getCollectionEfficiency(LocalDate from, LocalDate to) {
        BigDecimal totalDemand   = nullSafe(scheduleRepository.sumTotalDueBetween(from, to));
        BigDecimal totalCollected = nullSafe(repaymentRepository.sumCollectedBetween(from, to));

        BigDecimal efficiency = BigDecimal.ZERO;
        if (totalDemand.compareTo(BigDecimal.ZERO) != 0) {
            efficiency = totalCollected
                    .multiply(BigDecimal.valueOf(100))
                    .divide(totalDemand, 2, RoundingMode.HALF_UP);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("totalEmiDemand", totalDemand.setScale(2, RoundingMode.HALF_UP));
        result.put("totalCollected", totalCollected.setScale(2, RoundingMode.HALF_UP));
        result.put("collectionEfficiency", efficiency);
        result.put("fromDate", from);
        result.put("toDate", to);
        return result;
    }

    public Map<String, Object> getAccruedInterest(LocalDate from, LocalDate to) {
        BigDecimal totalAccrued = nullSafe(accrualRepository.sumAccruedInterestBetween(from, to));
        long overdueCount = scheduleRepository.countByStatus(ScheduleStatus.OVERDUE);

        Map<String, Object> result = new HashMap<>();
        result.put("totalAccruedInterest", totalAccrued.setScale(2, RoundingMode.HALF_UP));
        result.put("overdueInstallmentCount", overdueCount);
        result.put("fromDate", from);
        result.put("toDate", to);
        return result;
    }

    private BigDecimal nullSafe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    public Map<String, Object> getOverdueAmountsByLoan() {
        List<Object[]> rows = scheduleRepository.sumOverdueTotalDueByLoan();
        Map<Long, BigDecimal> overdueByLoan = new HashMap<>();

        for (Object[] row : rows) {
            Long loanAccountId = ((Number) row[0]).longValue();
            BigDecimal amount  = row[1] != null
                    ? new BigDecimal(row[1].toString())
                    : BigDecimal.ZERO;
            overdueByLoan.put(loanAccountId, amount);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("overdueAmountsByLoan", overdueByLoan);
        return result;
    }

    // For loan-account-and-disburse-service's portfolio/PAR KPIs.
    // Returns a map { loanAccountId(String) -> total principal repaid } so
    // the caller can compute (sanctioned - paid) per loan locally instead of
    // joining cross-schema to the repayment table.
    public Map<String, Object> getPrincipalRepaidByLoan() {
        List<Object[]> rows = repaymentRepository.sumPrincipalRepaidGroupByLoan();
        Map<String, BigDecimal> repaidByLoan = new HashMap<>();

        for (Object[] row : rows) {
            Long loanAccountId = ((Number) row[0]).longValue();
            BigDecimal amount  = row[1] != null
                    ? new BigDecimal(row[1].toString())
                    : BigDecimal.ZERO;
            repaidByLoan.put(loanAccountId.toString(), amount);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("principalRepaidByLoan", repaidByLoan);
        return result;
    }
}