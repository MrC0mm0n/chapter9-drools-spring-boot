package com.example.scoring;

import org.drools.scenariosimulation.backend.runner.TestScenarioActivator;
import org.junit.jupiter.api.Test;

/**
 * Chapter 9, page 37: ".scesim test scenarios run through JUnit 5 in the same mvn verify."
 * <p>
 * Kogito's kogito-scenario-simulation jar registers TestScenarioEngine (a JUnit Platform
 * TestEngine). It scans ClassSelectors for classes annotated with @TestScenarioActivator
 * and executes every *.scesim file found under the module directory (skipping /target/).
 */
@TestScenarioActivator
class LoanApprovalScesimTest {

    @Test
    void scesimRunnerIsActive() {
        // Ensures Surefire supplies a ClassSelector for this @TestScenarioActivator class.
    }
}
