package com.fluxgrid.fluxgrid.failure;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Plain code that decides what to do. The LLM only suggests. It never executes anything. */
@Component
public class FailurePolicyEngine {

    private final double confidenceThreshold;//min. confidence required for the engine to consider a classifier's(rule-based or llm) recommendation.
    private final Set<FailureAction> allowedActions;

    public FailurePolicyEngine(
            @Value("${fluxgrid.policy.confidence-threshold:0.75}") double confidenceThreshold,
            @Value("${fluxgrid.policy.allowed-actions:RETRY,DEAD_LETTER,PAUSE,ESCALATE}") String allowedActionsCsv) {
        this.confidenceThreshold = confidenceThreshold;
        this.allowedActions = parse(allowedActionsCsv);
    }

    private static Set<FailureAction> parse(String csv) {
        Set<FailureAction> actions = EnumSet.of(FailureAction.ESCALATE); // always allowed: the safe exit
        Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(FailureAction::valueOf) // a wrong name stops the app at startup
                .forEach(actions::add);
        return actions;
    }

    /**
     * @param attempts   how many times the job has been claimed so far (including the one that just failed)
     * @param maxRetries the job's retry limit; the job may run maxRetries + 1 times in total
     */
    public FailureDecision decide(Classification classification, int attempts, int maxRetries) {
        FailureCategory category = classification.category();
        FailureAction tableDefault = category.defaultAction();
        FailureAction recommended = classification.recommendedAction();

        boolean followModel = recommended != null
                && classification.confidence() >= confidenceThreshold
                && allowedActions.contains(recommended); //whether the engine is allowed to follow the recommendation

        FailureAction candidate = followModel ? recommended : tableDefault;
        String reason;
        if (followModel) {
            reason = "Followed recommended " + recommended + " (confidence " + percent(classification.confidence()) + ")";
        } else if (recommended == null) {
            reason = "No recommendation, used default " + tableDefault + " for " + category;
        } else if (classification.confidence() < confidenceThreshold) {
            reason = "Confidence " + percent(classification.confidence()) + " is below "
                    + percent(confidenceThreshold) + ", used default " + tableDefault + " for " + category;
        } else {
            reason = "Recommended " + recommended + " is not on the allow-list, used default "
                    + tableDefault + " for " + category;
        }

        // Risky: the model wants to give up on a job the policy would not give up on.
        if (followModel && candidate == FailureAction.DEAD_LETTER && tableDefault != FailureAction.DEAD_LETTER) {
            return new FailureDecision(FailureAction.ESCALATE,
                    "Model recommended DEAD_LETTER for a " + category
                            + " failure. A human must approve this", true);
        }

        // Retrying never fixes a permanent failure or a code bug.
        if (candidate == FailureAction.RETRY
                && (category == FailureCategory.PERMANENT || category == FailureCategory.CODE_BUG)) {
            candidate = tableDefault;
            reason = reason + "; retrying cannot fix a " + category + " failure";
        }

        // Retries are bounded.
        if (candidate == FailureAction.RETRY && attempts > maxRetries) {
            candidate = FailureAction.DEAD_LETTER;
            reason = "Retries used up (" + attempts + " attempts, " + maxRetries + " retries allowed)";
        }

        // Last guard: the allow-list.
        if (!allowedActions.contains(candidate)) {
            return new FailureDecision(FailureAction.ESCALATE,
                    candidate + " is not on the allow-list, escalating", false);
        }

        return new FailureDecision(candidate, reason, false);
    }

    private static String percent(double value) {
        return String.format(Locale.ROOT, "%.0f%%", value * 100);
    }
}