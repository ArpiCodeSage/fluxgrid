package com.fluxgrid.fluxgrid.failure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SecretRedactorTest {

    @Test
    void redactsEmailAddresses() {
        String out = SecretRedactor.redact("Failed to send to alice@example.com today");
        assertFalse(out.contains("alice@example.com"));
        assertTrue(out.contains("[REDACTED_EMAIL]"));
    }

    @Test
    void redactsPasswordInKeyValueText() {
        String out = SecretRedactor.redact("connect failed: password=hunter2 user=bob");
        assertFalse(out.contains("hunter2"));
        assertTrue(out.contains("password=[REDACTED]"));
        assertTrue(out.contains("user=bob"));
    }

    @Test
    void redactsPasswordInJson() {
        String out = SecretRedactor.redact("{\"password\":\"s3cr3t!\",\"user\":\"bob\"}");
        assertFalse(out.contains("s3cr3t!"));
        assertTrue(out.contains("\"user\":\"bob\""));
    }

    @Test
    void redactsProviderApiKeys() {
        String out = SecretRedactor.redact("Authorization failed for key sk-abcdefghijklmnopqrstuvwxyz123456");
        assertFalse(out.contains("sk-abcdefghijklmnopqrstuvwxyz123456"));
        assertTrue(out.contains("[REDACTED_API_KEY]"));
    }

    @Test
    void redactsAuthorizationHeader() {
        String out = SecretRedactor.redact("Authorization: Bearer abc123def456ghi789");
        assertFalse(out.contains("abc123def456ghi789"));
        assertTrue(out.contains("[REDACTED]"));
    }

    @Test
    void redactsJwtTokens() {
        String out = SecretRedactor.redact(
                "token eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.abcdefghijk");
        assertFalse(out.contains("eyJhbGciOiJIUzI1NiJ9"));
        assertTrue(out.contains("[REDACTED_JWT]"));
    }

    @Test
    void redactsCredentialsInsideUrls() {
        String out = SecretRedactor.redact("jdbc:postgresql://admin:pw123@db.internal:5432/app");
        assertFalse(out.contains("pw123"));
        assertFalse(out.contains("admin"));
        assertTrue(out.contains("db.internal:5432"));
    }

    @Test
    void leavesNormalErrorTextUnchanged() {
        String text = "java.net.SocketTimeoutException: Read timed out after 5000 ms";
        assertEquals(text, SecretRedactor.redact(text));
    }

    @Test
    void handlesNullAndEmpty() {
        assertNull(SecretRedactor.redact(null));
        assertEquals("", SecretRedactor.redact(""));
    }
}