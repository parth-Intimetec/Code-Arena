package com.codearena.cli.command.submission;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.submission.SubmissionResultResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

@Command(name = "submission", description = "Show detailed verdict and test case results.")
public class SubmissionDetailCommand implements Callable<Integer> {

    private final CliContext context;

    @Parameters(index = "0", description = "Submission ID.")
    private long submissionId;

    public SubmissionDetailCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        SubmissionResultResponse result = context.apiClient().getSubmissionResult(submissionId);
        context.printOut(context.submissionRenderer().renderResult(result));
        return 0;
    }
}
