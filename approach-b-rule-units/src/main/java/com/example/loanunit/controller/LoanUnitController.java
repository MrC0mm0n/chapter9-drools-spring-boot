package com.example.loanunit.controller;

import java.util.List;

import com.example.loanunit.config.LoanProperties;
import com.example.loanunit.model.LoanApplication;
import com.example.loanunit.service.LoanUnitService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/loan-unit")
public class LoanUnitController {

    private final LoanUnitService service;
    private final LoanProperties props;

    public LoanUnitController(LoanUnitService service, LoanProperties props) {
        this.service = service;
        this.props = props;
    }

    /** Book's approach: returns only approved applications from the FindApproved query. */
    @PostMapping("/approve")
    public List<LoanApplication> approve(@RequestBody List<@Valid LoanApplication> apps) {
        return service.approve(apps);
    }

    /** Runs the unit and returns every application with its decision reason. */
    @PostMapping("/evaluate")
    public List<LoanApplication> evaluate(@RequestBody List<@Valid LoanApplication> apps) {
        return service.evaluate(apps);
    }

    @GetMapping("/config")
    public LoanProperties config() {
        return props;
    }
}
