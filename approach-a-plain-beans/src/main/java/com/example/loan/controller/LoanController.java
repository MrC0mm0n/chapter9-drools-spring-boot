package com.example.loan.controller;

import com.example.loan.model.LoanApplication;
import com.example.loan.model.LoanDecision;
import com.example.loan.model.RiskScoreRequest;
import com.example.loan.model.RiskScoreResponse;
import com.example.loan.service.LoanDecisionService;
import com.example.loan.service.RiskScoringService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/loans")
public class LoanController {

    private final LoanDecisionService service;
    private final RiskScoringService riskScoringService;

    public LoanController(LoanDecisionService service, RiskScoringService riskScoringService) {
        this.service = service;
        this.riskScoringService = riskScoringService;
    }

    @PostMapping("/decisions")
    public LoanDecision decide(@Valid @RequestBody LoanApplication app) {
        return service.decide(app);
    }

    @PostMapping("/risk-score")
    public RiskScoreResponse riskScore(@Valid @RequestBody RiskScoreRequest request) {
        return riskScoringService.score(request);
    }
}
