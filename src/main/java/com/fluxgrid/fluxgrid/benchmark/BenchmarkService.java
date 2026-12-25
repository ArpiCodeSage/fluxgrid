package com.fluxgrid.fluxgrid.benchmark;

import com.fluxgrid.fluxgrid.failure.Classification;
import com.fluxgrid.fluxgrid.failure.ClassificationSource;
import com.fluxgrid.fluxgrid.failure.FailureAction;
import com.fluxgrid.fluxgrid.failure.FailureCategory;
import com.fluxgrid.fluxgrid.failure.FailureClassifierService;
import com.fluxgrid.fluxgrid.failure.FailureDecision;
import com.fluxgrid.fluxgrid.failure.FailurePolicyEngine;
import com.fluxgrid.fluxgrid.failure.RuleBasedClassifier;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/** Runs the labeled failures through the triage. Only exists when the "benchmark" profile is on. */
@Service
@Profile("benchmark")
public class BenchmarkService {

    private static final Logger log = LoggerFactory.getLogger(BenchmarkService.class);

    private final RuleBasedClassifier ruleClassifier;
    private final FailureClassifierService classifierService;
    private final FailurePolicyEngine policyEngine;
    private final String model;
    private final long llmTimeoutMs;

    public BenchmarkService(RuleBasedClassifier ruleClassifier,
                            FailureClassifierService classifierService,
                            FailurePolicyEngine policyEngine,
                            @Value("${spring.ai.google.genai.chat.model:unknown}") String model,
                            @Value("${fluxgrid.llm.timeout-ms:2000}") long llmTimeoutMs) {
        this.ruleClassifier = ruleClassifier;
        this.classifierService = classifierService;
        this.policyEngine = policyEngine;
        this.model = model;
        this.llmTimeoutMs = llmTimeoutMs;
    }

    public BenchmarkReport run(long delayMs, int maxRetries) {
        long delay = Math.max(0, Math.min(delayMs, 60_000));
        int retries = Math.max(0, Math.min(maxRetries, 10));
        List<BenchmarkCase> cases = BenchmarkDataset.cases();

        log.info("Benchmark started: {} cases, {} ms between LLM calls", cases.size(), delay);

        BenchmarkReport.SystemReport rulesOnly = evaluate("Rules only", cases, retries, 0,
                c -> ruleClassifier.classify(c.errorMessage(), c.stackTraceTail()));
        BenchmarkReport.SystemReport triage = evaluate("LLM with rule fallback", cases, retries, delay,
                c -> classifierService.classify(c.errorMessage(), c.stackTraceTail()));

        // A blind retry always retries, so it wastes every retry on a failure that retrying cannot fix.
        int nonRetryable = (int) cases.stream().filter(c -> !c.retryHelps()).count(); //retryHelps() from BenchmarkCase
        int blindWasted = nonRetryable * retries;

        log.info("Benchmark finished");
        return new BenchmarkReport(model, LocalDate.now().toString(), cases.size(), retries,
                delay, llmTimeoutMs, blindWasted, rulesOnly, triage);
    }

    private BenchmarkReport.SystemReport evaluate(String name, List<BenchmarkCase> cases,
                                                  int maxRetries, long delayMs,
                                                  Function<BenchmarkCase, Classification> classify) {
        List<BenchmarkReport.CaseResult> results = new ArrayList<>();
        int wasted = 0; //retry attempts wasted on failures that cannot be fixed by retrying
        int wronglyGivenUp = 0;
        int fallbacks = 0;//no. of classifications that used rule-based fallback

        for (int i = 0; i < cases.size(); i++) {
            BenchmarkCase c = cases.get(i);

            long start = System.nanoTime();
            Classification classification = classify.apply(c);
            FailureDecision decision = policyEngine.decide(classification, 1, maxRetries);
            long latencyMs = (System.nanoTime() - start) / 1_000_000;

            boolean retried = decision.action() == FailureAction.RETRY;
            if (c.retryHelps() && !retried) {
                wronglyGivenUp++;
            }
            if (!c.retryHelps() && retried) {
                wasted += maxRetries;
            }
            if (classification.source() == ClassificationSource.FALLBACK) {
                fallbacks++;
            }

            results.add(new BenchmarkReport.CaseResult(c.id(), c.expected(), classification.category(),
                    classification.source(), classification.confidence(), decision.action(), latencyMs,
                    classification.category() == c.expected(), c.ambiguous()));

            if ((i + 1) % 10 == 0) { //converts zero-based index into human-readable count
                log.info("{}: {} of {} cases done", name, i + 1, cases.size());
            }
            if (delayMs > 0 && i < cases.size() - 1) {
                pause(delayMs);
            }
        }

        List<FailureCategory> expected = results.stream().map(BenchmarkReport.CaseResult::expected).toList();
        List<FailureCategory> predicted = results.stream().map(BenchmarkReport.CaseResult::predicted).toList();
        List<BenchmarkReport.CaseResult> hard =
                results.stream().filter(BenchmarkReport.CaseResult::ambiguous).toList();
        double hardAccuracy = hard.isEmpty() ? 0.0 : BenchmarkMetrics.accuracy(
                hard.stream().map(BenchmarkReport.CaseResult::expected).toList(),
                hard.stream().map(BenchmarkReport.CaseResult::predicted).toList());
        List<Long> latencies = results.stream().map(BenchmarkReport.CaseResult::latencyMs).toList();

        return new BenchmarkReport.SystemReport(name,
                BenchmarkMetrics.accuracy(expected, predicted),
                hardAccuracy,
                BenchmarkMetrics.perCategory(expected, predicted),
                wasted,
                wronglyGivenUp,
                BenchmarkMetrics.percentile(latencies, 50),
                BenchmarkMetrics.percentile(latencies, 95),
                (double) fallbacks / results.size(),
                results);
    }

    private static void pause(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Benchmark was interrupted", e);
        }
    }
}