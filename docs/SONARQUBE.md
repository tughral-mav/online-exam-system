# SonarQube code-quality analysis

Two tools from Lab 10 (section 8) were used:

1. **SonarQube for IDE** (the `SonarSource.sonarlint-vscode` extension in VS Code). It flags
   issues in the editor while code is written. It reported **java:S2160** and **java:S6213**,
   which were fixed before the server scan.
2. **SonarQube Community Build 26.12** running locally, scanned with the
   `sonar-maven-plugin`. JaCoCo provides test coverage for every module.

```bash
mvn clean verify sonar:sonar -Dsonar.host.url=http://localhost:9000 -Dsonar.token=<token>
```

The project was analysed with the built-in **"Sonar way comprehensive"** Java quality
profile (608 rules). The default "Sonar way core" profile in this version reported no issues
at all, so the stricter profile was chosen to give the review real value.

## Before and after

The *before* scan is of the code as committed before the fixes. The *after* scan is of the
code with the fixes applied.

| Measure | Before | After |
|---|---|---|
| Quality gate | ❌ **Failed** (new issues > 0) | ✅ **Passed** |
| Bugs / reliability issues | 0 | 0 |
| Vulnerabilities / security issues | 0 | 0 |
| Security hotspots | 0 | 0 |
| Code smells / maintainability issues | **4** | **0** open (2 accepted with justification) |
| Maintainability / reliability / security rating | A / A / A | A / A / A |
| Duplicated lines | 0.0 % | 0.0 % |
| Test coverage (JaCoCo) | 78.1 % | 77.6 % |
| Unit + system tests | 72 passed | 72 passed |

Coverage moved by 0.5 points only because the new `equals`/`hashCode` lines in
`AdjustableClock` (the S2160 fix) are not exercised by a test.

## Issues found and how they were handled

| Rule | File | Issue | Resolution |
|---|---|---|---|
| java:S6213 | `ResultRepository.java` | Method named `record`, a restricted identifier since Java 16, which makes the code harder to read | **Fixed**: renamed to `save(...)`, with callers and tests updated |
| java:S2160 | `AdjustableClock.java` | Subclass of `Clock` adds state (`now`) but does not override `equals` | **Fixed**: added `equals`/`hashCode` based on identity, with a comment explaining why. Each clock moves independently, so two clocks showing the same time now are not interchangeable. |
| java:S106 | `ExamApplication.java` | Uses `System.out` instead of a logger | **Accepted** in SonarQube, with a comment. This is the command-line entry point, and printing the startup URL and the `--demo` report is its job. A logger would add timestamps and levels to user-facing output. The library code logs with `java.util.logging`. |
| java:S2925 | `AnswerEvaluatorTest.java` | `Thread.sleep()` in a test | **Accepted** in SonarQube, with a comment. The sleep simulates a slow marking (AI) service so that scoring calls overlap and the semaphore cap can be checked. It is not used to wait for results; the test waits with `CompletableFuture.allOf(...).get(timeout)`. |

## Dashboard after the fixes

Overall code: 0 open issues, A ratings, 77.6 % coverage, 0 % duplication, quality gate passed.

![SonarQube overall code](images/sonarqube-overall.png)

New-code view (quality gate conditions):

![SonarQube dashboard](images/sonarqube-dashboard.png)
