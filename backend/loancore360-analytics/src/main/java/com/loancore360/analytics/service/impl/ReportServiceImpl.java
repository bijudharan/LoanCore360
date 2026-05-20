package com.loancore360.analytics.service.impl;

import tools.jackson.databind.ObjectMapper;
import com.loancore360.analytics.dto.request.ReportRequestDto;
import com.loancore360.analytics.dto.response.LoanReportDto;
import com.loancore360.analytics.entity.LoanReport;
import com.loancore360.analytics.enums.ReportScope;
import com.loancore360.analytics.enums.ReportType;
import com.loancore360.analytics.exception.ResourceNotFoundException;
import com.loancore360.analytics.repository.LoanReportRepository;
import com.loancore360.analytics.service.AnalyticsService;
import com.loancore360.analytics.service.ReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private final AnalyticsService analyticsService;
    private final LoanReportRepository loanReportRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public LoanReportDto generateAndSaveReport(ReportRequestDto request) {
        log.debug("Generating report of type {} with scope {}", request.getReportType(), request.getScope());

        ReportType reportType;
        try {
            reportType = ReportType.valueOf(request.getReportType().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid reportType: " + request.getReportType()
                    + ". Valid values: " + java.util.Arrays.toString(ReportType.values()));
        }

        ReportScope reportScope;
        try {
            reportScope = ReportScope.valueOf(request.getScope().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid scope: " + request.getScope()
                    + ". Valid values: " + java.util.Arrays.toString(ReportScope.values()));
        }

        LocalDate from = request.getFromDate() != null ? request.getFromDate() : LocalDate.of(1900, 1, 1);
        LocalDate to = request.getToDate() != null ? request.getToDate() : LocalDate.now();

        Object metricsObject = switch (reportType) {
            case PORTFOLIO -> {
                log.debug("Generating PORTFOLIO report");
                yield analyticsService.getPortfolioKpi();
            }
            case PAR -> {
                log.debug("Generating PAR report");
                yield analyticsService.getParKpi();
            }
            case NPA -> {
                log.debug("Generating NPA report");
                yield analyticsService.getNpaKpi();
            }
            case DISBURSEMENT -> {
                log.debug("Generating DISBURSEMENT report from {} to {}", from, to);
                yield analyticsService.getDisbursementKpi(from, to);
            }
            case OVERDUE -> {
                log.debug("Generating OVERDUE report");
                yield analyticsService.getOverdueReport();
            }
            case COLLECTION_EFFICIENCY -> {
                log.debug("Generating COLLECTION_EFFICIENCY report from {} to {}", from, to);
                yield analyticsService.getCollectionEfficiency(from, to);
            }
        };

        String metricsJson;
        try {
            metricsJson = objectMapper.writeValueAsString(metricsObject);
        } catch (Exception e) {
            log.error("Failed to serialize metrics object to JSON", e);
            throw new RuntimeException("Failed to serialize report metrics to JSON: " + e.getMessage(), e);
        }

        LoanReport report = LoanReport.builder()
                .scope(reportScope)
                .scopeValue(request.getScopeValue())
                .reportType(reportType)
                .metrics(metricsJson)
                .generatedDate(LocalDateTime.now())
                .generatedBy(request.getGeneratedBy() != null ? request.getGeneratedBy() : "SYSTEM")
                .build();

        LoanReport savedReport = loanReportRepository.save(report);
        log.debug("Report saved with id: {}", savedReport.getReportId());

        return mapToDto(savedReport);
    }

    @Override
    public LoanReportDto getReportById(Long reportId) {
        log.debug("Fetching report by id: {}", reportId);
        LoanReport report = loanReportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));
        return mapToDto(report);
    }

    @Override
    public Page<LoanReportDto> getAllReports(Pageable pageable) {
        log.debug("Fetching all reports with pageable: {}", pageable);
        return loanReportRepository.findAll(pageable).map(this::mapToDto);
    }

    @Override
    public List<LoanReportDto> getReportsByScope(String scope) {
        log.debug("Fetching reports by scope: {}", scope);
        ReportScope reportScope;
        try {
            reportScope = ReportScope.valueOf(scope.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid scope: " + scope
                    + ". Valid values: " + java.util.Arrays.toString(ReportScope.values()));
        }
        return loanReportRepository.findByScope(reportScope)
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    public List<LoanReportDto> getReportsByType(String reportType) {
        log.debug("Fetching reports by type: {}", reportType);
        ReportType type;
        try {
            type = ReportType.valueOf(reportType.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid reportType: " + reportType
                    + ". Valid values: " + java.util.Arrays.toString(ReportType.values()));
        }
        return loanReportRepository.findByReportType(type)
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteReport(Long reportId) {
        log.debug("Deleting report with id: {}", reportId);
        LoanReport report = loanReportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));
        loanReportRepository.delete(report);
        log.debug("Report deleted: {}", reportId);
    }

    private LoanReportDto mapToDto(LoanReport report) {
        return LoanReportDto.builder()
                .reportId(report.getReportId())
                .scope(report.getScope() != null ? report.getScope().name() : null)
                .scopeValue(report.getScopeValue())
                .reportType(report.getReportType() != null ? report.getReportType().name() : null)
                .metrics(report.getMetrics())
                .generatedDate(report.getGeneratedDate())
                .generatedBy(report.getGeneratedBy())
                .build();
    }
}
