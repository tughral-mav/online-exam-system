# Test execution results

Command: `mvn clean package` (also runs in GitHub Actions on every push).

**72 tests, 0 failures, 0 errors, 0 skipped. BUILD SUCCESS.**

| Module | Test class | Tests | Failures | Errors | Skipped | Time (s) |
|---|---|---|---|---|---|---|
| exam-app | `ConcurrencyDemoTest` | 2 | 0 | 0 | 0 | 0.17 |
| exam-app | `ExamSystemTest` | 11 | 0 | 0 | 0 | 0.07 |
| exam-app | `WebServerTest` | 5 | 0 | 0 | 0 | 0.58 |
| examination-management | `ExamTest` | 9 | 0 | 0 | 0 | 0.07 |
| result-generation | `AnswerEvaluatorTest` | 4 | 0 | 0 | 0 | 0.55 |
| result-generation | `AnswerScorerTest` | 5 | 0 | 0 | 0 | 0.01 |
| result-generation | `ResultCalculatorTest` | 17 | 0 | 0 | 0 | 0.11 |
| result-generation | `ResultRepositoryTest` | 2 | 0 | 0 | 0 | 0.02 |
| student-management | `StudentRegistryTest` | 5 | 0 | 0 | 0 | 0.07 |
| submission-processing | `SubmissionQueueTest` | 3 | 0 | 0 | 0 | 0.06 |
| submission-processing | `SubmissionServiceTest` | 9 | 0 | 0 | 0 | 0.08 |
| **Total** | | **72** | **0** | **0** | **0** | |

## Concurrency demonstration

`java -jar exam-app/target/exam-app.jar --demo`

```
=== Concurrent submission demo ===
Students submitting at the same moment : 200
Accepted                               : 200
Rejected as duplicate                  : 40
Rejected after deadline                : 5
Results generated                      : 200
One result per accepted submission     : YES
Total time                             : 79 ms
Submissions processed by each worker thread:
  evaluation-worker-1    51
  evaluation-worker-2    49
  evaluation-worker-3    51
  evaluation-worker-4    49
```

200 students submit at the same moment from 32 threads. Every 5th student also submits a second time
at the same moment, and all 40 duplicates are rejected. 5 latecomers try after the deadline and are rejected.
Each of the 200 accepted submissions gets exactly one result, and the 4 consumer threads share the work evenly.
