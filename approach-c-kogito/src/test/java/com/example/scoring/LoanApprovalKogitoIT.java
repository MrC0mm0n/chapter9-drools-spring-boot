package com.example.scoring;

import java.net.URI;

import com.example.DecisionServiceApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Level 2 (Chapter 9, page 37): @SpringBootTest + MockMvc against both Kogito's generated
 * endpoints and our own ScoringFacade controller.
 */
@SpringBootTest(classes = DecisionServiceApplication.class)
@AutoConfigureMockMvc
// @SpringBootTest disables metrics export by default; opt back in to test /actuator/prometheus.
@AutoConfigureObservability(metrics = true, tracing = false)
class LoanApprovalKogitoIT {

    @Autowired
    MockMvc mvc;

    private static final String BOOK_PAYLOAD =
            "{\"Applicant\": {\"Age\": 34, \"Credit score\": 740}, \"Requested amount\": 20000}";

    @Test
    void bookCurlAgainstGeneratedEndpointReturnsInputsPlusEveryDecisionResult() throws Exception {
        // Book page 35: POST http://localhost:8080/Loan%20approval (this module listens on 8083)
        mvc.perform(post(URI.create("/Loan%20approval"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BOOK_PAYLOAD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.Applicant.Age").value(34))
                .andExpect(jsonPath("$.Applicant['Credit score']").value(740))
                .andExpect(jsonPath("$['Requested amount']").value(20000))
                .andExpect(jsonPath("$['Risk category']").value("Medium"))
                .andExpect(jsonPath("$.Approval").value(true))
                .andExpect(jsonPath("$['Approval reason']").value("Approved (Medium risk)"));
    }

    @Test
    void dmnresultVariantReturnsDecisionResultsAndContext() throws Exception {
        mvc.perform(post(URI.create("/Loan%20approval/dmnresult"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BOOK_PAYLOAD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modelName").value("Loan approval"))
                .andExpect(jsonPath("$.namespace").value("https://example.com/dmn/loan"))
                .andExpect(jsonPath("$.decisionResults", hasSize(3)))
                .andExpect(jsonPath("$.dmnContext.Approval").value(true));
    }

    @Test
    void decisionServiceEndpointIsExposed() throws Exception {
        mvc.perform(post(URI.create("/Loan%20approval/Loan%20scoring%20service"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BOOK_PAYLOAD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.Approval").value(true))
                .andExpect(jsonPath("$['Approval reason']").value("Approved (Medium risk)"));
    }

    @Test
    void scoringFacadeApprovalAndEvaluateEndpointsWork() throws Exception {
        mvc.perform(post("/api/scoring/approval")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BOOK_PAYLOAD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.Approval").value(true));

        mvc.perform(post("/api/scoring/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"Applicant\": {\"Age\": 41, \"Credit score\": 600}, \"Requested amount\": 5000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.Approval").value(false))
                .andExpect(jsonPath("$['Risk category']").value("High"))
                .andExpect(jsonPath("$['Approval reason']").value("Declined (High risk)"));
    }

    @Test
    void runtimeTypecheckRejectsWrongInputType() throws Exception {
        String badPayload =
                "{\"Applicant\": {\"Age\": 34, \"Credit score\": \"seven hundred forty\"}, \"Requested amount\": 20000}";

        // Via DecisionModel directly (ScoringFacade passes the raw map), runtime typecheck=true
        // produces DMNMessage.ERROR ("... is not allowed by the declared type ..."), and our
        // ScoringController maps DMN evaluation errors to 400 Bad Request.
        mvc.perform(post("/api/scoring/approval")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("DMN input validation failed"))
                .andExpect(jsonPath("$.detail", containsString("is not allowed by the declared type")));

        // Kogito's generated resource calls DMNJSONUtils.ctx(decision, variables), which runs
        // DynamicDMNContextBuilder first and coerces an unparseable number inside Applicant to null
        // BEFORE evaluation; FEEL comparisons against null yield null outputs without DMN errors,
        // so /Loan%20approval answers 200 with null decisions. Assert the real behavior:
        mvc.perform(post(URI.create("/Loan%20approval"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.Approval").value(nullValue()))
                .andExpect(jsonPath("$['Risk category']").value(nullValue()));
    }

    @Test
    void ruleUnitQueryEndpointAcceptsDataSourcesAsJson() throws Exception {
        mvc.perform(post("/find-approved")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"applications": [
                                  {"age": 34, "creditScore": 740, "amount": 20000},
                                  {"age": 16, "creditScore": 800, "amount": 1000},
                                  {"age": 40, "creditScore": 720, "amount": 30000}
                                ]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.age == 34)].approved",
                        org.hamcrest.Matchers.contains(true)))
                .andExpect(jsonPath("$[?(@.age == 40)].approved",
                        org.hamcrest.Matchers.contains(true)));
    }

    @Test
    void actuatorHealthAndPrometheusAreExposed() throws Exception {
        // Run one evaluation so decision metrics exist in the Prometheus registry
        mvc.perform(post(URI.create("/Loan%20approval"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BOOK_PAYLOAD))
                .andExpect(status().isOk());

        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mvc.perform(get("/actuator/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.names").isArray());

        mvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("# HELP")))
                // Registered by Kogito's generated Loan_32approvalResource via SystemMetricsCollector
                .andExpect(content().string(containsString("api_execution_elapsed")));
    }
}
