package com.example.loan.model;

/**
 * A result fact inserted by rules and read by the service after fireAllRules().
 * Rules never call repositories or external services directly (Chapter 9, Integration pitfalls).
 */
public class RiskFlag {

    private String code;
    private String message;

    public RiskFlag() {
    }

    public RiskFlag(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
