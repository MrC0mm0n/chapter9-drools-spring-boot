package com.example.loan.model;

import java.util.List;

public record LoanDecision(boolean approved, String reason, double interestRate, List<String> flags) {

    /** Two-argument convenience constructor matching Chapter 9's LoanDecision(app.isApproved(), app.getReason()). */
    public LoanDecision(boolean approved, String reason) {
        this(approved, reason, 0.0, List.of());
    }

    public LoanDecision {
        flags = flags == null ? List.of() : List.copyOf(flags);
    }
}
