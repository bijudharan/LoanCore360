package com.loancore360.m22.repository;

import com.loancore360.m22.constant.DocumentType;
import com.loancore360.m22.constant.VerificationStatus;
import com.loancore360.m22.entity.LoanDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LoanDocumentRepository extends JpaRepository<LoanDocument, Long> {
    List<LoanDocument> findByLoanApplicationApplicationId(Long applicationId);
    List<LoanDocument> findByLoanApplicationApplicationIdAndDocumentType(Long applicationId, DocumentType documentType);
    List<LoanDocument> findByLoanApplicationApplicationIdAndVerificationStatus(Long applicationId, VerificationStatus status);
    List<LoanDocument> findByVerificationStatus(VerificationStatus status);
    Optional<LoanDocument> findByDocumentIdAndLoanApplicationApplicationId(Long documentId, Long applicationId);
    long countByLoanApplicationApplicationId(Long applicationId);
    boolean existsByLoanApplicationApplicationIdAndDocumentType(Long applicationId, DocumentType documentType);
}
