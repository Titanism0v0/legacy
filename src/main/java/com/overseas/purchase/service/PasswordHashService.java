package com.overseas.purchase.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Password hashing with a one-time compatibility path for historical MD5 rows.
 */
@Service
public class PasswordHashService {

    private static final Pattern LEGACY_MD5 = Pattern.compile("^[a-fA-F0-9]{32}$");
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);

    public String encode(String rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("Password must not be null");
        }
        return encoder.encode(rawPassword);
    }

    public boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null) {
            return false;
        }
        if (isBcrypt(storedHash)) {
            try {
                return encoder.matches(rawPassword, storedHash);
            } catch (IllegalArgumentException ex) {
                return false;
            }
        }
        if (!LEGACY_MD5.matcher(storedHash).matches()) {
            return false;
        }
        String legacy = DigestUtils.md5DigestAsHex(rawPassword.getBytes(StandardCharsets.UTF_8));
        return MessageDigest.isEqual(
                legacy.getBytes(StandardCharsets.US_ASCII),
                storedHash.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII)
        );
    }

    public boolean needsUpgrade(String storedHash) {
        return storedHash != null && LEGACY_MD5.matcher(storedHash).matches();
    }

    private boolean isBcrypt(String storedHash) {
        return storedHash.startsWith("$2a$")
                || storedHash.startsWith("$2b$")
                || storedHash.startsWith("$2y$");
    }
}
