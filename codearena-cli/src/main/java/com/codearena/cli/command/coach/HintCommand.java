package com.codearena.cli.command.coach;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.learning.CoachGuidanceResponse;
import com.codearena.contracts.learning.NextHintRequest;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

@Command(name = "hint", description = "Request the next progressive hint for a problem.")
public class HintCommand implements Callable<Integer> {

    private final CliContext context;

    @Parameters(index = "0", description = "Problem ID.")
    private long problemId;

    @Option(names = "--current", defaultValue = "0", description = "Current hint level (0..3).")
    private int currentHintLevel;

    @Option(
            names = "--summary",
            defaultValue = "",
            description = "Optional summary of your attempt.")
    private String summary;

    public HintCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        NextHintRequest request = new NextHintRequest(currentHintLevel, summary);
        CoachGuidanceResponse response = context.apiClient().requestNextHint(problemId, request);
        context.printOut(context.learningRenderer().renderGuidance(response));
        return 0;
    }
}
