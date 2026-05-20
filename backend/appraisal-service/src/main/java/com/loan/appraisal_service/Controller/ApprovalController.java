package com.loan.appraisal_service.Controller;

import com.loan.appraisal_service.Service.ApprovalStageService;
import com.loan.appraisal_service.dto.ApprovalResponse;
import com.loan.appraisal_service.entity.ApprovalStage;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/approval")
public class ApprovalController {

    private final ApprovalStageService approvalStageService;

    public ApprovalController(ApprovalStageService approvalStageService) {
        this.approvalStageService = approvalStageService;
    }

    @PostMapping("/decide")
    public ResponseEntity<ApprovalResponse> recordDecision(@Valid @RequestBody ApprovalStage stage) {
        return ResponseEntity.status(HttpStatus.CREATED).body(approvalStageService.recordDecision(stage));
    }

    @GetMapping("/{applicationId}")
    public ResponseEntity<List<ApprovalResponse>> getStages(@PathVariable Long applicationId) {
        return ResponseEntity.ok(approvalStageService.getStagesByApplicationId(applicationId));
    }
}
