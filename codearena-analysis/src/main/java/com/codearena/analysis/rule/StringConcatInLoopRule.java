package com.codearena.analysis.rule;

import com.codearena.analysis.JavaQualityRule;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class StringConcatInLoopRule implements JavaQualityRule {

    public static final String RULE_CODE = "STRING_CONCAT_IN_LOOP";

    @Override
    public String ruleCode() {
        return RULE_CODE;
    }

    @Override
    public List<QualityFinding> evaluate(CompilationUnit unit, QualityRuleConfig config) {
        Set<String> stringVars = collectStringVariables(unit);
        List<QualityFinding> findings = new ArrayList<>();
        for (AssignExpr assign : unit.findAll(AssignExpr.class)) {
            if (isInsideLoop(assign) && isStringConcatenation(assign, stringVars)) {
                int line = assign.getBegin().map(p -> p.line).orElse(1);
                findings.add(buildFinding(config, line));
            }
        }
        return findings;
    }

    private Set<String> collectStringVariables(CompilationUnit unit) {
        return unit.findAll(VariableDeclarator.class).stream()
                .filter(v -> "String".equals(v.getTypeAsString()))
                .map(VariableDeclarator::getNameAsString)
                .collect(Collectors.toSet());
    }

    private boolean isStringConcatenation(AssignExpr assign, Set<String> stringVars) {
        String target = assign.getTarget().toString();
        boolean isStringTarget = stringVars.contains(target);
        if (assign.getOperator() == AssignExpr.Operator.PLUS) {
            return isStringTarget || containsStringLiteral(assign.getValue());
        }
        if (assign.getOperator() == AssignExpr.Operator.ASSIGN && isStringTarget) {
            return assign.getValue() instanceof BinaryExpr bin
                    && bin.getOperator() == BinaryExpr.Operator.PLUS;
        }
        return false;
    }

    private boolean containsStringLiteral(Node expression) {
        return expression instanceof StringLiteralExpr
                || !expression.findAll(StringLiteralExpr.class).isEmpty();
    }

    private boolean isInsideLoop(Node node) {
        Optional<Node> parent = node.getParentNode();
        while (parent.isPresent()) {
            Node current = parent.get();
            if (current instanceof ForStmt
                    || current instanceof ForEachStmt
                    || current instanceof WhileStmt
                    || current instanceof DoStmt) {
                return true;
            }
            parent = current.getParentNode();
        }
        return false;
    }

    private QualityFinding buildFinding(QualityRuleConfig config, int line) {
        return new QualityFinding(
                RULE_CODE,
                config.category(),
                config.severity(),
                line,
                "String concatenation inside a loop allocates intermediate String objects.",
                "Accumulate text using a StringBuilder and call toString() once after the loop.");
    }
}
