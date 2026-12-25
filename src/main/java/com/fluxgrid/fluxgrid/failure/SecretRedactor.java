package com.fluxgrid.fluxgrid.failure;

import java.util.regex.Pattern;

/** Blanks out secrets before an error text is stored or sent to an LLM. */
public final class SecretRedactor {

    // Longer texts are cut to head + tail first, so the patterns below always stay fast.
    private static final int MAX_INPUT_CHARS = 20_000;
    private static final String CUT_MARKER = "\n...[TRUNCATED]...\n";

    // Every pattern that starts with a character class begins with a lookbehind,
    // so it can only start at the beginning of a word. That keeps matching fast.
    private static final Pattern URL_CREDENTIALS =
            Pattern.compile("(?i)(?<!\\w)(\\w+://)[^\\s/:@]+:[^\\s/@]+@");

    private static final Pattern JWT =
            Pattern.compile("\\beyJ[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]{5,}");

    private static final Pattern PROVIDER_KEY = Pattern.compile(
            "\\b(?:sk-[A-Za-z0-9_-]{16,}|AKIA[0-9A-Z]{16}|ghp_[A-Za-z0-9]{20,}|AIza[0-9A-Za-z_-]{20,})");

    private static final Pattern AUTH_HEADER =
            Pattern.compile("(?i)(Authorization\\s*[:=]\\s*)(Bearer|Basic)\\s+\\S+");

    private static final Pattern BEARER =
            Pattern.compile("(?i)\\bBearer\\s+[A-Za-z0-9._~+/=-]{8,}");

    private static final Pattern KEY_VALUE = Pattern.compile(
            "(?i)(?<![\\w.-])([\\w.-]*(?:password|passwd|pwd|secret|token|api[_-]?key|apikey|access[_-]?key|client[_-]?secret)[\\w.-]*)"
                    + "([\"']?\\s*[:=]\\s*)"
                    + "(\"[^\"]*\"|'[^']*'|[^\\s,;&\"'}]+)");

    private static final Pattern EMAIL =
            Pattern.compile("(?<![A-Za-z0-9._%+-])[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private SecretRedactor() {
    }

    public static String redact(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String result = text.length() > MAX_INPUT_CHARS ? shorten(text) : text;
        result = URL_CREDENTIALS.matcher(result).replaceAll("$1[REDACTED]@");
        result = JWT.matcher(result).replaceAll("[REDACTED_JWT]");
        result = PROVIDER_KEY.matcher(result).replaceAll("[REDACTED_API_KEY]");
        result = AUTH_HEADER.matcher(result).replaceAll("$1$2 [REDACTED]");
        result = BEARER.matcher(result).replaceAll("Bearer [REDACTED]");
        result = KEY_VALUE.matcher(result).replaceAll("$1$2[REDACTED]");
        result = EMAIL.matcher(result).replaceAll("[REDACTED_EMAIL]");
        return result;
    }

    private static String shorten(String text) {
        int half = MAX_INPUT_CHARS / 2;
        return text.substring(0, half) + CUT_MARKER + text.substring(text.length() - half);
    }
}