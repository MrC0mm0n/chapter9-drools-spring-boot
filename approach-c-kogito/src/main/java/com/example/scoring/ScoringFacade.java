package com.example.scoring;

import java.util.Map;

import org.kie.dmn.api.core.DMNResult;
import org.kie.kogito.decision.DecisionModel;
import org.kie.kogito.decision.DecisionModels;
import org.springframework.stereotype.Service;

/**
 * Chapter 9, page 36: call a Kogito-generated DMN model from our own Java code by
 * injecting the generated DecisionModels.
 */
@Service
public class ScoringFacade {

    private final DecisionModel model;

    public ScoringFacade(DecisionModels models) {
        this.model = models.getDecisionModel("https://example.com/dmn/loan", "Loan approval");
    }

    public Object approval(Map<String, Object> inputs) {
        DMNResult r = model.evaluateAll(model.newContext(inputs));
        if (r.hasErrors()) {
            throw new IllegalArgumentException("DMN evaluation failed: " + r.getMessages());
        }
        return r.getDecisionResultByName("Approval").getResult();
    }

    /** Returns every decision's result plus diagnostics so callers can inspect all outputs. */
    public Map<String, Object> score(Map<String, Object> inputs) {
        DMNResult r = model.evaluateAll(model.newContext(inputs));
        if (r.hasErrors()) {
            throw new IllegalArgumentException("DMN evaluation failed: " + r.getMessages());
        }
        return Map.of(
                "Approval", r.getDecisionResultByName("Approval").getResult(),
                "Approval reason", r.getDecisionResultByName("Approval reason").getResult(),
                "Risk category", r.getDecisionResultByName("Risk category").getResult());
    }
}
