package com.example.loan;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Level 2 test from Chapter 9: @SpringBootTest + MockMvc against the controller endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
class LoanControllerIT {

    @Autowired
    MockMvc mvc;

    @Test
    void approvesGoodCredit() throws Exception {
        mvc.perform(post("/api/loans/decisions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"applicant": {"name": "Ana", "age": 34, "creditScore": 740}, "amount": 20000}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approved").value(true));
    }

    @Test
    void rejectsMinorWithReason() throws Exception {
        mvc.perform(post("/api/loans/decisions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"applicant": {"name": "Sam", "age": 16, "creditScore": 800}, "amount": 1000}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approved").value(false))
                .andExpect(jsonPath("$.reason").value("Applicant is a minor"));
    }

    @Test
    void flagsLargeLoanAmount() throws Exception {
        mvc.perform(post("/api/loans/decisions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"applicant": {"name": "Max", "age": 45, "creditScore": 810}, "amount": 90000}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approved").value(true))
                .andExpect(jsonPath("$.flags", hasItem("Amount exceeds 80000; flagged for treasury review")));
    }

    @Test
    void invalidRequestReturns400ProblemDetail() throws Exception {
        mvc.perform(post("/api/loans/decisions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"applicant": {"name": "", "age": -1, "creditScore": 740}, "amount": -5}
                            """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Request validation failed"));
    }

    @Test
    void evaluatesDmnRiskCategoryOverHttp() throws Exception {
        mvc.perform(post("/api/loans/risk-score")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"creditScore": 810, "debtToIncome": 0.30}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskCategory").value("Low"));
    }

    @Test
    void dmnContextIsPerCallWhenRuntimeIsShared() throws Exception {
        // Same singleton DMNRuntime serves very different inputs back-to-back without leaking context.
        mvc.perform(post("/api/loans/risk-score")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditScore\": 620, \"debtToIncome\": 0.20}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskCategory").value("High"))
                .andExpect(jsonPath("$.riskCategory", notNullValue()));

        mvc.perform(post("/api/loans/risk-score")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditScore\": 760, \"debtToIncome\": 0.40}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskCategory").value("Medium"));
    }
}
