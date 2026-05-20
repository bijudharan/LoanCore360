package com.loancore360.analytics.service;

import com.loancore360.analytics.dto.request.ReportRequestDto;
import com.loancore360.analytics.dto.response.LoanReportDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ReportService {

    LoanReportDto generateAndSaveReport(ReportRequestDto request);

    LoanReportDto getReportById(Long reportId);

    Page<LoanReportDto> getAllReports(Pageable pageable);

    List<LoanReportDto> getReportsByScope(String scope);

    List<LoanReportDto> getReportsByType(String reportType);

    void deleteReport(Long reportId);
}
