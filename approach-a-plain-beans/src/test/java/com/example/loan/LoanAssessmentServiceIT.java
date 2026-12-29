package com.example.loan;

import com.example.loan.model.Applicant;
import com.example.loan.model.LoanApplication;
import com.example.loan.model.LoanDecision;
import com.example.loan.persistence.LoanEntity;
import com.example.loan.persistence.LoanJpaRepository;
import com.example.loan.persistence.LoanAssessmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LoanAssessmentServiceIT {

    @Autowired
    LoanAssessmentService assessmentService;

    @Autowired
    LoanJpaRepository repo;

    @Autowired
    MockMvc mvc;

    @Test
    void mapsEntityToFactRunsRulesAndWritesResultsBackExplicitly() {
        // Save in its own transaction so the assess() call later loads a fresh entity graph.
        LoanEntity saved = assessmentService.create(
                new LoanApplication(new Applicant("Nadia", 29, 760), 25000));

        LoanDecision decision = assessmentService.assess(saved.getId());

        assertTrue(decision.approved());
        assertEquals("Auto-approved", decision.reason());

        // Non-transactional read in this test method: fetch-join loads applicant without LazyInitializationException.
        LoanEntity reloaded = assessmentService.findWithApplicant(saved.getId());
        assertTrue(reloaded.isApproved());
        assertEquals("Auto-approved", reloaded.getDecisionReason());
        assertEquals(4.5, reloaded.getInterestRate());

        // Also proves plain findById + rules is not needed when fetch-join is used.
        assertTrue(repo.findById(saved.getId()).isPresent());
    }

    @Test
    void storedMinorIsRejectedAndPersistedAsRejected() {
        LoanEntity saved = assessmentService.create(
                new LoanApplication(new Applicant("Tim", 17, 780), 5000));

        LoanDecision decision = assessmentService.assess(saved.getId());

        assertFalse(decision.approved());
        assertEquals("Applicant is a minor", decision.reason());

        LoanEntity reloaded = assessmentService.findWithApplicant(saved.getId());
        assertFalse(reloaded.isApproved());
        assertEquals("Applicant is a minor", reloaded.getDecisionReason());
    }

    @Test
    void fullRestLifecycleCreateAssessRead() throws Exception {
        String locationBody = mvc.perform(post("/api/stored-loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"applicant": {"name": "Omar", "age": 40, "creditScore": 820}, "amount": 95000}
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.approved").value(false))
                .andReturn().getResponse().getContentAsString();

        String id = locationBody.replaceAll(".*\"id\":(\\d+).*", "$1");

        mvc.perform(post("/api/stored-loans/" + id + "/assess"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approved").value(true))
                .andExpect(jsonPath("$.reason").value("Approved for premium credit"))
                .andExpect(jsonPath("$.interestRate").value(5.2))
                .andExpect(jsonPath("$.flags[0]").value("Amount exceeds 80000; flagged for treasury review"));

        mvc.perform(get("/api/stored-loans/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approved").value(true))
                .andExpect(jsonPath("$.decisionReason").value("Approved for premium credit"))
                .andExpect(jsonPath("$.applicantName").value("Omar"));
    }

    @Test
    void missingLoanReturns404() throws Exception {
        mvc.perform(post("/api/stored-loans/999999/assess"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource not found"));
    }
}
