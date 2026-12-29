# Chapter 9 — Integrating Drools with Spring Boot

Runnable multi-module sample project for **Chapter 9: "Integrating Drools with Spring Boot"** (pages 31–39) of
*Drools in Practice: The Rule Engine and Spring Boot*.

All three approaches from the chapter are implemented as independent Spring Boot applications so they can be
built, tested, and run side by side:

| Stack | Version |
|---|---|
| Drools / Kogito | `10.2.0` (`drools-bom`, `kie-dmn-bom`, `kogito-spring-boot-bom`) |
| Spring Boot | `3.5.10` (`spring-boot-starter-parent`) |
| Java | `21` source/target bytecode (build and run on JDK 21 or newer; verified on JDK 25) |
| Build tool | Maven 3.9+ (verified on Maven 3.10.3) |

---

## 1. Modules at a glance

| Module | Port | Book pages | Approach | What it demonstrates |
|---|---:|---|---|---|
| [`approach-a-plain-beans`](approach-a-plain-beans) | `8081` | pp. 31–33, 37–38 | **A. Plain Drools as Spring beans** | `KieBase` / `DMNRuntime` singletons built from `.drl` + `.dmn` at startup, per-request `KieSession`, globals, result facts (`RiskFlag`), DMN `DMNRuntime` service, JPA "database entities as facts" with H2 |
| [`approach-b-rule-units`](approach-b-rule-units) | `8082` | pp. 33–34 | **B. Rule units in a service** | `LoanUnit implements RuleUnitData` + `LoanUnit.drl` (`unit LoanUnit`), `RuleUnitProvider`, `FindApproved` query, `@ConfigurationProperties` limits passed into the unit per request — no `kmodule.xml` |
| [`approach-c-kogito`](approach-c-kogito) | `8083` | pp. 34–37 | **C. Kogito on Spring Boot** | `kogito-maven-plugin` codegen from `Loan approval.dmn` and `BatchLoanUnit.drl`, generated REST endpoints, DMN decision service endpoint, `DecisionModels` facade (`ScoringFacade`), runtime `typecheck=true`, Actuator + Prometheus metrics, `.scesim` scenario tests |

### Why three separate Spring Boot applications?

