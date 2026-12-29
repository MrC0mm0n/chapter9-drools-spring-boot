package com.example.loanunit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LoanUnitApplication {

    public static void main(String[] args) {
        SpringApplication.run(LoanUnitApplication.class, args);
    }
}
