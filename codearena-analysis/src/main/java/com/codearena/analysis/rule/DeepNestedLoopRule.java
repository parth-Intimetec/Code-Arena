package com.codearena.analysis.rule;

import com.codearena.analysis.JavaQualityRule;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class DeepNestedLoopRule implements JavaQualityRule {

    public static final String RULE_CODE = "DEEP_NESTED_LOOP";
    private static final int DEFAULT_WARN_AT_DEPTH = 2;

    @Override
    public String ruleCode() {
        return RULE_CODE;
    }

    @Override
    public List<QualityFinding> evaluate(CompilationUnit unit, QualityRuleConfig config) {
        int defaultDepth = config.intConfig("maxLoopDepth", DEFAULT_WARN_AT_DEPTH);
        int warnAtDepth = config.intConfig("warnAtDepth", defaultDepth);
        List<QualityFinding> findings = new ArrayList<>();
        for (Node node : unit.findAll(Node.class)) {
            if (isLoopNode(node)) {
                int depth = computeLoopDepth(node);
                if (depth >= warnAtDepth) {
                    int line = node.getBegin().map(p -> p.line).orElse(1);
                    findings.add(buildFinding(config, line, depth));
                }
            }
        }
        return findings;
    }

    private int computeLoopDepth(Node startNode) {
        int depth = 1;
        Optional<Node> parent = startNode.getParentNode();
        while (parent.isPresent()) {
            Node current = parent.get();
            if (isLoopNode(current)) {
                depth++;
            }
            parent = current.getParentNode();
        }
        return depth;
    }

    private boolean isLoopNode(Node node) {
        return node instanceof ForStmt
                || node instanceof ForEachStmt
                || node instanceof WhileStmt
                || node instanceof DoStmt;
    }

    private QualityFinding buildFinding(QualityRuleConfig config, int line, int depth) {
        return new QualityFinding(
                RULE_CODE,
                config.category(),
                config.severity(),
                line,
                "Nested loop depth " + depth + " may degrade time complexity.",
                "Consider a hash map, two-pointer pass, or precomputation to reduce nesting.");
    }
}
