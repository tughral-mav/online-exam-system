# Online Examination System

SE423L Software Construction and Development Lab, Reg. No. 2023532.

A simple online examination system that lets many students submit at the same time. It
accepts each student's answers once, enforces the exam deadline, marks the answers
automatically and publishes results.

## Run it

Requires Java 17+ and Maven.

```bash
mvn clean package                              # compile, run all tests, build the jar
java -jar exam-app/target/exam-app.jar         # web app at http://localhost:8080
java -jar exam-app/target/exam-app.jar --demo  # console demo of concurrent submissions
```

The web app has three tabs:

- **Take Exam:** enter a student ID (`2023532`, or `S001` to `S050`), answer, then submit.
- **Results:** marks, percentage, grade and pass/fail. The tab refreshes itself.
- **Concurrency Demo:** pick a number of students and run them all at once.

![Take Exam tab](docs/images/ui-take-exam.png)

## Modules

| Module | Responsibility | Depends on |
|---|---|---|
| `student-management` | Students and enrolment (`StudentRegistry`) | — |
| `examination-management` | Exams, questions, submission window / deadline (`Exam`, `ExamCatalog`) | — |
| `submission-processing` | Accepting submissions: deadline + duplicate checks, queueing (**producer**) | student, examination |
| `result-generation` | Marking answers and storing results (**consumer**) | examination, submission |
| `exam-app` | Wires the modules together; web frontend; demo; system tests | all |

Each module has one job (high cohesion). Modules talk only through small public types, for
example `StudentDirectory`, `SubmissionQueue` and `AnswerScorer` (low coupling), and the
dependencies have no cycles.

## How the requirements are met

```
students ──submit──▶ SubmissionService ──put──▶ SubmissionQueue ──take──▶ EvaluationWorkerPool
(many threads)       deadline + duplicate       bounded BlockingQueue     fixed thread pool
                     checks                                               │
                                                     AnswerEvaluator ◀────┘
                                                     CompletableFuture per question
                                                     Semaphore caps concurrent scoring
                                                              │
                                                              ▼
                                                     ResultRepository (one result per student)
```

| Requirement | Where |
|---|---|
| Thread pools / ExecutorService | `EvaluationWorkerPool` (consumer pool), `ExamSystem` (evaluation pool), `WebServer` (request pool) |
| CompletableFuture for evaluation and results | `AnswerEvaluator.evaluate`: `supplyAsync` per question, then `allOf`, `thenApply`; `EvaluationWorkerPool`: `thenAccept`, `exceptionally` |
| Producer-consumer | `SubmissionService` (producer), `SubmissionQueue` (bounded `BlockingQueue`), `EvaluationWorkerPool` (consumers) |
| Locks / semaphores, duplicate prevention | `DuplicateSubmissionGuard` (`ReentrantLock`), `ResultRepository` (`ReentrantReadWriteLock`, `putIfAbsent`), `AnswerEvaluator` (`Semaphore`) |
| Exam deadlines | `Exam.windowAt` (deadline inclusive), checked in `SubmissionService` |
| AI-based marking | `AnswerScorer` interface. `KeywordSimilarityScorer` marks short answers by similarity to the model answer, and `ExactMatchScorer` marks MCQs. An LLM-backed scorer could replace them without other changes. |
| Red-Green-Refactor | `ResultCalculator`; see [docs/TDD.md](docs/TDD.md) |
| JUnit system tests | `exam-app/src/test/.../ExamSystemTest.java` |
| Maven build automation | Parent `pom.xml` + 5 modules; Surefire runs tests, Shade builds the runnable jar, JaCoCo measures coverage |
| CI/CD | [.github/workflows/maven-ci.yml](.github/workflows/maven-ci.yml) |
| SonarQube | See below |

## Tests

72 JUnit 5 tests run on every `mvn package`. All pass; see [docs/TEST-RESULTS.md](docs/TEST-RESULTS.md) for the
full results and the concurrency demo output.

| Area | Test class | Covers |
|---|---|---|
| System (end to end) | `ExamSystemTest` | valid submission; unknown student; resubmission; 30 simultaneous duplicates leave 1 result; after, at and before the deadline; full marks, mixed and partial marks; 300 students at once all marked accurately |
| Demo | `ConcurrencyDemoTest` | 100 students: 100 accepted, 20 duplicates, 5 late, 100 results |
| Web | `WebServerTest` | page, exam API without answers, submit/duplicate, HTTP errors |
| Unit | one per module | registry, deadline boundaries, queue, duplicate guard, scorers, async evaluator, semaphore cap, result store, TDD calculator |

## Development workflow

- One branch per feature (`feature/student-management`, `feature/submission-processing`,
  `feature/result-generation`, `ci/github-actions`, ...), merged into `main` with `--no-ff`
  so each feature stays visible in the history.
- Commit messages follow Conventional Commits (`feat:`, `test:`, `refactor:`, `ci:`, `fix:`).
- GitHub Actions builds and tests every push.

## CI pipeline

![Successful GitHub Actions run](docs/images/ci-pipeline-success.png)

## SonarQube

Quality gate passed: 0 open issues, A ratings for security, reliability and maintainability,
0% duplication. Details are in [docs/SONARQUBE.md](docs/SONARQUBE.md).

![SonarQube summary](docs/images/sonarqube-overall.png)
