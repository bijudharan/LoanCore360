package com.loancore360.loan_servicing_service.service;

import com.loancore360.loan_servicing_service.dto.EmiGenerationRequest;
import com.loancore360.loan_servicing_service.dto.RepaymentScheduleResponse;
import com.loancore360.loan_servicing_service.dto.ScheduleStatusUpdateRequest;
import com.loancore360.loan_servicing_service.entity.RepaymentSchedule;
import com.loancore360.loan_servicing_service.enums.ScheduleStatus;
import com.loancore360.loan_servicing_service.exception.ResourceNotFoundException;
import com.loancore360.loan_servicing_service.repository.RepaymentScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RepaymentScheduleService {

    private final RepaymentScheduleRepository scheduleRepository;

    /**
     * Generates EMI schedule using the reducing balance (amortisation) method.
     * EMI = P * r * (1 + r)^n / ((1 + r)^n - 1)
     * where r = monthly interest rate, n = tenure in months
     */
    @Transactional
    public List<RepaymentScheduleResponse> generateSchedule(EmiGenerationRequest request) {
        if (scheduleRepository.existsByLoanAccountId(request.getLoanAccountId())) {
            scheduleRepository.deleteByLoanAccountId(request.getLoanAccountId());
        }

        BigDecimal principal = request.getSanctionedAmount();
        BigDecimal annualRate = request.getAnnualInterestRate();
        int tenure = request.getTenureMonths();
        LocalDate startDate = request.getStartDate();

        // Monthly interest rate
        BigDecimal monthlyRate = annualRate.divide(BigDecimal.valueOf(1200), 10, RoundingMode.HALF_UP);

        BigDecimal emi = calculateEmi(principal, monthlyRate, tenure);

        List<RepaymentSchedule> schedules = new ArrayList<>();
        BigDecimal outstandingPrincipal = principal;

        for (int i = 1; i <= tenure; i++) {
            BigDecimal interestDue = outstandingPrincipal.multiply(monthlyRate).setScale(4, RoundingMode.HALF_UP);
            BigDecimal principalDue;

            if (i == tenure) {
                // Last installment: remaining principal clears any rounding difference
                principalDue = outstandingPrincipal;
            } else {
                principalDue = emi.subtract(interestDue);
            }

            BigDecimal totalDue = principalDue.add(interestDue).setScale(4, RoundingMode.HALF_UP);

            RepaymentSchedule schedule = RepaymentSchedule.builder()
                    .loanAccountId(request.getLoanAccountId())
                    .installmentNo(i)
                    .dueDate(startDate.plusMonths(i))
                    .principalDue(principalDue.setScale(4, RoundingMode.HALF_UP))
                    .interestDue(interestDue)
                    .totalDue(totalDue)
                    .status(ScheduleStatus.DUE)
                    .build();

            schedules.add(schedule);
            outstandingPrincipal = outstandingPrincipal.subtract(principalDue);
        }

        List<RepaymentSchedule> saved = scheduleRepository.saveAll(schedules);
        return saved.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<RepaymentScheduleResponse> getScheduleByLoan(Long loanAccountId) {
        return scheduleRepository
                .findByLoanAccountIdOrderByInstallmentNo(loanAccountId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RepaymentScheduleResponse getScheduleById(Long scheduleId) {
        RepaymentSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Repayment schedule not found with id: " + scheduleId));
        return toResponse(schedule);
    }

    @Transactional(readOnly = true)
    public List<RepaymentScheduleResponse> getScheduleByLoanAndStatus(Long loanAccountId, ScheduleStatus status) {
        return scheduleRepository
                .findByLoanAccountIdAndStatus(loanAccountId, status)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public RepaymentScheduleResponse updateStatus(Long scheduleId, ScheduleStatusUpdateRequest request) {
        RepaymentSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Repayment schedule not found with id: " + scheduleId));
        schedule.setStatus(request.getStatus());
        return toResponse(scheduleRepository.save(schedule));
    }

    /**
     * Marks overdue installments: DUE installments past their due date become OVERDUE.
     */
    @Transactional
    public int markOverdueInstallments() {
        List<RepaymentSchedule> overdue = scheduleRepository
                .findByStatusAndDueDateBefore(ScheduleStatus.DUE, LocalDate.now());
        overdue.forEach(s -> s.setStatus(ScheduleStatus.OVERDUE));
        scheduleRepository.saveAll(overdue);
        return overdue.size();
    }

    // EMI = P * r * (1+r)^n / ((1+r)^n - 1)
    private BigDecimal calculateEmi(BigDecimal principal, BigDecimal monthlyRate, int tenure) {
        if (monthlyRate.compareTo(BigDecimal.ZERO) == 0) {
            // Zero-interest loan: equal principal installments
            return principal.divide(BigDecimal.valueOf(tenure), 4, RoundingMode.HALF_UP);
        }
        MathContext mc = new MathContext(20, RoundingMode.HALF_UP);
        BigDecimal onePlusR = BigDecimal.ONE.add(monthlyRate);
        BigDecimal onePlusRPowN = onePlusR.pow(tenure, mc);
        BigDecimal numerator = principal.multiply(monthlyRate).multiply(onePlusRPowN);
        BigDecimal denominator = onePlusRPowN.subtract(BigDecimal.ONE);
        return numerator.divide(denominator, 4, RoundingMode.HALF_UP);
    }

    private RepaymentScheduleResponse toResponse(RepaymentSchedule schedule) {
        return RepaymentScheduleResponse.builder()
                .scheduleId(schedule.getScheduleId())
                .loanAccountId(schedule.getLoanAccountId())
                .installmentNo(schedule.getInstallmentNo())
                .dueDate(schedule.getDueDate())
                .principalDue(schedule.getPrincipalDue())
                .interestDue(schedule.getInterestDue())
                .totalDue(schedule.getTotalDue())
                .status(schedule.getStatus())
//                .createdAt(schedule.getCreatedAt())
//                .updatedAt(schedule.getUpdatedAt())
                .build();
    }
}
