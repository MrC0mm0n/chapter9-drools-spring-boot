package com.example.loanunit.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class LoanApplication {

    @NotNull
    @Valid
    private Applicant applicant;

    @Positive
    private double amount;

    private boolean approved;
    private String reason;

    public LoanApplication() {
    }

    public LoanApplication(Applicant applicant, double amount) {
        this.applicant = applicant;
        this.amount = amount;
    }

    public Applicant getApplicant() {
        return applicant;
    }

    public void setApplicant(Applicant applicant) {
        this.applicant = applicant;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public boolean isApproved() {
        return approved;
    }

    public void setApproved(boolean approved) {
        this.approved = approved;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    /** Fresh copy so rule-unit store updates never mutate caller-owned objects across invocations. */
    public LoanApplication copy() {
        return new LoanApplication(applicant == null ? null : applicant.copy(), amount);
    }
}
