# Red-Green-Refactor: result calculation

**Feature:** turn a student's marks into a percentage, a letter grade and a pass/fail outcome
(`result-generation/.../ResultCalculator.java`).

**Rules:** A ≥ 85, B ≥ 70, C ≥ 60, D ≥ 50 (pass mark), F < 50. Percentage rounded to
2 decimal places. Reject total ≤ 0, negative marks, and marks above the total.

Each phase is its own commit on branch `feature/result-generation`, so the cycle can be
checked in the git history.

| Phase | Commit | What changed | `mvn test` result |
|---|---|---|---|
| 🔴 RED | `e7ca9f7` | `ResultCalculatorTest` written first; `calculate()` is a stub that throws `UnsupportedOperationException` | **17 run, 3 failures, 14 errors — BUILD FAILURE** |
| 🟢 GREEN | `69aa617` | Simplest code that passes: one combined validation check and an if/else grade ladder | **17 run, 0 failures — BUILD SUCCESS** |
| 🔵 REFACTOR | `aa19259` | Thresholds moved into the `Grade` enum (`Grade.forPercentage`), pass mark named, one message per validation rule, rounding extracted | **17 run, 0 failures — BUILD SUCCESS** |

## Test design (Lab 10, sections 3.1–3.2)

Equivalence partitions and boundary values for an exam out of 100:

| Partition | Inputs tested | Expected |
|---|---|---|
| Invalid total | total = 0 | `IllegalArgumentException` |
| Invalid obtained | −1, 11 of 10 | `IllegalArgumentException` |
| Grade A / B boundary | 85, 84 | A, B |
| Grade B / C boundary | 70, 69 | B, C |
| Grade C / D boundary | 60, 59 | C, D |
| Pass boundary (D / F) | 50, 49, 49.99 | D pass, F fail, F fail |
| Lowest score | 0 | F |
| Rounding | 2 of 3 | 66.67 % |
| Partial marks | 7.5 of 10 | 75 %, B |

## Output excerpts

RED:
```
[ERROR] Tests run: 17, Failures: 3, Errors: 14, Skipped: 0 <<< FAILURE! -- in com.exam.result.ResultCalculatorTest
[ERROR] com.exam.result.ResultCalculatorTest.fullMarksGiveHundredPercentAndGradeA <<< ERROR!
java.lang.UnsupportedOperationException: Not implemented yet
[ERROR] com.exam.result.ResultCalculatorTest.zeroTotalMarksIsRejected <<< FAILURE!
Unexpected exception type thrown, expected: <IllegalArgumentException> but was: <UnsupportedOperationException>
```

GREEN:
```
[INFO] Tests run: 17, Failures: 0, Errors: 0, Skipped: 0 -- in com.exam.result.ResultCalculatorTest
[INFO] BUILD SUCCESS
```

REFACTOR:
```
[INFO] Tests run: 17, Failures: 0, Errors: 0, Skipped: 0 -- in com.exam.result.ResultCalculatorTest
[INFO] BUILD SUCCESS
```
