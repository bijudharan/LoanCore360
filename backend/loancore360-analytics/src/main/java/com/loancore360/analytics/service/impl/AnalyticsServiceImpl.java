package com.loancore360.analytics.service.impl;

import com.loancore360.analytics.client.DelinquencyAnalyticsClient;
import com.loancore360.analytics.client.LoanAccountAnalyticsClient;
import com.loancore360.analytics.client.LoanServicingAnalyticsClient;
import com.loancore360.analytics.dto.response.*;
import com.loancore360.analytics.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class AnalyticsServiceImpl implements AnalyticsService {

    private final LoanAccountAnalyticsClient loanAccountAnalyticsClient;
    private final LoanServicingAnalyticsClient loanServicingAnalyticsClient;
    private final DelinquencyAnalyticsClient delinquencyAnalyticsClient;

    @Override
    public PortfolioKpiDto getPortfolioKpi() {
        log.debug("Fetching Portfolio KPI via Feign");
        Map<String, Object> data = loanAccountAnalyticsClient.getPortfolioKpi();

        return PortfolioKpiDto.builder()
                .totalActiveLoans(toLong(data.get("totalActiveLoans")))
                .totalClosedLoans(toLong(data.get("totalClosedLoans")))
                .totalNpaLoans(toLong(data.get("totalNpaLoans")))
                .totalSanctionedAmount(toBigDecimal(data.get("totalSanctionedAmount")))
                .totalDisbursedAmount(toBigDecimal(data.get("totalDisbursedAmount")))
                .totalOutstandingPrincipal(toBigDecimal(data.get("totalOutstandingPrincipal")))
                .averageLoanSize(toBigDecimal(data.get("averageLoanSize")))
                .asOfDate(LocalDate.now())
                .build();
    }

    @Override
    public ParKpiDto getParKpi() {
        log.debug("Fetching PAR KPI via Feign");
        Map<String, Object> data = loanAccountAnalyticsClient.getParKpi();

        return ParKpiDto.builder()
                .totalPortfolioOutstanding(toBigDecimal(data.get("totalPortfolioOutstanding")))
                .par30Amount(toBigDecimal(data.get("par30Amount")))
                .par30Ratio(toBigDecimal(data.get("par30Ratio")))
                .par60Amount(toBigDecimal(data.get("par60Amount")))
                .par60Ratio(toBigDecimal(data.get("par60Ratio")))
                .par90Amount(toBigDecimal(data.get("par90Amount")))
                .par90Ratio(toBigDecimal(data.get("par90Ratio")))
                .asOfDate(LocalDate.now())
                .build();
    }

    @Override
    public NpaKpiDto getNpaKpi() {
        log.debug("Fetching NPA KPI via Feign");
        Map<String, Object> data = loanAccountAnalyticsClient.getNpaKpi();

        return NpaKpiDto.builder()
                .totalNpaAccounts(toLong(data.get("totalNpaAccounts")))
                .totalNpaOutstanding(toBigDecimal(data.get("totalNpaOutstanding")))
                .totalPortfolioOutstanding(toBigDecimal(data.get("totalPortfolioOutstanding")))
                .npaRatio(toBigDecimal(data.get("npaRatio")))
                .asOfDate(LocalDate.now())
                .build();
    }

    @Override
    public DisbursementKpiDto getDisbursementKpi(LocalDate from, LocalDate to) {
        log.debug("Fetching Disbursement KPI via Feign from {} to {}", from, to);
        Map<String, Object> data = loanAccountAnalyticsClient.getDisbursementKpi(from, to);

        return DisbursementKpiDto.builder()
                .totalDisbursements(toLong(data.get("totalDisbursements")))
                .totalDisbursedAmount(toBigDecimal(data.get("totalDisbursedAmount")))
                .averageDisbursementAmount(toBigDecimal(data.get("averageDisbursementAmount")))
                .disbursementsByMode((Map<String, BigDecimal>) data.get("disbursementsByMode"))
                .fromDate(from)
                .toDate(to)
                .build();
    }

    @Override
    public OverdueReportDto getOverdueReport() {
        log.debug("Fetching Overdue Report via Feign");

        // Step 1 - get bucket + loanAccountIds from delinquency-service
        Map<String, Object> delinquencyData =
                delinquencyAnalyticsClient.getOverdueReport();

        // Step 2 - get overdue amounts per loan from loan-servicing-service
        Map<String, Object> servicingData =
                loanServicingAnalyticsClient.getOverdueAmountsByLoan();

        Map<String, BigDecimal> overdueAmountsByLoan = new HashMap<>();
        if (servicingData.get("overdueAmountsByLoan") instanceof Map) {
            Map<?, ?> raw = (Map<?, ?>) servicingData.get("overdueAmountsByLoan");
            raw.forEach((k, v) -> overdueAmountsByLoan.put(
                    k.toString(),
                    v != null ? new BigDecimal(v.toString()) : BigDecimal.ZERO));
        }

        // Step 3 - combine
        List<Map<String, Object>> rawBuckets =
                (List<Map<String, Object>>) delinquencyData.get("buckets");

        List<BucketSummaryDto> buckets = new ArrayList<>();
        long totalOverdueAccounts = 0L;
        BigDecimal totalOverdueAmount = BigDecimal.ZERO;

        if (rawBuckets != null) {
            for (Map<String, Object> row : rawBuckets) {
                String bucket     = (String) row.get("bucket");
                Long accountCount = toLong(row.get("accountCount"));
                String loanIds    = (String) row.get("loanAccountIds");

                // Sum overdue amounts for all loans in this bucket
                BigDecimal bucketAmount = BigDecimal.ZERO;
                if (loanIds != null && !loanIds.isEmpty()) {
                    for (String loanId : loanIds.split(",")) {
                        BigDecimal amount = overdueAmountsByLoan
                                .getOrDefault(loanId.trim(), BigDecimal.ZERO);
                        bucketAmount = bucketAmount.add(amount);
                    }
                }

                buckets.add(BucketSummaryDto.builder()
                        .bucket(bucket)
                        .accountCount(accountCount)
                        .totalOverdueAmount(bucketAmount
                                .setScale(2, RoundingMode.HALF_UP))
                        .build());

                totalOverdueAccounts += accountCount;
                totalOverdueAmount = totalOverdueAmount.add(bucketAmount);
            }
        }

        return OverdueReportDto.builder()
                .buckets(buckets)
                .totalOverdueAccounts(totalOverdueAccounts)
                .totalOverdueAmount(totalOverdueAmount
                        .setScale(2, RoundingMode.HALF_UP))
                .asOfDate(LocalDate.now())
                .build();
    }

    @Override
    public CollectionEfficiencyDto getCollectionEfficiency(LocalDate from, LocalDate to) {
        log.debug("Fetching Collection Efficiency via Feign from {} to {}", from, to);
        Map<String, Object> data =
                loanServicingAnalyticsClient.getCollectionEfficiency(from, to);

        return CollectionEfficiencyDto.builder()
                .totalEmiDemand(toBigDecimal(data.get("totalEmiDemand")))
                .totalCollected(toBigDecimal(data.get("totalCollected")))
                .collectionEfficiency(toBigDecimal(data.get("collectionEfficiency")))
                .fromDate(from)
                .toDate(to)
                .build();
    }

    // ── Type conversion helpers ───────────────────────────────────────────────
    private BigDecimal toBigDecimal(Object value) {
        if (value == null) return BigDecimal.ZERO;
        if (value instanceof BigDecimal) return (BigDecimal) value;
        if (value instanceof Number) return new BigDecimal(value.toString());
        return new BigDecimal(value.toString());
    }

    private Long toLong(Object value) {
        if (value == null) return 0L;
        if (value instanceof Long) return (Long) value;
        if (value instanceof Number) return ((Number) value).longValue();
        return Long.parseLong(value.toString());
    }
}