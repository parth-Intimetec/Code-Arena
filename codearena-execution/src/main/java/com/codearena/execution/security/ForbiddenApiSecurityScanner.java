package com.codearena.execution.security;

import com.codearena.domain.exception.UnsafeCodeSubmissionException;
import com.codearena.domain.port.CodeSecurityScannerPort;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import java.util.List;
import java.util.Set;

public class ForbiddenApiSecurityScanner implements CodeSecurityScannerPort {

    private static final ParserConfiguration PARSER_CONFIG =
            new ParserConfiguration()
                    .setLanguageLevel(ParserConfiguration.LanguageLevel.BLEEDING_EDGE);

    private static final List<String> FORBIDDEN_IMPORT_PREFIXES =
            List.of(
                    "java.net",
                    "java.nio.file",
                    "java.lang.reflect",
                    "java.lang.invoke",
                    "java.util.concurrent",
                    "javax.script",
                    "sun.misc",
                    "jdk.internal.misc");

    private static final Set<String> FORBIDDEN_IMPORTS =
            Set.of(
                    "java.io.File",
                    "java.io.FileInputStream",
                    "java.io.FileOutputStream",
                    "java.io.FileReader",
                    "java.io.FileWriter",
                    "java.io.RandomAccessFile",
                    "java.lang.ProcessBuilder",
                    "java.lang.Runtime",
                    "java.lang.Process",
                    "java.lang.Thread",
                    "java.lang.ThreadGroup",
                    "java.lang.ClassLoader");

    private static final Set<String> FORBIDDEN_TYPES =
            Set.of(
                    "ProcessBuilder",
                    "Runtime",
                    "Process",
                    "File",
                    "FileInputStream",
                    "FileOutputStream",
                    "FileReader",
                    "FileWriter",
                    "RandomAccessFile",
                    "Files",
                    "Paths",
                    "Path",
                    "Socket",
                    "ServerSocket",
                    "URL",
                    "URI",
                    "HttpURLConnection",
                    "HttpClient",
                    "Unsafe",
                    "Thread",
                    "ThreadGroup",
                    "ExecutorService",
                    "Executors",
                    "ForkJoinPool",
                    "MethodHandles",
                    "ClassLoader",
                    "URLClassLoader",
                    "ScriptEngineManager",
                    "CompletableFuture",
                    "ProcessHandle",
                    "SecurityManager");

    private static final Set<String> FORBIDDEN_SYSTEM_METHODS =
            Set.of(
                    "exit",
                    "load",
                    "loadLibrary",
                    "getenv",
                    "getProperties",
                    "getProperty",
                    "setProperty",
                    "clearProperty");

    private static final Set<String> FORBIDDEN_REFLECTION_METHODS =
            Set.of(
                    "setAccessible",
                    "getDeclaredMethod",
                    "getDeclaredField",
                    "getDeclaredMethods",
                    "getDeclaredFields",
                    "getDeclaredConstructor",
                    "getConstructor",
                    "getMethod",
                    "getField",
                    "getClassLoader",
                    "newInstance",
                    "forName");

    private static final List<String> FALLBACK_TOKENS =
            List.of(
                    "ProcessBuilder",
                    "Runtime.getRuntime",
                    "java.lang.Runtime",
                    "java.lang.ProcessBuilder",
                    "java.io.File",
                    "System.exit",
                    "System.getenv",
                    "System.getProperty",
                    "Class.forName",
                    "CompletableFuture",
                    "ScriptEngineManager",
                    "java.net.",
                    "java.nio.file.",
                    "sun.misc.Unsafe");

    @Override
    public void scanOrThrow(String sourceCode) {
        JavaParser parser = new JavaParser(PARSER_CONFIG);
        ParseResult<CompilationUnit> result = parser.parse(sourceCode);
        if (result.getResult().isEmpty()) {
            scanUnparseableSource(sourceCode);
            return;
        }
        CompilationUnit unit = result.getResult().get();
        scanImports(unit);
        scanTypesAndNames(unit);
        scanFieldAccesses(unit);
        scanMethodCalls(unit);
    }

    private void scanImports(CompilationUnit unit) {
        for (ImportDeclaration imp : unit.getImports()) {
            String name = imp.getNameAsString();
            if (FORBIDDEN_IMPORTS.contains(name) || matchesForbiddenPrefix(name)) {
                throw new UnsafeCodeSubmissionException("Disallowed import detected: " + name);
            }
        }
    }

    private void scanTypesAndNames(CompilationUnit unit) {
        for (ClassOrInterfaceType type : unit.findAll(ClassOrInterfaceType.class)) {
            if (FORBIDDEN_TYPES.contains(type.getNameAsString())) {
                throw new UnsafeCodeSubmissionException(
                        "Disallowed API type detected: " + type.getNameAsString());
            }
        }
        for (NameExpr nameExpr : unit.findAll(NameExpr.class)) {
            if (FORBIDDEN_TYPES.contains(nameExpr.getNameAsString())) {
                throw new UnsafeCodeSubmissionException(
                        "Disallowed API reference detected: " + nameExpr.getNameAsString());
            }
        }
    }

    private void scanFieldAccesses(CompilationUnit unit) {
        for (FieldAccessExpr access : unit.findAll(FieldAccessExpr.class)) {
            String full = access.toString();
            if (matchesForbiddenPrefix(full)
                    || FORBIDDEN_IMPORTS.contains(full)
                    || FORBIDDEN_TYPES.contains(access.getNameAsString())) {
                throw new UnsafeCodeSubmissionException(
                        "Disallowed package access detected: " + full);
            }
        }
    }

    private void scanMethodCalls(CompilationUnit unit) {
        for (MethodCallExpr call : unit.findAll(MethodCallExpr.class)) {
            String methodName = call.getNameAsString();
            String scope = call.getScope().map(Object::toString).orElse("");
            boolean systemScope = "System".equals(scope) || "java.lang.System".equals(scope);
            if (systemScope && FORBIDDEN_SYSTEM_METHODS.contains(methodName)) {
                throw new UnsafeCodeSubmissionException(
                        "Disallowed System call detected: " + scope + "." + methodName);
            }
            if (FORBIDDEN_REFLECTION_METHODS.contains(methodName)) {
                throw new UnsafeCodeSubmissionException(
                        "Disallowed reflective call detected: " + methodName);
            }
        }
    }

    private boolean matchesForbiddenPrefix(String name) {
        return FORBIDDEN_IMPORT_PREFIXES.stream()
                .anyMatch(prefix -> name.equals(prefix) || name.startsWith(prefix + "."));
    }

    private void scanUnparseableSource(String sourceCode) {
        for (String token : FALLBACK_TOKENS) {
            if (sourceCode.contains(token)) {
                throw new UnsafeCodeSubmissionException(
                        "Disallowed API reference detected: " + token);
            }
        }
    }
}
