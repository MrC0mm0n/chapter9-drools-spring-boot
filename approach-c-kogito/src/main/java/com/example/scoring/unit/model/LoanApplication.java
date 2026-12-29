package com.example.scoring.unit.model;

public class LoanApplication {

    private int age;
    private int creditScore;
    private double amount;
    private boolean approved;
    private String reason;

    public LoanApplication() {
    }

    public LoanApplication(int age, int creditScore, double amount) {
        this.age = age;
        this.creditScore = creditScore;
        this.amount = amount;
    }

    public int getAge() {
        return age;
    }

    public void setAge(int age) {
        this.age = age;
    }

    public int getCreditScore() {
        return creditScore;
    }

    public void setCreditScore(int creditScore) {
        this.creditScore = creditScore;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public boolean isApproved() {
        return approved;
    }

    public void setApproved(boolean approved) {
        this.approved = approved;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
