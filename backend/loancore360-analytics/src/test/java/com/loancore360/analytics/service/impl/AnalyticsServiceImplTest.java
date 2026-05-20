package com.loancore360.analytics.service.impl;

import com.loancore360.analytics.client.DelinquencyAnalyticsClient;
import com.loancore360.analytics.client.LoanAccountAnalyticsClient;
import com.loancore360.analytics.client.LoanServicingAnalyticsClient;
import com.loancore360.analytics.dto.response.CollectionEfficiencyDto;
import com.loancore360.analytics.dto.response.DisbursementKpiDto;
import com.loancore360.analytics.dto.response.NpaKpiDto;
import com.loancore360.analytics.dto.response.OverdueReportDto;
import com.loancore360.analytics.dto.response.ParKpiDto;
import com.loancore360.analytics.dto.response.PortfolioKpiDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for AnalyticsServiceImpl — this service has no DB of its own;
 * it stitches data from three Feign clients. The tests focus on:
 *  - field mapping from raw Map → typed KPI DTO
 *  - the toLong / toBigDecimal helpers being robust to Integer vs Long vs null
 *  - the overdue-report join: bucket info from delinquency-service +
 *    per-loan amounts from loan-servicing-service must aggregate correctly
 */
@ExtendWith(MockitoExtension.class)
class AnalyticsServiceImplTest {

    @Mock private LoanAccountAnalyticsClient loanAccountAnalyticsClient;
    @Mock private LoanServicingAnalyticsClient loanServicingAnalyticsClient;
    @Mock private DelinquencyAnalyticsClient delinquencyAnalyticsClient;

    @InjectMocks private AnalyticsServiceImpl service;

    // ─────────────────────────────────────────────────────────────────
    // getPortfolioKpi()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getPortfolioKpi() maps raw Map to typed KPI DTO")
    void portfolio_mapsFields() {
        when(loanAccountAnalyticsClient.getPortfolioKpi()).thenReturn(Map.of(
                "totalActiveLoans", 10,                       // Integer — tests toLong coercion
                "totalClosedLoans", 5L,
                "totalNpaLoans", 1L,
                "totalSanctionedAmount", new BigDecimal("10000000"),
                "totalDisbursedAmount", "8500000",            // String — tests toBigDecimal coercion
                "totalOutstandingPrincipal", new BigDecimal("6000000"),
                "averageLoanSize", new BigDecimal("1000000")
        ));

        PortfolioKpiDto dto = service.getPortfolioKpi();

        assertEquals(10L, dto.getTotalActiveLoans(),
                "Integer should coerce cleanly to Long");
        assertEquals(5L, dto.getTotalClosedLoans());
        assertEquals(1L, dto.getTotalNpaLoans());
        assertEquals(new BigDecimal("8500000"), dto.getTotalDisbursedAmount(),
                "String should parse to BigDecimal via toBigDecimal helper");
        assertEquals(LocalDate.now(), dto.getAsOfDate(),
                "asOfDate must be stamped server-side as today");
    }

    @Test
    @DisplayName("getPortfolioKpi() returns zeros when upstream returns nulls (defensive)")
    void portfolio_handlesNulls() {
        // Empty map — every field will be null in the lookup
        when(loanAccountAnalyticsClient.getPortfolioKpi()).thenReturn(Map.of());

        PortfolioKpiDto dto = service.getPortfolioKpi();

        assertEquals(0L, dto.getTotalActiveLoans());
        assertEquals(BigDecimal.ZERO, dto.getTotalSanctionedAmount(),
                "Missing fields must default to ZERO, not propagate null");
    }

    // ─────────────────────────────────────────────────────────────────
    // getParKpi()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getParKpi() maps all three PAR thresholds (30 / 60 / 90)")
    void par_mapsAllThreeThresholds() {
        when(loanAccountAnalyticsClient.getParKpi()).thenReturn(Map.of(
                "totalPortfolioOutstanding", new BigDecimal("1000000"),
                "par30Amount", new BigDecimal("100000"),
                "par30Ratio", new BigDecimal("10.00"),
                "par60Amount", new BigDecimal("50000"),
                "par60Ratio", new BigDecimal("5.00"),
                "par90Amount", new BigDecimal("20000"),
                "par90Ratio", new BigDecimal("2.00")
        ));

        ParKpiDto dto = service.getParKpi();

        assertEquals(new BigDecimal("10.00"), dto.getPar30Ratio());
        assertEquals(new BigDecimal("5.00"),  dto.getPar60Ratio());
        assertEquals(new BigDecimal("2.00"),  dto.getPar90Ratio());
    }

