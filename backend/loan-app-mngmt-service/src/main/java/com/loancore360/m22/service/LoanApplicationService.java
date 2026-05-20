package com.loancore360.m22.service;

import com.loancore360.m22.constant.LoanApplicationStatus;
import com.loancore360.m22.dto.request.InternalStatusUpdateRequest;
import com.loancore360.m22.dto.request.LoanApplicationRequest;
import com.loancore360.m22.dto.request.LoanApplicationUpdateRequest;
import com.loancore360.m22.dto.request.StatusUpdateRequest;
import com.loancore360.m22.dto.response.EligibilityResponse;
import com.loancore360.m22.dto.response.LoanApplicationResponse;
import com.loancore360.m22.dto.response.LoanDocumentResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface LoanApplicationService {
    LoanApplicationResponse createApplication(LoanApplicationRequest request);
    List<LoanApplicationResponse> getAllApplications();
    LoanApplicationResponse getApplicationById(Long id);
    List<LoanApplicationResponse> getApplicationsByCustomer(Long customerId);
    List<LoanApplicationResponse> getApplicationsByStatus(LoanApplicationStatus status);
    List<LoanApplicationResponse> getApplicationsByProduct(Long productId);
    List<LoanApplicationResponse> getApplicationsByDateRange(LocalDate from, LocalDate to);
    List<LoanApplicationResponse> getApplicationsByAmountRange(BigDecimal min, BigDecimal max);
    LoanApplicationResponse updateApplication(Long id, LoanApplicationUpdateRequest request);
    LoanApplicationResponse submitApplication(Long id);
    LoanApplicationResponse updateApplicationStatus(Long id, StatusUpdateRequest request);
    LoanApplicationResponse updateRemarks(Long id, String remarks);
    LoanApplicationResponse requestMoreInfoFromCustomer(Long id, String reason);
    LoanApplicationResponse markReadyForReview(Long id);
    void deleteApplication(Long id);
    EligibilityResponse checkEligibility(Long id);
    Map<String, Object> getApplicationStatistics();
    List<LoanDocumentResponse> getDocumentsByApplication(Long id);
    LoanApplicationResponse getApplicationByIdInternal(Long id);
    LoanApplicationResponse updateApplicationStatusInternal(Long id, InternalStatusUpdateRequest request);
    Long getCustomerUserIdByApplication(Long applicationId);

    // Returns the bank-internal customerId (not the auth userId) for a given
    // application. Used by delinquency-collection-npa-service for cross-loan
    // NPA propagation: loanAccountId → applicationId → customerId → fetch all
    // loans of that customer.
    Long getCustomerIdByApplication(Long applicationId);
}
