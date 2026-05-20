package com.loan.appraisal_service.Controller;

import com.loan.appraisal_service.Service.ApprovalStageService;
import com.loan.appraisal_service.Service.CreditAppraisalService;
import com.loan.appraisal_service.dto.AppraisalResponse;
import com.loan.appraisal_service.dto.AppraisalTriggerRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/appraisal/internal")
public class AppraisalInternalController {

    private final CreditAppraisalService creditAppraisalService;
    private final ApprovalStageService approvalStageService;

    public AppraisalInternalController(CreditAppraisalService creditAppraisalService,
                                       ApprovalStageService approvalStageService) {
        this.creditAppraisalService = creditAppraisalService;
        this.approvalStageService = approvalStageService;
    }

    @PostMapping("/trigger")
    public ResponseEntity<AppraisalResponse> triggerAppraisal(
            @RequestBody AppraisalTriggerRequest request) {
        return ResponseEntity.ok(
                creditAppraisalService.triggerAppraisal(
                        request.getApplicationId(), request.getAnalystId()));
    }

    @GetMapping("/{applicationId}/approved")
    public ResponseEntity<Boolean> isApproved(@PathVariable Long applicationId) {
        return ResponseEntity.ok(
                approvalStageService.hasApprovedDecision(applicationId));
    }
}