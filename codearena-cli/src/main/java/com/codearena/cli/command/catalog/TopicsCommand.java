package com.codearena.cli.command.catalog;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.problem.TopicResponse;
import java.util.List;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;

@Command(name = "topics", description = "List all DSA topics in the problem catalog.")
public class TopicsCommand implements Callable<Integer> {

    private final CliContext context;

    public TopicsCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        List<TopicResponse> topics = context.apiClient().listTopics();
        context.printOut(context.catalogRenderer().renderTopics(topics));
        return 0;
    }
}
