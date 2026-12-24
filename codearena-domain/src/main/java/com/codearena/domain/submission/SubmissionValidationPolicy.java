package com.codearena.domain.submission;

import com.codearena.domain.exception.DomainValidationException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

public class SubmissionValidationPolicy {

    public static final int MAX_SOURCE_BYTES = 65_536;
    public static final String REQUIRED_FILE_NAME = "Solution.java";

    private static final Pattern FILE_NAME_PATTERN =
            Pattern.compile("^[A-Z][A-Za-z0-9_]{0,60}\\.java$");
    private static final Pattern SOLUTION_CLASS_PATTERN =
            Pattern.compile("\\b(?:public\\s+)?class\\s+Solution\\b");

    public String validateFileName(String rawFileName) {
        if (rawFileName == null || rawFileName.isBlank()) {
            throw new DomainValidationException("INVALID_SOURCE_FILENAME", "File name is required");
        }
        String name = rawFileName.trim();
        if (containsUnsafePathChars(name)) {
            throw new DomainValidationException(
                    "INVALID_SOURCE_FILENAME", "File name must not contain path traversal chars");
        }
        if (!FILE_NAME_PATTERN.matcher(name).matches()) {
            throw new DomainValidationException(
                    "INVALID_SOURCE_FILENAME",
                    "File name must match ^[A-Z][A-Za-z0-9_]{0,60}\\.java$");
        }
        if (!REQUIRED_FILE_NAME.equals(name)) {
            throw new DomainValidationException(
                    "INVALID_SOURCE_FILENAME", "Submitted file must be named Solution.java");
        }
        return name;
    }

    public String validateSourceCode(String sourceCode) {
        if (sourceCode == null || sourceCode.isBlank()) {
            throw new DomainValidationException(
                    "INVALID_SOURCE_CODE", "Source code cannot be blank");
        }
        if (sourceCode.indexOf('\0') >= 0) {
            throw new DomainValidationException(
                    "INVALID_SOURCE_CODE", "Source code must not contain null bytes");
        }
        byte[] bytes = sourceCode.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_SOURCE_BYTES) {
            throw new DomainValidationException(
                    "SOURCE_TOO_LARGE",
                    "Source code exceeds maximum allowed size of " + MAX_SOURCE_BYTES + " bytes");
        }
        if (!SOLUTION_CLASS_PATTERN.matcher(sourceCode).find()) {
            throw new DomainValidationException(
                    "MISSING_SOLUTION_CLASS",
                    "Source code must declare 'class Solution' or 'public class Solution'");
        }
        return sourceCode;
    }

    public String computeSha256(String sourceCode) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(sourceCode.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private boolean containsUnsafePathChars(String fileName) {
        return fileName.indexOf('\0') >= 0
                || fileName.contains("..")
                || fileName.contains("/")
                || fileName.contains("\\");
    }
}
