package com.codearena.cli.command.catalog;

import com.codearena.cli.client.ProblemQuery;
import com.codearena.cli.command.CliContext;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.problem.ProblemSummaryResponse;
import java.util.Optional;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "problems", description = "Browse active coding problems.")
public class ProblemsCommand implements Callable<Integer> {

    private final CliContext context;

    @Option(names = "--topic", description = "Filter by topic code (e.g. arrays).")
    private String topic;

    @Option(names = "--difficulty", description = "Filter by EASY, MEDIUM, or HARD.")
    private Difficulty difficulty;

    @Option(names = "--search", description = "Search title/slug text.")
    private String search;

    @Option(names = "--page", defaultValue = "0", description = "Zero-based page index.")
    private int page;

    public ProblemsCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        ProblemQuery query =
                new ProblemQuery(
                        Optional.ofNullable(topic),
                        Optional.ofNullable(difficulty),
                        Optional.ofNullable(search),
                        page,
                        20);
        PageResponse<ProblemSummaryResponse> result = context.apiClient().listProblems(query);
        context.printOut(context.catalogRenderer().renderProblemList(result));
        return 0;
    }
}
