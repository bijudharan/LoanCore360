package Delinquency_Collections_NPAModule.controller;

import Delinquency_Collections_NPAModule.dto.CollectionActionRequest;
import Delinquency_Collections_NPAModule.dto.DelinquencyResponseDTO;
import Delinquency_Collections_NPAModule.dto.NotifyCustomerRequest;
import Delinquency_Collections_NPAModule.dto.SyncAllResponse;
import Delinquency_Collections_NPAModule.entity.CollectionAction;
import Delinquency_Collections_NPAModule.service.CollectionsService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/collections")
public class CollectionsController {

    @Autowired
    private CollectionsService collectionsService;

    @PostMapping("/sync-status/{loanId}")
    public ResponseEntity<DelinquencyResponseDTO> syncStatus(
            @PathVariable Long loanId) {
        return ResponseEntity.ok(
                collectionsService.syncBucketFromSchedule(loanId));
    }

    @PostMapping("/actions")
    public ResponseEntity<String> logAction(
            @RequestBody CollectionActionRequest request) {
        return ResponseEntity.ok(collectionsService.saveAction(request));
    }

    @GetMapping("/history/{loanId}")
    public ResponseEntity<List<CollectionAction>> getHistory(
            @PathVariable Long loanId) {
        return ResponseEntity.ok(collectionsService.getHistory(loanId));
    }

    // ── Resolve delinquency - COLLECTIONS + ADMIN ─────────────────────────
    @PatchMapping("/resolve/{loanId}")
    public ResponseEntity<DelinquencyResponseDTO> resolveDelinquency(
            @PathVariable Long loanId) {
        return ResponseEntity.ok(
                collectionsService.resolveDelinquency(loanId));
    }

    // ── List all non-resolved delinquency records (Collections dashboard) ──
    @GetMapping("/overdue")
    public ResponseEntity<List<DelinquencyResponseDTO>> getAllOverdue() {
        return ResponseEntity.ok(collectionsService.getAllOverdue());
    }

    // ── Send a free-form message from the Collections officer to the
    //    overdue customer. The customer sees it on their Notifications page;
    //    a parallel CollectionAction (type EMAIL) is recorded for audit.
    @PostMapping("/notify/{loanId}")
    public ResponseEntity<DelinquencyResponseDTO> notifyCustomer(
            @PathVariable Long loanId,
            @Valid @RequestBody NotifyCustomerRequest request) {
        return ResponseEntity.ok(
                collectionsService.notifyCustomer(loanId, request));
    }

    // ── End-of-day sweep: recompute DPD for every active loan, write /
    //    update DelinquencyRecord rows, flip NPAs where appropriate,
    //    propagate NPA across each customer's other ACTIVE loans, and
    //    auto-resolve fully-repaid loans. Triggered by Operations after
    //    the schedule Mark-Overdue sweep, and by Collections from their
    //    dashboard at the start of the day.
    @PostMapping("/sync-all")
    public ResponseEntity<SyncAllResponse> syncAll() {
        return ResponseEntity.ok(collectionsService.syncAll());
    }

    // ── Per-officer Action Log feed. Returns every CollectionAction the
    //    requesting officer has recorded across every loan they've touched
    //    (newest first). ADMIN sees the bank-wide feed for oversight. The
    //    scoping happens server-side in CollectionsService.getMyActions so
    //    the client can't paper over it.
    @GetMapping("/my-actions")
    public ResponseEntity<List<CollectionAction>> getMyActions() {
        return ResponseEntity.ok(collectionsService.getMyActions());
    }
}