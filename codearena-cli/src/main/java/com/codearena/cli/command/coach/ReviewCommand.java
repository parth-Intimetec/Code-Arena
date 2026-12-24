package com.codearena.cli.command.coach;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.learning.SubmissionAiReviewResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

@Command(name = "review", description = "Request advisory AI review of a past submission.")
public class ReviewCommand implements Callable<Integer> {

    private final CliContext context;

    @Parameters(index = "0", description = "Submission ID.")
    private long submissionId;

    public ReviewCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        SubmissionAiReviewResponse review = context.apiClient().reviewSubmission(submissionId);
        context.printOut(context.learningRenderer().renderReview(review));
        return 0;
    }
}
