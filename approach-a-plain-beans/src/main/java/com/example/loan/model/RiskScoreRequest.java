package com.example.loan.model;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record RiskScoreRequest(
        @Min(0) @Max(1000) int creditScore,
        @DecimalMin("0.0") @DecimalMax("1.0") double debtToIncome) {
}
