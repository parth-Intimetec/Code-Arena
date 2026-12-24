package com.codearena.cli.command.submission;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.submission.SubmissionSummaryResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "submissions", description = "List your recent submission history.")
public class SubmissionsCommand implements Callable<Integer> {

    private final CliContext context;

    @Option(names = "--page", defaultValue = "0", description = "Zero-based page index.")
    private int page;

    public SubmissionsCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        PageResponse<SubmissionSummaryResponse> slice =
                context.apiClient().listSubmissions(page, 20);
        context.printOut(context.submissionRenderer().renderSummaryList(slice));
        return 0;
    }
}
