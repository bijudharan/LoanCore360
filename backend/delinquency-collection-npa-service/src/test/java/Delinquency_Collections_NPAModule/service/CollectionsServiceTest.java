package Delinquency_Collections_NPAModule.service;

import Delinquency_Collections_NPAModule.client.LoanAccountClient;
import Delinquency_Collections_NPAModule.client.LoanApplicationClient;
import Delinquency_Collections_NPAModule.client.LoanServicingClient;
import Delinquency_Collections_NPAModule.client.NotificationClient;
import Delinquency_Collections_NPAModule.dto.DelinquencyResponseDTO;
import Delinquency_Collections_NPAModule.entity.CollectionAction;
import Delinquency_Collections_NPAModule.entity.DelinquencyRecord;
import Delinquency_Collections_NPAModule.enums.ActionType;
import Delinquency_Collections_NPAModule.enums.Status;
import Delinquency_Collections_NPAModule.exception.ResourceNotFoundException;
import Delinquency_Collections_NPAModule.repository.CollectionActionRepository;
import Delinquency_Collections_NPAModule.repository.DelinquencyRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for CollectionsService — focus on the read-side scoping rules
 * and the resolveDelinquency() write path.
 *
 * The service depends heavily on Feign clients for cross-service data; here
 * we keep all Feign mocks at default and test only the methods whose
 * behaviour doesn't fan out to other services.
 */
@ExtendWith(MockitoExtension.class)
class CollectionsServiceTest {

    @Mock private DelinquencyRepository delinquencyRepository;
    @Mock private CollectionActionRepository collectionActionRepository;
    @Mock private LoanServicingClient loanServicingClient;
    @Mock private LoanAccountClient loanAccountClient;
    @Mock private LoanApplicationClient loanApplicationClient;
    @Mock private NotificationClient notificationClient;

    @InjectMocks private CollectionsService service;

    @BeforeEach
    void setUp() {
        // Default to an ADMIN request scope so currentRole()/currentUserId()
        // helpers return predictable values. Individual tests override.
        bindRequest("ADMIN", 1L);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    // ─────────────────────────────────────────────────────────────────
    // resolveDelinquency()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("resolveDelinquency() flips status to RESOLVED, DPD to 0, bucket to 0-30")
    void resolve_persistsClearedState() {
        DelinquencyRecord record = new DelinquencyRecord();
        record.setDelinquencyId(1L);
        record.setLoanAccountId(10L);
        record.setDaysPastDue(45);
        record.setBucket("31-60");
        record.setStatus(Status.ACTIVE);

        when(delinquencyRepository.findByLoanAccountId(10L)).thenReturn(Optional.of(record));
        when(delinquencyRepository.save(any(DelinquencyRecord.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        // toEnrichedResponse() makes a Feign call; allow it to return null safely.
        when(loanAccountClient.getLoanAccountInternal(10L)).thenReturn(null);
        when(loanServicingClient.getScheduleInternal(10L)).thenReturn(List.of());

        DelinquencyResponseDTO resp = service.resolveDelinquency(10L);

        assertEquals(0, record.getDaysPastDue(),
                "DPD must reset to 0 once delinquency is cleared");
        assertEquals("0-30", record.getBucket(),
                "Bucket must drop to 0-30 once delinquency is cleared");
        assertEquals(Status.RESOLVED, record.getStatus());
        assertNotNull(resp);
    }

    @Test
    @DisplayName("resolveDelinquency() throws when no record exists for the loan")
    void resolve_missing_throws() {
        when(delinquencyRepository.findByLoanAccountId(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.resolveDelinquency(99L));
        verify(delinquencyRepository, never()).save(any());
    }

    // ─────────────────────────────────────────────────────────────────
    // getHistory() — scoping rules
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getHistory() returns empty list when no actions exist (not 404)")
    void getHistory_emptyList_notException() {
        when(collectionActionRepository.findByLoanAccountId(10L)).thenReturn(List.of());

        List<CollectionAction> history = service.getHistory(10L);

        assertNotNull(history);
        assertTrue(history.isEmpty(),
                "Empty history must be returned as an empty list, never a 404 — that was a real UX bug");
    }

    @Test
    @DisplayName("getHistory() returns bank-wide actions for ADMIN")
    void getHistory_admin_seesEverything() {
        bindRequest("ADMIN", 1L);
        CollectionAction byAlice = newAction(101L, 10L, 4L, "alice");
        CollectionAction byBob   = newAction(102L, 10L, 5L, "bob");
        when(collectionActionRepository.findByLoanAccountId(10L))
                .thenReturn(List.of(byAlice, byBob));

        List<CollectionAction> history = service.getHistory(10L);

        assertEquals(2, history.size());
        // ADMIN MUST NOT hit the per-officer query
        verify(collectionActionRepository, never())
                .findByLoanAccountIdAndCreatedByUserId(any(), any());
    }

    @Test
    @DisplayName("getHistory() scopes to current officer when role is COLLECTIONS")
    void getHistory_collections_scopedToOfficer() {
        bindRequest("COLLECTIONS", 4L);
        CollectionAction byAlice = newAction(101L, 10L, 4L, "alice");
        when(collectionActionRepository.findByLoanAccountIdAndCreatedByUserId(10L, 4L))
                .thenReturn(List.of(byAlice));

        List<CollectionAction> history = service.getHistory(10L);

        assertEquals(1, history.size());
        assertEquals(4L, history.get(0).getCreatedByUserId(),
                "COLLECTIONS officer must only see their own action log");
        // Non-admin must NOT trigger the bank-wide query
        verify(collectionActionRepository, never()).findByLoanAccountId(any());
    }

    // ─────────────────────────────────────────────────────────────────
    // getMyActions() — scoping rules
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getMyActions() returns bank-wide history for ADMIN, newest first")
    void getMyActions_admin_bankWide() {
        bindRequest("ADMIN", 1L);
        when(collectionActionRepository.findAllByOrderByActionDateDesc())
                .thenReturn(List.of(newAction(1L, 10L, 4L, "alice")));

        List<CollectionAction> result = service.getMyActions();

        assertEquals(1, result.size());
        verify(collectionActionRepository).findAllByOrderByActionDateDesc();
    }

    @Test
    @DisplayName("getMyActions() returns empty list when no userId is in the request context")
    void getMyActions_noUserId_returnsEmpty() {
        bindRequest("COLLECTIONS", null);   // role set, but userId absent

        List<CollectionAction> result = service.getMyActions();

        assertTrue(result.isEmpty());
        // Must not have queried the per-user index at all.
        verify(collectionActionRepository, never())
                .findByCreatedByUserIdOrderByActionDateDesc(any());
    }

    // ─────────────────────────────────────────────────────────────────
    // helpers
    // ─────────────────────────────────────────────────────────────────

    /**
     * Push role + userId into the current servlet request so the service's
     * currentRole() / currentUserId() helpers see them.
     */
    private void bindRequest(String role, Long userId) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        if (role != null) req.setAttribute("role", role);
        if (userId != null) req.setAttribute("userId", userId);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
    }

    private CollectionAction newAction(Long id, Long loanId, Long userId, String username) {
        CollectionAction a = new CollectionAction();
        a.setActionId(id);
        a.setLoanAccountId(loanId);
        a.setActionType(ActionType.values()[0]);
        a.setNotes("test");
        a.setActionDate(LocalDateTime.now());
        a.setCreatedByUserId(userId);
        a.setCreatedByUsername(username);
        return a;
    }
}
