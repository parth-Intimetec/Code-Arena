package com.codearena.analysis.rule;

import com.codearena.analysis.JavaQualityRule;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.WhileStmt;
import java.util.ArrayList;
import java.util.List;

public final class CyclomaticComplexityRule implements JavaQualityRule {

    public static final String RULE_CODE = "HIGH_CYCLOMATIC_COMPLEXITY";
    private static final int DEFAULT_MAX_COMPLEXITY = 10;

    @Override
    public String ruleCode() {
        return RULE_CODE;
    }

    @Override
    public List<QualityFinding> evaluate(CompilationUnit unit, QualityRuleConfig config) {
        int maxComplexity = config.intConfig("maxComplexity", DEFAULT_MAX_COMPLEXITY);
        List<QualityFinding> findings = new ArrayList<>();
        for (MethodDeclaration method : unit.findAll(MethodDeclaration.class)) {
            int complexity = computeComplexity(method);
            if (complexity > maxComplexity) {
                int line = method.getBegin().map(p -> p.line).orElse(1);
                findings.add(
                        new QualityFinding(
                                RULE_CODE,
                                config.category(),
                                config.severity(),
                                line,
                                "Method '"
                                        + method.getNameAsString()
                                        + "' has cyclomatic complexity "
                                        + complexity
                                        + " (limit "
                                        + maxComplexity
                                        + ").",
                                "Decompose branching logic into smaller focused methods."));
            }
        }
        return findings;
    }

    private int computeComplexity(MethodDeclaration method) {
        int count = 1;
        count += method.findAll(IfStmt.class).size();
        count += method.findAll(ForStmt.class).size();
        count += method.findAll(ForEachStmt.class).size();
        count += method.findAll(WhileStmt.class).size();
        count += method.findAll(DoStmt.class).size();
        count += method.findAll(CatchClause.class).size();
        count += method.findAll(ConditionalExpr.class).size();
        count += countNonDefaultSwitchEntries(method);
        count += countLogicalOperators(method);
        return count;
    }

    private int countNonDefaultSwitchEntries(MethodDeclaration method) {
        return (int)
                method.findAll(SwitchEntry.class).stream()
                        .filter(entry -> !entry.getLabels().isEmpty())
                        .count();
    }

    private int countLogicalOperators(MethodDeclaration method) {
        return (int)
                method.findAll(BinaryExpr.class).stream()
                        .filter(expr ->
                                expr.getOperator() == BinaryExpr.Operator.AND
                                        || expr.getOperator() == BinaryExpr.Operator.OR)
                        .count();
    }
}
