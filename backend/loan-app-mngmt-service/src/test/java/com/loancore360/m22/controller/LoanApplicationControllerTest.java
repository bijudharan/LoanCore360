package com.loancore360.m22.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.loancore360.m22.constant.LoanApplicationStatus;
import com.loancore360.m22.dto.request.*;
import com.loancore360.m22.dto.response.*;
import com.loancore360.m22.exception.BusinessException;
import com.loancore360.m22.exception.GlobalExceptionHandler;
import com.loancore360.m22.exception.ResourceNotFoundException;
import com.loancore360.m22.service.LoanApplicationService;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(LoanApplicationController.class)
@Import(GlobalExceptionHandler.class)
@DisplayName("LoanApplicationController Integration Tests")
class LoanApplicationControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private LoanApplicationService applicationService;
    @Autowired private ObjectMapper objectMapper;

    private LoanApplicationResponse sampleResponse;
    private LoanApplicationRequest sampleRequest;

    @BeforeEach
    void setUp() {
        sampleResponse = new LoanApplicationResponse(
                10L, 1L, "Akash Raj", "akash@email.com",
                3L, BigDecimal.valueOf(500000), 60,
                LocalDateTime.now(), "DRAFT", null, 0, false
        );
        sampleRequest = new LoanApplicationRequest(1L, 3L, BigDecimal.valueOf(500000), 60, null);
    }

    // ─── POST /api/v1/applications ────────────────────────────────────────────

    @Nested
    @DisplayName("POST /api/v1/applications")
    class Create {

        @Test
        @DisplayName("should return 201 with application in DRAFT status")
        void returns201() throws Exception {
            when(applicationService.createApplication(any())).thenReturn(sampleResponse);

            mockMvc.perform(post("/api/v1/applications")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(sampleRequest)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.applicationId").value(10))
                    .andExpect(jsonPath("$.data.status").value("DRAFT"));
        }

        @Test
        @DisplayName("should return 400 when requestedAmount is missing")
        void missingAmount_returns400() throws Exception {
            LoanApplicationRequest bad = new LoanApplicationRequest(1L, 3L, null, 60, null);

            mockMvc.perform(post("/api/v1/applications")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(bad)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 422 when customer is blacklisted")
        void blacklisted_returns422() throws Exception {
            when(applicationService.createApplication(any()))
                    .thenThrow(new BusinessException("Blacklisted customer cannot apply for loans"));

            mockMvc.perform(post("/api/v1/applications")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(sampleRequest)))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Blacklisted")));
        }
    }

    // ─── GET /api/v1/applications ─────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/v1/applications should return 200 with list")
    void getAll_returns200() throws Exception {
        when(applicationService.getAllApplications()).thenReturn(List.of(sampleResponse));

        mockMvc.perform(get("/api/v1/applications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].applicationId").value(10));
    }

    // ─── GET /api/v1/applications/{id} ────────────────────────────────────────

    @Nested
    @DisplayName("GET /api/v1/applications/{id}")
    class GetById {

        @Test
        @DisplayName("should return 200 when application exists")
        void found_returns200() throws Exception {
            when(applicationService.getApplicationById(10L)).thenReturn(sampleResponse);

            mockMvc.perform(get("/api/v1/applications/10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.applicationId").value(10))
                    .andExpect(jsonPath("$.data.requestedAmount").value(500000));
        }

        @Test
        @DisplayName("should return 404 when not found")
        void notFound_returns404() throws Exception {
            when(applicationService.getApplicationById(999L))
                    .thenThrow(new ResourceNotFoundException("Loan application not found: 999"));

            mockMvc.perform(get("/api/v1/applications/999"))
                    .andExpect(status().isNotFound());
        }
    }

    // ─── GET /api/v1/applications/status/{status} ─────────────────────────────

    @Test
    @DisplayName("GET /api/v1/applications/status/DRAFT should return 200")
    void getByStatus_returns200() throws Exception {
        when(applicationService.getApplicationsByStatus(LoanApplicationStatus.DRAFT))
                .thenReturn(List.of(sampleResponse));

        mockMvc.perform(get("/api/v1/applications/status/DRAFT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("DRAFT"));
    }

    // ─── PATCH /api/v1/applications/{id}/submit ───────────────────────────────

    @Nested
    @DisplayName("PATCH /api/v1/applications/{id}/submit")
    class Submit {

        @Test
        @DisplayName("should return 200 when submitted successfully")
        void returns200() throws Exception {
            LoanApplicationResponse submitted = new LoanApplicationResponse(
                    10L, 1L, "Akash Raj", "akash@email.com",
                    3L, BigDecimal.valueOf(500000), 60,
                    LocalDateTime.now(), "SUBMITTED", null, 0, false
            );
            when(applicationService.submitApplication(10L)).thenReturn(submitted);

            mockMvc.perform(patch("/api/v1/applications/10/submit"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                    .andExpect(jsonPath("$.message").value("Application submitted successfully"));
        }

        @Test
        @DisplayName("should return 422 when application is not in DRAFT status")
        void notDraft_returns422() throws Exception {
            when(applicationService.submitApplication(10L))
                    .thenThrow(new BusinessException("Only DRAFT applications can be submitted"));

            mockMvc.perform(patch("/api/v1/applications/10/submit"))
                    .andExpect(status().isUnprocessableEntity());
        }
    }

    // ─── PATCH /api/v1/applications/{id}/status ───────────────────────────────

    @Test
    @DisplayName("PATCH /api/v1/applications/{id}/status should return 200 on valid transition")
    void updateStatus_returns200() throws Exception {
        StatusUpdateRequest req = new StatusUpdateRequest(LoanApplicationStatus.UNDER_REVIEW, "Moving to review");
        when(applicationService.updateApplicationStatus(eq(10L), any())).thenReturn(sampleResponse);

        mockMvc.perform(patch("/api/v1/applications/10/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Status updated"));
    }

    // ─── DELETE /api/v1/applications/{id} ─────────────────────────────────────

    @Test
    @DisplayName("DELETE /api/v1/applications/{id} should return 200 for DRAFT")
    void delete_returns200() throws Exception {
        doNothing().when(applicationService).deleteApplication(10L);

        mockMvc.perform(delete("/api/v1/applications/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Application deleted successfully"));
    }

    @Test
    @DisplayName("DELETE should return 422 for non-DRAFT application")
    void deleteNonDraft_returns422() throws Exception {
        doThrow(new BusinessException("Only DRAFT applications can be deleted"))
                .when(applicationService).deleteApplication(10L);

        mockMvc.perform(delete("/api/v1/applications/10"))
                .andExpect(status().isUnprocessableEntity());
    }

    // ─── GET /api/v1/applications/{id}/eligibility ────────────────────────────

    @Test
    @DisplayName("GET /api/v1/applications/{id}/eligibility should return result")
    void eligibility_returns200() throws Exception {
        EligibilityResponse eligibility = new EligibilityResponse(false,
                List.of("KYC not verified"), "Not eligible");
        when(applicationService.checkEligibility(10L)).thenReturn(eligibility);

        mockMvc.perform(get("/api/v1/applications/10/eligibility"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligible").value(false))
                .andExpect(jsonPath("$.data.failureReasons[0]").value("KYC not verified"));
    }

    // ─── GET /api/v1/applications/statistics ─────────────────────────────────

    @Test
    @DisplayName("GET /api/v1/applications/statistics should return counts")
    void statistics_returns200() throws Exception {
        when(applicationService.getApplicationStatistics()).thenReturn(
                Map.of("total", 25L, "byStatus", Map.of("DRAFT", 5L, "APPROVED", 10L))
        );

        mockMvc.perform(get("/api/v1/applications/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(25));
    }
}
