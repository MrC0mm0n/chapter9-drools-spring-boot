package com.example.loan.persistence;

import com.example.loan.model.Applicant;
import com.example.loan.model.LoanApplication;
import org.springframework.stereotype.Component;

@Component
public class LoanEntityMapper {

    /** Map JPA entity graph to a plain fact class so rules never touch Hibernate proxies. */
    public LoanApplication toFact(LoanEntity entity) {
        Applicant applicant = new Applicant(
                entity.getApplicant().getName(),
                entity.getApplicant().getAge(),
                entity.getApplicant().getCreditScore());
        return new LoanApplication(applicant, entity.getAmount());
    }

    public LoanEntity toEntity(LoanApplication fact) {
        ApplicantEntity applicant = new ApplicantEntity(
                fact.getApplicant().getName(),
                fact.getApplicant().getAge(),
                fact.getApplicant().getCreditScore());
        return new LoanEntity(applicant, fact.getAmount());
    }
}
