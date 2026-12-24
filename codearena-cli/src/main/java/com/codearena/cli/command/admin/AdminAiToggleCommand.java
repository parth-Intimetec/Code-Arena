package com.codearena.cli.command.admin;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.learning.AiStatusResponse;
import com.codearena.contracts.learning.UpdateAiStatusRequest;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "ai-toggle", description = "Toggle the runtime AI coach kill-switch.")
public class AdminAiToggleCommand implements Callable<Integer> {

    private final CliContext context;

    @Option(names = "--enabled", required = true, arity = "1", description = "true or false.")
    private boolean enabled;

    public AdminAiToggleCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        AiStatusResponse status =
                context.apiClient().updateAiStatus(new UpdateAiStatusRequest(enabled));
        context.printOut(context.learningRenderer().renderAiStatus(status));
        return 0;
    }
}
