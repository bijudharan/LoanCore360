package Delinquency_Collections_NPAModule.service;

import Delinquency_Collections_NPAModule.client.LoanAccountClient;
import Delinquency_Collections_NPAModule.client.LoanApplicationClient;
import Delinquency_Collections_NPAModule.client.LoanServicingClient;
import Delinquency_Collections_NPAModule.client.NotificationClient;
import Delinquency_Collections_NPAModule.dto.CollectionActionRequest;
import Delinquency_Collections_NPAModule.dto.DelinquencyResponseDTO;
import Delinquency_Collections_NPAModule.dto.LoanAccountInfo;
import Delinquency_Collections_NPAModule.dto.LoanAccountStatusRequest;
import Delinquency_Collections_NPAModule.dto.NotificationRequest;
import Delinquency_Collections_NPAModule.dto.NotifyCustomerRequest;
import Delinquency_Collections_NPAModule.dto.RepaymentScheduleResponse;
import Delinquency_Collections_NPAModule.dto.SyncAllResponse;
import Delinquency_Collections_NPAModule.entity.CollectionAction;
import Delinquency_Collections_NPAModule.entity.DelinquencyRecord;
import Delinquency_Collections_NPAModule.enums.ActionType;
import Delinquency_Collections_NPAModule.enums.Status;
import Delinquency_Collections_NPAModule.exception.ResourceNotFoundException;
import Delinquency_Collections_NPAModule.repository.CollectionActionRepository;
import Delinquency_Collections_NPAModule.repository.DelinquencyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CollectionsService {

    private final DelinquencyRepository delinquencyRepository;
    private final CollectionActionRepository collectionActionRepository;
    private final LoanServicingClient loanServicingClient;
    private final LoanAccountClient loanAccountClient;
    private final LoanApplicationClient loanApplicationClient;
    private final NotificationClient notificationClient;

    // ── Chain 6: Calculate DPD from real schedule data ────────────────────────
    public DelinquencyResponseDTO syncBucketFromSchedule(Long loanAccountId) {

        // Fetch schedule from loan-servicing-service. If the fetch fails (e.g.
        // because the loan never had a schedule generated - this happens for
        // older loan accounts that pre-date the auto-generation on disbursement
        // fix) we treat that as "no overdue installments" rather than throwing.
        // Without this fallback, syncAll's per-loan try/catch swallows the
        // ResourceNotFoundException and the loan is never reconciled - the
        // stale DelinquencyRecord stays ACTIVE/0-30/0 on the dashboard forever.
        List<RepaymentScheduleResponse> schedule;
        try {
            schedule = loanServicingClient.getSchedule(loanAccountId);
        } catch (Exception e) {
            log.warn("Schedule unavailable for loanAccountId={} - treating "
                    + "as no overdue installments. Reason: {}",
                    loanAccountId, e.getMessage());
            schedule = List.of();
        }

        // Find oldest OVERDUE installment
        RepaymentScheduleResponse oldestOverdue = schedule.stream()
                .filter(s -> "OVERDUE".equals(s.getStatus())
                        || "DUE".equals(s.getStatus()) && s.getDueDate().isBefore(LocalDate.now()))
                .min(Comparator.comparing(RepaymentScheduleResponse::getDueDate))
                .orElse(null);

        // If nothing overdue - loan is current, DPD = 0
        int dpd = 0;
        if (oldestOverdue != null) {
            dpd = (int) ChronoUnit.DAYS.between(oldestOverdue.getDueDate(), LocalDate.now());
        }

        // Reuse the schedule we already fetched for overdueAmount; skip a
        // duplicate Feign call inside updateBucketMovement.
        BigDecimal overdueAmount = fetchOverdueAmountFromSchedule(schedule);

        // Auto-resolve: if the schedule is fully repaid (every installment is
        // PAID and there's nothing left to chase), don't keep this loan on the
        // overdue dashboard - flip the delinquency record to RESOLVED and
        // return early. This implements the "once the repayment is fully done,
        // remove from collections officer dashboard" requirement.
        if (isFullyRepaid(schedule)) {
            DelinquencyRecord existing = delinquencyRepository
                    .findByLoanAccountId(loanAccountId)
                    .orElse(null);
            if (existing != null && existing.getStatus() != Status.RESOLVED) {
                existing.setDaysPastDue(0);
                existing.setBucket("0-30");
                existing.setStatus(Status.RESOLVED);
                delinquencyRepository.save(existing);
                log.info("Auto-resolved delinquency for loanAccountId={} - all "
                        + "installments paid", loanAccountId);
            }
            DelinquencyResponseDTO resolved = toEnrichedResponse(
                    existing != null ? existing : newCleanRecord(loanAccountId),
                    "Loan fully repaid - delinquency resolved");
            resolved.setOverdueAmount(BigDecimal.ZERO);
            return resolved;
        }

        DelinquencyResponseDTO result = updateBucketMovement(loanAccountId, dpd);
        result.setOverdueAmount(overdueAmount);
        return result;
    }

    // True iff this customer has at least one OTHER loan (not the trigger
    // loan) in NPA. Used so a brand-new loan created after a customer
    // already had an NPA exposure is contagion-flipped to NPA on the very
    // next sync, not left dangling as ACTIVE forever.
    //
    // Best-effort: a Feign failure logs and returns false. The downstream
    // cost is the loan reads as ACTIVE for one more cycle, which is the
    // same as a transient outage.
    private boolean customerHasAnyOtherNpaLoan(Long thisLoanId, LoanAccountInfo info) {
        if (info == null || info.getApplicationId() == null) return false;
        try {
            ResponseEntity<Long> custResp = loanApplicationClient
                    .getCustomerId(info.getApplicationId());
            Long customerId = custResp != null ? custResp.getBody() : null;
            if (customerId == null) return false;
            List<LoanAccountInfo> siblings =
                    loanAccountClient.getLoansByCustomerInternal(customerId);
            if (siblings == null) return false;
            return siblings.stream().anyMatch(s ->
                    s != null
                    && s.getLoanAccountId() != null
                    && !s.getLoanAccountId().equals(thisLoanId)
                    && "NPA".equalsIgnoreCase(s.getStatus()));
        } catch (Exception e) {
            log.warn("Could not check sibling NPA for loanAccountId={}: {}",
                    thisLoanId, e.getMessage());
            return false;
        }
    }

    // ── Internal bucket logic ────────────────────────────────────────────────
    //
    // Honors the bank's golden rule:
    //   • DPD = 0 with no upstream NPA → loan is current. NO DelinquencyRecord
    //     is created. If one existed (loan was previously delinquent and just
    //     caught up), it's flipped to RESOLVED so the row drops off the
    //     Collections dashboard.
    //   • 1..30 DPD → 0-30 bucket, ACTIVE
    //   • 31..60 DPD → 31-60 bucket, ACTIVE
    //   • 61..90 DPD → 61-90 bucket, ACTIVE
    //   • 90+ DPD → 90+ bucket, NPA. LoanAccount itself flips to NPA via
    //     Feign, and every other ACTIVE loan held by the same customer also
    //     flips to NPA (Phase 3 cross-loan contagion).
    //
    // Critical: if the upstream LoanAccount is ALREADY NPA (typically because
    // a sibling loan dragged it in via cross-loan contagion), we PRESERVE
    // NPA on the DelinquencyRecord even when this loan's OWN DPD is 0.
    // Without this, syncAll iterating customer loans would race
    // propagateNpaAcrossCustomerLoans and silently overwrite the contagion
    // state with "loan is current" - exactly the bug that made LN-6 show
    // ACTIVE on Collections while showing NPA on Loan Accounts. We never
    // demote out of NPA based on DPD alone; clearing NPA requires explicit
    // resolveDelinquency or the auto-resolve when the loan is fully repaid.
    public DelinquencyResponseDTO updateBucketMovement(Long loanId, Integer dpd) {
        // Find out if the LoanAccount upstream is already NPA. This is the
        // contagion signal - if it is, we mirror it regardless of this
        // loan's own DPD. Best-effort: a Feign failure falls through to
        // pure-DPD bucketing rather than aborting.
        LoanAccountInfo loanInfo = null;
        try {
            loanInfo = loanAccountClient.getLoanAccountInternal(loanId);
        } catch (Exception e) {
            log.warn("Could not fetch loan info for {} during bucket update: {}",
                    loanId, e.getMessage());
        }
        boolean upstreamNpa = loanInfo != null
                && "NPA".equalsIgnoreCase(loanInfo.getStatus());

        // Cross-loan contagion (forward direction): if this loan itself isn't
        // NPA yet but any SIBLING loan held by the same customer is, treat
        // this loan as contagion-NPA. Catches loans that were created
        // AFTER the original NPA flip, which propagateNpaAcrossCustomerLoans
        // would have missed (it only walks siblings that exist at the moment
        // a flip happens).
        boolean siblingContagion =
                !upstreamNpa && customerHasAnyOtherNpaLoan(loanId, loanInfo);
        boolean effectiveNpa = upstreamNpa || siblingContagion;

        Optional<DelinquencyRecord> existingOpt =
                delinquencyRepository.findByLoanAccountId(loanId);

        // Golden rule, fast-path: loan is current AND NOT NPA in any form
        // (own status, or contagion from a sibling) AND we have no prior
        // delinquency record → don't pollute the dashboard.
        if (existingOpt.isEmpty()
                && (dpd == null || dpd == 0)
                && !effectiveNpa) {
            return toEnrichedResponse(newCleanRecord(loanId), "Loan is current");
        }

        DelinquencyRecord entity = existingOpt.orElseGet(() -> {
            DelinquencyRecord r = new DelinquencyRecord();
            r.setLoanAccountId(loanId);
            return r;
        });
        entity.setLoanAccountId(loanId);
        entity.setDaysPastDue(dpd);

        boolean flippedToNpa = false;
        int safeDpd = dpd == null ? 0 : dpd;

        if (effectiveNpa) {
            // Either this loan's loan_account.status is already NPA, OR a
            // sibling of this customer is NPA. Either way, lock to NPA.
            entity.setBucket("90+");
            entity.setStatus(Status.NPA);
            if (entity.getDaysPastDue() == null || entity.getDaysPastDue() < 91) {
                entity.setDaysPastDue(91);
            }
            // If we got here via sibling contagion (this loan's own
            // loan_account.status was still ACTIVE), flip loan_account to
            // NPA too so Operations / Customer screens stay consistent
            // with the delinquency record. Best-effort.
            if (siblingContagion) {
                try {
                    loanAccountClient.updateLoanStatus(loanId,
                            new LoanAccountStatusRequest("NPA"));
                    log.info("Loan account {} contagion-flipped to NPA "
                            + "(sibling of an existing NPA loan)", loanId);
                } catch (Exception e) {
                    log.error("Failed to contagion-flip loan account {} to NPA - {}",
                            loanId, e.getMessage());
                }
                // Also re-blacklist the customer to keep it in sync, in case
                // an earlier NPA cycle's BLACKLIST call failed.
                try {
                    if (loanInfo != null && loanInfo.getApplicationId() != null) {
                        ResponseEntity<Long> custResp = loanApplicationClient
                                .getCustomerId(loanInfo.getApplicationId());
                        Long customerId = custResp != null ? custResp.getBody() : null;
                        if (customerId != null) {
                            loanApplicationClient.setCustomerStatus(customerId, "BLACKLISTED");
                        }
                    }
                } catch (Exception e) {
                    log.warn("Failed to re-BLACKLIST customer for sibling-"
                            + "contagion NPA on loanAccountId={}: {}",
                            loanId, e.getMessage());
                }
            }
        } else if (safeDpd == 0) {
            // Previously delinquent, customer just caught up. Resolve so the
            // row drops off the Overdue Accounts dashboard.
            entity.setBucket("0-30");
            entity.setStatus(Status.RESOLVED);
            entity.setDaysPastDue(0);
        } else if (safeDpd <= 30) {
            entity.setBucket("0-30");
            entity.setStatus(Status.ACTIVE);
        } else if (safeDpd <= 60) {
            entity.setBucket("31-60");
            entity.setStatus(Status.ACTIVE);
        } else if (safeDpd <= 90) {
            entity.setBucket("61-90");
            entity.setStatus(Status.ACTIVE);
        } else {
            entity.setBucket("90+");
            // Only flip + propagate if we weren't already NPA - otherwise we
            // churn redundant status updates on every dashboard refresh.
            flippedToNpa = entity.getStatus() != Status.NPA;
            entity.setStatus(Status.NPA);

            try {
                loanAccountClient.updateLoanStatus(loanId,
                        new LoanAccountStatusRequest("NPA"));
                log.info("Loan account {} flipped to NPA - DPD={}", loanId, safeDpd);
            } catch (Exception e) {
                log.error("Failed to flip loan account {} to NPA - {}",
                        loanId, e.getMessage());
            }
        }

        DelinquencyRecord savedEntity = delinquencyRepository.save(entity);

        if (flippedToNpa) {
            propagateNpaAcrossCustomerLoans(loanId);
        }

        return toEnrichedResponse(savedEntity, "Bucket status updated successfully");
    }

    // Feeds the Collections dashboard. Two passes:
    //
    // Pass 1 - Reconcile upstream NPA into the delinquency table.
    //   For every LoanAccount upstream with status = NPA, make sure a
    //   matching DelinquencyRecord exists with status = NPA / bucket = 90+.
    //   This catches three scenarios that otherwise leak past the dashboard:
    //
    //     • Cross-loan contagion NPAs whose DelinquencyRecord was overwritten
    //       by an earlier (now fixed) sync race. The contagion would otherwise
    //       be invisible here, with no UI handle for the officer to recover
    //       it (they can't Refresh DPD on a row they can't see).
    //     • Manual NPA flips done directly on the loan_account table by ops
    //       (without going through the collections service).
    //     • Genuine contagion NPAs created since the last sync but where the
    //       sibling-loan record wasn't yet written.
    //
    //   RESOLVED records are left alone - that was an explicit operator or
    //   auto-resolve decision and we don't want to re-open a closed case.
    //
    // Pass 2 - Apply the golden rule.
    //   • RESOLVED                       → skipped
    //   • Fully-repaid schedule           → auto-flip to RESOLVED, skip
    //   • DPD == 0 AND status != NPA      → skipped (loan is current)
    //   • Everything else (DPD > 0 OR NPA) → shown
    // Reconcile customer.customerStatus against the loan portfolio:
    // every customer who has at least one NPA loan should be BLACKLISTED.
    // Called from getAllOverdue so the flag self-heals on every dashboard
    // load. Idempotent on the loan-app-mngmt side - re-BLACKLISTing an
    // already-blacklisted customer is a no-op there.
    //
    // Why this exists: BLACKLIST used to be set only inside the in-flight
    // NPA flip path (propagateNpaAcrossCustomerLoans / siblingContagion).
    // Loans that went NPA BEFORE that code path existed never triggered it
    // and stayed ACTIVE forever on the Customers screen. Reconciliation
    // closes that retroactive gap once and forever.
    private void reconcileCustomerBlacklistFromUpstream(List<LoanAccountInfo> upstream) {
        if (upstream == null || upstream.isEmpty()) return;
        java.util.Set<Long> customersToBlacklist = new java.util.HashSet<>();
        for (LoanAccountInfo info : upstream) {
            if (info == null || info.getApplicationId() == null) continue;
            if (!"NPA".equalsIgnoreCase(info.getStatus())) continue;
            try {
                ResponseEntity<Long> resp = loanApplicationClient
                        .getCustomerId(info.getApplicationId());
                Long custId = resp != null ? resp.getBody() : null;
                if (custId != null) customersToBlacklist.add(custId);
            } catch (Exception e) {
                log.warn("Could not fetch customerId for application {} "
                        + "during BLACKLIST reconcile: {}",
                        info.getApplicationId(), e.getMessage());
            }
        }
        for (Long custId : customersToBlacklist) {
            try {
                loanApplicationClient.setCustomerStatus(custId, "BLACKLISTED");
                log.info("Reconciled customer {} -> BLACKLISTED (has NPA "
                        + "loan exposure)", custId);
            } catch (Exception e) {
                log.warn("Failed to BLACKLIST customer {} during "
                        + "reconcile: {}", custId, e.getMessage());
            }
        }
    }

    public List<DelinquencyResponseDTO> getAllOverdue() {
        // ── Pass 0: Kill stale ACTIVE records that aren't actually overdue.
        // A DelinquencyRecord with DPD = 0 AND status = ACTIVE has no business
        // on this dashboard - it's left over from an earlier (buggy) sync.
        // Marking it RESOLVED here means the user gets a clean dashboard on
        // the very next page load, without having to manually clean MySQL or
        // wait for another sync-all cycle. NPA records are left alone (they
        // surface contagion). RESOLVED records were already an explicit
        // decision and we don't touch them.
        for (DelinquencyRecord d : delinquencyRepository.findAll()) {
            if (d.getStatus() == Status.RESOLVED) continue;
            if (d.getStatus() == Status.NPA) continue;
            int dpd = d.getDaysPastDue() == null ? 0 : d.getDaysPastDue();
            if (dpd > 0) continue;
            // Loan is current AND not NPA → mark RESOLVED so it disappears.
            d.setStatus(Status.RESOLVED);
            d.setBucket("0-30");
            d.setDaysPastDue(0);
            delinquencyRepository.save(d);
            log.info("Killed stale ACTIVE delinquency record for "
                    + "loanAccountId={} (DPD=0, not NPA) during dashboard load",
                    d.getLoanAccountId());
        }

        // ── Pass 1: Reconcile upstream NPA ────────────────────────────────
        List<LoanAccountInfo> upstreamSnapshot = null;
        try {
            List<LoanAccountInfo> upstream = loanAccountClient.getAllLoansInternal();
            upstreamSnapshot = upstream;
            if (upstream != null) {
                for (LoanAccountInfo info : upstream) {
                    if (info == null || info.getLoanAccountId() == null) continue;
                    if (!"NPA".equalsIgnoreCase(info.getStatus())) continue;

                    DelinquencyRecord existing = delinquencyRepository
                            .findByLoanAccountId(info.getLoanAccountId())
                            .orElse(null);

                    if (existing == null) {
                        // Upstream is NPA but we never wrote a delinquency
                        // record for it. Create one now so it shows.
                        DelinquencyRecord fresh = new DelinquencyRecord();
                        fresh.setLoanAccountId(info.getLoanAccountId());
                        fresh.setBucket("90+");
                        fresh.setStatus(Status.NPA);
                        fresh.setDaysPastDue(91);
                        delinquencyRepository.save(fresh);
                        log.info("Reconciled missing DelinquencyRecord for "
                                + "NPA loanAccountId={}", info.getLoanAccountId());
                    } else if (existing.getStatus() != Status.NPA
                            && existing.getStatus() != Status.RESOLVED) {
                        // Stale record (e.g. ACTIVE/0-30/0 left over from
                        // the race the previous commit fixed). Force it
                        // back to NPA so the dashboard reflects truth.
                        Status was = existing.getStatus();
                        existing.setBucket("90+");
                        existing.setStatus(Status.NPA);
                        if (existing.getDaysPastDue() == null
                                || existing.getDaysPastDue() < 91) {
                            existing.setDaysPastDue(91);
                        }
                        delinquencyRepository.save(existing);
                        log.info("Reconciled stale DelinquencyRecord for "
                                + "NPA loanAccountId={} (was {})",
                                info.getLoanAccountId(), was);
                    }
                    // status == NPA → already aligned, nothing to do.
                    // status == RESOLVED → operator/auto-resolve decision,
                    //   leave alone.
                }
            }
        } catch (Exception e) {
            log.warn("Could not reconcile upstream NPA during getAllOverdue: {}",
                    e.getMessage());
            // Fall through; we'll return whatever's in the table.
        }

        // ── Pass 1.5: Reconcile customer BLACKLIST from upstream NPA ──────
        // Any customer whose loan portfolio contains at least one NPA must be
        // BLACKLISTED in loan-app-mngmt. This catches loans that went NPA
        // before the BLACKLIST propagation code existed - the upstream loan
        // status alone is now enough to drive the customer flag.
        reconcileCustomerBlacklistFromUpstream(upstreamSnapshot);

        // ── Pass 2: Filter and enrich ─────────────────────────────────────
        List<DelinquencyResponseDTO> out = new ArrayList<>();
        for (DelinquencyRecord d : delinquencyRepository.findAll()) {
            if (d.getStatus() == Status.RESOLVED) {
                continue;
            }
            // Best-effort auto-resolve check: pull the schedule; if every
            // installment is PAID, retire this record and skip it from the
            // result. Any Feign failure → fall through and apply the
            // golden-rule filter below so the dashboard stays usable.
            List<RepaymentScheduleResponse> schedule =
                    loadScheduleQuietly(d.getLoanAccountId());
            if (isFullyRepaid(schedule)) {
                d.setDaysPastDue(0);
                d.setBucket("0-30");
                d.setStatus(Status.RESOLVED);
                delinquencyRepository.save(d);
                log.info("Auto-resolved loanAccountId={} during dashboard "
                        + "refresh - all installments paid", d.getLoanAccountId());
                continue;
            }

            // Golden rule: show only loans that are actually overdue
            // (DPD > 0) or that are NPA (including contagion NPAs whose
            // own DPD may be 0). Everything else has no business on the
            // collections officer's dashboard.
            boolean hasOverdue = d.getDaysPastDue() != null
                    && d.getDaysPastDue() > 0;
            boolean isNpa = d.getStatus() == Status.NPA;
            if (!hasOverdue && !isNpa) {
                continue;
            }

            out.add(toEnrichedResponse(d, null));
        }
        return out;
    }

    // ── End-of-day sweep ─────────────────────────────────────────────────────
    //
    // Walks every loan account in the system. For each:
    //   - CLOSED loans are skipped (they don't generate delinquency).
    //   - Otherwise we run syncBucketFromSchedule, which recomputes DPD from
    //     the live schedule, updates / creates the DelinquencyRecord, flips
    //     the LoanAccount to NPA when DPD > 90, propagates NPA across the
    //     customer's other ACTIVE loans, and auto-resolves a fully repaid loan.
    //
    // This is the operation chained behind the Operations "Mark Overdue Sweep"
    // button so a single click takes the bank's books from "EMIs are stale"
    // to "delinquency dashboard and loan statuses reflect reality."
    //
    // Per-loan failures are swallowed so a transient Feign blip on one loan
    // doesn't abort the batch - the failures counter on the response lets
    // ops know to check the service log.
    public SyncAllResponse syncAll() {
        List<LoanAccountInfo> all;
        try {
            all = loanAccountClient.getAllLoansInternal();
        } catch (Exception e) {
            log.error("Sync-all aborted: could not list loan accounts - {}",
                    e.getMessage());
            throw new ResourceNotFoundException(
                    "Could not list loan accounts to sync.");
        }
        if (all == null) all = List.of();

        int scanned = 0;
        int skipped = 0;
        int updated = 0;
        int newNpa = 0;
        int autoResolved = 0;
        int failures = 0;

        for (LoanAccountInfo info : all) {
            if (info == null || info.getLoanAccountId() == null) {
                skipped++;
                continue;
            }
            // CLOSED loans aren't candidates for delinquency tracking.
            // NPA loans are still scanned so siblings that just turned NPA
            // get reconciled (e.g. if propagation failed earlier).
            if ("CLOSED".equalsIgnoreCase(info.getStatus())) {
                skipped++;
                continue;
            }

            scanned++;
            // Snapshot the pre-sync state so we can tell what changed.
            DelinquencyRecord before = delinquencyRepository
                    .findByLoanAccountId(info.getLoanAccountId())
                    .orElse(null);
            Status beforeStatus = before != null ? before.getStatus() : null;

            try {
                DelinquencyResponseDTO after =
                        syncBucketFromSchedule(info.getLoanAccountId());
                updated++;
                if (after.getAccountStatus() == Status.NPA
                        && beforeStatus != Status.NPA) {
                    newNpa++;
                }
                if (after.getAccountStatus() == Status.RESOLVED
                        && beforeStatus != Status.RESOLVED) {
                    autoResolved++;
                }
            } catch (Exception e) {
                failures++;
                log.warn("Sync-all: failed for loanAccountId={} - {}",
                        info.getLoanAccountId(), e.getMessage());
            }
        }

        log.info("Sync-all complete: scanned={} skipped={} updated={} "
                + "newNpa={} autoResolved={} failures={}",
                scanned, skipped, updated, newNpa, autoResolved, failures);

        return new SyncAllResponse(
                scanned, skipped, updated, newNpa, autoResolved, failures);
    }

    // ── Caller-identity helpers ──────────────────────────────────────────────
    //
    // The GatewayHeaderFilter stuffs the authenticated user's id, role, and
    // username onto the inbound HttpServletRequest as attributes. We read
    // them here so every CollectionAction we persist carries provenance.
    // Nullable on purpose - service-to-service Feign calls without a user
    // context (none right now) would otherwise NPE.
    private Long currentUserId() {
        HttpServletRequest req = currentRequest();
        if (req == null) return null;
        Object v = req.getAttribute("userId");
        return v instanceof Long ? (Long) v : null;
    }

    private String currentUsername() {
        HttpServletRequest req = currentRequest();
        if (req == null) return null;
        Object v = req.getAttribute("username");
        return v instanceof String ? (String) v : null;
    }

    private String currentRole() {
        HttpServletRequest req = currentRequest();
        if (req == null) return null;
        Object v = req.getAttribute("role");
        return v instanceof String ? (String) v : null;
    }

    private HttpServletRequest currentRequest() {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attrs == null ? null : attrs.getRequest();
    }

    public String saveAction(CollectionActionRequest request) {
        CollectionAction action = new CollectionAction();
        action.setLoanAccountId(request.getLoanAccountId());
        action.setActionType(request.getActionType());
        action.setNotes(request.getNotes());
        action.setActionDate(LocalDateTime.now());
        // Stamp the action with the officer's identity so per-collector
        // isolation in getHistory / getMyActions actually has something to
        // filter on.
        action.setCreatedByUserId(currentUserId());
        action.setCreatedByUsername(currentUsername());
        collectionActionRepository.save(action);
        return "Collection Action '" + request.getActionType()
                + "' logged for Loan ID: " + request.getLoanAccountId();
    }

    // ── Phase 2: Custom notification from collections officer ────────────────
    //
    // The collections officer writes a free-form message to an overdue
    // customer. We resolve the customer's userId by hopping:
    //
    //   loanAccountId -> applicationId (loan-account-and-disburse-service)
    //                 -> customerUserId (loan-app-mngmt-service)
    //
    // then POST it to notification-service. We also record a CollectionAction
    // of type EMAIL so it shows up in the audit trail for that loan and
    // counts as evidence of contact for regulators.
    //
    // We refuse to notify a delinquency that's already RESOLVED, because
    // there's no reason to chase a customer who's caught up.
    public DelinquencyResponseDTO notifyCustomer(Long loanAccountId,
                                                 NotifyCustomerRequest req) {
        DelinquencyRecord record = delinquencyRepository
                .findByLoanAccountId(loanAccountId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No delinquency record for loan account: " + loanAccountId));

        if (record.getStatus() == Status.RESOLVED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Loan " + loanAccountId + " is already resolved; "
                            + "no notification needed.");
        }

        // Step 1: applicationId from loan-account
        LoanAccountInfo loanInfo;
        try {
            loanInfo = loanAccountClient.getLoanAccountInternal(loanAccountId);
        } catch (Exception e) {
            log.error("Failed to fetch loan account {} for notification - {}",
                    loanAccountId, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not look up customer for this loan. Try again.");
        }
        if (loanInfo == null || loanInfo.getApplicationId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Loan account " + loanAccountId
                            + " has no linked application; cannot notify.");
        }

        // Step 2: customerUserId from loan-app-mngmt
        Long customerUserId;
        try {
            ResponseEntity<Long> resp = loanApplicationClient
                    .getCustomerUserId(loanInfo.getApplicationId());
            customerUserId = resp != null ? resp.getBody() : null;
        } catch (Exception e) {
            log.error("Failed to fetch customerUserId for applicationId={} - {}",
                    loanInfo.getApplicationId(), e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not resolve the customer to notify. Try again.");
        }
        if (customerUserId == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Customer record missing for application "
                            + loanInfo.getApplicationId());
        }

        // Step 3: POST to notification-service. The customer sees this in
        // their Notifications page. We deliberately don't include the loan
        // number here because the message body is the officer's own words;
        // they can reference the loan if needed.
        try {
            notificationClient.sendNotification(new NotificationRequest(
                    customerUserId,
                    loanInfo.getApplicationId(),
                    req.getMessage(),
                    "DELINQUENCY",
                    record.getStatus() == Status.NPA ? "NPA" : "OVERDUE"
            ));
            log.info("Delinquency notification sent for loanAccountId={} -> "
                    + "userId={} ({} chars)",
                    loanAccountId, customerUserId, req.getMessage().length());
        } catch (Exception e) {
            log.error("Failed to send delinquency notification for "
                    + "loanAccountId={} - {}", loanAccountId, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Notification service is not reachable right now.");
        }

        // Step 4: audit trail. Log the message body as a CollectionAction of
        // type EMAIL so it appears in /history/{loanId} for the loan AND in
        // /my-actions for this officer. Stamping createdByUserId is what
        // makes the per-collector Action Log isolation work - without it,
        // every officer would see every other officer's notify-customer
        // notes. The verbatim message body is preserved in `notes`.
        CollectionAction audit = new CollectionAction();
        audit.setLoanAccountId(loanAccountId);
        audit.setActionType(ActionType.EMAIL);
        audit.setNotes(req.getMessage());
        audit.setActionDate(LocalDateTime.now());
        audit.setCreatedByUserId(currentUserId());
        audit.setCreatedByUsername(currentUsername());
        collectionActionRepository.save(audit);

        return toEnrichedResponse(record, "Notification sent to customer");
    }

    // ── Phase 3: cross-loan NPA propagation ──────────────────────────────────
    //
    // Triggered after a loan flips to NPA. Walk:
    //   trigger loan -> applicationId -> customerId -> all loans of customer
    // and flip every ACTIVE loan to NPA. Already-NPA and CLOSED loans are
    // skipped. Each failure is logged but does not abort the propagation -
    // we'd rather catch as many loans as we can than fail the whole batch.
    private void propagateNpaAcrossCustomerLoans(Long triggerLoanId) {
        try {
            LoanAccountInfo trigger = loanAccountClient.getLoanAccountInternal(triggerLoanId);
            if (trigger == null || trigger.getApplicationId() == null) {
                log.warn("Cannot propagate NPA for loanAccountId={} - no applicationId",
                        triggerLoanId);
                return;
            }
            ResponseEntity<Long> custResp = loanApplicationClient
                    .getCustomerId(trigger.getApplicationId());
            Long customerId = custResp != null ? custResp.getBody() : null;
            if (customerId == null) {
                log.warn("Cannot propagate NPA for loanAccountId={} - no customerId "
                        + "on application {}", triggerLoanId, trigger.getApplicationId());
                return;
            }

            List<LoanAccountInfo> siblings =
                    loanAccountClient.getLoansByCustomerInternal(customerId);
            if (siblings == null || siblings.isEmpty()) {
                return;
            }

            int flipped = 0;
            for (LoanAccountInfo sibling : siblings) {
                if (sibling == null || sibling.getLoanAccountId() == null) continue;
                if (sibling.getLoanAccountId().equals(triggerLoanId)) continue;
                if (!"ACTIVE".equalsIgnoreCase(sibling.getStatus())) {
                    // CLOSED loans stay CLOSED; already-NPA stays NPA. We only
                    // contaminate live exposure.
                    continue;
                }
                try {
                    loanAccountClient.updateLoanStatus(
                            sibling.getLoanAccountId(),
                            new LoanAccountStatusRequest("NPA"));
                    // Mirror the delinquency record so the Collections
                    // dashboard reflects the contagion even before the next
                    // sync-status cycle runs for that loan.
                    DelinquencyRecord contagion = delinquencyRepository
                            .findByLoanAccountId(sibling.getLoanAccountId())
                            .orElse(new DelinquencyRecord());
                    contagion.setLoanAccountId(sibling.getLoanAccountId());
                    contagion.setBucket("90+");
                    contagion.setStatus(Status.NPA);
                    if (contagion.getDaysPastDue() == null
                            || contagion.getDaysPastDue() < 91) {
                        contagion.setDaysPastDue(91);
                    }
                    delinquencyRepository.save(contagion);
                    flipped++;
                } catch (Exception e) {
                    log.error("Cross-loan NPA: failed to flip sibling "
                            + "loanAccountId={} - {}",
                            sibling.getLoanAccountId(), e.getMessage());
                }
            }
            if (flipped > 0) {
                log.info("Cross-loan NPA propagation: trigger loanAccountId={}, "
                        + "customerId={}, additional loans flipped={}",
                        triggerLoanId, customerId, flipped);
            }

            // BLACKLIST the customer themselves. Once any of their loans is
            // NPA, the bank should not create new loan accounts for them
            // (loan-account-and-disburse-service's createLoanAccount checks
            // this) and the customer should not be able to draft new
            // applications (loan-app-mngmt-service's createApplication has
            // had this guard for a while; it was just never triggered
            // because nothing flipped the status).
            //
            // Idempotent: re-blacklisting an already-blacklisted customer
            // is a no-op on the loan-app-mngmt side. Failures here log a
            // warning and don't abort the cascade - the loan-level NPA
            // flips above are the more important part.
            try {
                loanApplicationClient.setCustomerStatus(customerId, "BLACKLISTED");
                log.info("Customer {} BLACKLISTED (triggered by NPA on loan {})",
                        customerId, triggerLoanId);
            } catch (Exception e) {
                log.warn("Failed to BLACKLIST customerId={} after NPA on "
                        + "loanAccountId={} - {}",
                        customerId, triggerLoanId, e.getMessage());
            }
        } catch (Exception e) {
            log.error("Cross-loan NPA propagation failed for trigger loanAccountId={} - {}",
                    triggerLoanId, e.getMessage());
        }
    }

    // ── Enrichment helpers ────────────────────────────────────────────────────
    private String fetchCustomerName(Long loanAccountId) {
        try {
            LoanAccountInfo info = loanAccountClient.getLoanAccountInternal(loanAccountId);
            return info != null ? info.getCustomerName() : null;
        } catch (Exception e) {
            log.warn("Could not fetch customerName for loanAccountId={}: {}",
                    loanAccountId, e.getMessage());
            return null;
        }
    }

    private BigDecimal fetchOverdueAmount(Long loanAccountId) {
        return fetchOverdueAmountFromSchedule(loadScheduleQuietly(loanAccountId));
    }

    private List<RepaymentScheduleResponse> loadScheduleQuietly(Long loanAccountId) {
        try {
            return loanServicingClient.getSchedule(loanAccountId);
        } catch (Exception e) {
            log.warn("Could not fetch schedule for loanAccountId={}: {}",
                    loanAccountId, e.getMessage());
            return List.of();
        }
    }

    private BigDecimal fetchOverdueAmountFromSchedule(List<RepaymentScheduleResponse> schedule) {
        if (schedule == null || schedule.isEmpty()) return BigDecimal.ZERO;
        return schedule.stream()
                .filter(s -> "OVERDUE".equals(s.getStatus())
                        || ("DUE".equals(s.getStatus())
                                && s.getDueDate() != null
                                && s.getDueDate().isBefore(LocalDate.now())))
                .map(RepaymentScheduleResponse::getTotalDue)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // A schedule counts as fully repaid only when it has at least one row
    // (so we don't auto-resolve a brand-new loan with no schedule yet) and
    // every row is PAID. Anything DUE or OVERDUE means the customer still
    // owes something and we should keep them on the dashboard.
    private boolean isFullyRepaid(List<RepaymentScheduleResponse> schedule) {
        if (schedule == null || schedule.isEmpty()) return false;
        return schedule.stream().allMatch(s -> "PAID".equals(s.getStatus()));
    }

    private DelinquencyRecord newCleanRecord(Long loanAccountId) {
        DelinquencyRecord r = new DelinquencyRecord();
        r.setLoanAccountId(loanAccountId);
        r.setDaysPastDue(0);
        r.setBucket("0-30");
        r.setStatus(Status.RESOLVED);
        return r;
    }

    private DelinquencyResponseDTO toEnrichedResponse(DelinquencyRecord d, String message) {
        return DelinquencyResponseDTO.builder()
                .loanId(d.getLoanAccountId())
                .dpd(d.getDaysPastDue())
                .currentBucket(d.getBucket())
                .accountStatus(d.getStatus())
                .message(message)
                .customerName(fetchCustomerName(d.getLoanAccountId()))
                .overdueAmount(fetchOverdueAmount(d.getLoanAccountId()))
                .build();
    }

    public List<CollectionAction> getHistory(Long loanId) {
        // ADMIN sees every officer's notes for the loan. COLLECTIONS sees
        // only their own. Anyone else (shouldn't reach here under
        // SecurityConfig) also gets only their own.
        boolean isAdmin = "ADMIN".equalsIgnoreCase(currentRole());
        Long userId = currentUserId();

        List<CollectionAction> history = isAdmin || userId == null
                ? collectionActionRepository.findByLoanAccountId(loanId)
                : collectionActionRepository
                        .findByLoanAccountIdAndCreatedByUserId(loanId, userId);

        if (history.isEmpty()) {
            // We deliberately do NOT throw here anymore. Returning an empty
            // list is the right answer for "this officer hasn't touched the
            // loan yet" - throwing 404 made the frontend show an error
            // toast when the dashboard just needed to render an empty table.
            return List.of();
        }
        return history;
    }

    // Every action this officer has recorded, across every loan they've
    // touched, newest first. ADMIN gets the bank-wide view. Powers the
    // Collections Action Log page's default landing state.
    public List<CollectionAction> getMyActions() {
        boolean isAdmin = "ADMIN".equalsIgnoreCase(currentRole());
        if (isAdmin) {
            return collectionActionRepository.findAllByOrderByActionDateDesc();
        }
        Long userId = currentUserId();
        if (userId == null) return List.of();
        return collectionActionRepository
                .findByCreatedByUserIdOrderByActionDateDesc(userId);
    }

    public DelinquencyResponseDTO resolveDelinquency(Long loanAccountId) {
        DelinquencyRecord entity = delinquencyRepository
                .findByLoanAccountId(loanAccountId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No delinquency record found for loan account: "
                                + loanAccountId));
        entity.setDaysPastDue(0);
        entity.setBucket("0-30");
        entity.setStatus(Status.RESOLVED);
        DelinquencyRecord saved = delinquencyRepository.save(entity);
        log.info("Delinquency resolved for loanAccountId={}", loanAccountId);
        return toEnrichedResponse(saved, "Delinquency resolved - loan account current");
    }
}
