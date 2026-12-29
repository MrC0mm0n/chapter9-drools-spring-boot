package com.example.loan.persistence;

import com.example.loan.model.LoanApplication;
import com.example.loan.model.LoanDecision;
import com.example.loan.model.RiskFlag;
import java.util.List;
import org.kie.api.KieBase;
import org.kie.api.runtime.ClassObjectFilter;
import org.kie.api.runtime.KieSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoanAssessmentService {

    private static final Logger log = LoggerFactory.getLogger(LoanAssessmentService.class);

    private final LoanJpaRepository repo;
    private final LoanEntityMapper mapper;
    private final KieBase kieBase;

    public LoanAssessmentService(LoanJpaRepository repo, LoanEntityMapper mapper, KieBase kieBase) {
        this.repo = repo;
        this.mapper = mapper;
        this.kieBase = kieBase;
    }

    @Transactional
    public LoanEntity create(LoanApplication fact) {
        LoanEntity entity = mapper.toEntity(fact);
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public LoanEntity findWithApplicant(Long id) {
        return repo.findWithApplicantById(id).orElseThrow(() -> new LoanNotFoundException(id));
    }

    /**
     * Chapter 9 recommended pattern (pages 37-38):
     * load entity (fetch-join what rules need) -> map to plain fact -> run rules in a short-lived session
     * -> copy results back explicitly. Only the service decides what gets saved.
     */
    @Transactional
    public LoanDecision assess(Long id) {
        LoanEntity entity = repo.findWithApplicantById(id).orElseThrow(() -> new LoanNotFoundException(id));
        LoanApplication fact = mapper.toFact(entity);
        KieSession s = kieBase.newKieSession();
        List<String> flags;
        try {
            s.setGlobal("log", log);
            s.insert(fact);
            s.fireAllRules(1_000);
            // Read result facts before disposing the session (same pattern as LoanDecisionService).
            flags = s.getObjects(new ClassObjectFilter(RiskFlag.class))
                    .stream()
                    .map(RiskFlag.class::cast)
                    .map(RiskFlag::getMessage)
                    .toList();
        } finally {
            s.dispose();
        }
        entity.setApproved(fact.isApproved()); // explicit, reviewable write
        entity.setDecisionReason(fact.getReason());
        entity.setInterestRate(fact.getInterestRate());

        return new LoanDecision(fact.isApproved(), fact.getReason(), fact.getInterestRate(), flags);
    }
}
