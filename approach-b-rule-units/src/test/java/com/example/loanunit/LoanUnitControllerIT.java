package com.example.loanunit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LoanUnitControllerIT {

    @Autowired
    MockMvc mvc;

    @Test
    void approveReturnsOnlyApprovedApplicationsFromBatch() throws Exception {
        mvc.perform(post("/api/loan-unit/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            [
                              {"applicant": {"name": "Ana", "age": 34, "creditScore": 740}, "amount": 20000},
                              {"applicant": {"name": "Sam", "age": 16, "creditScore": 800}, "amount": 1000},
                              {"applicant": {"name": "Big", "age": 40, "creditScore": 780}, "amount": 60000}
                            ]
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].applicant.name").value("Ana"))
                .andExpect(jsonPath("$[0].approved").value(true))
                .andExpect(jsonPath("$[0].reason").value("Auto-approved"));
    }

    @Test
    void evaluateReturnsReasonsForApprovedAndRejected() throws Exception {
        mvc.perform(post("/api/loan-unit/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            [
                              {"applicant": {"name": "Ana", "age": 34, "creditScore": 740}, "amount": 20000},
                              {"applicant": {"name": "Sam", "age": 16, "creditScore": 800}, "amount": 1000},
                              {"applicant": {"name": "Big", "age": 40, "creditScore": 780}, "amount": 60000}
                            ]
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[?(@.applicant.name == 'Ana')].approved",
                        org.hamcrest.Matchers.contains(true)))
                .andExpect(jsonPath("$[?(@.applicant.name == 'Sam')].reason",
                        org.hamcrest.Matchers.contains("Applicant is a minor")))
                .andExpect(jsonPath("$[?(@.applicant.name == 'Big')].reason",
                        org.hamcrest.Matchers.contains("Amount exceeds limit of 50000")));
    }

    @Test
    void exposesSpringConfigurationProperties() throws Exception {
        mvc.perform(get("/api/loan-unit/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxAmount").value(50000))
                .andExpect(jsonPath("$.minCreditScore").value(700));
    }
}
