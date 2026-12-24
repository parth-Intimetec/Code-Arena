package com.codearena.analysis.rule;

import com.codearena.analysis.JavaQualityRule;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.stmt.BlockStmt;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class MethodLengthRule implements JavaQualityRule {

    public static final String RULE_CODE = "EXCESSIVE_METHOD_LENGTH";
    private static final int DEFAULT_MAX_LINES = 25;

    @Override
    public String ruleCode() {
        return RULE_CODE;
    }

    @Override
    public List<QualityFinding> evaluate(CompilationUnit unit, QualityRuleConfig config) {
        int maxLines = config.intConfig("maxLines", DEFAULT_MAX_LINES);
        List<QualityFinding> findings = new ArrayList<>();
        for (MethodDeclaration method : unit.findAll(MethodDeclaration.class)) {
            evaluateMethod(method, maxLines, config, findings);
        }
        return findings;
    }

    private void evaluateMethod(
            MethodDeclaration method,
            int maxLines,
            QualityRuleConfig config,
            List<QualityFinding> findings) {
        Optional<BlockStmt> body = method.getBody();
        if (body.isEmpty() || body.get().getBegin().isEmpty() || body.get().getEnd().isEmpty()) {
            return;
        }
        int lineSpan = body.get().getEnd().get().line - body.get().getBegin().get().line + 1;
        if (lineSpan > maxLines) {
            int startLine = method.getBegin().map(p -> p.line).orElse(1);
            findings.add(
                    new QualityFinding(
                            RULE_CODE,
                            config.category(),
                            config.severity(),
                            startLine,
                            "Method '"
                                    + method.getNameAsString()
                                    + "' spans "
                                    + lineSpan
                                    + " lines (limit "
                                    + maxLines
                                    + ").",
                            "Extract cohesive helper methods to improve readability."));
        }
    }
}
