package com.codearena.cli.command.admin;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.quality.QualityRuleResponse;
import com.codearena.contracts.quality.UpdateQualityRuleRequest;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

@Command(name = "rule", description = "Enable, disable, or tune a quality rule penalty.")
public class AdminRuleUpdateCommand implements Callable<Integer> {

    private final CliContext context;

    @Parameters(index = "0", description = "Rule code (e.g. UNUSED_LOCAL_VARIABLE).")
    private String ruleCode;

    @Option(names = "--enabled", required = true, arity = "1", description = "true or false.")
    private boolean enabled;

    @Option(names = "--penalty", description = "Optional new penalty points (0..50).")
    private Integer penalty;

    public AdminRuleUpdateCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        QualityRuleResponse current = findRule(ruleCode);
        int nextPenalty = penalty == null ? current.penaltyPoints() : penalty;
        UpdateQualityRuleRequest request =
                new UpdateQualityRuleRequest(
                        current.defaultSeverity(), nextPenalty, enabled, current.configJson());
        QualityRuleResponse updated = context.apiClient().updateQualityRule(ruleCode, request);
        context.io()
                .out()
                .println(
                        "[OK] Updated rule "
                                + updated.ruleCode()
                                + " -> enabled="
                                + updated.enabled()
                                + ", penalty="
                                + updated.penaltyPoints());
        return 0;
    }

    private QualityRuleResponse findRule(String code) {
        return context.apiClient().listQualityRules().stream()
                .filter(rule -> rule.ruleCode().equalsIgnoreCase(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown rule code: " + code));
    }
}
