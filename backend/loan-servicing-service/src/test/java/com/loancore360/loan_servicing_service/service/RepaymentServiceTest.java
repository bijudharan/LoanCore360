package com.loancore360.loan_servicing_service.service;

import com.loancore360.loan_servicing_service.client.GlLedgerClient;
import com.loancore360.loan_servicing_service.client.LoanAccountClient;
import com.loancore360.loan_servicing_service.client.NotificationClient;
import com.loancore360.loan_servicing_service.dto.LoanAccountResponse;
import com.loancore360.loan_servicing_service.dto.RepaymentRequest;
import com.loancore360.loan_servicing_service.dto.RepaymentResponse;
import com.loancore360.loan_servicing_service.entity.Repayment;
import com.loancore360.loan_servicing_service.enums.RepaymentComponent;
import com.loancore360.loan_servicing_service.enums.RepaymentMode;
import com.loancore360.loan_servicing_service.enums.RepaymentStatus;
import com.loancore360.loan_servicing_service.exception.ResourceNotFoundException;
import com.loancore360.loan_servicing_service.repository.RepaymentRepository;
import com.loancore360.loan_servicing_service.repository.RepaymentScheduleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for RepaymentService — focus on:
 *  - validateLoanAccount() rejects CLOSED / NPA loans
 *  - recordRepayment() saves with status=SUCCESS and posts a GL CREDIT
 *  - getTotalRepaidAmount() passes through the repository's aggregated sum
 *  - GL failure does NOT abort the repayment (defensive logging only)
 */
@ExtendWith(MockitoExtension.class)
class RepaymentServiceTest {

    @Mock private RepaymentRepository repaymentRepository;
    @Mock private RepaymentScheduleRepository scheduleRepository;
    @Mock private GlLedgerClient glLedgerClient;
    @Mock private LoanAccountClient loanAccountClient;
    @Mock private NotificationClient notificationClient;

    @InjectMocks private RepaymentService service;

    private RepaymentRequest validRequest;
    private LoanAccountResponse activeLoan;

    @BeforeEach
    void setUp() {
        validRequest = new RepaymentRequest();
        validRequest.setLoanAccountId(1L);
        validRequest.setPaidDate(LocalDate.now());
        validRequest.setAmount(new BigDecimal("8615.00"));
        validRequest.setMode(RepaymentMode.values()[0]);
        validRequest.setComponent(RepaymentComponent.PRINCIPAL);

        activeLoan = new LoanAccountResponse();
        activeLoan.setLoanAccountId(1L);
        activeLoan.setStatus("ACTIVE");
    }

    // ─────────────────────────────────────────────────────────────────
    // recordRepayment() — validateLoanAccount() guards
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("recordRepayment() rejects when the loan account cannot be fetched")
    void record_loanAccountMissing_throws() {
        when(loanAccountClient.getLoanAccount(1L)).thenThrow(new RuntimeException("404"));
        assertThrows(ResourceNotFoundException.class, () -> service.recordRepayment(validRequest));
        verify(repaymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("recordRepayment() rejects a CLOSED loan with IllegalArgumentException")
    void record_closedLoan_throws() {
        activeLoan.setStatus("CLOSED");
        when(loanAccountClient.getLoanAccount(1L)).thenReturn(activeLoan);

        assertThrows(IllegalArgumentException.class, () -> service.recordRepayment(validRequest));
        verify(repaymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("recordRepayment() rejects an NPA loan with IllegalArgumentException")
    void record_npaLoan_throws() {
        activeLoan.setStatus("NPA");
        when(loanAccountClient.getLoanAccount(1L)).thenReturn(activeLoan);

        assertThrows(IllegalArgumentException.class, () -> service.recordRepayment(validRequest));
        verify(repaymentRepository, never()).save(any());
    }

    // ─────────────────────────────────────────────────────────────────
    // recordRepayment() — happy path
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("recordRepayment() saves with status=SUCCESS and posts a GL CREDIT entry")
    void record_happyPath_savesAndPostsGl() {
        when(loanAccountClient.getLoanAccount(1L)).thenReturn(activeLoan);
        when(repaymentRepository.save(any(Repayment.class))).thenAnswer(inv -> {
            Repayment r = inv.getArgument(0);
            r.setRepaymentId(99L);
            return r;
        });
        when(scheduleRepository.findByLoanAccountIdOrderByInstallmentNo(1L))
                .thenReturn(List.of());   // empty schedule short-circuits reconcile

        RepaymentResponse resp = service.recordRepayment(validRequest);

        ArgumentCaptor<Repayment> captor = ArgumentCaptor.forClass(Repayment.class);
        verify(repaymentRepository).save(captor.capture());
        assertEquals(RepaymentStatus.SUCCESS, captor.getValue().getStatus(),
                "Recorded repayment must default to SUCCESS");
        assertEquals(99L, resp.getRepaymentId());

        // GL entry must be CREDIT (money flowing IN to the bank)
        verify(glLedgerClient).postEntry(argThat(req ->
                "CREDIT".equals(req.getEntryType())
                        && "REPAYMENT".equals(req.getSource())
                        && req.getReferenceId().equals(99L)
        ));
    }

    @Test
    @DisplayName("recordRepayment() succeeds even if GL posting throws (defensive logging only)")
    void record_glFailure_doesNotAbortRepayment() {
        when(loanAccountClient.getLoanAccount(1L)).thenReturn(activeLoan);
        when(repaymentRepository.save(any(Repayment.class))).thenAnswer(inv -> {
            Repayment r = inv.getArgument(0);
            r.setRepaymentId(99L);
            return r;
        });
        when(scheduleRepository.findByLoanAccountIdOrderByInstallmentNo(1L))
                .thenReturn(List.of());
        doThrow(new RuntimeException("gl-ledger-service down"))
                .when(glLedgerClient).postEntry(any());

        // Must NOT throw — repayment persistence must survive GL failures.
        // Ops will reconcile the GL entry manually using the audit log.
        assertDoesNotThrow(() -> service.recordRepayment(validRequest));

        verify(repaymentRepository).save(any(Repayment.class));
    }

    @Test
    @DisplayName("recordRepayment() with a non-PRINCIPAL/INTEREST component skips schedule reconcile")
    void record_chargeComponent_skipsReconcile() {
        validRequest.setComponent(RepaymentComponent.CHARGES);
        when(loanAccountClient.getLoanAccount(1L)).thenReturn(activeLoan);
        when(repaymentRepository.save(any(Repayment.class))).thenAnswer(inv -> {
            Repayment r = inv.getArgument(0);
            r.setRepaymentId(99L);
            return r;
        });

        service.recordRepayment(validRequest);

        verify(scheduleRepository, never()).findByLoanAccountIdOrderByInstallmentNo(any());
    }

    // ─────────────────────────────────────────────────────────────────
    // updateStatus()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getRepaymentById() throws when missing")
    void getById_missing_throws() {
        when(repaymentRepository.findById(99L)).thenReturn(java.util.Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getRepaymentById(99L));
    }

    // ─────────────────────────────────────────────────────────────────
    // getTotalRepaidAmount()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getTotalRepaidAmount() returns the repository's aggregated sum")
    void totalRepaid_passesThrough() {
        when(repaymentRepository.sumSuccessfulRepaymentsByLoan(1L))
                .thenReturn(new BigDecimal("25845.00"));

        BigDecimal total = service.getTotalRepaidAmount(1L);

        assertEquals(new BigDecimal("25845.00"), total);
    }
}
