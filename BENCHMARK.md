# Failure triage benchmark

**Date:** 2026-12-25
**Model:** gemini-3.5-flash-lite (Gemini free tier), temperature 0
**Settings:** 4 s pause between LLM calls, maxRetries 3, confidence threshold 0.75
**Two runs:** the LLM had 2 seconds to answer in run 1 (the app's setting) and 5 seconds in run 2.

## What was tested
48 hand-written job failures, each with a known true category:
TRANSIENT 11, DEPENDENCY 9, RESOURCE 8, PERMANENT 11, CODE_BUG 9.
Seven of them are ambiguous on purpose (T07, D07, P10, A01 to A04).

Four setups were compared on the same cases:
- **Blind retry:** always retry (the usual baseline).
- **Rules only:** the rule classifier plus the policy engine.
- **LLM with rule fallback, 2 s limit (run 1):** the real system. If the LLM is slow, broken or invalid, the rules answer.
- **LLM with rule fallback, 5 s limit (run 2):** the same, with more time for the LLM.

A failure counts as "retry can help" only for TRANSIENT and DEPENDENCY.
It is assumed that the same error repeats on every attempt.
A wasted retry is a retry of a failure that retrying cannot fix. Each one costs maxRetries (3) retries.

## Results
| | Blind retry | Rules only | LLM + rules, 2 s (run 1) | LLM + rules, 5 s (run 2) |
|---|---|---|---|---|
| Accuracy (48 cases) | n/a | 75.0% (36/48) | 87.5% (42/48) | **91.7%** (44/48) |
| Accuracy on the 7 ambiguous cases | n/a | 28.6% (2/7) | 57.1% (4/7) | 85.7% (6/7) |
| Wasted retries | 84 | 0 | 0 | 0 |
| Retryable failures given up on | 0 | 5 | 2 | 1 |
| Right retry-or-not decision* | 41.7% (20/48) | 89.6% (43/48) | 95.8% (46/48) | **97.9%** (47/48) |
| Decision time p50 / p95 | n/a | 0 ms / 1 ms | 893 ms / 2018 ms | 1811 ms / 4895 ms |
| Fell back to the rules | n/a | n/a | 18.75% (9/48) | 8.3% (4/48) |

*Computed by hand from the reports: 48 minus wasted cases minus retryable failures given up on.

### F1 per category
| Category | Cases | Rules only | Run 1 (2 s) | Run 2 (5 s) |
|---|---|---|---|---|
| TRANSIENT | 11 | 0.80 | 0.76 | 0.91 |
| PERMANENT | 11 | 0.84 | 0.95 | 0.91 |
| RESOURCE | 8 | 0.77 | 1.00 | 1.00 |
| DEPENDENCY | 9 | 0.80 | 0.82 | 0.94 |
| CODE_BUG | 9 | 0.62 | 0.86 | 0.84 |

Rules only has CODE_BUG precision of 0.45: an error that matches no rule is labeled CODE_BUG and escalated to a
human. That is safe (nothing gets retried blindly), but it sends many ordinary failures to a person.

### Only the cases where the LLM answered
- Run 1: LLM 92.3% (36/39). Rules on the same 39 cases: 76.9% (30/39).
- Run 2: LLM 95.5% (42/44). Rules on the same 44 cases: 77.3% (34/44).

## What this shows
- The triage avoided every wasted retry (84 for a blind retry). The price is that it gave up too early on
  1 to 2 of the 20 retryable failures. A blind retry never does that.
- When the LLM answered, it was clearly better than the rules.
- More time for the LLM helps: going from 2 s to 5 s cut the fallbacks from 9 to 4 and raised accuracy from
  87.5% to 91.7%. The cost is a slower worst case (p95 from 2.0 s to 4.9 s). In run 2, 16 of the 44 LLM answers
  took longer than 2 seconds, so the 2-second limit is tight for this model on the free tier.
- Fallbacks are not only timeouts. In run 1, 8 of 9 were timeouts and 1 was an answer that was cut off in
  the middle (invalid JSON, rejected by the checks). In run 2, 2 of 4 hit the 5-second limit; the other 2
  failed earlier (cause not yet checked).
- Mix-ups between TRANSIENT and DEPENDENCY did not change the action, because both retry.
- The LLM's confidence did not separate right from wrong answers. Its wrong answers had 85 to 95% confidence,
  and no LLM answer in either run was below 80%, so the 0.75 threshold filtered nothing.
- The two runs got different cases wrong (run 1: T09, D02, D03; run 2: D03, C08), so results vary from run to run.
  D03 ("Broken pipe") was wrong both times, and its label is a matter of opinion.

## Limitations 
- **Synthetic and small.** 48 hand-written cases. One case is worth about 2 points of accuracy.
- **The rules and the cases were written by the same person**, so the rules look better here than they would on real failures.
- **Only two runs.** LLM answers differ between runs. No confidence intervals.
- **Free tier.** Results are for this model on this date, with throttling (4 s between calls).
  Response times were slower in run 2 than in run 1, so timing results depend on when you run it.
- **Classification and decisions only.** Full job runs (retries, crashes, dependencies) were tested separately,
  by hand and with unit tests.

## Reproduce
1. Run 1: `mvn spring-boot:run "-Dspring-boot.run.arguments=--spring.profiles.active=benchmark"`
2. Run 2: add `--fluxgrid.llm.timeout-ms=5000` to the arguments.
3. `POST http://localhost:8080/api/benchmark/run` (optional: `?delayMs=4000&maxRetries=3`). It takes about 4 minutes.