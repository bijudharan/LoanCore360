package com.loancore360.m22.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.loancore360.m22.constant.*;
import com.loancore360.m22.dto.request.*;
import com.loancore360.m22.dto.response.*;
import com.loancore360.m22.exception.BusinessException;
import com.loancore360.m22.exception.GlobalExceptionHandler;
import com.loancore360.m22.exception.ResourceNotFoundException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import com.loancore360.m22.service.CustomerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CustomerController.class)
@Import(GlobalExceptionHandler.class)
@DisplayName("CustomerController Integration Tests")
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerService customerService;

    @Autowired
    private ObjectMapper objectMapper;

    private CustomerResponse sampleResponse;
    private CustomerRequest sampleRequest;

    @BeforeEach
    void setUp() {
        sampleResponse = new CustomerResponse(
                1L, null, "Akash Raj", LocalDate.of(1990, 5, 15),
                "akash@email.com", "VERIFIED", "RETAIL", "ACTIVE", 0L
        );
        sampleRequest = new CustomerRequest(
                "Akash Raj", LocalDate.of(1990, 5, 15),
                "akash@email.com", KYCStatus.VERIFIED, CustomerSegment.RETAIL, null
        );
    }

    // ─── POST /api/v1/customers ───────────────────────────────────────────────

    @Nested
    @DisplayName("POST /api/v1/customers")
    class CreateCustomer {

        @Test
        @DisplayName("should return 201 with created customer")
        void returns201() throws Exception {
            when(customerService.createCustomer(any())).thenReturn(sampleResponse);

            mockMvc.perform(post("/api/v1/customers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(sampleRequest)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.customerId").value(1))
                    .andExpect(jsonPath("$.data.name").value("Akash Raj"))
                    .andExpect(jsonPath("$.data.kycStatus").value("VERIFIED"));
        }

        @Test
        @DisplayName("should return 400 when name is blank")
        void blankName_returns400() throws Exception {
            CustomerRequest badRequest = new CustomerRequest(
                    "", LocalDate.of(1990, 5, 15),
                    "akash@email.com", KYCStatus.VERIFIED, CustomerSegment.RETAIL, null
            );

            mockMvc.perform(post("/api/v1/customers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(badRequest)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 422 when contact info already exists")
        void duplicateContact_returns422() throws Exception {
            when(customerService.createCustomer(any()))
                    .thenThrow(new BusinessException("A customer with contact info already exists"));

            mockMvc.perform(post("/api/v1/customers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(sampleRequest)))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already exists")));
        }
    }

    // ─── GET /api/v1/customers ────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/v1/customers should return 200 with list")
    void getAllCustomers_returns200() throws Exception {
        when(customerService.getAllCustomers()).thenReturn(List.of(sampleResponse));

        mockMvc.perform(get("/api/v1/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].customerId").value(1));
    }

    // ─── GET /api/v1/customers/{id} ───────────────────────────────────────────

    @Nested
    @DisplayName("GET /api/v1/customers/{id}")
    class GetById {

        @Test
        @DisplayName("should return 200 when customer exists")
        void found_returns200() throws Exception {
            when(customerService.getCustomerById(1L)).thenReturn(sampleResponse);

            mockMvc.perform(get("/api/v1/customers/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.customerId").value(1))
                    .andExpect(jsonPath("$.data.segment").value("RETAIL"));
        }

        @Test
        @DisplayName("should return 404 when customer not found")
        void notFound_returns404() throws Exception {
            when(customerService.getCustomerById(99L))
                    .thenThrow(new ResourceNotFoundException("Customer not found with ID: 99"));

            mockMvc.perform(get("/api/v1/customers/99"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("99")));
        }
    }

    // ─── GET /api/v1/customers/search ─────────────────────────────────────────

    @Test
    @DisplayName("GET /api/v1/customers/search?name= should return matching customers")
    void searchByName_returns200() throws Exception {
        when(customerService.searchCustomersByName("akash")).thenReturn(List.of(sampleResponse));

        mockMvc.perform(get("/api/v1/customers/search").param("name", "akash"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].name").value("Akash Raj"));
    }

    // ─── GET /api/v1/customers/segment/{segment} ──────────────────────────────

    @Test
    @DisplayName("GET /api/v1/customers/segment/RETAIL should return 200")
    void getBySegment_returns200() throws Exception {
        when(customerService.getCustomersBySegment(CustomerSegment.RETAIL))
                .thenReturn(List.of(sampleResponse));

        mockMvc.perform(get("/api/v1/customers/segment/RETAIL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].segment").value("RETAIL"));
    }

    // ─── PATCH /api/v1/customers/{id}/kyc ─────────────────────────────────────

    @Test
    @DisplayName("PATCH /api/v1/customers/{id}/kyc should return 200")
    void updateKYC_returns200() throws Exception {
        KYCUpdateRequest kycReq = new KYCUpdateRequest(KYCStatus.VERIFIED, "Documents verified");
        when(customerService.updateKYCStatus(eq(1L), any())).thenReturn(sampleResponse);

        mockMvc.perform(patch("/api/v1/customers/1/kyc")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(kycReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // ─── PATCH /api/v1/customers/{id}/status ──────────────────────────────────

    @Test
    @DisplayName("PATCH /api/v1/customers/{id}/status should return 200")
    void updateStatus_returns200() throws Exception {
        when(customerService.updateCustomerStatus(1L, CustomerStatus.BLACKLISTED)).thenReturn(sampleResponse);

        mockMvc.perform(patch("/api/v1/customers/1/status").param("status", "BLACKLISTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // ─── DELETE /api/v1/customers/{id} ────────────────────────────────────────

    @Test
    @DisplayName("DELETE /api/v1/customers/{id} should return 200")
    void deleteCustomer_returns200() throws Exception {
        doNothing().when(customerService).deleteCustomer(1L);

        mockMvc.perform(delete("/api/v1/customers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Customer deleted successfully"));
    }

    @Test
    @DisplayName("DELETE should return 422 when customer has applications")
    void deleteWithApplications_returns422() throws Exception {
        doThrow(new BusinessException("Cannot delete customer with 2 associated loan application(s)"))
                .when(customerService).deleteCustomer(1L);

        mockMvc.perform(delete("/api/v1/customers/1"))
                .andExpect(status().isUnprocessableEntity());
    }

    // ─── GET /api/v1/customers/{id}/eligibility ───────────────────────────────

    @Test
    @DisplayName("GET /api/v1/customers/{id}/eligibility should return eligibility result")
    void checkEligibility_returns200() throws Exception {
        EligibilityResponse eligibility = new EligibilityResponse(true, List.of(), "Eligible");
        when(customerService.checkCustomerEligibility(1L)).thenReturn(eligibility);

        mockMvc.perform(get("/api/v1/customers/1/eligibility"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligible").value(true))
                .andExpect(jsonPath("$.data.failureReasons").isArray());
    }

    // ─── GET /api/v1/customers/statistics ─────────────────────────────────────

    @Test
    @DisplayName("GET /api/v1/customers/statistics should return stats")
    void statistics_returns200() throws Exception {
        when(customerService.getCustomerStatistics()).thenReturn(
                Map.of("totalCustomers", 10L, "byStatus", Map.of(), "bySegment", Map.of())
        );

        mockMvc.perform(get("/api/v1/customers/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCustomers").value(10));
    }

    // ─── DB EXCEPTION HANDLERS ────────────────────────────────────────────────

    @Test
    @DisplayName("should return 503 when DB connection fails (DataAccessResourceFailureException)")
    void dbConnectionFailure_returns503() throws Exception {
        when(customerService.getAllCustomers())
                .thenThrow(new DataAccessResourceFailureException("HikariPool - Connection timed out"));

        mockMvc.perform(get("/api/v1/customers"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("Database Unavailable"))
                .andExpect(jsonPath("$.message").value("Unable to connect to the database. Please try again later."));
    }

    @Test
    @DisplayName("should return 500 when a general DB error occurs (DataAccessException)")
    void dataAccessError_returns500() throws Exception {
        when(customerService.getAllCustomers())
                .thenThrow(new DataIntegrityViolationException("Constraint violation"));

        mockMvc.perform(get("/api/v1/customers"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("Database Error"))
                .andExpect(jsonPath("$.message").value("A database error occurred"));
    }
}
