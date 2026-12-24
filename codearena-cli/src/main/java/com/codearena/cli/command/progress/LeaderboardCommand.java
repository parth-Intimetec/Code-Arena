package com.codearena.cli.command.progress;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.learning.LeaderboardEntryResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "leaderboard", description = "View the CodeArena rating leaderboard.")
public class LeaderboardCommand implements Callable<Integer> {

    private final CliContext context;

    @Option(names = "--page", defaultValue = "0", description = "Zero-based page index.")
    private int page;

    public LeaderboardCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        PageResponse<LeaderboardEntryResponse> slice = context.apiClient().getLeaderboard(page, 20);
        context.printOut(context.learningRenderer().renderLeaderboard(slice));
        return 0;
    }
}
