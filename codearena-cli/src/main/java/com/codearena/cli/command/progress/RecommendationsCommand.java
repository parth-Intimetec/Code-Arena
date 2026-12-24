package com.codearena.cli.command.progress;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.learning.UserRecommendationsResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;

@Command(name = "recommendations", description = "View personalized study recommendations.")
public class RecommendationsCommand implements Callable<Integer> {

    private final CliContext context;

    public RecommendationsCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        UserRecommendationsResponse recommendations = context.apiClient().getRecommendations();
        context.printOut(context.learningRenderer().renderRecommendations(recommendations));
        return 0;
    }
}