    // ─────────────────────────────────────────────────────────────────
    // getNpaKpi()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getNpaKpi() maps the NPA ratio + outstanding amount")
    void npa_mapsRatio() {
        when(loanAccountAnalyticsClient.getNpaKpi()).thenReturn(Map.of(
                "totalNpaAccounts", 3L,
                "totalNpaOutstanding", new BigDecimal("180000"),
                "totalPortfolioOutstanding", new BigDecimal("1000000"),
                "npaRatio", new BigDecimal("18.00")
        ));

        NpaKpiDto dto = service.getNpaKpi();

        assertEquals(3L, dto.getTotalNpaAccounts());
        assertEquals(new BigDecimal("18.00"), dto.getNpaRatio());
    }

    // ─────────────────────────────────────────────────────────────────
    // getDisbursementKpi()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getDisbursementKpi() passes from/to dates to client and includes them in response")
    void disbursement_passesDates() {
        LocalDate from = LocalDate.of(2026, 5, 1);
        LocalDate to   = LocalDate.of(2026, 5, 31);

        when(loanAccountAnalyticsClient.getDisbursementKpi(from, to)).thenReturn(Map.of(
                "totalDisbursements", 12L,
                "totalDisbursedAmount", new BigDecimal("4500000"),
                "averageDisbursementAmount", new BigDecimal("375000")
        ));

        DisbursementKpiDto dto = service.getDisbursementKpi(from, to);

        assertEquals(from, dto.getFromDate());
        assertEquals(to, dto.getToDate());
        assertEquals(12L, dto.getTotalDisbursements());
        verify(loanAccountAnalyticsClient).getDisbursementKpi(from, to);
    }

    // ─────────────────────────────────────────────────────────────────
    // getOverdueReport()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getOverdueReport() joins bucket data + per-loan amounts and sums per bucket")
    void overdueReport_joinsBucketAndAmounts() {
        // 2 buckets: 0-30 (loans 1,2) and 31-60 (loan 3)
        when(delinquencyAnalyticsClient.getOverdueReport()).thenReturn(Map.of(
                "buckets", List.of(
                        Map.of("bucket", "0-30",  "accountCount", 2L, "loanAccountIds", "1,2"),
                        Map.of("bucket", "31-60", "accountCount", 1L, "loanAccountIds", "3")
                )
        ));
        when(loanServicingAnalyticsClient.getOverdueAmountsByLoan()).thenReturn(Map.of(
                "overdueAmountsByLoan", Map.of(
                        "1", new BigDecimal("8000"),
                        "2", new BigDecimal("2000"),
                        "3", new BigDecimal("50000")
                )
        ));

        OverdueReportDto dto = service.getOverdueReport();

        assertEquals(2, dto.getBuckets().size());
        assertEquals(3L, dto.getTotalOverdueAccounts(),
                "Totals must aggregate accountCount across every bucket");

        // 0-30 bucket: 8000 + 2000 = 10000
        assertEquals(new BigDecimal("10000.00"), dto.getBuckets().get(0).getTotalOverdueAmount());
        // 31-60 bucket: just 50000
        assertEquals(new BigDecimal("50000.00"), dto.getBuckets().get(1).getTotalOverdueAmount());
        // Grand total = 60000
        assertEquals(new BigDecimal("60000.00"), dto.getTotalOverdueAmount());
    }

    @Test
    @DisplayName("getOverdueReport() handles empty/missing data without throwing")
    void overdueReport_emptyData() {
        when(delinquencyAnalyticsClient.getOverdueReport()).thenReturn(Map.of());
        when(loanServicingAnalyticsClient.getOverdueAmountsByLoan()).thenReturn(Map.of());

        OverdueReportDto dto = service.getOverdueReport();

        assertTrue(dto.getBuckets().isEmpty());
        assertEquals(0L, dto.getTotalOverdueAccounts());
        assertEquals(0, dto.getTotalOverdueAmount().compareTo(BigDecimal.ZERO));
    }

    // ─────────────────────────────────────────────────────────────────
    // getCollectionEfficiency()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getCollectionEfficiency() echoes the date range and maps the efficiency ratio")
    void collectionEfficiency_mapsRatio() {
        LocalDate from = LocalDate.of(2026, 5, 1);
        LocalDate to   = LocalDate.of(2026, 5, 31);

        when(loanServicingAnalyticsClient.getCollectionEfficiency(from, to)).thenReturn(Map.of(
                "totalEmiDemand", new BigDecimal("100000"),
                "totalCollected", new BigDecimal("92500"),
                "collectionEfficiency", new BigDecimal("92.50")
        ));

        CollectionEfficiencyDto dto = service.getCollectionEfficiency(from, to);

        assertEquals(new BigDecimal("92.50"), dto.getCollectionEfficiency());
        assertEquals(from, dto.getFromDate());
        assertEquals(to, dto.getToDate());
    }
}
