package com.fluxgrid.fluxgrid.failure;

import com.fluxgrid.fluxgrid.entity.Job;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Handles a failed job: redact, classify (LLM first, rules as backup), decide, apply.
 * It has no transaction on purpose, because the LLM call can take up to 2 seconds.
 */
@Service
public class FailureTriageService {

    private static final Logger log = LoggerFactory.getLogger(FailureTriageService.class);

    private static final int MAX_STORED_MESSAGE_CHARS = 4000;
    private static final int MAX_STORED_TAIL_CHARS = 3000;

    private final FailureClassifierService classifierService;
    private final FailurePolicyEngine policyEngine;
    private final FailureOutcomeService outcomeService;

    public FailureTriageService(FailureClassifierService classifierService,
                                FailurePolicyEngine policyEngine,
                                FailureOutcomeService outcomeService) {
        this.classifierService = classifierService;
        this.policyEngine = policyEngine;
        this.outcomeService = outcomeService;
    }

    public FailureDecision handle(Job job, String workerId, Throwable failure) {
        // Redact first, then cut, so a secret is never cut in half and left behind.
        String message = limitStart(SecretRedactor.redact(describe(failure)), MAX_STORED_MESSAGE_CHARS);
        String tail = limitEnd(SecretRedactor.redact(stackTrace(failure)), MAX_STORED_TAIL_CHARS);

        Classification classification = classifierService.classify(message, tail);
        FailureDecision decision =
                policyEngine.decide(classification, job.getAttempts(), job.getMaxRetries());
        boolean applied = outcomeService.apply(job, workerId, message, tail, classification, decision);

        log.info("Job {} failed on attempt {} -> {} (category {}, source {}, confidence {}){}",
                job.getId(), job.getAttempts(), decision.action(),
                classification.category(), classification.source(),
                String.format(Locale.ROOT, "%.2f", classification.confidence()),
                applied ? "" : " [NOT APPLIED: lease was lost]");
        return decision;
    }

    private static String describe(Throwable failure) {
        return failure.getClass().getName()
                + (failure.getMessage() == null ? "" : ": " + failure.getMessage());
    }

    private static String stackTrace(Throwable failure) {
        StringWriter writer = new StringWriter();
        failure.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }

    private static String limitStart(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }

    private static String limitEnd(String text, int max) {
        return text.length() <= max ? text : "..." + text.substring(text.length() - max);
    }
}