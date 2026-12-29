package com.example.loanunit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Proves that application.yml configuration is passed into LoanUnit's plain fields
 * (unit.setMaxAmount(props.maxAmount())) on each request (Chapter 9, page 34).
 */
@SpringBootTest(properties = "loan.rules.max-amount=75000")
@AutoConfigureMockMvc
class LoanUnitConfigurationOverrideIT {

    @Autowired
    MockMvc mvc;

    @Test
    void applicationAboveDefaultLimitIsApprovedWhenPropertyRaised() throws Exception {
        mvc.perform(post("/api/loan-unit/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            [{"applicant": {"name": "Big", "age": 40, "creditScore": 780}, "amount": 60000}]
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].amount").value(60000))
                .andExpect(jsonPath("$[0].reason").value("Auto-approved"));
    }
}
