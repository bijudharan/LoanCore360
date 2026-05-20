package com.loancore360.analytics.repository;

import com.loancore360.analytics.entity.LoanReport;
import com.loancore360.analytics.enums.ReportScope;
import com.loancore360.analytics.enums.ReportType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface LoanReportRepository extends JpaRepository<LoanReport, Long> {

    List<LoanReport> findByScope(ReportScope scope);

    List<LoanReport> findByReportType(ReportType reportType);

    List<LoanReport> findByGeneratedDateBetween(LocalDateTime from, LocalDateTime to);

    Page<LoanReport> findAll(Pageable pageable);
}
