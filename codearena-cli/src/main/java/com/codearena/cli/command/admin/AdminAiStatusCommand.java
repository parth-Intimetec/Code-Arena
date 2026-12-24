package com.codearena.cli.command.admin;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.learning.AiStatusResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;

@Command(name = "ai-status", description = "Inspect active AI coach provider and breaker state.")
public class AdminAiStatusCommand implements Callable<Integer> {

    private final CliContext context;

    public AdminAiStatusCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        AiStatusResponse status = context.apiClient().getAiStatus();
        context.printOut(context.learningRenderer().renderAiStatus(status));
        return 0;
    }
}
