package com.loan.appraisal_service.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

@Entity
@Table(name = "CreditAppraisal")
public class CreditAppraisal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "AppraisalID")
    private Long appraisalId;

    @NotNull(message = "ApplicationID is required")
    @Column(name = "ApplicationID", nullable = false)
    private Long applicationId;

    @NotNull(message = "AnalystID is required")
    @Column(name = "AnalystID", nullable = false)
    private Long analystId;

    @NotNull(message = "Score is required")
    @Min(value = 0, message = "Score must be at least 0")
    @Max(value = 1000, message = "Score must not exceed 1000")
    @Column(name = "Score", nullable = false)
    private Integer score;

    @Size(max = 500, message = "Remarks must not exceed 500 characters")
    @Column(name = "Remarks", length = 500)
    private String remarks;

    @Column(name = "AppraisedDate", nullable = false)
    private LocalDate appraisedDate;

    public CreditAppraisal() {}

    public CreditAppraisal(Long appraisalId, Long applicationId, Long analystId,
                            Integer score, String remarks, LocalDate appraisedDate) {
        this.appraisalId = appraisalId;
        this.applicationId = applicationId;
        this.analystId = analystId;
        this.score = score;
        this.remarks = remarks;
        this.appraisedDate = appraisedDate;
    }

    public Long getAppraisalId() { return appraisalId; }
    public void setAppraisalId(Long appraisalId) { this.appraisalId = appraisalId; }

    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }

    public Long getAnalystId() { return analystId; }
    public void setAnalystId(Long analystId) { this.analystId = analystId; }

    public Integer getScore() { return score; }
    public void setScore(Integer score) { this.score = score; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public LocalDate getAppraisedDate() { return appraisedDate; }
    public void setAppraisedDate(LocalDate appraisedDate) { this.appraisedDate = appraisedDate; }
}
