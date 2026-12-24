package com.codearena.domain.identity;

import com.codearena.domain.exception.DomainValidationException;
import java.util.Locale;
import java.util.regex.Pattern;

public class IdentityValidationPolicy {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,40}$");
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;
    private static final int MAX_EMAIL_LENGTH = 160;

    public String normalizeUsername(String rawUsername) {
        String trimmed = requireNonBlank(rawUsername, "INVALID_USERNAME", "Username is required");
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            throw new DomainValidationException(
                    "INVALID_USERNAME",
                    "Username must be 3-40 characters using letters, digits, or underscores");
        }
        return trimmed;
    }

    public String normalizeEmail(String rawEmail) {
        String trimmed = requireNonBlank(rawEmail, "INVALID_EMAIL", "Email is required");
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_EMAIL_LENGTH
                || !EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new DomainValidationException("INVALID_EMAIL", "Email format is invalid");
        }
        return normalized;
    }

    public void validatePasswordStrength(String rawPassword) {
        String value = requireNonBlank(rawPassword, "WEAK_PASSWORD", "Password is required");
        if (value.length() < MIN_PASSWORD_LENGTH || value.length() > MAX_PASSWORD_LENGTH) {
            throw new DomainValidationException(
                    "WEAK_PASSWORD", "Password must be between 8 and 128 characters");
        }
        if (!hasRequiredCharacterClasses(value)) {
            throw new DomainValidationException(
                    "WEAK_PASSWORD",
                    "Password must include an uppercase letter, lowercase letter, and digit");
        }
    }

    private boolean hasRequiredCharacterClasses(String value) {
        boolean hasUpper = value.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = value.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = value.chars().anyMatch(Character::isDigit);
        return hasUpper && hasLower && hasDigit;
    }

    private String requireNonBlank(String value, String code, String message) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException(code, message);
        }
        return value.trim();
    }
}
