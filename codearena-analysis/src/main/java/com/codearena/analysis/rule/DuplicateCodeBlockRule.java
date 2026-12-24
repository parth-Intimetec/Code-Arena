package com.codearena.analysis.rule;

import com.codearena.analysis.JavaQualityRule;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.printer.configuration.DefaultConfigurationOption;
import com.github.javaparser.printer.configuration.DefaultPrinterConfiguration;
import com.github.javaparser.printer.configuration.PrinterConfiguration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DuplicateCodeBlockRule implements JavaQualityRule {

    public static final String RULE_CODE = "DUPLICATE_CODE_BLOCK";
    private static final int DEFAULT_MIN_STATEMENTS = 4;
    private static final PrinterConfiguration NO_COMMENTS =
            new DefaultPrinterConfiguration()
                    .removeOption(
                            new DefaultConfigurationOption(
                                    DefaultPrinterConfiguration.ConfigOption.PRINT_COMMENTS));

    @Override
    public String ruleCode() {
        return RULE_CODE;
    }

    @Override
    public List<QualityFinding> evaluate(CompilationUnit unit, QualityRuleConfig config) {
        int window = config.intConfig("minStatements", DEFAULT_MIN_STATEMENTS);
        DuplicateTracker tracker =
                new DuplicateTracker(new HashMap<>(), new HashSet<>(), new ArrayList<>());
        for (BlockStmt block : unit.findAll(BlockStmt.class)) {
            scanBlock(new ScanContext(block, window, config), tracker);
        }
        return tracker.findings();
    }

    private void scanBlock(ScanContext ctx, DuplicateTracker tracker) {
        List<Statement> stmts = ctx.block().getStatements();
        if (stmts.size() < ctx.window()) {
            return;
        }
        List<String> normalized = stmts.stream().map(this::normalize).toList();
        int i = 0;
        while (i + ctx.window() <= normalized.size()) {
            String key = String.join("\n", normalized.subList(i, i + ctx.window()));
            int line = stmts.get(i).getBegin().map(p -> p.line).orElse(1);
            boolean matched = recordOrFlag(key, line, ctx, tracker);
            i += matched ? ctx.window() : 1;
        }
    }

    private boolean recordOrFlag(String key, int line, ScanContext ctx, DuplicateTracker tracker) {
        Integer firstLine = tracker.seen().putIfAbsent(key, line);
        if (firstLine == null) {
            return false;
        }
        if (tracker.reported().add(key)) {
            tracker.findings().add(buildFinding(ctx.config(), line, firstLine, ctx.window()));
        }
        return true;
    }

    private String normalize(Statement statement) {
        return statement.toString(NO_COMMENTS).replaceAll("\\s+", " ").trim();
    }

    private QualityFinding buildFinding(
            QualityRuleConfig config, int duplicateLine, int firstLine, int window) {
        return new QualityFinding(
                RULE_CODE,
                config.category(),
                config.severity(),
                duplicateLine,
                "Duplicate sequence of "
                        + window
                        + " statements also seen near line "
                        + firstLine
                        + ".",
                "Extract the repeated logic into a reusable helper method.");
    }

    private record ScanContext(BlockStmt block, int window, QualityRuleConfig config) {}

    private record DuplicateTracker(
            Map<String, Integer> seen, Set<String> reported, List<QualityFinding> findings) {}
}
