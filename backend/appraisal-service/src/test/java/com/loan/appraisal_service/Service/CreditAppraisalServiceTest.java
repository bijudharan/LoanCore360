package com.loan.appraisal_service.Service;

import com.loan.appraisal_service.dto.AppraisalResponse;
import com.loan.appraisal_service.entity.CreditAppraisal;
import com.loan.appraisal_service.enums.RiskLevel;
import com.loan.appraisal_service.exception.AppraisalNotFoundException;
import com.loan.appraisal_service.exception.DuplicateAppraisalException;
import com.loan.appraisal_service.repository.CreditAppraisalRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for CreditAppraisalService — covers:
 *  - submitAppraisal rejects a duplicate for the same applicationId
 *  - submitAppraisal stamps appraisedDate on save
 *  - getAppraisalByApplicationId returns the expected risk band per score
 *  - risk band edge cases (749 = MEDIUM, 750 = LOW, 499 = HIGH, 500 = MEDIUM)
 */
@ExtendWith(MockitoExtension.class)
class CreditAppraisalServiceTest {

    @Mock private CreditAppraisalRepository creditAppraisalRepository;
    @Mock private RestClient restClient;
    @Mock private LoadBalancerClient loadBalancerClient;

    @InjectMocks private CreditAppraisalService service;

    // ─────────────────────────────────────────────────────────────────
    // submitAppraisal()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("submitAppraisal() rejects a duplicate for the same applicationId")
    void submit_duplicate_throws() {
        CreditAppraisal incoming = newAppraisal(1L, 10L, 700);
        when(creditAppraisalRepository.findByApplicationId(10L))
                .thenReturn(Optional.of(newAppraisal(99L, 10L, 600)));

        assertThrows(DuplicateAppraisalException.class,
                () -> service.submitAppraisal(incoming));

        verify(creditAppraisalRepository, never()).save(any());
    }

    @Test
    @DisplayName("submitAppraisal() stamps today's appraisedDate and persists the row")
    void submit_success_stampsDateAndSaves() {
        CreditAppraisal incoming = newAppraisal(null, 10L, 700);
        incoming.setAppraisedDate(null);

        when(creditAppraisalRepository.findByApplicationId(10L)).thenReturn(Optional.empty());
        when(creditAppraisalRepository.save(any(CreditAppraisal.class)))
                .thenAnswer(inv -> {
                    CreditAppraisal a = inv.getArgument(0);
                    a.setAppraisalId(1L);
                    return a;
                });

        AppraisalResponse resp = service.submitAppraisal(incoming);

        assertNotNull(resp);
        assertEquals(10L, resp.applicationId());
        assertEquals(1L, resp.appraisalId());
        assertEquals(LocalDate.now(), incoming.getAppraisedDate(),
                "submitAppraisal() must stamp today's date on the row");
    }

    // ─────────────────────────────────────────────────────────────────
    // getAppraisalByApplicationId() + risk-band classification
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getAppraisalByApplicationId() throws AppraisalNotFoundException when missing")
    void getByApplicationId_missing_throws() {
        when(creditAppraisalRepository.findByApplicationId(99L)).thenReturn(Optional.empty());
        assertThrows(AppraisalNotFoundException.class,
                () -> service.getAppraisalByApplicationId(99L));
    }

    @Test
    @DisplayName("Score >= 750 → LOW risk")
    void riskBand_low() {
        stubAppraisalWithScore(750);
        assertEquals(RiskLevel.LOW, service.getAppraisalByApplicationId(10L).riskLevel());
    }

    @Test
    @DisplayName("Score 749 → MEDIUM risk (just below the LOW threshold)")
    void riskBand_mediumUpperEdge() {
        stubAppraisalWithScore(749);
        assertEquals(RiskLevel.MEDIUM, service.getAppraisalByApplicationId(10L).riskLevel());
    }

    @Test
    @DisplayName("Score 500 → MEDIUM risk (the MEDIUM lower edge)")
    void riskBand_mediumLowerEdge() {
        stubAppraisalWithScore(500);
        assertEquals(RiskLevel.MEDIUM, service.getAppraisalByApplicationId(10L).riskLevel());
    }

    @Test
    @DisplayName("Score 499 → HIGH risk (just below the MEDIUM threshold)")
    void riskBand_high() {
        stubAppraisalWithScore(499);
        assertEquals(RiskLevel.HIGH, service.getAppraisalByApplicationId(10L).riskLevel());
    }

    @Test
    @DisplayName("Score 0 → HIGH risk")
    void riskBand_zeroHigh() {
        stubAppraisalWithScore(0);
        assertEquals(RiskLevel.HIGH, service.getAppraisalByApplicationId(10L).riskLevel());
    }

    // ─────────────────────────────────────────────────────────────────
    // helpers
    // ─────────────────────────────────────────────────────────────────

    private CreditAppraisal newAppraisal(Long id, Long appId, int score) {
        CreditAppraisal a = new CreditAppraisal();
        a.setAppraisalId(id);
        a.setApplicationId(appId);
        a.setAnalystId(1L);
        a.setScore(score);
        a.setRemarks("ok");
        return a;
    }

    private void stubAppraisalWithScore(int score) {
        CreditAppraisal a = newAppraisal(1L, 10L, score);
        a.setAppraisedDate(LocalDate.now());
        when(creditAppraisalRepository.findByApplicationId(10L)).thenReturn(Optional.of(a));
    }
}
