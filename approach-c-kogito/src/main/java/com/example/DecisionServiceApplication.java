package com.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Chapter 9, page 35: Spring must scan Kogito's generated classes, which live in Kogito
 * packages (org.kie.kogito.app) and in a Java package derived from the DMN namespace.
 * <p>
 * Note: the book's {@code "http*"} entry in scanBasePackages does not resolve on Spring's
 * classpath scanner, because Spring turns it into a classpath-all resource pattern rooted
 * at a literal directory named {@code "http*"} (ClassLoader.getResources cannot match
 * wildcard directory names). Wildcards only work after a literal root package segment.
 * Also, a namespace of "https://..." encodes to package {@code https_58_47_47...}, which
 * starts with "https" rather than "http". So we list the DMN namespace package directly.
 */
@SpringBootApplication(scanBasePackages = {
        "com.example",
        "org.kie.kogito.app",
        "org.kie.kogito.**",
        "https_58_47_47example_46com_47dmn_47loan"
})
public class DecisionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DecisionServiceApplication.class, args);
    }
}
