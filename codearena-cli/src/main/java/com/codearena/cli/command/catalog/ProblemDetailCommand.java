package com.codearena.cli.command.catalog;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.problem.ProblemDetailResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

@Command(name = "problem", description = "Show problem statement, constraints, and sample cases.")
public class ProblemDetailCommand implements Callable<Integer> {

    private final CliContext context;

    @Parameters(index = "0", description = "Problem ID.")
    private long problemId;

    public ProblemDetailCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        ProblemDetailResponse problem = context.apiClient().getProblem(problemId);
        context.printOut(context.catalogRenderer().renderProblemDetail(problem));
        return 0;
    }
}
