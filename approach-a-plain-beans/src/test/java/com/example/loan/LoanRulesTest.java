package com.example.loan;

import com.example.loan.model.Applicant;
import com.example.loan.model.LoanApplication;
import com.example.loan.model.RiskFlag;
import org.junit.jupiter.api.BeforeAll;
import org.drools.model.codegen.ExecutableModelProject;
import org.junit.jupiter.api.Test;
import org.kie.api.KieBase;
import org.kie.api.KieServices;
import org.kie.api.builder.KieBuilder;
import org.kie.api.builder.KieFileSystem;
import org.kie.api.builder.Message;
import org.kie.api.runtime.ClassObjectFilter;
import org.kie.api.runtime.KieRuntimeFactory;
import org.kie.api.runtime.KieSession;
import org.kie.dmn.api.core.DMNContext;
import org.kie.dmn.api.core.DMNModel;
import org.kie.dmn.api.core.DMNResult;
import org.kie.dmn.api.core.DMNRuntime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Level 1 test from Chapter 9 ("Rules alone, with no Spring context").
 * Runs in milliseconds and covers every rule without starting Spring Boot.
 */
class LoanRulesTest {

    private static KieBase kieBase;

    @BeforeAll
    static void buildKieBase() {
        KieServices ks = KieServices.Factory.get();
        KieFileSystem kfs = ks.newKieFileSystem();
        kfs.write("src/main/resources/rules/com/example/loan/loan.drl",
                ks.getResources().newClassPathResource("rules/com/example/loan/loan.drl"));
        kfs.write("src/main/resources/rules/com/example/loan/loan-risk.dmn",
                ks.getResources().newClassPathResource("rules/com/example/loan/loan-risk.dmn"));
        KieBuilder builder = ks.newKieBuilder(kfs).buildAll(ExecutableModelProject.class);
        if (builder.getResults().hasMessages(Message.Level.ERROR)) {
            throw new IllegalStateException(builder.getResults().getMessages(Message.Level.ERROR).toString());
        }
        kieBase = ks.newKieContainer(ks.getRepository().getDefaultReleaseId()).getKieBase();
    }

    private LoanApplication fire(LoanApplication app) {
        KieSession s = kieBase.newKieSession();
        try {
            s.setGlobal("log", org.slf4j.LoggerFactory.getLogger(LoanRulesTest.class));
            s.insert(app);
            s.fireAllRules(1_000);
            return app;
        } finally {
            s.dispose();
        }
    }

    @Test
    void minorIsRejected() {
        LoanApplication app = fire(new LoanApplication(new Applicant("Sam", 16, 800), 1000));
        assertFalse(app.isApproved());
        assertEquals("Applicant is a minor", app.getReason());
    }

    @Test
    void lowCreditScoreIsRejected() {
        LoanApplication app = fire(new LoanApplication(new Applicant("Lee", 30, 590), 5000));
        assertFalse(app.isApproved());
        assertEquals("Credit score below 600", app.getReason());
    }

    @Test
    void goodCreditForModestAmountIsApproved() {
        LoanApplication app = fire(new LoanApplication(new Applicant("Ana", 34, 740), 20000));
        assertTrue(app.isApproved());
        assertEquals("Auto-approved", app.getReason());
        assertEquals(4.5, app.getInterestRate());
    }

    @Test
    void premiumCreditForLargeAmountIsApprovedAndFlagged() {
        LoanApplication app = new LoanApplication(new Applicant("Max", 45, 810), 90000);
        KieSession s = kieBase.newKieSession();
        try {
            s.setGlobal("log", org.slf4j.LoggerFactory.getLogger(LoanRulesTest.class));
            s.insert(app);
            s.fireAllRules(1_000);
            assertTrue(app.isApproved());
            assertEquals("Approved for premium credit", app.getReason());

            long flagCount = s.getObjects(new ClassObjectFilter(RiskFlag.class)).size();
            assertEquals(1, flagCount);
        } finally {
            s.dispose();
        }
    }

    @Test
    void moderateCreditNeedsManualReview() {
        LoanApplication app = fire(new LoanApplication(new Applicant("Jo", 28, 650), 10000));
        assertFalse(app.isApproved());
        assertEquals("Manual review required: does not meet auto-approval rules", app.getReason());
    }

    @Test
    void dmnRuntimeFromSameKieBaseEvaluatesRiskCategory() {
        DMNRuntime dmn = KieRuntimeFactory.of(kieBase).get(DMNRuntime.class);
        DMNModel model = dmn.getModel("https://example.com/dmn/loan-risk", "Loan risk");

        assertEquals("Low", evaluateRisk(dmn, model, 800, 0.30));
        assertEquals("Medium", evaluateRisk(dmn, model, 800, 0.40));
        assertEquals("Medium", evaluateRisk(dmn, model, 700, 0.20));
        assertEquals("High", evaluateRisk(dmn, model, 620, 0.20));
    }

    private String evaluateRisk(DMNRuntime dmn, DMNModel model, int creditScore, double dti) {
        DMNContext ctx = dmn.newContext();
        ctx.set("Credit score", creditScore);
        ctx.set("Debt-to-income", dti);
        DMNResult result = dmn.evaluateAll(model, ctx);
        assertFalse(result.hasErrors(), () -> result.getMessages().toString());
        return (String) result.getDecisionResultByName("Risk category").getResult();
    }
}