Keeping them as separate modules (rather than one combined app) prevents classpath scanning, Kogito build-time
codegen, and Approach A's runtime `KieFileSystem` builder from interfering with each other. They also mirror how
you would choose *one* of the three approaches for a real microservice. Running them on ports `8081`, `8082`,
and `8083` (instead of the book's `8080`) lets all three run simultaneously.

---

## 2. Build and test

```bash
cd chapter9-drools-spring-boot

# Compile, run unit tests (*Test via Surefire), run .scesim scenarios,
# run integration tests (*IT via Failsafe), and package executable Spring Boot jars:
mvn clean verify

# Only unit tests + .scesim scenarios (skips *IT integration tests):
mvn test
```

### `mvn test` vs `mvn verify`

* **`mvn test`** runs Maven Surefire (`*Test`). In module C this *also* runs `loan-approval.scesim`, because
  Kogito's `TestScenarioEngine` is a JUnit Platform `TestEngine` discovered by Surefire (see
  [Testing levels](#7-testing-levels-pages-3637)).
* **`mvn verify`** additionally runs Maven Failsafe (bound in the parent POM for the `integration-test` and
  `verify` phases) on classes named `*IT`, and produces repackaged executable jars via `spring-boot-maven-plugin`.

Test summary (all green with `mvn clean verify`):

| Module | Surefire (`*Test` + `.scesim`) | Failsafe (`*IT`) | Total |
|---|---|---|---:|
| `approach-a-plain-beans` | `LoanRulesTest` (6), `ApiErrorsTest` (1) = 7 | `LoanControllerIT` (6), `LoanAssessmentServiceIT` (4) = 10 | **17** |
| `approach-b-rule-units` | `LoanUnitRulesTest` (3) | `LoanUnitControllerIT` (3), `LoanUnitConfigurationOverrideIT` (1) = 4 | **7** |
| `approach-c-kogito` | `LoanApprovalDmnUnitTest` (8), `.scesim` scenarios via `LoanApprovalScesimTest` (4) = 12 | `LoanApprovalKogitoIT` (7) | **19** |
| **Total** | **22** | **21** | **43** |

Running a single module's build/tests:

```bash
mvn -pl approach-c-kogito clean verify
```

---

## 3. Running the applications

Either run from source with `spring-boot:run` (in separate terminals) or run the packaged executable jars
(after `mvn clean verify`):

```bash
# Module A - plain Drools beans + JPA (http://localhost:8081)
mvn -pl approach-a-plain-beans spring-boot:run
# or: java -jar approach-a-plain-beans/target/approach-a-plain-beans-1.0.0-SNAPSHOT.jar

# Module B - rule units (http://localhost:8082)
mvn -pl approach-b-rule-units spring-boot:run
# or: java -jar approach-b-rule-units/target/approach-b-rule-units-1.0.0-SNAPSHOT.jar

# Module C - Kogito decision service (http://localhost:8083)
mvn -pl approach-c-kogito spring-boot:run
# or: java -jar approach-c-kogito/target/approach-c-kogito-1.0.0-SNAPSHOT.jar
```

> **Windows PowerShell note:** PowerShell aliases `curl` to `Invoke-WebRequest` in Windows PowerShell 5.1.
> Either use **`curl.exe`** explicitly with the commands below, or use `Invoke-RestMethod`, e.g.:
> `Invoke-RestMethod -Method Post -Uri "http://localhost:8083/Loan%20approval" -ContentType "application/json" -Body '{"Applicant":{"Age":34,"Credit score":740},"Requested amount":20000}'`.
> Notice that URLs containing spaces (`Loan approval`) must keep `%20` encoded (`http://localhost:8083/Loan%20approval`).

All curl commands below were executed against the running executable jars (launched from an unrelated working
directory to prove the fat jars are self-contained) and returned the documented results.

---

## 4. Module A — Plain Drools as Spring beans (`:8081`, pp. 31–33)

### What to look at

* `config/DroolsConfig.java`
  * Loads `classpath*:rules/**/*.drl`, `classpath*:rules/**/*.xlsx`, and `classpath*:rules/**/*.dmn` into a
    `KieFileSystem` as byte arrays so resources also load inside an executable jar (`BOOT-INF/classes/...`).
  * Builds once at startup with `ks.newKieBuilder(kfs).buildAll(ExecutableModelProject.class)` (executable
    model; plain `buildAll()` without `drools-mvel` fails at runtime in Drools 10.2.0).
  * Exposes singleton `KieBase` and `DMNRuntime` beans (`KieRuntimeFactory.of(kieBase).get(DMNRuntime.class)`).
* `service/LoanDecisionService.java` — opens a fresh `KieSession` per call, sets `global org.slf4j.Logger log`,
  inserts the fact, calls `fireAllRules(1_000)` (capped loop guard), collects `RiskFlag` **result facts** after
  firing, and always calls `session.dispose()` in `finally`.
* `rules/com/example/loan/loan.drl` — package `rules.com.example.loan`; mutually exclusive rules guarded by
  `reason == null` (conditions decide the winner, not file order or salience).
* `rules/com/example/loan/loan-risk.dmn` — `Risk category` decision (namespace
  `https://example.com/dmn/loan-risk`, model name `Loan risk`), evaluated via shared `DMNRuntime` and a per-call
  `DMNContext` in `RiskScoringService`.

### Try it (curl)

```bash
# 1. Good credit, modest amount -> Auto-approved at 4.5% (book's LoanControllerIT example)
curl -s -X POST http://localhost:8081/api/loans/decisions \
  -H "Content-Type: application/json" \
  -d '{"applicant": {"name": "Ana", "age": 34, "creditScore": 740}, "amount": 20000}'
# -> {"approved":true,"reason":"Auto-approved","interestRate":4.5,"flags":[]}

# 2. Minor -> rejected (age guard beats credit score 800)
curl -s -X POST http://localhost:8081/api/loans/decisions \
  -H "Content-Type: application/json" \
  -d '{"applicant": {"name": "Sam", "age": 16, "creditScore": 800}, "amount": 1000}'
# -> {"approved":false,"reason":"Applicant is a minor","interestRate":0.0,"flags":[]}

# 3. Large amount (> 80000) -> approved AND inserts a RiskFlag result fact collected by the service
curl -s -X POST http://localhost:8081/api/loans/decisions \
  -H "Content-Type: application/json" \
  -d '{"applicant": {"name": "Max", "age": 45, "creditScore": 810}, "amount": 90000}'
# -> {"approved":true,"reason":"Approved for premium credit","interestRate":5.2,
#     "flags":["Amount exceeds 80000; flagged for treasury review"]}

# 4. Bean Validation (400 ProblemDetail-style error body)
curl -s -X POST http://localhost:8081/api/loans/decisions \
  -H "Content-Type: application/json" \
  -d '{"applicant": {"name": "Bad", "age": 34, "creditScore": 740}, "amount": -10}'

# 5. DMN evaluation through the same KieBase (DMNRuntime bean)
curl -s -X POST http://localhost:8081/api/loans/risk-score \
  -H "Content-Type: application/json" \
  -d '{"creditScore": 780, "debtToIncome": 0.2}'
# -> {"riskCategory":"Low"}
```

---

## 5. Module A JPA extension — Database entities as facts (`:8081`, pp. 37–38)

### Pattern implemented (matches the book's listing on p. 38)

`LoanAssessmentService.assess(Long id)`:

1. **Fetch-join** loads `LoanEntity` together with its `Applicant` inside a `@Transactional` method
   (`LoanJpaRepository.findWithApplicantById`), with `spring.jpa.open-in-view: false` so no lazy proxy is
   ever handed to rules.
2. `LoanEntityMapper.toFact(entity)` maps to a **plain `LoanApplication` POJO fact** (avoids
   `LazyInitializationException`, accidental Hibernate dirty-checking writes from `modify(...)`, mutable-ID
   `equals`/`hashCode` breaking `equalsBehavior`, and leaking entities into APIs).
3. Runs a short-lived `KieSession` and disposes it in `finally`.
4. **Copies results back explicitly** (`setApproved`, `setDecisionReason`, `setInterestRate`); only the service
   decides what gets saved (Hibernate dirty checking commits on transaction boundary). Controllers return DTOs
   (`LoanView`, `LoanDecision`), never entities.

H2 runs in-memory (`jdbc:h2:mem:chapter9a...`, `ddl-auto: update`), so no database server is required.

### JPA curl sequence

```bash
# 1. Create a stored loan + applicant (201 Created; decision fields are still initial)
curl -s -X POST http://localhost:8081/api/stored-loans \
  -H "Content-Type: application/json" \
  -d '{"applicant": {"name": "Bob", "age": 40, "creditScore": 790}, "amount": 85000}'
# -> {"id":1,"applicantName":"Bob","age":40,"creditScore":790,"amount":85000.0,
#     "approved":false,"decisionReason":null,"interestRate":0.0}

# 2. Assess the stored loan (uses the ID returned above; here 1)
curl -s -X POST http://localhost:8081/api/stored-loans/1/assess
# -> {"approved":true,"reason":"Approved for premium credit","interestRate":5.2,
#     "flags":["Amount exceeds 80000; flagged for treasury review"]}

# 3. Read it back -> decision was persisted explicitly on the entity
curl -s http://localhost:8081/api/stored-loans/1
# -> {"id":1,"applicantName":"Bob","age":40,"creditScore":790,"amount":85000.0,
#     "approved":true,"decisionReason":"Approved for premium credit","interestRate":5.2}

# 4. Missing ID -> 404
curl -s -X POST http://localhost:8081/api/stored-loans/999999/assess
# -> {"type":"about:blank","title":"Resource not found","status":404,...}
```

---

## 6. Module B — Rule units in a Spring service (`:8082`, pp. 33–34)

### What to look at

* `unit/LoanUnit.java` — implements `RuleUnitData`, exposes `DataStore<LoanApplication> applications` plus plain
  `maxAmount` and `minCreditScore` fields populated from `LoanProperties` on each request.
* `unit/LoanUnit.drl` — `unit LoanUnit;` (no `kmodule.xml`), rules use OOPath `/applications[ ... ]` and call
  `applications.update($a)`, plus queries `FindApproved`, `FindRejected`, `FindAll`.
* `service/LoanUnitService.java` — `RuleUnitProvider.get().createRuleUnitInstance(unit)` in try-with-resources,
  copies caller inputs first so store updates never mutate caller-owned objects across calls, and runs
  `instance.executeQuery("FindApproved").toList("$a")` (book's approach) or `instance.fire()` (for `/evaluate`).
* `config/LoanProperties.java` — `@ConfigurationProperties(prefix = "loan.rules")` (`max-amount`, `min-credit-score`
  in `application.yml`), demonstrating keeping thresholds in config rather than hard-coded in DRL.
* `pom.xml` — includes **`org.drools:drools-wiring-dynamic`**, which is mandatory for runtime rule-unit
  classloading without Kogito codegen (otherwise execution fails with
  `StaticProjectClassLoader$DummyInternalTypesClassLoader` `UnsupportedOperationException`).

### Try it (curl)

```bash
# 1. Approve only matching applications via the FindApproved query
curl -s -X POST http://localhost:8082/api/loan-unit/approve \
  -H "Content-Type: application/json" \
  -d '[
    {"applicant": {"name": "Good", "age": 30, "creditScore": 720}, "amount": 30000},
    {"applicant": {"name": "LowScore", "age": 30, "creditScore": 650}, "amount": 10000},
    {"applicant": {"name": "Big", "age": 30, "creditScore": 750}, "amount": 90000}
  ]'
# -> only "Good" is returned (approved=true, reason="Auto-approved")

# 2. Evaluate all applications and inspect every decision reason
curl -s -X POST http://localhost:8082/api/loan-unit/evaluate \
  -H "Content-Type: application/json" \
  -d '[
    {"applicant": {"name": "Good", "age": 30, "creditScore": 720}, "amount": 30000},
    {"applicant": {"name": "LowScore", "age": 30, "creditScore": 650}, "amount": 10000},
    {"applicant": {"name": "Big", "age": 30, "creditScore": 750}, "amount": 90000}
  ]'
# -> 3 items: "Auto-approved", "Credit score below 700", "Amount exceeds limit of 50000"

# 3. Inspect the bound configuration properties
curl -s http://localhost:8082/api/loan-unit/config
# -> {"maxAmount":50000,"minCreditScore":700}
```

To override limits at startup (covered by `LoanUnitConfigurationOverrideIT`):

```bash
java -jar approach-b-rule-units/target/approach-b-rule-units-1.0.0-SNAPSHOT.jar --loan.rules.max-amount=75000
```

---

## 7. Module C — Kogito on Spring Boot (`:8083`, pp. 34–37)

### What to look at

* `src/main/resources/Loan approval.dmn` — namespace `https://example.com/dmn/loan`, name `Loan approval`:
  * Inputs: `Applicant` (structured type with `Age`, `Credit score`) and `Requested amount`.
  * Decision `Risk category` (UNIQUE hit policy):
    * `Credit score >= 750` and `Requested amount <= 50000` → `"Low"`
    * `Credit score >= 750` and `Requested amount > 50000` → `"Medium"`
    * `Credit score` in `[650..750)` → `"Medium"`
    * `Credit score < 650` → `"High"`
  * Decision `Approval` (boolean): Low → `true`; Medium and `Requested amount <= 50000` → `true`; else `false`.
  * Decision `Approval reason` (string): `if Approval then "Approved (" + Risk category + " risk)" else "Declined (" + Risk category + " risk)"`.
  * Decision service **`Loan scoring service`** outputting `Approval` and `Approval reason`.
* `src/main/java/com/example/scoring/unit/BatchLoanUnit.java` + `src/main/resources/com/example/scoring/unit/BatchLoanUnit.drl`
  — a `RuleUnitData` rule unit compiled by Kogito codegen, whose queries Kogito automatically exposes as REST endpoints
  (`/find-approved`, `/find-approved/first`).
* `config` / application class `DecisionServiceApplication.java` — lists the concrete generated packages in
  `scanBasePackages` (see [Gotcha #1](#9-drools--kogito-1020--spring-boot-35-gotchas)).
* `application.properties` — sets `org.kie.dmn.runtime.typecheck=true` (required at **build time** by Kogito codegen)
  and exposes Actuator `health,info,metrics,prometheus`.
* `pom.xml` — `drools-decisions-spring-boot-starter`, `drools-rules-spring-boot-starter`, Actuator,
  `kie-addons-springboot-monitoring-prometheus`, `micrometer-registry-prometheus`, test-scoped
  `kogito-scenario-simulation`, and `kogito-maven-plugin` with `<extensions>true</extensions>` plus explicit
  `generateModel` execution.

### Generated endpoints (from `Loan approval.dmn`)

For the book's curl payload `{"Applicant": {"Age": 34, "Credit score": 740}, "Requested amount": 20000}`:

```bash
# 1. Evaluate the whole DMN model (inputs echoed back + all decisions)
curl -s -X POST "http://localhost:8083/Loan%20approval" \
  -H "Content-Type: application/json" \
  -d '{"Applicant": {"Age": 34, "Credit score": 740}, "Requested amount": 20000}'
# -> {"Requested amount":20000,"Risk category":"Medium","Approval reason":"Approved (Medium risk)",
#     "Approval":true,"Applicant":{"Credit score":740,"Age":34}}

# 2. DMNResult variant (decision results + context + messages)
curl -s -X POST "http://localhost:8083/Loan%20approval/dmnresult" \
  -H "Content-Type: application/json" \
  -d '{"Applicant": {"Age": 34, "Credit score": 740}, "Requested amount": 20000}'

# 3. DMN decision service endpoint (<decisionService> in the .dmn file) and its /dmnresult variant
curl -s -X POST "http://localhost:8083/Loan%20approval/Loan%20scoring%20service" \
  -H "Content-Type: application/json" \
  -d '{"Applicant": {"Age": 34, "Credit score": 740}, "Requested amount": 20000}'
# -> {"Requested amount":20000,"Approval reason":"Approved (Medium risk)","Approval":true,"Applicant":{...}}

curl -s -X POST "http://localhost:8083/Loan%20approval/Loan%20scoring%20service/dmnresult" \
  -H "Content-Type: application/json" \
  -d '{"Applicant": {"Age": 34, "Credit score": 740}, "Requested amount": 20000}'

# 4. Fetch the raw DMN XML definition
curl -s "http://localhost:8083/Loan%20approval"
```

> Kogito 10.2.0 exposes `POST` on the model root, `/dmnresult`, and **one sub-path per `<decisionService>`**
> (plus each decision service's `/dmnresult`). Individual `<decision>` elements such as `Risk category` are
> **not** given standalone sub-paths — calling `POST /Loan%20approval/Risk%20category` returns 404. Read single
> decision outputs from the root response JSON or from `decisionResults` in `/dmnresult`.

### Calling DMN from our own Java code (`DecisionModels` facade, p. 36)

`ScoringFacade` injects Kogito's `DecisionModels`, looks up
`models.getDecisionModel("https://example.com/dmn/loan", "Loan approval")`, evaluates it with
`model.evaluateAll(model.newContext(inputs))`, checks `r.hasErrors()`, and `ScoringController` exposes it with
clean RFC 7807 error responses (`ProblemDetail` with title `DMN input validation failed` on HTTP 400):

```bash
# Approval output only
curl -s -X POST http://localhost:8083/api/scoring/approval \
  -H "Content-Type: application/json" \
  -d '{"Applicant": {"Age": 34, "Credit score": 740}, "Requested amount": 20000}'
# -> {"Approval":true}

# All three decisions
curl -s -X POST http://localhost:8083/api/scoring/evaluate \
  -H "Content-Type: application/json" \
  -d '{"Applicant": {"Age": 60, "Credit score": 600}, "Requested amount": 10000}'
# -> {"Approval":false,"Approval reason":"Declined (High risk)","Risk category":"High"}

# Wrong input type ("Credit score" as text) -> HTTP 400 with DMN type error message
curl -s -i -X POST http://localhost:8083/api/scoring/approval \
  -H "Content-Type: application/json" \
  -d '{"Applicant": {"Age": 34, "Credit score": "seven hundred forty"}, "Requested amount": 20000}'
# -> HTTP/1.1 400 ... {"type":"about:blank","title":"DMN input validation failed","status":400,
#    "detail":"DMN evaluation failed: ... is not allowed by the declared type ..."}
```

> **Why does `/Loan%20approval` behave differently for `"Credit score": "seven hundred forty"`?**
> Kogito's generated `Loan_32approvalResource` parses the body via `DMNJSONUtils.ctx(...)` →
> `DynamicDMNContextBuilder.populateContextWith(...)`, which converts an unparseable number inside a nested
> input object to `null` *before* evaluation. FEEL comparisons with `null` then evaluate to `null` without
> raising a DMN type error, so `/Loan%20approval` returns **HTTP 200 with `null` decisions**. Our `ScoringFacade`
> passes the raw map into `DecisionModel.newContext(inputs)`, where runtime `typecheck=true` checks declared
> DMN types and emits `DMNMessage.ERROR` (`hasErrors() == true`), which `ScoringController` maps to **400**.
> Both behaviors are explicitly asserted in `LoanApprovalKogitoIT`, and `LoanApprovalDmnUnitTest` proves
> `DMNRuntime` with `RuntimeTypeCheckOption(true)` flags the raw bad input.

### Rule unit query endpoint (p. 36)

Kogito generates REST endpoints for each query in `BatchLoanUnit.drl` (`FindApproved` → `/find-approved`), accepting
the unit's data sources as JSON (`DataStore` serializes as a JSON array under the store's property name):

```bash
curl -s -X POST http://localhost:8083/find-approved \
  -H "Content-Type: application/json" \
  -d '{"applications": [
        {"age": 34, "creditScore": 740, "amount": 20000},
        {"age": 16, "creditScore": 800, "amount": 1000},
        {"age": 40, "creditScore": 720, "amount": 30000}
      ]}'
# -> returns the 2 approved applications (ages 34 and 40)
```

### Monitoring / Actuator

```bash
curl -s http://localhost:8083/actuator/health
# -> {"status":"UP","components":{...}}

curl -s http://localhost:8083/actuator/metrics

# After making at least one decision REST call:
curl -s http://localhost:8083/actuator/prometheus
# Contains standard Micrometer metrics plus Kogito's REST execution timers (api_execution_elapsed_*, etc.)
```

> **Tracing add-on intentionally omitted:** the book (p. 36) lists `kie-addons-springboot-tracing-decision` for audit
> traces. In 10.2.0, `SpringBootDecisionTracingConfiguration` **requires Kafka**
> (`kogito.addon.tracing.decision.kafka.bootstrapAddress`) and fails application startup with
> `Could not resolve placeholder 'kogito.addon.tracing.decision.kafka.bootstrapAddress'` when no broker is configured.
> It was left out so all three services run out of the box with zero external infrastructure. To enable it with a
> running Kafka broker, add that dependency to `approach-c-kogito/pom.xml` and set
> `kogito.addon.tracing.decision.kafka.bootstrapAddress=localhost:9092` in `application.properties`.

---

## 8. Testing levels (pages 36–37)

The book recommends two test levels plus `.scesim` scenarios; all three are implemented and run in one `mvn verify`:

1. **Level 1 — Rules/DMN alone, no Spring context** (run in milliseconds, cover every rule):
   * Module A: `LoanRulesTest` builds a `KieBase` in `@BeforeAll` from `loan.drl` and `loan-risk.dmn` via
     `KieFileSystem` + `ExecutableModelProject` and tests every rule branch plus the DMN `Risk category` table.
   * Module B: `LoanUnitRulesTest` creates `LoanUnit` instances and runs them through `RuleUnitProvider` with no Spring.
   * Module C: `LoanApprovalDmnUnitTest` loads `Loan approval.dmn` from the classpath with
     `DMNRuntimeBuilder.fromDefaults().setOption(new RuntimeTypeCheckOption(true))` and tests Low / Medium /
     High / boundary / typecheck error cases.
2. **DMN `.scesim` scenario tests** (page 37):
   * File: `approach-c-kogito/src/test/resources/loan-approval.scesim` (4 scenarios covering Low, Medium, High,
     and the Medium + large-amount decline boundary).
   * Engine: `org.kie.kogito:kogito-scenario-simulation` (test scope, explicit `<version>${kogito.version}</version>`
     because it is not managed by `kogito-spring-boot-bom`) registers **`TestScenarioEngine`** with JUnit Platform.
   * Activator: `LoanApprovalScesimTest` is annotated with
     `@org.drools.scenariosimulation.backend.runner.TestScenarioActivator` and has one ordinary `@Test` method so
     Surefire submits a `ClassSelector` that the engine scans for (it executes every `.scesim` file in the module,
     skipping `/target/`).
3. **Level 2 — Service slice with `@SpringBootTest` + `@AutoConfigureMockMvc`** (`*IT`, run by Failsafe in `mvn verify`):
   * `LoanControllerIT` (A): book's `approvesGoodCredit` plus rejection, risk-score DMN, and validation cases.
   * `LoanAssessmentServiceIT` (A): JPA lifecycle create → assess → reload (asserts persisted decision and
     `RiskFlag` output) and 404 handling.
   * `LoanUnitControllerIT` (B) and `LoanUnitConfigurationOverrideIT` (B): rule-unit REST endpoints and
     `@SpringBootTest(properties = "loan.rules.max-amount=75000")` configuration override.
   * `LoanApprovalKogitoIT` (C): generated DMN model endpoint, `/dmnresult`, `<decisionService>` endpoint, `ScoringFacade`
     endpoints, `typecheck=true` 400 behavior vs generated endpoint coercion, `/find-approved` rule-unit query
     endpoint, and Actuator `/health` + `/actuator/prometheus`.

---

## 9. Integration pitfalls checklist (pages 38–39)

The five pitfalls listed on pages 38–39 and how this codebase handles each one:

1. **Sharing a `KieSession` between requests** — Sessions are not thread-safe and accumulate facts. One session
   per request, always disposed: `LoanDecisionService.decide` and `LoanAssessmentService.assess` both create a
   local `KieSession` and dispose it in `finally`. (Rule units use a fresh `RuleUnitInstance` in try-with-resources.)
2. **Building the `KieBase` per request** — Compilation takes hundreds of milliseconds to seconds. Module A builds
   its `KieBase` once at startup as a singleton `@Bean` in `DroolsConfig`. Kogito (module C) compiles models at
   build time via `kogito-maven-plugin` and reuses singleton generated `DecisionModel` instances.
3. **Calling Spring beans from rules** — Rules never inject or call repositories/services. The only global is the
   SLF4J `Logger` (`global org.slf4j.Logger log`). Side effects like treasury review flags are emitted as
   **`RiskFlag` result facts** (`insert( new RiskFlag(...) )`), collected by the service *after* `fireAllRules()`
   (before `session.dispose()`), and acted on in Java. `LoanDecisionService` and `LoanAssessmentService` both do this.
4. **JPA entities as facts** — Lazy-loading proxies and `equals`/`hashCode` surprises cause missed matches or
   accidental writes. Module A maps `LoanEntity` to plain `LoanApplication` facts after a fetch-join
   (`findWithApplicantById`) and copies `approved`/`decisionReason`/`interestRate` back explicitly in a
   `@Transactional` service method. `open-in-view` is `false`.
5. **Changing rules at runtime** — None of the sample endpoints recompile rules on a request thread. If you add
   database-driven rule updates later, follow the book's guidance: rebuild the `KieContainer` on a background
   thread and atomically swap an `AtomicReference<KieBase>` so in-flight sessions finish on the old `KieBase`.
   Never rebuild a shared `KieBase` while requests are using it.

Additional production-adjacent guard used in this sample: `session.fireAllRules(1_000)` caps agenda firings so a
runaway rule loop cannot spin indefinitely on a request thread.

---

## 10. Drools / Kogito 10.2.0 + Spring Boot 3.5 gotchas (found and verified in this build)

Several details in the chapter's short snippets or in older Kogito guides need adjustment on **Drools/Kogito
10.2.0** with **Spring Boot 3.5.10**. Every item below was reproduced and solved in this project.

1. **Book's `"http*"` wildcard in `scanBasePackages` does not match any package.**
   The book suggests `scanBasePackages = {"com.example", "org.kie.kogito.**", "http*"}` for the generated DMN
   classes. Spring turns `"http*"` into `classpath*:http*/...` and calls `ClassLoader.getResources("http*/...")`,
   which looks for a **literal directory named `http*`** (`ClassLoader` resource lookup only expands wildcards
   *after* a literal root path segment). Additionally, a DMN namespace starting with `https://` is encoded by
   Kogito to Java package **`https_58_47_47...`** (starting with `https`, not `http`).
   **Fix:** list the concrete namespace package explicitly — here:
   `"https_58_47_47example_46com_47dmn_47loan"` (alongside `"com.example"`, `"org.kie.kogito.app"`, `"org.kie.kogito.**"`).
   Without it, the generated `*Resource` REST controllers are not picked up by Spring component scanning.

2. **`org.kie.dmn.runtime.typecheck=true` must be in `application.properties` (not only `.yml`).**
   Kogito's `DecisionCodegen` reads build properties at *Maven build time* from `application.properties`
   (`KogitoBuildContext.getPropertiesMap()`). Putting it only in `application.yml` does not enable codegen-time
   runtime type checking. Module C therefore uses `application.properties` for this setting.

3. **`DMNJSONUtils.ctx` coercion vs `DecisionModel` typecheck on generated REST endpoints.**
   Covered in detail in section 7: Kogito's generated REST resource coerces bad leaf strings inside nested input
   maps to `null` before FEEL evaluation (producing HTTP 200 + `null` decisions even with `typecheck=true`), whereas
   calling `DecisionModel.evaluateAll(model.newContext(rawMap))` directly produces DMN type errors
   (`hasErrors() == true`). Do not assume `/ModelName` returns 4xx/5xx for malformed leaf strings.

4. **`kie-addons-springboot-tracing-decision` requires Kafka.**
   Including it without `kogito.addon.tracing.decision.kafka.bootstrapAddress` fails Spring context startup.
   Omitted here; see section 7 for how to add it back when a Kafka broker is available.

5. **`kogito-maven-plugin` 10.2.0 needs an explicit `generateModel` execution, and its default phase matters.**
   Version 10.2.0 ships `META-INF/maven/plugin.xml` **without** lifecycle-mapping metadata, so `<extensions>true</extensions>`
   alone does not bind any goal. You must also declare:
   ```xml
   <executions>
     <execution>
       <id>generate-model</id>
       <goals><goal>generateModel</goal></goals>
     </execution>
   </executions>
   ```
   Its default phase is **`process-classes`** (after `compile`). That ordering is essential when a rule unit class
   like `BatchLoanUnit` is hand-written in `src/main/java`: `javac` compiles `RuleUnitData` first, and codegen then
   finds it on the classpath to generate the `.drl` rule-unit code and query REST resources. Moving `generateModel`
   to `generate-sources` breaks compilation because `BatchLoanUnit.class` does not exist yet.

6. **DMN 1.5 XML constraints enforced by Kogito 10.2.0 codegen.**
   * `<decisionService>` must declare `<variable name="Loan scoring service"/>` (or appropriate variable name).
   * Inside `<decisionService>`, `<output>` elements may only carry `id` and `label` (and optionally `label` /
     child `<outputDecision>` references) — adding `name` or `typeRef` to `<output>` fails DMN XSD validation.
   * `typeRef` belongs on `<decision><variable name="..." typeRef="..."/></decision>`, not on `<output>`.

7. **FEEL string concatenation: use `+`, not `concatenate(...)`.**
   In Drools 10.2.0's FEEL engine, `concatenate("a", "b")` returned a collection/list result in our expression and
   failed string type checking for `Approval reason`. Standard FEEL `+` (`"Approved (" + Risk category + " risk)"`)
   works cleanly for strings.

8. **Approach A executable model & fat-jar `KieFileSystem` loading.**
   * With `drools-engine` (no `drools-mvel`), call `ks.newKieBuilder(kfs).buildAll(ExecutableModelProject.class)`;
     bare `buildAll()` requires MVEL support not on the classpath.
   * Spring's `PathMatchingResourcePatternResolver` does not expand `{drl,dmn,xlsx}` brace alternation — use three
     separate Ant patterns: `classpath*:rules/**/*.drl`, `classpath*:rules/**/*.xlsx`, `classpath*:rules/**/*.dmn`.
   * Read `Resource` bytes and call `kfs.write(pathInKfs, bytes)` rather than passing `File` paths, so `KieFileSystem`
     works identically in exploded classes and inside `BOOT-INF/classes` of an executable jar (verified live).
   * Set `global org.slf4j.Logger log;` in DRL and call `kieSession.setGlobal("log", log)` before `insert(...)`, or
     rules that call `log.info(...)` throw `NullPointerException`.

9. **Approach B runtime rule units require `org.drools:drools-wiring-dynamic`.**
   `drools-ruleunits-engine` alone compiles rules, but executing them through `RuleUnitProvider` outside Kogito
   codegen hits `StaticProjectClassLoader$DummyInternalTypesClassLoader` throwing `UnsupportedOperationException`
   when wiring typed project classes. Adding `org.drools:drools-wiring-dynamic` (managed by `drools-bom`) fixes it.

10. **MockMvc URL-encoding trap for DMN names with spaces.**
    `mvc.perform(post("/Loan%20approval"))` treats the string as an unencoded URI template and encodes `%` to `%25`,
    producing `Request URI = /Loan%2520approval` and a 404. Use **`post(URI.create("/Loan%20approval"))`**.
    Real `curl` / HTTP clients with `"http://localhost:8083/Loan%20approval"` work normally.

11. **`/actuator/prometheus` returns 404 in `@SpringBootTest` + MockMvc unless observability export is re-enabled.**
    `@SpringBootTest` automatically registers Spring Boot's `DisableObservabilityContextCustomizer`, which sets
    `management.defaults.metrics.export.enabled=false`. Because `PrometheusMetricsExportAutoConfiguration` is
    guarded by `@ConditionalOnEnabledMetricsExport`, the **`PrometheusScrapeEndpoint` bean is never created in
    tests** (confirmed with `--debug` condition evaluation report: `Did not match: management.defaults.metrics.export.enabled
    is considered false`), even though `management.endpoints.web.exposure.include` lists `prometheus` and real Tomcat
    serves `/actuator/prometheus` with HTTP 200. Health/metrics still work, which makes this confusing.
    **Fix:** annotate the integration test with
    `@AutoConfigureObservability(metrics = true, tracing = false)` from
    `org.springframework.boot.test.autoconfigure.actuate.observability`. (Also assert `api_execution_elapsed`
    in the scrape *after* making a decision request so Kogito's execution timer metrics are populated.)

12. **Micrometer version alignment between Kogito BOM and Spring Boot 3.5.10.**
    `drools-bom` / `kogito-spring-boot-bom` 10.2.0 pin Micrometer `1.14.x`, which otherwise overrides Spring Boot
    3.5.10's Micrometer `1.15.x` and mixes `micrometer-core` 1.14.12 with `micrometer-observation` 1.15.8.
    Module C imports `io.micrometer:micrometer-bom` with `${micrometer.version}` (from `spring-boot-dependencies`)
    **first** in `<dependencyManagement>` (Maven uses the first matching managed version), before `kogito-spring-boot-bom`.

13. **`.scesim` execution and authoring details.**
    * `kogito-scenario-simulation` is not version-managed by `kogito-spring-boot-bom` — give it `<version>${kogito.version}</version>`.
    * When generating `.scesim` programmatically with `ScenarioSimulationXMLPersistence`, `model.setBackground(new Background())`
      must be non-null or marshalling/execution fails, and literal values use FEEL syntax (strings quoted as `"\"Medium\""`,
      numbers and booleans unquoted). Always verify generated files by round-tripping with `unmarshal` and running `mvn test`.
    * Query results from rule-unit REST endpoints can come back in non-deterministic iteration order — assert with
      order-independent JsonPath filters like `$[?(@.age == 34)].approved` rather than positional indices.
