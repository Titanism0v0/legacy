package com.overseas.purchase.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtSecretValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "change_me",
            "overseas-purchase-system-secret-key-2024-please-change-me-64bytes-long-123456",
            "short-secret",
            " 9f7f8e4f6a1b4e7ca0de42c93c0d77c5a83f87d9e2164ea4a65c75bd87491a55"
    })
    void rejectsMissingPlaceholderAndWeakSecrets(String secret) {
        assertThatThrownBy(() -> new JwtSecretValidator(secret).validate())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void acceptsRandomSecretWithAtLeast64Utf8Bytes() {
        assertThatCode(() -> new JwtSecretValidator(
                "9f7f8e4f6a1b4e7ca0de42c93c0d77c5a83f87d9e2164ea4a65c75bd87491a55"
        ).validate()).doesNotThrowAnyException();
    }
}
