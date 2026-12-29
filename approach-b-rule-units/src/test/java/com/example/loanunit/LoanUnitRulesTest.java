package com.example.loanunit;

import java.util.List;

import com.example.loanunit.model.Applicant;
import com.example.loanunit.model.LoanApplication;
import com.example.loanunit.unit.LoanUnit;
import org.drools.ruleunits.api.RuleUnitInstance;
import org.drools.ruleunits.api.RuleUnitProvider;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Level 1: plain JUnit 5 tests of the rule unit with no Spring context (Chapter 9, page 37).
 */
class LoanUnitRulesTest {

    @Test
    void findApprovedQueryReturnsOnlyApprovedApplications() {
        LoanUnit unit = new LoanUnit();
        unit.getApplications().add(new LoanApplication(new Applicant("Ana", 34, 740), 20000));
        unit.getApplications().add(new LoanApplication(new Applicant("Sam", 16, 800), 1000));
        unit.getApplications().add(new LoanApplication(new Applicant("Big", 40, 780), 60000));

        try (RuleUnitInstance<LoanUnit> instance =
                     RuleUnitProvider.get().createRuleUnitInstance(unit)) {
            List<LoanApplication> approved = instance.executeQuery("FindApproved").toList("$a");
            assertEquals(1, approved.size());
            assertEquals("Ana", approved.get(0).getApplicant().getName());
            assertEquals("Auto-approved", approved.get(0).getReason());

            List<LoanApplication> rejected = instance.executeQuery("FindRejected").toList("$a");
            assertEquals(2, rejected.size());
        }
    }

    @Test
    void maxAmountPlainFieldIsUsedAsLimit() {
        LoanUnit unit = new LoanUnit();
        unit.setMaxAmount(75_000);
        unit.getApplications().add(new LoanApplication(new Applicant("Ana", 34, 740), 60000));

        try (RuleUnitInstance<LoanUnit> instance =
                     RuleUnitProvider.get().createRuleUnitInstance(unit)) {
            List<LoanApplication> approved = instance.executeQuery("FindApproved").toList("$a");
            assertEquals(1, approved.size());
            assertTrue(approved.get(0).isApproved());
        }
    }

    @Test
    void reasonIsSetForLowCreditScore() {
        LoanUnit unit = new LoanUnit();
        unit.getApplications().add(new LoanApplication(new Applicant("Low", 40, 600), 1000));

        try (RuleUnitInstance<LoanUnit> instance =
                     RuleUnitProvider.get().createRuleUnitInstance(unit)) {
            List<LoanApplication> rejected = instance.executeQuery("FindRejected").toList("$a");
            assertEquals(1, rejected.size());
            assertFalse(rejected.get(0).isApproved());
            assertEquals("Credit score below 700", rejected.get(0).getReason());
        }
    }
}
