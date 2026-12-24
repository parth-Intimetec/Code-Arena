package com.codearena.cli.command.coach;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.learning.CoachGuidanceResponse;
import com.codearena.contracts.learning.CoachMode;
import com.codearena.contracts.learning.CoachRequest;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

@Command(name = "coach", description = "Request Socratic guided coaching for a problem.")
public class CoachCommand implements Callable<Integer> {

    private final CliContext context;

    @Parameters(index = "0", description = "Problem ID.")
    private long problemId;

    @Option(names = "--level", defaultValue = "1", description = "Hint level (1..4).")
    private int level;

    @Option(names = "--mode", defaultValue = "GUIDED", description = "Coach mode (GUIDED or HINT).")
    private CoachMode mode;

    @Option(names = "--message", defaultValue = "", description = "Optional question or approach.")
    private String message;

    public CoachCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        CoachRequest request = new CoachRequest(mode, message, level);
        CoachGuidanceResponse response = context.apiClient().coachProblem(problemId, request);
        context.printOut(context.learningRenderer().renderGuidance(response));
        return 0;
    }
}
