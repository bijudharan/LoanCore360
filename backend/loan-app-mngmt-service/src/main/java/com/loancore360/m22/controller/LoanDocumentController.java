package com.loancore360.m22.controller;

import com.loancore360.m22.constant.DocumentType;
import com.loancore360.m22.dto.request.DocumentVerificationRequest;
import com.loancore360.m22.dto.response.ApiResponse;
import com.loancore360.m22.dto.response.LoanDocumentResponse;
import com.loancore360.m22.service.LoanDocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Loan Document Management", description = "APIs for uploading, verifying, downloading and managing loan application documents")
public class LoanDocumentController {

    private final LoanDocumentService documentService;

    // ─── APPLICATION-SCOPED ENDPOINTS (/api/v1/applications/{appId}/documents) ─

    @PostMapping("/api/v1/applications/{applicationId}/documents")
    @Operation(summary = "Upload a document for a loan application", description = "Multipart upload. Specify documentType as a query parameter.")
    public ResponseEntity<ApiResponse<LoanDocumentResponse>> uploadDocument(
            @PathVariable Long applicationId,
            @Parameter(description = "Document category") @RequestParam DocumentType documentType,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Document uploaded successfully",
                        documentService.uploadDocument(applicationId, documentType, file)));
    }

    @GetMapping("/api/v1/applications/{applicationId}/documents")
    @Operation(summary = "Get all documents for an application")
    public ResponseEntity<ApiResponse<List<LoanDocumentResponse>>> getDocumentsByApplication(
            @PathVariable Long applicationId) {
        return ResponseEntity.ok(ApiResponse.ok(documentService.getDocumentsByApplication(applicationId)));
    }

    @GetMapping("/api/v1/applications/{applicationId}/documents/{documentId}")
    @Operation(summary = "Get metadata for a specific document")
    public ResponseEntity<ApiResponse<LoanDocumentResponse>> getDocumentById(
            @PathVariable Long applicationId,
            @PathVariable Long documentId) {
        return ResponseEntity.ok(ApiResponse.ok(documentService.getDocumentById(applicationId, documentId)));
    }

    @GetMapping("/api/v1/applications/{applicationId}/documents/{documentId}/download")
    @Operation(summary = "Download a document file", description = "Returns the raw file as an attachment.")
    public ResponseEntity<Resource> downloadDocument(
            @PathVariable Long applicationId,
            @PathVariable Long documentId) {
        Resource resource = documentService.downloadDocument(applicationId, documentId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }

    @PatchMapping("/api/v1/applications/{applicationId}/documents/{documentId}/verify")
    @Operation(summary = "Verify or reject a document", description = "Sets verification status: VERIFIED or REJECTED with optional remarks.")
    public ResponseEntity<ApiResponse<LoanDocumentResponse>> verifyDocument(
            @PathVariable Long applicationId,
            @PathVariable Long documentId,
            @Valid @RequestBody DocumentVerificationRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Document verification status updated",
                documentService.verifyDocument(applicationId, documentId, request)));
    }

    @DeleteMapping("/api/v1/applications/{applicationId}/documents/{documentId}")
    @Operation(summary = "Delete a document", description = "Removes the document record and the physical file.")
    public ResponseEntity<ApiResponse<Void>> deleteDocument(
            @PathVariable Long applicationId,
            @PathVariable Long documentId) {
        documentService.deleteDocument(applicationId, documentId);
        return ResponseEntity.ok(ApiResponse.ok("Document deleted successfully", null));
    }

    @GetMapping("/api/v1/applications/{applicationId}/documents/type/{documentType}")
    @Operation(summary = "Get documents by type for an application")
    public ResponseEntity<ApiResponse<List<LoanDocumentResponse>>> getDocumentsByType(
            @PathVariable Long applicationId,
            @PathVariable DocumentType documentType) {
        return ResponseEntity.ok(ApiResponse.ok(documentService.getDocumentsByType(applicationId, documentType)));
    }

    @GetMapping("/api/v1/applications/{applicationId}/documents/pending-verification")
    @Operation(summary = "Get documents pending verification for an application")
    public ResponseEntity<ApiResponse<List<LoanDocumentResponse>>> getPendingDocuments(
            @PathVariable Long applicationId) {
        return ResponseEntity.ok(ApiResponse.ok(documentService.getPendingDocuments(applicationId)));
    }

    // ─── GLOBAL DOCUMENT ENDPOINTS (/api/v1/documents) ────────────────────────

    @GetMapping("/api/v1/documents")
    @Operation(summary = "[Admin] Get all documents across all applications")
    public ResponseEntity<ApiResponse<List<LoanDocumentResponse>>> getAllDocuments() {
        return ResponseEntity.ok(ApiResponse.ok(documentService.getAllDocuments()));
    }

    @GetMapping("/api/v1/documents/pending")
    @Operation(summary = "[Admin] Get all pending documents across all applications")
    public ResponseEntity<ApiResponse<List<LoanDocumentResponse>>> getAllPendingDocuments() {
        return ResponseEntity.ok(ApiResponse.ok(documentService.getAllPendingDocuments()));
    }
}
