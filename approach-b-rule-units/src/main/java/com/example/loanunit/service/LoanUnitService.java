package com.example.loanunit.service;

import java.util.List;

import com.example.loanunit.config.LoanProperties;
import com.example.loanunit.model.LoanApplication;
import com.example.loanunit.unit.LoanUnit;
import org.drools.ruleunits.api.RuleUnitInstance;
import org.drools.ruleunits.api.RuleUnitProvider;
import org.springframework.stereotype.Service;

@Service
public class LoanUnitService {

    private final LoanProperties props;

    public LoanUnitService(LoanProperties props) {
        this.props = props;
    }

    public List<LoanApplication> approve(List<LoanApplication> apps) {
        LoanUnit unit = newUnit();
        apps.forEach(app -> unit.getApplications().add(app.copy()));
        try (RuleUnitInstance<LoanUnit> instance =
                     RuleUnitProvider.get().createRuleUnitInstance(unit)) {
            return instance.executeQuery("FindApproved").toList("$a");
        }
    }

    public List<LoanApplication> evaluate(List<LoanApplication> apps) {
        LoanUnit unit = newUnit();
        apps.forEach(app -> unit.getApplications().add(app.copy()));
        try (RuleUnitInstance<LoanUnit> instance =
                     RuleUnitProvider.get().createRuleUnitInstance(unit)) {
            return instance.executeQuery("FindAll").toList("$a");
        }
    }

    private LoanUnit newUnit() {
        LoanUnit unit = new LoanUnit(); // fresh instance per request
        unit.setMaxAmount(props.maxAmount());
        unit.setMinCreditScore(props.minCreditScore());
        return unit;
    }
}
