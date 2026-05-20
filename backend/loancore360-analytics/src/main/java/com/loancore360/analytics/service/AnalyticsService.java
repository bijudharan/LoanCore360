package com.loancore360.analytics.service;

import com.loancore360.analytics.dto.response.*;

import java.time.LocalDate;

public interface AnalyticsService {

    PortfolioKpiDto getPortfolioKpi();

    ParKpiDto getParKpi();

    NpaKpiDto getNpaKpi();

    DisbursementKpiDto getDisbursementKpi(LocalDate from, LocalDate to);

    OverdueReportDto getOverdueReport();

    CollectionEfficiencyDto getCollectionEfficiency(LocalDate from, LocalDate to);
}
