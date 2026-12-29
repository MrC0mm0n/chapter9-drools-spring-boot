package com.example.loan.persistence;

import com.example.loan.model.LoanApplication;
import com.example.loan.model.LoanDecision;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Demonstrates JPA persistence with the "Database entities as facts" pattern from Chapter 9.
 * Responses are plain DTOs (never Hibernate entities/proxies).
 */
@RestController
@RequestMapping("/api/stored-loans")
public class StoredLoanController {

    private final LoanAssessmentService service;

    public StoredLoanController(LoanAssessmentService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LoanView create(@Valid @RequestBody LoanApplication request) {
        LoanEntity saved = service.create(request);
        return LoanView.from(saved);
    }

    @GetMapping("/{id}")
    public LoanView get(@PathVariable Long id) {
        return LoanView.from(service.findWithApplicant(id));
    }

    @PostMapping("/{id}/assess")
    public LoanDecision assess(@PathVariable Long id) {
        return service.assess(id);
    }

    public record LoanView(Long id, String applicantName, int age, int creditScore, double amount,
                           boolean approved, String decisionReason, double interestRate) {
        static LoanView from(LoanEntity e) {
            return new LoanView(e.getId(), e.getApplicant().getName(), e.getApplicant().getAge(),
                    e.getApplicant().getCreditScore(), e.getAmount(), e.isApproved(),
                    e.getDecisionReason(), e.getInterestRate());
        }
    }
}
