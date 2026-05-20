package Delinquency_Collections_NPAModule.repository;

import Delinquency_Collections_NPAModule.entity.CollectionAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CollectionActionRepository extends JpaRepository<CollectionAction, Long> {
    List<CollectionAction> findByLoanAccountId(Long loanAccountId);

    // Per-collector scoping: officer sees only their own notes for the loan.
    List<CollectionAction> findByLoanAccountIdAndCreatedByUserId(
            Long loanAccountId, Long createdByUserId);

    // Full action history for a single officer across every loan they've
    // touched - powers the default view of the Action Log page.
    List<CollectionAction> findByCreatedByUserIdOrderByActionDateDesc(
            Long createdByUserId);

    // ADMIN-only: every action ever recorded, newest first.
    List<CollectionAction> findAllByOrderByActionDateDesc();
}
