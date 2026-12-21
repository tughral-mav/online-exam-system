package com.exam.app;

import com.exam.submission.SubmissionStatus;
import java.util.Map;

/** What happened during a {@link ConcurrencyDemo} run. */
public record DemoReport(int students, Map<SubmissionStatus, Integer> receiptsByStatus,
                         int resultsGenerated, Map<String, Integer> processedByWorker, long elapsedMillis) {

    public int count(SubmissionStatus status) {
        return receiptsByStatus.getOrDefault(status, 0);
    }

    /** Accurate when every accepted submission produced exactly one result. */
    public boolean resultsMatchAcceptedSubmissions() {
        return resultsGenerated == count(SubmissionStatus.ACCEPTED);
    }
}
