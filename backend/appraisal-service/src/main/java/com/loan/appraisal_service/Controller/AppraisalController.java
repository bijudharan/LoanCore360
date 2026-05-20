package com.loan.appraisal_service.Controller;

import com.loan.appraisal_service.Service.CreditAppraisalService;
import com.loan.appraisal_service.dto.AppraisalResponse;
import com.loan.appraisal_service.entity.CreditAppraisal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/appraisal")
public class AppraisalController {

    private final CreditAppraisalService creditAppraisalService;

    public AppraisalController(CreditAppraisalService creditAppraisalService) {
        this.creditAppraisalService = creditAppraisalService;
    }

    @PostMapping("/submit")
    public ResponseEntity<AppraisalResponse> submitAppraisal(@Valid @RequestBody CreditAppraisal appraisal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(creditAppraisalService.submitAppraisal(appraisal));
    }

    @GetMapping("/{applicationId}")
    public ResponseEntity<AppraisalResponse> getAppraisal(@PathVariable Long applicationId) {
        return ResponseEntity.ok(creditAppraisalService.getAppraisalByApplicationId(applicationId));
    }
}
