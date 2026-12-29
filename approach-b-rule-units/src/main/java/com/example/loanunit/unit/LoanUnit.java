package com.example.loanunit.unit;

import com.example.loanunit.model.LoanApplication;
import org.drools.ruleunits.api.DataSource;
import org.drools.ruleunits.api.DataStore;
import org.drools.ruleunits.api.RuleUnitData;

public class LoanUnit implements RuleUnitData {

    private final DataStore<LoanApplication> applications;
    private int maxAmount = 50_000;      // plain fields act like read-only globals
    private int minCreditScore = 700;

    public LoanUnit() {
        this(DataSource.createStore());
    }

    public LoanUnit(DataStore<LoanApplication> applications) {
        this.applications = applications;
    }

    public DataStore<LoanApplication> getApplications() {
        return applications;
    }

    public int getMaxAmount() {
        return maxAmount;
    }

    public void setMaxAmount(int max) {
        this.maxAmount = max;
    }

    public int getMinCreditScore() {
        return minCreditScore;
    }

    public void setMinCreditScore(int minCreditScore) {
        this.minCreditScore = minCreditScore;
    }
}
