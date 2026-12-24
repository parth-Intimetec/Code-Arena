package com.codearena.analysis.rule;

import com.codearena.analysis.JavaQualityRule;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.MethodReferenceExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class UnusedImportRule implements JavaQualityRule {

    public static final String RULE_CODE = "UNUSED_IMPORT";

    @Override
    public String ruleCode() {
        return RULE_CODE;
    }

    @Override
    public List<QualityFinding> evaluate(CompilationUnit unit, QualityRuleConfig config) {
        Set<String> referencedNames = collectReferencedNames(unit);
        List<QualityFinding> findings = new ArrayList<>();
        for (ImportDeclaration imp : unit.getImports()) {
            if (isUnusedExplicitImport(imp, referencedNames)) {
                int line = imp.getBegin().map(p -> p.line).orElse(1);
                String name = imp.getNameAsString();
                findings.add(
                        new QualityFinding(
                                RULE_CODE,
                                config.category(),
                                config.severity(),
                                line,
                                "Import '" + name + "' is never used.",
                                "Remove the unused import statement for '" + name + "'."));
            }
        }
        return findings;
    }

    private boolean isUnusedExplicitImport(ImportDeclaration imp, Set<String> referencedNames) {
        if (imp.isAsterisk()) {
            return false;
        }
        String simpleName = imp.getName().getIdentifier();
        return !referencedNames.contains(simpleName);
    }

    private Set<String> collectReferencedNames(CompilationUnit unit) {
        Set<String> names = new HashSet<>();
        unit.findAll(ClassOrInterfaceType.class).forEach(t -> names.add(t.getNameAsString()));
        unit.findAll(NameExpr.class).forEach(n -> names.add(n.getNameAsString()));
        unit.findAll(MethodCallExpr.class).forEach(m -> names.add(m.getNameAsString()));
        unit.findAll(AnnotationExpr.class).forEach(a -> names.add(a.getName().getIdentifier()));
        unit.findAll(MethodReferenceExpr.class).forEach(r -> names.add(r.getIdentifier()));
        return names;
    }
}
