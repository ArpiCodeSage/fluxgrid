package com.fluxgrid.fluxgrid.failure;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** The baseline classifier. It is also the fallback when the LLM is unavailable. */
@Component
public class RuleBasedClassifier {

    private record Rule(Pattern pattern, FailureCategory category,
                        double confidence, String rootCause) {
        static Rule of(String regex, FailureCategory category, double confidence, String rootCause) {
            return new Rule(Pattern.compile(regex, Pattern.CASE_INSENSITIVE), category, confidence, rootCause);
        }
    }

    // The order matters: the first match wins.
    private static final List<Rule> RULES = List.of(
            Rule.of("out ?of ?memory|java heap space|gc overhead limit|no space left on device"
                            + "|cannot allocate memory|disk (?:is )?full",
                    FailureCategory.RESOURCE, 0.90, "Out of memory or disk space"),

            Rule.of("(?:http|status|code|response)[^a-z0-9]{0,3}(?:401|403)\\b|unauthori[sz]ed|forbidden"
                            + "|authentication failed|invalid (?:api[ _-]?key|credentials|token)"
                            + "|access denied|permission denied",
                    FailureCategory.PERMANENT, 0.90, "Authentication or permission error"),

            Rule.of("connection (?:refused|reset|lost|closed|failed)|broken pipe|unknownhostexception"
                            + "|unable to connect|no route to host|communications link failure"
                            + "|connection is not available",
                    FailureCategory.DEPENDENCY, 0.80, "Connection to a dependency was lost or refused"),

            Rule.of("timed out|timeout|time-out|deadline exceeded",
                    FailureCategory.TRANSIENT, 0.85, "Operation timed out"),

            Rule.of("(?:http|status|code|response)[^a-z0-9]{0,3}(?:429|502|503|504)\\b|service unavailable"
                            + "|bad gateway|gateway time-?out|too many requests|rate limit",
                    FailureCategory.TRANSIENT, 0.85, "Upstream service unavailable or rate limited"),

            Rule.of("illegalargumentexception|numberformatexception|invalid input|validation failed|malformed"
                            + "|jsonparse|unexpected character|bad request"
                            + "|(?:http|status|code|response)[^a-z0-9]{0,3}400\\b|unprocessable"
                            + "|invalid payload|missing required",
                    FailureCategory.PERMANENT, 0.80, "Invalid input data"),

            Rule.of("nullpointerexception|classcastexception|indexoutofboundsexception|arithmeticexception"
                            + "|nosuchmethod|nosuchfield|stackoverflowerror|concurrentmodificationexception"
                            + "|unsupportedoperationexception|assertionerror",
                    FailureCategory.CODE_BUG, 0.85, "Programming error in the job code")
    );

    private static final double AMBIGUITY_PENALTY = 0.25;
    private static final double MIN_CONFIDENCE = 0.30;

    public Classification classify(String errorMessage, String stackTraceTail) { //main method
        String text = (errorMessage == null ? "" : errorMessage)
                + "\n" + (stackTraceTail == null ? "" : stackTraceTail);

        List<Rule> matched = new ArrayList<>();
        for (Rule rule : RULES) {
            if (rule.pattern().matcher(text).find()) {
                matched.add(rule);
            }
        }

        if (matched.isEmpty()) {
            return new Classification(FailureCategory.CODE_BUG, MIN_CONFIDENCE,
                    "No rule matched this error", FailureAction.ESCALATE,
                    ClassificationSource.RULES);
        }

        Rule first = matched.get(0); //1st matching rule has priority
        boolean ambiguous = matched.stream().anyMatch(r -> r.category() != first.category());
        double confidence = ambiguous
                ? Math.max(MIN_CONFIDENCE, first.confidence() - AMBIGUITY_PENALTY)
                : first.confidence();

        return new Classification(first.category(), confidence, first.rootCause(),
                first.category().defaultAction(), ClassificationSource.RULES);
    }
}