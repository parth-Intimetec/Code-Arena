package com.codearena.cli.command;

import com.codearena.cli.client.CodeArenaApiClient;
import com.codearena.contracts.quality.SubmissionQualityReportResponse;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.contracts.submission.SubmissionSummaryResponse;
import java.util.EnumSet;
import java.util.Set;

public class SubmissionPoller {

    private static final Set<SubmissionStatus> IN_FLIGHT =
            EnumSet.of(
                    SubmissionStatus.QUEUED, SubmissionStatus.COMPILING, SubmissionStatus.RUNNING);

    private final CodeArenaApiClient apiClient;
    private final long pollIntervalMs;
    private final int maxAttempts;

    public SubmissionPoller(CodeArenaApiClient apiClient) {
        this(apiClient, 300L, 100);
    }

    public SubmissionPoller(CodeArenaApiClient apiClient, long pollIntervalMs, int maxAttempts) {
        this.apiClient = apiClient;
        this.pollIntervalMs = pollIntervalMs;
        this.maxAttempts = maxAttempts;
    }

    public SubmissionSummaryResponse awaitTerminal(long submissionId) {
        SubmissionSummaryResponse latest = apiClient.getSubmission(submissionId);
        int attempt = 0;
        while (IN_FLIGHT.contains(latest.status()) && attempt < maxAttempts) {
            pause();
            latest = apiClient.getSubmission(submissionId);
            attempt++;
        }
        return latest;
    }

    public SubmissionQualityReportResponse awaitQuality(long submissionId) {
        SubmissionQualityReportResponse report = apiClient.getSubmissionQuality(submissionId);
        int attempt = 0;
        int qualityAttempts = Math.min(maxAttempts, 12);
        while (!report.analyzed() && attempt < qualityAttempts) {
            pause();
            report = apiClient.getSubmissionQuality(submissionId);
            attempt++;
        }
        return report;
    }

    private void pause() {
        if (pollIntervalMs <= 0) {
            return;
        }
        try {
            Thread.sleep(pollIntervalMs);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
