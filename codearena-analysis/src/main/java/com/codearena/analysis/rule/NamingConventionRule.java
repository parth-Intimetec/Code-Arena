package com.codearena.analysis.rule;

import com.codearena.analysis.JavaQualityRule;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class NamingConventionRule implements JavaQualityRule {

    public static final String RULE_CODE = "NAMING_CONVENTION";

    private static final Pattern PASCAL_CASE = Pattern.compile("^[A-Z][A-Za-z0-9]*$");
    private static final Pattern CAMEL_CASE = Pattern.compile("^[a-z][a-zA-Z0-9]*$");
    private static final Pattern UPPER_SNAKE = Pattern.compile("^[A-Z][A-Z0-9_]*$");
    private static final Set<String> ALLOWED_LOOP_NAMES = Set.of("i", "j", "k");

    @Override
    public String ruleCode() {
        return RULE_CODE;
    }

    @Override
    public List<QualityFinding> evaluate(CompilationUnit unit, QualityRuleConfig config) {
        RuleContext ctx = new RuleContext(config, new ArrayList<>());
        checkTypes(unit, ctx);
        checkMethodsAndParams(unit, ctx);
        checkFields(unit, ctx);
        checkLocalVariables(unit, ctx);
        return ctx.findings();
    }

    private void checkTypes(CompilationUnit unit, RuleContext ctx) {
        for (TypeDeclaration<?> type : unit.findAll(TypeDeclaration.class)) {
            String name = type.getNameAsString();
            if (!PASCAL_CASE.matcher(name).matches()) {
                ctx.add(lineOf(type), "Type '" + name + "' should use PascalCase.", "PascalCase");
            }
        }
    }

    private void checkMethodsAndParams(CompilationUnit unit, RuleContext ctx) {
        for (MethodDeclaration method : unit.findAll(MethodDeclaration.class)) {
            String name = method.getNameAsString();
            if (!CAMEL_CASE.matcher(name).matches()) {
                ctx.add(lineOf(method), "Method '" + name + "' should use camelCase.", "camelCase");
            }
            for (Parameter param : method.getParameters()) {
                checkCamel(param.getNameAsString(), lineOf(param), "Parameter", ctx);
            }
        }
    }

    private void checkFields(CompilationUnit unit, RuleContext ctx) {
        for (FieldDeclaration field : unit.findAll(FieldDeclaration.class)) {
            if (field.isStatic() && field.isFinal()) {
                field.getVariables().forEach(var -> checkConstantField(var, ctx));
            } else {
                field.getVariables().forEach(var -> checkInstanceField(var, ctx));
            }
        }
    }

    private void checkConstantField(VariableDeclarator var, RuleContext ctx) {
        String name = var.getNameAsString();
        if (!UPPER_SNAKE.matcher(name).matches()) {
            ctx.add(
                    lineOf(var),
                    "Constant '" + name + "' should use UPPER_SNAKE_CASE.",
                    "UPPER_SNAKE_CASE");
        }
    }

    private void checkInstanceField(VariableDeclarator var, RuleContext ctx) {
        checkCamel(var.getNameAsString(), lineOf(var), "Field", ctx);
    }

    private void checkLocalVariables(CompilationUnit unit, RuleContext ctx) {
        for (VariableDeclarationExpr decl : unit.findAll(VariableDeclarationExpr.class)) {
            for (VariableDeclarator var : decl.getVariables()) {
                String name = var.getNameAsString();
                if (!ALLOWED_LOOP_NAMES.contains(name)) {
                    checkCamel(name, lineOf(var), "Variable", ctx);
                }
            }
        }
    }

    private void checkCamel(String name, int line, String kind, RuleContext ctx) {
        if (!CAMEL_CASE.matcher(name).matches()) {
            ctx.add(line, kind + " '" + name + "' should use camelCase.", "camelCase");
        }
    }

    private int lineOf(Node node) {
        return node.getBegin().map(p -> p.line).orElse(1);
    }

    private record RuleContext(QualityRuleConfig config, List<QualityFinding> findings) {
        void add(int line, String message, String style) {
            findings.add(
                    new QualityFinding(
                            RULE_CODE,
                            config.category(),
                            config.severity(),
                            line,
                            message,
                            "Rename identifier to follow " + style + " convention."));
        }
    }
}
