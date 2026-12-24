package com.codearena.analysis.rule;

import com.codearena.analysis.JavaQualityRule;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class UnusedLocalVariableRule implements JavaQualityRule {

    public static final String RULE_CODE = "UNUSED_LOCAL_VARIABLE";

    @Override
    public String ruleCode() {
        return RULE_CODE;
    }

    @Override
    public List<QualityFinding> evaluate(CompilationUnit unit, QualityRuleConfig config) {
        List<QualityFinding> findings = new ArrayList<>();
        for (CallableDeclaration<?> callable : unit.findAll(CallableDeclaration.class)) {
            scanCallable(callable, config, findings);
        }
        return findings;
    }

    private void scanCallable(
            CallableDeclaration<?> callable,
            QualityRuleConfig config,
            List<QualityFinding> findings) {
        Set<String> readNames =
                callable.findAll(NameExpr.class).stream()
                        .filter(this::isReadReference)
                        .map(NameExpr::getNameAsString)
                        .collect(Collectors.toSet());
        for (VariableDeclarationExpr decl : callable.findAll(VariableDeclarationExpr.class)) {
            checkDeclarators(decl, readNames, config, findings);
        }
    }

    private void checkDeclarators(
            VariableDeclarationExpr decl,
            Set<String> readNames,
            QualityRuleConfig config,
            List<QualityFinding> findings) {
        for (VariableDeclarator var : decl.getVariables()) {
            String name = var.getNameAsString();
            if (!name.startsWith("_") && !readNames.contains(name)) {
                int line = var.getBegin().map(p -> p.line).orElse(1);
                findings.add(
                        new QualityFinding(
                                RULE_CODE,
                                config.category(),
                                config.severity(),
                                line,
                                "Local variable '" + name + "' is declared but never read.",
                                "Remove '" + name + "' or use its value in your computation."));
            }
        }
    }

    private boolean isReadReference(NameExpr expr) {
        return expr.getParentNode()
                .filter(AssignExpr.class::isInstance)
                .map(AssignExpr.class::cast)
                .filter(a -> a.getOperator() == AssignExpr.Operator.ASSIGN && a.getTarget() == expr)
                .isEmpty();
    }
}
