package com.example.loanunit.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Chapter 9, page 34: keep limits in application.yml rather than in DRL,
 * then pass them into the unit's plain fields per request.
 */
@ConfigurationProperties(prefix = "loan.rules")
public record LoanProperties(int maxAmount, int minCreditScore) {
}
