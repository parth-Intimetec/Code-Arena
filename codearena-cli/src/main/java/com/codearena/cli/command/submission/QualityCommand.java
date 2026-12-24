package com.codearena.cli.command.submission;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.quality.SubmissionQualityReportResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

@Command(name = "quality", description = "Show AST static code quality report for a submission.")
public class QualityCommand implements Callable<Integer> {

    private final CliContext context;

    @Parameters(index = "0", description = "Submission ID.")
    private long submissionId;

    public QualityCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        SubmissionQualityReportResponse report =
                context.apiClient().getSubmissionQuality(submissionId);
        context.printOut(context.submissionRenderer().renderQuality(report));
        return 0;
    }
}
