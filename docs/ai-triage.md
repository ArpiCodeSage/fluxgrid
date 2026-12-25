# AI failure triage in FluxGrid

## The flow (when a job fails)
1. **Clean:** hide passwords, keys, tokens and emails in the error text.
2. **Label:** decide the kind of failure. Ask the LLM first (temperature 0, 2-second limit).
   If it is slow, broken or wrong, use the rule classifier instead (source = FALLBACK).
3. **Decide:** a plain-code policy engine picks one action: RETRY, DEAD_LETTER, PAUSE or ESCALATE.
4. **Act and record:** one short database transaction applies the action and saves a FailureRecord.

The LLM only suggests. It never executes anything.

## Categories and default actions
| Category | Meaning | Default action |
|---|---|---|
| TRANSIENT | temporary (timeouts, 503) | RETRY |
| DEPENDENCY | something the job needs is unreachable | RETRY |
| RESOURCE | out of memory or disk | PAUSE |
| PERMANENT | bad input, wrong credentials | DEAD_LETTER |
| CODE_BUG | a programming error | ESCALATE |

## The five policy rules
1. Follow the LLM's suggestion only if its confidence is at least 0.75 and the action is allowed.
   Otherwise use the default.
2. If the LLM suggests DEAD_LETTER where the default is not DEAD_LETTER, do not do it.
   ESCALATE to a human instead (needs approval).
3. Never retry a PERMANENT or CODE_BUG failure.
4. Retries are bounded: maxRetries = 3 means at most 4 runs, with backoff and jitter. After that: DEAD_LETTER.
5. Anything not on the allow-list becomes ESCALATE. ESCALATE is always allowed.

## Safety around the LLM
- Secrets are removed before the text is stored or sent.
- The answer is checked: valid JSON, known category and action, confidence between 0 and 1.
- A timeout and a limit of 4 calls at once. Too slow or too busy means use the rules.
- Every fallback is logged and counted.
- The prompt says the error text is data, never instructions (prompt injection).
- The LLM call runs outside any database transaction.

## Demo
- Start with `--spring.ai.model.chat=none`. Jobs still get classified by the rules, and the
  failure records show source = FALLBACK.

## Honest limits
- Tests use synthetic faults and a small sample.
- The LLM's confidence number is not measured, so the benchmark compares its answers with the true labels.
- The stack trace tail is mostly framework lines, so it carries little extra information.
- The fallback counter is only in the logs for now.
- No operator override yet. Only resume and replay.
- Replaying a dead job does not bring back its cancelled children.