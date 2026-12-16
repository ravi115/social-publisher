package com.socialpublisher.cloud.impl.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class TokenCipherTest {
    private final TokenCipher cipher = new TokenCipher(new AppProperties("k",
            Base64.getEncoder().encodeToString(new byte[32]), "https://test.invalid/social-publisher", null,
            java.util.Map.of()));

    @Test
    void roundTripsAndUsesAFreshIv() {
        String first = cipher.encrypt("secret-token");
        assertNotEquals(first, cipher.encrypt("secret-token"));
        assertEquals("secret-token", cipher.decrypt(first));
    }

    @Test
    void rejectsTamperedText() {
        byte[] bytes = Base64.getDecoder().decode(cipher.encrypt("secret-token"));
        bytes[bytes.length - 1] ^= 1;
        assertThrows(IllegalStateException.class, () -> cipher.decrypt(Base64.getEncoder().encodeToString(bytes)));
    }
}
