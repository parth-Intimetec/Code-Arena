package com.codearena.cli.command.progress;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.learning.UserProgressResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;

@Command(name = "progress", description = "View your Elo rating, rank, and topic progress.")
public class ProgressCommand implements Callable<Integer> {

    private final CliContext context;

    public ProgressCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        UserProgressResponse progress = context.apiClient().getProgress();
        context.printOut(context.learningRenderer().renderProgress(progress));
        return 0;
    }
}
