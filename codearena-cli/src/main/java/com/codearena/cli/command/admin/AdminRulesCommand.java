package com.codearena.cli.command.admin;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.quality.QualityRuleResponse;
import java.util.List;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;

@Command(name = "rules", description = "List all configured AST code quality rules.")
public class AdminRulesCommand implements Callable<Integer> {

    private final CliContext context;

    public AdminRulesCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        List<QualityRuleResponse> rules = context.apiClient().listQualityRules();
        context.printOut(context.learningRenderer().renderQualityRules(rules));
        return 0;
    }
}
