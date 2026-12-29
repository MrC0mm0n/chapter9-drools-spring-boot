package com.example.loan.service;

import java.util.List;

import com.example.loan.model.LoanApplication;
import com.example.loan.model.LoanDecision;
import com.example.loan.model.RiskFlag;
import org.kie.api.KieBase;
import org.kie.api.runtime.ClassObjectFilter;
import org.kie.api.runtime.KieSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class LoanDecisionService {

    private static final Logger log = LoggerFactory.getLogger(LoanDecisionService.class);

    private final KieBase kieBase;

    public LoanDecisionService(KieBase kieBase) {
        this.kieBase = kieBase;
    }

    public LoanDecision decide(LoanApplication app) {
        KieSession session = kieBase.newKieSession();
        try {
            session.setGlobal("log", log);
            session.insert(app);
            session.fireAllRules(1_000); // cap firings: protects against loops

            // Collect result facts in the service after fireAllRules() instead of calling
            // services from inside rules (Chapter 9, Integration pitfalls).
            List<String> messages = session.getObjects(new ClassObjectFilter(RiskFlag.class))
                    .stream()
                    .map(RiskFlag.class::cast)
                    .map(RiskFlag::getMessage)
                    .toList();

            return new LoanDecision(app.isApproved(), app.getReason(), app.getInterestRate(), messages);
        } finally {
            session.dispose();
        }
    }
}
