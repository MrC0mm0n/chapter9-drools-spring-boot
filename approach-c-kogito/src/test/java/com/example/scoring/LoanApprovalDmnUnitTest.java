package com.example.scoring;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.kie.dmn.api.core.DMNContext;
import org.kie.dmn.api.core.DMNModel;
import org.kie.dmn.api.core.DMNResult;
import org.kie.dmn.api.core.DMNRuntime;
import org.kie.dmn.core.compiler.RuntimeTypeCheckOption;
import org.kie.dmn.core.internal.utils.DMNRuntimeBuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Level 1 (Chapter 9, page 37): DMN decisions tested alone, no Spring context.
 */
class LoanApprovalDmnUnitTest {

    private final DMNRuntime runtime = DMNRuntimeBuilder.fromDefaults()
            .setOption(new RuntimeTypeCheckOption(true))
            .buildConfiguration()
            .fromClasspathResource("Loan approval.dmn", getClass())
            .getOrElseThrow(e -> new IllegalStateException("Cannot load Loan approval.dmn", e));

    private DMNResult evaluate(Number age, Object creditScore, Object amount) {
        DMNModel model = runtime.getModel("https://example.com/dmn/loan", "Loan approval");
        DMNContext ctx = runtime.newContext();
        ctx.set("Applicant", Map.of("Age", age, "Credit score", creditScore));
        ctx.set("Requested amount", amount);
        return runtime.evaluateAll(model, ctx);
    }

    private DMNResult evaluate(double creditScore, double amount) {
        return evaluate(34, creditScore, amount);
    }

    @Test
    void modelLoadsWithExpectedInputsAndDecisions() {
        DMNModel model = runtime.getModel("https://example.com/dmn/loan", "Loan approval");
        assertEquals("Loan approval", model.getName());
        assertEquals("https://example.com/dmn/loan", model.getNamespace());
    }

    @Test
    void bookPayloadGivesMediumRiskApproved() {
        DMNResult r = evaluate(740, 20000);
        assertFalse(r.hasErrors(), () -> r.getMessages().toString());
        assertEquals("Medium", r.getDecisionResultByName("Risk category").getResult());
        assertEquals(true, r.getDecisionResultByName("Approval").getResult());
        assertEquals("Approved (Medium risk)", r.getDecisionResultByName("Approval reason").getResult());
    }

    @Test
    void highCreditSmallAmountIsLowRiskApproved() {
        DMNResult r = evaluate(780, 20000);
        assertEquals("Low", r.getDecisionResultByName("Risk category").getResult());
        assertEquals(true, r.getDecisionResultByName("Approval").getResult());
        assertEquals("Approved (Low risk)", r.getDecisionResultByName("Approval reason").getResult());
    }

    @Test
    void lowCreditIsHighRiskDeclined() {
        DMNResult r = evaluate(600, 10000);
        assertEquals("High", r.getDecisionResultByName("Risk category").getResult());
        assertEquals(false, r.getDecisionResultByName("Approval").getResult());
        assertEquals("Declined (High risk)", r.getDecisionResultByName("Approval reason").getResult());
    }

    @Test
    void mediumRiskLargeAmountIsDeclined() {
        DMNResult r = evaluate(700, 60000);
        assertEquals("Medium", r.getDecisionResultByName("Risk category").getResult());
        assertEquals(false, r.getDecisionResultByName("Approval").getResult());
        assertEquals("Declined (Medium risk)", r.getDecisionResultByName("Approval reason").getResult());
    }

    @Test
    void highCreditLargeAmountIsMediumRiskDeclined() {
        DMNResult r = evaluate(780, 60000);
        assertEquals("Medium", r.getDecisionResultByName("Risk category").getResult());
        assertEquals(false, r.getDecisionResultByName("Approval").getResult());
    }

    @Test
    void decisionBoundariesAreExact() {
        // 650 inclusive -> Medium; 750 exclusive of [650..750) -> Low
        assertEquals("Medium", evaluate(650, 50000).getDecisionResultByName("Risk category").getResult());
        assertEquals("Low", evaluate(750, 50000).getDecisionResultByName("Risk category").getResult());
        assertEquals(true, evaluate(650, 50000).getDecisionResultByName("Approval").getResult());
    }

    @Test
    void runtimeTypecheckRejectsStringForNumber() {
        // Page 36: org.kie.dmn.runtime.typecheck=true surfaces a DMNMessage.ERROR instead of silently coercing
        DMNResult r = evaluate(34, "seven hundred forty", 20000);
        assertTrue(r.hasErrors(), () -> "Expected typecheck errors, got " + r.getMessages());
        assertTrue(r.getMessages().toString().contains("is not allowed by the declared type"),
                () -> r.getMessages().toString());
        assertNull(r.getDecisionResultByName("Approval").getResult());
    }
}
