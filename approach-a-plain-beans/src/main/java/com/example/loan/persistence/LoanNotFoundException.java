package com.example.loan.persistence;

public class LoanNotFoundException extends RuntimeException {

    public LoanNotFoundException(Long id) {
        super("Loan application with id " + id + " was not found");
    }
}
