package com.example.scoring.unit;

import com.example.scoring.unit.model.LoanApplication;
import org.drools.ruleunits.api.DataSource;
import org.drools.ruleunits.api.DataStore;
import org.drools.ruleunits.api.RuleUnitData;

/**
 * Small rule unit to demonstrate Chapter 9 page 36: Kogito exposes each query
 * as an endpoint accepting the unit's data sources as JSON.
 */
public class BatchLoanUnit implements RuleUnitData {

    private DataStore<LoanApplication> applications;

    public BatchLoanUnit() {
        this(DataSource.createStore());
    }

    public BatchLoanUnit(DataStore<LoanApplication> applications) {
        this.applications = applications;
    }

    public DataStore<LoanApplication> getApplications() {
        return applications;
    }

    public void setApplications(DataStore<LoanApplication> applications) {
        this.applications = applications;
    }
}
