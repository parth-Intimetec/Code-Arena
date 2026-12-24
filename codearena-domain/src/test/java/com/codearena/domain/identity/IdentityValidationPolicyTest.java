package com.codearena.domain.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.domain.exception.DomainValidationException;
import org.junit.jupiter.api.Test;

class IdentityValidationPolicyTest {

    private final IdentityValidationPolicy policy = new IdentityValidationPolicy();

    @Test
    void normalizesValidUsernameAndEmail() {
        // Given / When
        String username = policy.normalizeUsername("  Alice_Dev42  ");
        String email = policy.normalizeEmail("  ALICE@Example.COM ");

        // Then
        assertThat(username).isEqualTo("Alice_Dev42");
        assertThat(email).isEqualTo("alice@example.com");
    }

    @Test
    void rejectsInvalidUsername() {
        // Given / When / Then
        assertThatThrownBy(() -> policy.normalizeUsername("ab"))
                .isInstanceOf(DomainValidationException.class)
                .hasMessageContaining("3-40");
        assertThatThrownBy(() -> policy.normalizeUsername("bad-name!"))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void rejectsWeakPasswords() {
        // Given / When / Then
        assertThatThrownBy(() -> policy.validatePasswordStrength("Short1A"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validatePasswordStrength("alllowercase123"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validatePasswordStrength("NoDigitsHere"))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void acceptsStrongPassword() {
        // Given / When / Then
        policy.validatePasswordStrength("StrongPass123");
    }
}
