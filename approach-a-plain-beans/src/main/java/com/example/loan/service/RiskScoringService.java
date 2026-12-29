package com.example.loan.service;

import com.example.loan.model.RiskScoreRequest;
import com.example.loan.model.RiskScoreResponse;
import org.kie.dmn.api.core.DMNContext;
import org.kie.dmn.api.core.DMNModel;
import org.kie.dmn.api.core.DMNResult;
import org.kie.dmn.api.core.DMNRuntime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class RiskScoringService {

    private static final Logger log = LoggerFactory.getLogger(RiskScoringService.class);

    private final DMNRuntime dmnRuntime;

    public RiskScoringService(DMNRuntime dmnRuntime) {
        this.dmnRuntime = dmnRuntime;
    }

    public RiskScoreResponse score(RiskScoreRequest request) {
        DMNModel model = dmnRuntime.getModel("https://example.com/dmn/loan-risk", "Loan risk");
        DMNContext ctx = dmnRuntime.newContext(); // per call; DMNRuntime itself is shared
        ctx.set("Credit score", request.creditScore());
        ctx.set("Debt-to-income", request.debtToIncome());

        DMNResult result = dmnRuntime.evaluateAll(model, ctx);
        if (result.hasErrors()) {
            result.getMessages().forEach(m -> log.error("DMN evaluation error: {}", m));
            throw new IllegalStateException("DMN evaluation failed: " + result.getMessages());
        }
        Object category = result.getDecisionResultByName("Risk category").getResult();
        return new RiskScoreResponse((String) category);
    }
}
