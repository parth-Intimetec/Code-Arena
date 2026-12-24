package com.codearena.cli.command.submission;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.quality.SubmissionQualityReportResponse;
import com.codearena.contracts.submission.CreateSubmissionRequest;
import com.codearena.contracts.submission.ProgrammingLanguage;
import com.codearena.contracts.submission.SubmissionAcceptedResponse;
import com.codearena.contracts.submission.SubmissionResultResponse;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.contracts.submission.SubmissionSummaryResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

@Command(name = "submit", description = "Submit a local .java solution and display results.")
public class SubmitCommand implements Callable<Integer> {

    private final CliContext context;

    @Parameters(index = "0", description = "Problem ID.")
    private long problemId;

    @Parameters(index = "1", description = "Path to local Solution.java file.")
    private Path filePath;

    public SubmitCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() throws IOException {
        if (!Files.isRegularFile(filePath)) {
            throw new IllegalArgumentException("Source file not found: " + filePath);
        }
        String fileName = filePath.toAbsolutePath().normalize().getFileName().toString();
        String source = readSourceWithoutBom(filePath);
        SubmissionAcceptedResponse accepted = submit(fileName, source);
        SubmissionSummaryResponse summary = context.poller().awaitTerminal(accepted.submissionId());
        renderOutcome(summary);
        return 0;
    }

    private String readSourceWithoutBom(Path path) throws IOException {
        String raw = Files.readString(path, StandardCharsets.UTF_8);
        return raw.startsWith("\uFEFF") ? raw.substring(1) : raw;
    }

    private SubmissionAcceptedResponse submit(String fileName, String source) {
        CreateSubmissionRequest request =
                new CreateSubmissionRequest(problemId, ProgrammingLanguage.JAVA, fileName, source);
        SubmissionAcceptedResponse accepted = context.apiClient().submitCode(request);
        context.io().out().println("Submitted #" + accepted.submissionId() + " -> evaluating...");
        return accepted;
    }

    private void renderOutcome(SubmissionSummaryResponse summary) {
        SubmissionResultResponse result =
                context.apiClient().getSubmissionResult(summary.submissionId());
        context.printOut(context.submissionRenderer().renderResult(result));
        SubmissionQualityReportResponse quality =
                summary.status() == SubmissionStatus.COMPILATION_ERROR
                        ? context.apiClient().getSubmissionQuality(summary.submissionId())
                        : context.poller().awaitQuality(summary.submissionId());
        context.printOut(context.submissionRenderer().renderQuality(quality));
    }
}
