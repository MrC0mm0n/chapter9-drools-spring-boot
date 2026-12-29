package com.example.loan;

import com.example.loan.service.LoanDecisionService;
import com.example.loan.service.RiskScoringService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.loan.controller.ApiErrors;
import com.example.loan.controller.LoanController;

import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies Chapter 9's ApiErrors advice: generic 500 for callers, correlationId for operators,
 * and internal exception messages never leaked in the response body.
 */
@WebMvcTest(LoanController.class)
@Import(ApiErrors.class)
class ApiErrorsTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LoanDecisionService loanDecisionService;

    @MockitoBean
    RiskScoringService riskScoringService;

    @Test
    void unexpectedErrorReturnsGenericProblemDetailWithCorrelationId() throws Exception {
        when(loanDecisionService.decide(any()))
                .thenThrow(new IllegalStateException("sensitive internal detail"));

        mvc.perform(post("/api/loans/decisions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"applicant": {"name": "Ana", "age": 34, "creditScore": 740}, "amount": 20000}
                            """))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.title").value("The request could not be processed"))
                .andExpect(jsonPath("$.correlationId", notNullValue()))
                .andExpect(jsonPath("$.correlationId").value(not(emptyString())))
                .andExpect(content().string(not(org.hamcrest.Matchers.containsString("sensitive internal detail"))));
    }
}
