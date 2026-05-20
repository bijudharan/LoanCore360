package com.loancore360.m22.service.impl;

import com.loancore360.m22.constant.*;
import com.loancore360.m22.dto.request.*;
import com.loancore360.m22.dto.response.*;
import com.loancore360.m22.entity.Customer;
import com.loancore360.m22.exception.BusinessException;
import com.loancore360.m22.exception.ResourceNotFoundException;
import com.loancore360.m22.repository.CustomerRepository;
import com.loancore360.m22.repository.LoanApplicationRepository;
import com.loancore360.m22.service.CustomerService;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDate;
import java.time.Period;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerServiceImpl implements CustomerService {

    private static final String SERVICE_NAME = "customerService";

    private final CustomerRepository customerRepository;
    private final LoanApplicationRepository loanApplicationRepository;

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "createCustomerFallback")
    public CustomerResponse createCustomer(CustomerRequest request) {
        if (customerRepository.existsByContactInfo(request.contactInfo())) {
            throw new BusinessException(
                    "A customer with contact info '" + request.contactInfo() + "' already exists");
        }
        if (request.userId() != null && customerRepository.existsByUserId(request.userId())) {
            throw new BusinessException(
                    "User ID " + request.userId() + " is already linked to another customer");
        }
        Customer customer = Customer.builder()
                .name(request.name())
                .dob(request.dob())
                .contactInfo(request.contactInfo())
                .kycStatus(request.kycStatus())
                .segment(request.segment())
                .customerStatus(CustomerStatus.ACTIVE)
                .userId(request.userId())
                .build();
        Customer saved = customerRepository.save(customer);
        log.info("Created customer {} userId={}", saved.getCustomerId(), saved.getUserId());
        return toResponse(saved);
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "linkUserFallback")
    public CustomerResponse linkUser(Long customerId, Long userId) {
        Customer customer = findById(customerId);
        if (customerRepository.existsByUserId(userId)) {
            throw new BusinessException(
                    "User ID " + userId + " is already linked to another customer");
        }
        customer.setUserId(userId);
        log.info("Linked userId={} to customerId={}", userId, customerId);
        return toResponse(customerRepository.save(customer));
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getMyProfileFallback")
    @Retry(name = SERVICE_NAME)
    public CustomerResponse getMyProfile(Long userId) {
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No customer profile linked to your account"));
        return toResponse(customer);
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getMyApplicationsFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanApplicationResponse> getMyApplications(Long userId) {
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No customer profile linked to your account"));
        return loanApplicationRepository
                .findByCustomerOrderByDateDesc(customer.getCustomerId())
                .stream()
                .map(app -> new LoanApplicationResponse(
                        app.getApplicationId(),
                        app.getCustomer().getCustomerId(),
                        app.getCustomer().getName(),
                        app.getCustomer().getContactInfo(),
                        app.getCustomer().getCustomerStatus() != null
                                ? app.getCustomer().getCustomerStatus().name()
                                : null,
                        app.getProductId(),
                        app.getRequestedAmount(),
                        app.getTenureMonths(),
                        app.getApplicationDate(),
                        app.getStatus().name(),
                        app.getRemarks(),
                        app.getDocuments().size(),
                        Boolean.TRUE.equals(app.getAwaitingCustomerResponse())
                ))
                .collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getAllCustomersFallback")
    @Retry(name = SERVICE_NAME)
    public List<CustomerResponse> getAllCustomers() {
        return customerRepository.findAll().stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getCustomerByIdFallback")
    @Retry(name = SERVICE_NAME)
    public CustomerResponse getCustomerById(Long id) {
        Customer customer = findById(id);

        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            String role = (String) attrs.getRequest().getAttribute("role");
            if ("CUSTOMER".equals(role)) {
                Long userId = (Long) attrs.getRequest().getAttribute("userId");
                if (!userId.equals(customer.getUserId())) {
                    throw new BusinessException("You can only access your own profile");
                }
            }
        }

        return toResponse(customer);
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getCustomerByContactInfoFallback")
    @Retry(name = SERVICE_NAME)
    public CustomerResponse getCustomerByContactInfo(String contactInfo) {
        return toResponse(customerRepository.findByContactInfo(contactInfo)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Customer not found with contact: " + contactInfo)));
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "searchCustomersByNameFallback")
    @Retry(name = SERVICE_NAME)
    public List<CustomerResponse> searchCustomersByName(String name) {
        return customerRepository.findByNameContainingIgnoreCase(name).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getCustomersBySegmentFallback")
    @Retry(name = SERVICE_NAME)
    public List<CustomerResponse> getCustomersBySegment(CustomerSegment segment) {
        return customerRepository.findBySegment(segment).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getCustomersByKYCStatusFallback")
    @Retry(name = SERVICE_NAME)
    public List<CustomerResponse> getCustomersByKYCStatus(KYCStatus kycStatus) {
        return customerRepository.findByKycStatus(kycStatus).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getCustomersByStatusFallback")
    @Retry(name = SERVICE_NAME)
    public List<CustomerResponse> getCustomersByStatus(CustomerStatus status) {
        return customerRepository.findByCustomerStatus(status).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "updateCustomerFallback")
    public CustomerResponse updateCustomer(Long id, CustomerRequest request) {
        Customer customer = findById(id);
        if (!customer.getContactInfo().equals(request.contactInfo())
                && customerRepository.existsByContactInfo(request.contactInfo())) {
            throw new BusinessException(
                    "Contact info '" + request.contactInfo() + "' is already taken");
        }
        customer.setName(request.name());
        customer.setDob(request.dob());
        customer.setContactInfo(request.contactInfo());
        customer.setKycStatus(request.kycStatus());
        customer.setSegment(request.segment());
        return toResponse(customerRepository.save(customer));
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "updateKYCStatusFallback")
    public CustomerResponse updateKYCStatus(Long id, KYCUpdateRequest request) {
        Customer customer = findById(id);
        customer.setKycStatus(request.kycStatus());
        log.info("KYC status updated for customer {} to {}", id, request.kycStatus());
        return toResponse(customerRepository.save(customer));
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "updateCustomerStatusFallback")
    public CustomerResponse updateCustomerStatus(Long id, CustomerStatus status) {
        Customer customer = findById(id);
        customer.setCustomerStatus(status);
        log.info("Customer {} status changed to {}", id, status);
        return toResponse(customerRepository.save(customer));
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "deleteCustomerFallback")
    public void deleteCustomer(Long id) {
        Customer customer = findById(id);
        long appCount = loanApplicationRepository.countByCustomerId(id);
        if (appCount > 0) {
            throw new BusinessException(
                    "Cannot delete customer with " + appCount + " associated loan application(s)");
        }
        customerRepository.delete(customer);
        log.info("Deleted customer {}", id);
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getApplicationsByCustomerFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanApplicationResponse> getApplicationsByCustomer(Long customerId) {
        Customer customer = findById(customerId);

        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            String role = (String) attrs.getRequest().getAttribute("role");
            if ("CUSTOMER".equals(role)) {
                Long userId = (Long) attrs.getRequest().getAttribute("userId");
                // If customer has no linked userId OR userId doesn't match - block
                if (customer.getUserId() == null || !customer.getUserId().equals(userId)) {
                    throw new BusinessException("You can only access your own applications");
                }
            }
        }

        return loanApplicationRepository.findByCustomerOrderByDateDesc(customerId).stream()
                .map(app -> new LoanApplicationResponse(
                        app.getApplicationId(),
                        app.getCustomer().getCustomerId(),
                        app.getCustomer().getName(),
                        app.getCustomer().getContactInfo(),
                        app.getCustomer().getCustomerStatus() != null
                                ? app.getCustomer().getCustomerStatus().name()
                                : null,
                        app.getProductId(),
                        app.getRequestedAmount(),
                        app.getTenureMonths(),
                        app.getApplicationDate(),
                        app.getStatus().name(),
                        app.getRemarks(),
                        app.getDocuments().size(),
                        Boolean.TRUE.equals(app.getAwaitingCustomerResponse())
                ))
                .collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "checkCustomerEligibilityFallback")
    @Retry(name = SERVICE_NAME)
    public EligibilityResponse checkCustomerEligibility(Long customerId) {
        Customer customer = findById(customerId);
        List<String> failures = new ArrayList<>();
        if (customer.getCustomerStatus() == CustomerStatus.BLACKLISTED)
            failures.add("Customer is blacklisted");
        if (customer.getCustomerStatus() == CustomerStatus.CLOSED)
            failures.add("Customer account is closed");
        if (customer.getKycStatus() != KYCStatus.VERIFIED)
            failures.add("KYC is not verified (current status: " + customer.getKycStatus() + ")");
        int age = Period.between(customer.getDob(), LocalDate.now()).getYears();
        if (age < 18) failures.add("Customer must be at least 18 years old (current age: " + age + ")");
        if (age > 70) failures.add("Customer exceeds maximum eligible age of 70 (current age: " + age + ")");
        boolean eligible = failures.isEmpty();
        return new EligibilityResponse(eligible, failures,
                eligible ? "Customer is eligible to apply for a loan"
                        : "Customer is not eligible: " + String.join("; ", failures));
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "countCustomersFallback")
    @Retry(name = SERVICE_NAME)
    public long countCustomers() {
        return customerRepository.count();
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getCustomerStatisticsFallback")
    @Retry(name = SERVICE_NAME)
    public Map<String, Object> getCustomerStatistics() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalCustomers", customerRepository.count());
        stats.put("byStatus", Map.of(
                "ACTIVE", customerRepository.countByCustomerStatus(CustomerStatus.ACTIVE),
                "BLACKLISTED", customerRepository.countByCustomerStatus(CustomerStatus.BLACKLISTED),
                "CLOSED", customerRepository.countByCustomerStatus(CustomerStatus.CLOSED)
        ));
        stats.put("bySegment", Map.of(
                "RETAIL", customerRepository.countBySegment(CustomerSegment.RETAIL),
                "CORPORATE", customerRepository.countBySegment(CustomerSegment.CORPORATE)
        ));
        return stats;
    }

    private Customer findById(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Customer not found with ID: " + id));
    }

    private CustomerResponse toResponse(Customer c) {
        long appCount = loanApplicationRepository.countByCustomerId(c.getCustomerId());
        return new CustomerResponse(
                c.getCustomerId(),
                c.getUserId(),
                c.getName(),
                c.getDob(),
                c.getContactInfo(),
                c.getKycStatus().name(),
                c.getSegment().name(),
                c.getCustomerStatus().name(),
                appCount
        );
    }

    // ─── CIRCUIT BREAKER FALLBACKS ────────────────────────────────────────────

    private CustomerResponse createCustomerFallback(CustomerRequest request, Throwable t) {
        log.error("CB createCustomer: {}", t.getMessage());
        throw new BusinessException("Customer service temporarily unavailable.");
    }
    private CustomerResponse linkUserFallback(Long customerId, Long userId, Throwable t) {
        log.error("CB linkUser: {}", t.getMessage());
        if (t instanceof BusinessException) {
            throw (BusinessException) t;
        }
        throw new BusinessException("Customer service temporarily unavailable.");
    }
    private CustomerResponse getMyProfileFallback(Long userId, Throwable t) {
        log.error("CB getMyProfile: {}", t.getMessage());
        throw new BusinessException("Customer service temporarily unavailable.");
    }
    private List<LoanApplicationResponse> getMyApplicationsFallback(Long userId, Throwable t) {
        log.error("CB getMyApplications: {}", t.getMessage());
        return Collections.emptyList();
    }
    private List<CustomerResponse> getAllCustomersFallback(Throwable t) {
        log.error("CB getAllCustomers: {}", t.getMessage()); return Collections.emptyList();
    }
    private CustomerResponse getCustomerByIdFallback(Long id, Throwable t) {
        log.error("CB getCustomerById [{}]: {}", id, t.getMessage());
        if (t instanceof BusinessException) throw (BusinessException) t;
        throw new BusinessException("Customer service temporarily unavailable.");
    }
    private CustomerResponse getCustomerByContactInfoFallback(String contactInfo, Throwable t) {
        log.error("CB getCustomerByContactInfo: {}", t.getMessage());
        throw new BusinessException("Customer service temporarily unavailable.");
    }
    private List<CustomerResponse> searchCustomersByNameFallback(String name, Throwable t) {
        log.error("CB searchCustomersByName: {}", t.getMessage()); return Collections.emptyList();
    }
    private List<CustomerResponse> getCustomersBySegmentFallback(CustomerSegment segment, Throwable t) {
        log.error("CB getCustomersBySegment: {}", t.getMessage()); return Collections.emptyList();
    }
    private List<CustomerResponse> getCustomersByKYCStatusFallback(KYCStatus kycStatus, Throwable t) {
        log.error("CB getCustomersByKYCStatus: {}", t.getMessage()); return Collections.emptyList();
    }
    private List<CustomerResponse> getCustomersByStatusFallback(CustomerStatus status, Throwable t) {
        log.error("CB getCustomersByStatus: {}", t.getMessage()); return Collections.emptyList();
    }
    private CustomerResponse updateCustomerFallback(Long id, CustomerRequest request, Throwable t) {
        log.error("CB updateCustomer [{}]: {}", id, t.getMessage());
        throw new BusinessException("Customer service temporarily unavailable.");
    }
    private CustomerResponse updateKYCStatusFallback(Long id, KYCUpdateRequest request, Throwable t) {
        log.error("CB updateKYCStatus [{}]: {}", id, t.getMessage());
        throw new BusinessException("Customer service temporarily unavailable.");
    }
    private CustomerResponse updateCustomerStatusFallback(Long id, CustomerStatus status, Throwable t) {
        log.error("CB updateCustomerStatus [{}]: {}", id, t.getMessage());
        throw new BusinessException("Customer service temporarily unavailable.");
    }
    private void deleteCustomerFallback(Long id, Throwable t) {
        log.error("CB deleteCustomer [{}]: {}", id, t.getMessage());
        throw new BusinessException("Customer service temporarily unavailable.");
    }
    private List<LoanApplicationResponse> getApplicationsByCustomerFallback(Long customerId, Throwable t) {
        log.error("CB getApplicationsByCustomer [{}]: {}", customerId, t.getMessage());
        if (t instanceof BusinessException) throw (BusinessException) t;
        return Collections.emptyList();
    }
    private EligibilityResponse checkCustomerEligibilityFallback(Long customerId, Throwable t) {
        log.error("CB checkCustomerEligibility [{}]: {}", customerId, t.getMessage());
        throw new BusinessException("Eligibility check temporarily unavailable.");
    }
    private long countCustomersFallback(Throwable t) {
        log.error("CB countCustomers: {}", t.getMessage()); return -1L;
    }
    private Map<String, Object> getCustomerStatisticsFallback(Throwable t) {
        log.error("CB getCustomerStatistics: {}", t.getMessage());
        return Map.of("error", "Statistics temporarily unavailable");
    }
}