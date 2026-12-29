package com.example.loan.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

import org.kie.api.KieBase;
import org.kie.api.KieServices;
import org.kie.api.builder.KieBuilder;
import org.kie.api.builder.KieFileSystem;
import org.kie.api.builder.Message;
import org.kie.api.builder.Results;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieRuntimeFactory;
import org.kie.dmn.api.core.DMNRuntime;
import org.drools.model.codegen.ExecutableModelProject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * Chapter 9 (Approach A): build the compiled KieBase once at startup and expose it as a singleton bean.
 *
 * Rules are loaded through Spring's resource resolver into a KieFileSystem so they also work inside
 * an executable Spring Boot fat JAR, whose nested-JAR layout can confuse classpath scanning.
 */
@Configuration
public class DroolsConfig {

    // The book writes "classpath*:rules/**/*.{drl,xlsx,dmn}". Spring's Ant-style resource matcher does
    // not expand {a,b} braces, so list one Ant pattern per resource extension instead.
    private static final String[] RULES_PATTERNS = {
            "classpath*:rules/**/*.drl",
            "classpath*:rules/**/*.xlsx",
            "classpath*:rules/**/*.dmn"
    };

    @Bean
    public KieContainer kieContainer() throws IOException {
        KieServices ks = KieServices.Factory.get();
        KieFileSystem kfs = ks.newKieFileSystem();

        Map<String, Resource> resourcesByKfsPath = new LinkedHashMap<>();
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        for (String pattern : RULES_PATTERNS) {
            for (Resource r : resolver.getResources(pattern)) {
                String kfsPath = toKieFileSystemPath(r);
                resourcesByKfsPath.put(kfsPath, r);
            }
        }

        for (Map.Entry<String, Resource> entry : resourcesByKfsPath.entrySet()) {
            Resource r = entry.getValue();
            try (InputStream in = r.getInputStream()) {
                // Byte-array resource buffers the content so the stream can be closed immediately.
                kfs.write(entry.getKey(), ks.getResources().newByteArrayResource(in.readAllBytes()));
            }
        }

        // In 10.2.0, buildAll() without a ProjectType defaults to classic KieModuleKieProject (which needs
        // drools-mvel). Passing ExecutableModelProject.class compiles DRL to Java at runtime as Chapter 8 describes.
        KieBuilder builder = ks.newKieBuilder(kfs).buildAll(ExecutableModelProject.class);
        Results results = builder.getResults();
        if (results.hasMessages(Message.Level.ERROR)) {
            throw new IllegalStateException("Rule compilation failed: " + results.getMessages());
        }
        return ks.newKieContainer(ks.getRepository().getDefaultReleaseId());
    }

    @Bean
    public KieBase kieBase(KieContainer container) {
        return container.getKieBase();
    }

    /**
     * DMN runtime from the same KieBase (Chapter 9, page 33). Safe to share as a singleton;
     * each DMNContext is created per call.
     */
    @Bean
    public DMNRuntime dmnRuntime(KieBase kieBase) {
        return KieRuntimeFactory.of(kieBase).get(DMNRuntime.class);
    }

    /**
     * Maps classpath resource "rules/com/example/loan/loan.drl" to KFS path
     * "src/main/resources/rules/com/example/loan/loan.drl", preserving relative folders so
     * package paths match and two files with the same name never overwrite each other.
     */
    private String toKieFileSystemPath(Resource r) throws IOException {
        String uri = r.getURI().toString();
        int marker = uri.lastIndexOf("/rules/");
        if (marker >= 0) {
            String relative = uri.substring(marker + "/rules/".length());
            return "src/main/resources/rules/" + relative;
        }
        return "src/main/resources/rules/" + r.getFilename();
    }
}
