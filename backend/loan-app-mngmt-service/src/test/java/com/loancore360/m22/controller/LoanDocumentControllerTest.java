package com.loancore360.m22.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.loancore360.m22.constant.DocumentType;
import com.loancore360.m22.constant.VerificationStatus;
import com.loancore360.m22.dto.request.DocumentVerificationRequest;
import com.loancore360.m22.dto.response.LoanDocumentResponse;
import com.loancore360.m22.exception.GlobalExceptionHandler;
import com.loancore360.m22.exception.ResourceNotFoundException;
import com.loancore360.m22.service.LoanDocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(LoanDocumentController.class)
@Import(GlobalExceptionHandler.class)
@DisplayName("LoanDocumentController Integration Tests")
class LoanDocumentControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private LoanDocumentService documentService;
    @Autowired private ObjectMapper objectMapper;

    private LoanDocumentResponse sampleDocResponse;

    @BeforeEach
    void setUp() {
        sampleDocResponse = new LoanDocumentResponse(
                100L, 10L, "IDENTITY_PROOF",
                "uploads/documents/10/uuid.pdf", "aadhaar.pdf",
                "application/pdf", 102400L,
                LocalDateTime.now(), "PENDING", null, null
        );
    }

    // ─── POST /api/v1/applications/{id}/documents ──────────────────────────────

    @Test
    @DisplayName("POST upload should return 201 with document metadata")
    void upload_returns201() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "aadhaar.pdf", "application/pdf", "pdf-bytes".getBytes());
        when(documentService.uploadDocument(eq(10L), eq(DocumentType.IDENTITY_PROOF), any()))
                .thenReturn(sampleDocResponse);

        mockMvc.perform(multipart("/api/v1/applications/10/documents")
                        .file(file)
                        .param("documentType", "IDENTITY_PROOF"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.documentId").value(100))
                .andExpect(jsonPath("$.data.documentType").value("IDENTITY_PROOF"))
                .andExpect(jsonPath("$.data.verificationStatus").value("PENDING"));
    }

    // ─── GET /api/v1/applications/{id}/documents ──────────────────────────────

    @Test
    @DisplayName("GET documents for application should return 200 with list")
    void getDocumentsByApplication_returns200() throws Exception {
        when(documentService.getDocumentsByApplication(10L)).thenReturn(List.of(sampleDocResponse));

        mockMvc.perform(get("/api/v1/applications/10/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].documentId").value(100))
                .andExpect(jsonPath("$.data[0].originalFileName").value("aadhaar.pdf"));
    }

    // ─── GET /api/v1/applications/{appId}/documents/{docId} ──────────────────

    @Test
    @DisplayName("GET document by id should return 200")
    void getDocumentById_returns200() throws Exception {
        when(documentService.getDocumentById(10L, 100L)).thenReturn(sampleDocResponse);

        mockMvc.perform(get("/api/v1/applications/10/documents/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.documentId").value(100))
                .andExpect(jsonPath("$.data.applicationId").value(10));
    }

    @Test
    @DisplayName("GET document by id should return 404 when not found")
    void getDocumentById_notFound_returns404() throws Exception {
        when(documentService.getDocumentById(10L, 999L))
                .thenThrow(new ResourceNotFoundException("Document 999 not found for application 10"));

        mockMvc.perform(get("/api/v1/applications/10/documents/999"))
                .andExpect(status().isNotFound());
    }

    // ─── GET /api/v1/applications/{appId}/documents/{docId}/download ──────────

    @Test
    @DisplayName("GET download should return file as attachment")
    void download_returnsFile() throws Exception {
        Resource resource = new ByteArrayResource("pdf-content".getBytes()) {
            @Override public String getFilename() { return "aadhaar.pdf"; }
        };
        when(documentService.downloadDocument(10L, 100L)).thenReturn(resource);

        mockMvc.perform(get("/api/v1/applications/10/documents/100/download"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("aadhaar.pdf")));
    }

    // ─── PATCH /api/v1/applications/{appId}/documents/{docId}/verify ──────────

    @Test
    @DisplayName("PATCH verify should return 200 with updated status")
    void verify_returns200() throws Exception {
        DocumentVerificationRequest req = new DocumentVerificationRequest(
                VerificationStatus.VERIFIED, "Genuine documents");
        LoanDocumentResponse verified = new LoanDocumentResponse(
                100L, 10L, "IDENTITY_PROOF", "uploads/documents/10/uuid.pdf",
                "aadhaar.pdf", "application/pdf", 102400L,
                LocalDateTime.now(), "VERIFIED", "Genuine documents", LocalDateTime.now()
        );
        when(documentService.verifyDocument(eq(10L), eq(100L), any())).thenReturn(verified);

        mockMvc.perform(patch("/api/v1/applications/10/documents/100/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.data.verificationRemarks").value("Genuine documents"));
    }

    // ─── DELETE /api/v1/applications/{appId}/documents/{docId} ───────────────

    @Test
    @DisplayName("DELETE should return 200")
    void delete_returns200() throws Exception {
        doNothing().when(documentService).deleteDocument(10L, 100L);

        mockMvc.perform(delete("/api/v1/applications/10/documents/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Document deleted successfully"));
    }

    // ─── GET pending-verification ─────────────────────────────────────────────

    @Test
    @DisplayName("GET pending-verification should return pending docs")
    void getPendingDocs_returns200() throws Exception {
        when(documentService.getPendingDocuments(10L)).thenReturn(List.of(sampleDocResponse));

        mockMvc.perform(get("/api/v1/applications/10/documents/pending-verification"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].verificationStatus").value("PENDING"));
    }

    // ─── GET /api/v1/documents (admin) ────────────────────────────────────────

    @Test
    @DisplayName("GET /api/v1/documents should return all docs")
    void getAllDocs_returns200() throws Exception {
        when(documentService.getAllDocuments()).thenReturn(List.of(sampleDocResponse));

        mockMvc.perform(get("/api/v1/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("GET /api/v1/documents/pending should return all pending")
    void getAllPending_returns200() throws Exception {
        when(documentService.getAllPendingDocuments()).thenReturn(List.of(sampleDocResponse));

        mockMvc.perform(get("/api/v1/documents/pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].verificationStatus").value("PENDING"));
    }
}
