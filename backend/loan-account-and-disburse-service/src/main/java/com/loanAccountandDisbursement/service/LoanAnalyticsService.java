package com.loanAccountandDisbursement.service;

import com.loanAccountandDisbursement.client.DelinquencyAnalyticsClient;
import com.loanAccountandDisbursement.client.LoanServicingClient;
import com.loanAccountandDisbursement.enums.DisbursementStatus;
import com.loanAccountandDisbursement.enums.LoanStatus;
import com.loanAccountandDisbursement.repository.DisbursementRepository;
import com.loanAccountandDisbursement.repository.LoanAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoanAnalyticsService {

    private final LoanAccountRepository loanAccountRepository;
    private final DisbursementRepository disbursementRepository;
    private final LoanServicingClient loanServicingClient;
    private final DelinquencyAnalyticsClient delinquencyAnalyticsClient;

    public Map<String, Object> getPortfolioKpi() {
        long activeCount  = loanAccountRepository.countByStatus(LoanStatus.ACTIVE);
        long closedCount  = loanAccountRepository.countByStatus(LoanStatus.CLOSED);
        long npaCount     = loanAccountRepository.countByStatus(LoanStatus.NPA);

        BigDecimal sanctionedActive = nullSafe(loanAccountRepository.sumSanctionedAmountByStatus(LoanStatus.ACTIVE));
        BigDecimal sanctionedClosed = nullSafe(loanAccountRepository.sumSanctionedAmountByStatus(LoanStatus.CLOSED));
        BigDecimal sanctionedNpa    = nullSafe(loanAccountRepository.sumSanctionedAmountByStatus(LoanStatus.NPA));
        BigDecimal totalSanctioned  = sanctionedActive.add(sanctionedClosed).add(sanctionedNpa);

        BigDecimal totalDisbursed   = nullSafe(disbursementRepository.sumPostedAmountBetween(
                LocalDate.of(1900, 1, 1), LocalDate.now()));

        // Outstanding principal = Σ (sanctioned − principalRepaid) over ACTIVE
        // loans. The principal-repaid map comes from loan-servicing-service via
        // Feign (since the `repayment` table lives in loan_servicing_db).
        List<Object[]> activeLoans = loanAccountRepository.findActiveLoanSanctionedAmounts();
        Map<Long, BigDecimal> principalRepaid = fetchPrincipalRepaidByLoan();
        BigDecimal totalOutstanding = sumOutstanding(activeLoans, principalRepaid, null);

        long totalLoans = activeCount + closedCount + npaCount;
        BigDecimal avgLoanSize = totalLoans > 0 && totalSanctioned.compareTo(BigDecimal.ZERO) > 0
                ? totalSanctioned.divide(BigDecimal.valueOf(totalLoans), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        Map<String, Object> result = new HashMap<>();
        result.put("totalActiveLoans", activeCount);
        result.put("totalClosedLoans", closedCount);
        result.put("totalNpaLoans", npaCount);
        result.put("totalSanctionedAmount", totalSanctioned.setScale(2, RoundingMode.HALF_UP));
        result.put("totalDisbursedAmount", totalDisbursed.setScale(2, RoundingMode.HALF_UP));
        result.put("totalOutstandingPrincipal", totalOutstanding.setScale(2, RoundingMode.HALF_UP));
        result.put("averageLoanSize", avgLoanSize);
        result.put("asOfDate", LocalDate.now());
        return result;
    }

    public Map<String, Object> getParKpi() {
        BigDecimal totalPortfolio = nullSafe(loanAccountRepository.sumTotalPortfolioOutstanding());

        // PAR buckets: filter ACTIVE loans by DPD > N (loan IDs come from
        // collections service via Feign), then sum (sanctioned − principalRepaid)
        // over the filtered set.
        List<Object[]> activeLoans = loanAccountRepository.findActiveLoanSanctionedAmounts();
        Map<Long, BigDecimal> principalRepaid = fetchPrincipalRepaidByLoan();

        BigDecimal par30 = sumOutstanding(activeLoans, principalRepaid, fetchDpdLoanIds(30));
        BigDecimal par60 = sumOutstanding(activeLoans, principalRepaid, fetchDpdLoanIds(60));
        BigDecimal par90 = sumOutstanding(activeLoans, principalRepaid, fetchDpdLoanIds(90));

        Map<String, Object> result = new HashMap<>();
        result.put("totalPortfolioOutstanding", totalPortfolio.setScale(2, RoundingMode.HALF_UP));
        result.put("par30Amount", par30.setScale(2, RoundingMode.HALF_UP));
        result.put("par30Ratio", computeRatio(par30, totalPortfolio));
        result.put("par60Amount", par60.setScale(2, RoundingMode.HALF_UP));
        result.put("par60Ratio", computeRatio(par60, totalPortfolio));
        result.put("par90Amount", par90.setScale(2, RoundingMode.HALF_UP));
        result.put("par90Ratio", computeRatio(par90, totalPortfolio));
        result.put("asOfDate", LocalDate.now());
        return result;
    }

    public Map<String, Object> getNpaKpi() {
        long npaCount         = loanAccountRepository.countByStatus(LoanStatus.NPA);
        BigDecimal npaOut     = nullSafe(loanAccountRepository.sumSanctionedAmountByStatus(LoanStatus.NPA));
        BigDecimal totalPort  = nullSafe(loanAccountRepository.sumTotalPortfolioOutstanding());

        Map<String, Object> result = new HashMap<>();
        result.put("totalNpaAccounts", npaCount);
        result.put("totalNpaOutstanding", npaOut.setScale(2, RoundingMode.HALF_UP));
        result.put("totalPortfolioOutstanding", totalPort.setScale(2, RoundingMode.HALF_UP));
        result.put("npaRatio", computeRatio(npaOut, totalPort));
        result.put("asOfDate", LocalDate.now());
        return result;
    }

    public Map<String, Object> getDisbursementKpi(LocalDate from, LocalDate to) {
        BigDecimal totalAmount = nullSafe(disbursementRepository.sumPostedAmountBetween(from, to));
        long totalCount = disbursementRepository.countByDisbursementDateBetweenAndStatus(
                from, to, DisbursementStatus.POSTED);

        BigDecimal avgAmount = totalCount > 0 && totalAmount.compareTo(BigDecimal.ZERO) > 0
                ? totalAmount.divide(BigDecimal.valueOf(totalCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<Object[]> modeRows = disbursementRepository.sumAmountGroupByMode(from, to);
        Map<String, BigDecimal> byMode = new HashMap<>();
        for (Object[] row : modeRows) {
            if (row[0] != null && row[1] != null) {
                byMode.put(row[0].toString(),
                        ((BigDecimal) row[1]).setScale(2, RoundingMode.HALF_UP));
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("totalDisbursements", totalCount);
        result.put("totalDisbursedAmount", totalAmount.setScale(2, RoundingMode.HALF_UP));
        result.put("averageDisbursementAmount", avgAmount);
        result.put("disbursementsByMode", byMode);
        result.put("fromDate", from);
        result.put("toDate", to);
        return result;
    }

    // ── Cross-service helpers ────────────────────────────────────────────────

    // Fetches { loanAccountId -> total principal repaid } from
    // loan-servicing-service. Returns empty map if the call fails so the KPI
    // still renders (outstanding will equal sanctioned for affected loans).
    private Map<Long, BigDecimal> fetchPrincipalRepaidByLoan() {
        try {
            Map<String, Object> resp = loanServicingClient.getPrincipalRepaidByLoan();
            Object raw = resp != null ? resp.get("principalRepaidByLoan") : null;
            if (!(raw instanceof Map)) return Collections.emptyMap();
            Map<?, ?> rawMap = (Map<?, ?>) raw;
            Map<Long, BigDecimal> out = new HashMap<>();
            for (Map.Entry<?, ?> e : rawMap.entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                out.put(Long.valueOf(e.getKey().toString()),
                        new BigDecimal(e.getValue().toString()));
            }
            return out;
        } catch (Exception ex) {
            log.warn("Failed to fetch principal-repaid-by-loan from loan-servicing-service; defaulting to empty map. cause={}", ex.toString());
            return Collections.emptyMap();
        }
    }

    // Fetches the set of loanAccountIds with DPD > the given threshold from
    // delinquency-collection-npa-service. Returns empty set on failure.
    private Set<Long> fetchDpdLoanIds(int dpd) {
        try {
            List<Long> ids = delinquencyAnalyticsClient.getLoanAccountIdsByDpdGreaterThan(dpd);
            return ids != null ? new HashSet<>(ids) : Collections.emptySet();
        } catch (Exception ex) {
            log.warn("Failed to fetch loan-ids at dpd>{} from delinquency service; defaulting to empty set. cause={}", dpd, ex.toString());
            return Collections.emptySet();
        }
    }

    // Sum of (sanctioned − principalRepaid) over the given active-loan rows,
    // optionally filtered by an allow-set of loanAccountIds (null = no filter).
    private BigDecimal sumOutstanding(List<Object[]> activeLoans,
                                      Map<Long, BigDecimal> principalRepaid,
                                      Set<Long> filterLoanIds) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Object[] row : activeLoans) {
            if (row[0] == null) continue;
            Long loanId = ((Number) row[0]).longValue();
            if (filterLoanIds != null && !filterLoanIds.contains(loanId)) continue;
            BigDecimal sanctioned = row[1] != null
                    ? new BigDecimal(row[1].toString())
                    : BigDecimal.ZERO;
            BigDecimal paid = principalRepaid.getOrDefault(loanId, BigDecimal.ZERO);
            sum = sum.add(sanctioned.subtract(paid));
        }
        return sum;
    }

    private BigDecimal nullSafe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private BigDecimal computeRatio(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0)
            return BigDecimal.ZERO;
        return numerator.multiply(BigDecimal.valueOf(100))
                .divide(denominator, 2, RoundingMode.HALF_UP);
    }
}
