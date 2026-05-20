package com.loancore360.m22.service;

import com.loancore360.m22.constant.CustomerSegment;
import com.loancore360.m22.constant.CustomerStatus;
import com.loancore360.m22.constant.KYCStatus;
import com.loancore360.m22.dto.request.CustomerRequest;
import com.loancore360.m22.dto.request.KYCUpdateRequest;
import com.loancore360.m22.dto.response.CustomerResponse;
import com.loancore360.m22.dto.response.EligibilityResponse;
import com.loancore360.m22.dto.response.LoanApplicationResponse;

import java.util.List;
import java.util.Map;

public interface CustomerService {
    CustomerResponse createCustomer(CustomerRequest request);
    List<CustomerResponse> getAllCustomers();
    CustomerResponse getCustomerById(Long id);
    CustomerResponse getCustomerByContactInfo(String contactInfo);
    List<CustomerResponse> searchCustomersByName(String name);
    List<CustomerResponse> getCustomersBySegment(CustomerSegment segment);
    List<CustomerResponse> getCustomersByKYCStatus(KYCStatus kycStatus);
    List<CustomerResponse> getCustomersByStatus(CustomerStatus status);
    CustomerResponse updateCustomer(Long id, CustomerRequest request);
    CustomerResponse updateKYCStatus(Long id, KYCUpdateRequest request);
    CustomerResponse updateCustomerStatus(Long id, CustomerStatus status);
    void deleteCustomer(Long id);
    List<LoanApplicationResponse> getApplicationsByCustomer(Long customerId);
    EligibilityResponse checkCustomerEligibility(Long customerId);
    long countCustomers();
    Map<String, Object> getCustomerStatistics();
    CustomerResponse getMyProfile(Long userId);
    List<LoanApplicationResponse> getMyApplications(Long userId);
    CustomerResponse linkUser(Long customerId, Long userId);
}
