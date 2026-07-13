package com.overseas.purchase.service;

import org.junit.jupiter.api.Test;
import org.springframework.util.DigestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordHashServiceTest {

    private final PasswordHashService service = new PasswordHashService();

    @Test
    void encodedPasswordUsesBcryptAndMatches() {
        String hash = service.encode("CorrectHorseBatteryStaple!");

        assertThat(hash).startsWith("$2");
        assertThat(service.matches("CorrectHorseBatteryStaple!", hash)).isTrue();
        assertThat(service.needsUpgrade(hash)).isFalse();
    }

    @Test
    void wrongPasswordDoesNotMatchBcrypt() {
        String hash = service.encode("CorrectHorseBatteryStaple!");

        assertThat(service.matches("wrong-password", hash)).isFalse();
    }

    @Test
    void legacyMd5PasswordMatchesAndNeedsUpgrade() {
        String legacyHash = DigestUtils.md5DigestAsHex("legacy-password".getBytes());

        assertThat(service.matches("legacy-password", legacyHash)).isTrue();
        assertThat(service.needsUpgrade(legacyHash)).isTrue();
    }

    @Test
    void malformedHashNeverMatches() {
        assertThat(service.matches("password", "not-a-password-hash")).isFalse();
        assertThat(service.matches("password", "$2a$broken")).isFalse();
    }
}
