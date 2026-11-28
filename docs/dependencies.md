# Job dependencies

- A job runs only when **all** the jobs it depends on are COMPLETED.
- Adding a dependency is rejected if it creates a cycle (409), if a job depends on itself (400),
  if the child is not PENDING (409), or if the parent is DEAD_LETTER or CANCELLED (409).
- Dependency changes happen one at a time (a table lock), so two requests cannot create a cycle together.

## When a parent fails for good
If a parent becomes DEAD_LETTER (or is cancelled), every PENDING job that waits for it is moved to
CANCELLED, with the reason in `lastError`. A cleanup step in the reaper does this every 10 seconds,
one level at a time, so grandchildren follow in the next rounds.

Why: children left PENDING would wait forever with no visible reason.

Limits:
- Replaying a dead parent does not bring its cancelled children back. Submit them again.
- CANCELLED is used instead of a dedicated "upstream failed" status.