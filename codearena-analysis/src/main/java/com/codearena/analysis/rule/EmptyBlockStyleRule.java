package com.codearena.analysis.rule;

import com.codearena.analysis.JavaQualityRule;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import java.util.ArrayList;
import java.util.List;

public final class EmptyBlockStyleRule implements JavaQualityRule {

    public static final String RULE_CODE = "EMPTY_BLOCK_STYLE";

    @Override
    public String ruleCode() {
        return RULE_CODE;
    }

    @Override
    public List<QualityFinding> evaluate(CompilationUnit unit, QualityRuleConfig config) {
        List<QualityFinding> findings = new ArrayList<>();
        for (BlockStmt block : unit.findAll(BlockStmt.class)) {
            if (isEmptyGuardedBlock(block)) {
                int line = block.getBegin().map(p -> p.line).orElse(1);
                findings.add(buildFinding(config, line, describeParent(block)));
            }
        }
        return findings;
    }

    private boolean isEmptyGuardedBlock(BlockStmt block) {
        if (!block.getStatements().isEmpty()) {
            return false;
        }
        return block.getParentNode().map(this::isGuardedParent).orElse(false);
    }

    private boolean isGuardedParent(Node parent) {
        return parent instanceof CatchClause
                || parent instanceof IfStmt
                || parent instanceof ForStmt
                || parent instanceof ForEachStmt
                || parent instanceof WhileStmt
                || parent instanceof DoStmt;
    }

    private String describeParent(BlockStmt block) {
        Node parent = block.getParentNode().orElse(block);
        if (parent instanceof CatchClause) {
            return "catch";
        }
        if (parent instanceof IfStmt) {
            return "if/else";
        }
        return "loop";
    }

    private QualityFinding buildFinding(QualityRuleConfig config, int line, String kind) {
        return new QualityFinding(
                RULE_CODE,
                config.category(),
                config.severity(),
                line,
                "Empty " + kind + " block detected.",
                "Remove the empty block or add explicit handling/justification.");
    }
}
