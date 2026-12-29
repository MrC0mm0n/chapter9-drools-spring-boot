package com.example.loanunit.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public class Applicant {

    @NotBlank
    private String name;

    @Min(0)
    @Max(130)
    private int age;

    @Min(0)
    @Max(1000)
    private int creditScore;

    public Applicant() {
    }

    public Applicant(String name, int age, int creditScore) {
        this.name = name;
        this.age = age;
        this.creditScore = creditScore;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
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

    public Applicant copy() {
        return new Applicant(name, age, creditScore);
    }
}
