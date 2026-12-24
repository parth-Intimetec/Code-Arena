package com.codearena.cli.command.admin;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.problem.ProblemSummaryResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

@Command(name = "activate", description = "Reactivate a previously deactivated problem.")
public class ActivateProblemCommand implements Callable<Integer> {

    private final CliContext context;

    @Parameters(index = "0", description = "Problem ID.")
    private long problemId;

    public ActivateProblemCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        ProblemSummaryResponse updated = context.apiClient().activateProblem(problemId);
        context.io()
                .out()
                .println(
                        "[OK] Activated problem #"
                                + updated.id()
                                + " ("
                                + updated.slug()
                                + "), active="
                                + updated.active());
        return 0;
    }
}
