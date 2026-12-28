# FluxGrid: distributed job orchestration with AI failure triage

A small Airflow/Temporal-style job scheduler. Jobs run on a pool of workers, workers can crash without losing
jobs, and when a job fails an AI triage step decides what to do: retry, dead-letter, pause or escalate to a human.
A plain-code policy engine makes the final decision. The LLM only suggests, and the system works with the LLM turned off.

## Demo

[Watch FluxGrid in Action]  https://www.youtube.com/watch?v=7dpRmqNQC-U

## Architecture
```mermaid
flowchart LR
  Client["Client / Postman / Swagger"] -->|REST| API["Spring Boot API"]
  API --> DB[("PostgreSQL")]
  W1["Worker A"] -->|"claim: FOR UPDATE SKIP LOCKED"| DB
  W2["Worker B"] -->|"claim: FOR UPDATE SKIP LOCKED"| DB
  W1 -.->|"job fails"| T["Failure triage"]
  T --> R["Redact secrets"]
  R --> L{"LLM (Gemini)<br/>2 s timeout"}
  L -->|"valid answer"| P["Policy engine"]
  L -->|"slow / invalid / down"| RB["Rule classifier"]
  RB --> P
  P -->|"RETRY / DEAD_LETTER / PAUSE / ESCALATE"| DB
  Reaper["Reaper"] -->|"expired leases, blocked children"| DB
```

## Job life cycle
```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> RUNNING: claimed by a worker
    RUNNING --> COMPLETED: success
    RUNNING --> PENDING: retry with backoff, or lease expired
    RUNNING --> DEAD_LETTER: permanent failure or retries used up
    RUNNING --> PAUSED: resource problem
    RUNNING --> ESCALATED: needs a human
    PAUSED --> PENDING: resume
    ESCALATED --> PENDING: resume
    DEAD_LETTER --> PENDING: replay
    PENDING --> CANCELLED: cancel, or a parent job failed
```

## What it does
- **Safe claiming.** Workers claim jobs with `SELECT ... FOR UPDATE SKIP LOCKED`. Two workers never run the same job.
- **Leases and heartbeats.** A running job has a lease that its worker keeps extending. If a worker dies, the reaper puts the job back.
- **Retries** with exponential backoff and jitter, then a dead-letter state with replay.
- **Dependencies** between jobs, with cycle detection. A job runs only when all its parents are COMPLETED.
- **AI failure triage.** Secrets are redacted, the failure is classified (LLM first, rules as a fallback), a policy engine decides, and every decision is saved as a failure record.
- **Priorities.** Higher priority runs first, then the oldest job.

## Tech
Java 21, Spring Boot 4.1, Spring Data JPA, PostgreSQL 16, Spring AI with the Gemini API, springdoc (Swagger UI), Docker Compose.

## Run it
You need Java 21, Maven and Docker.

```powershell
# 1. Choose a database username and password. The username must match POSTGRES_USER in docker-compose.yml.
$env:DB_USERNAME = "your-username"
$env:DB_PASSWORD = "choose-a-password"

# 2. Optional: a free Gemini key from Google AI Studio, for the LLM part
$env:GEMINI_API_KEY = "your-key"

# 3. Start PostgreSQL, then the app
docker compose up -d
mvn spring-boot:run
```
The app expects PostgreSQL on port 5433 and a database called `fluxgrid`.

- Swagger UI: http://localhost:8080/swagger-ui/index.html
- **Without the LLM:** add `"-Dspring-boot.run.arguments=--spring.ai.model.chat=none"`. Triage still works, from the rules.
- **Two workers:** start a second instance with `"-Dspring-boot.run.arguments=--server.port=8081"`.
- **Tests:** `mvn clean verify`

## API
| Method | Path | What it does |
|---|---|---|
| POST | /api/jobs | create a job |
| GET | /api/jobs/{id} | get a job |
| GET | /api/jobs?status=&page=&size= | list jobs (paged) |
| POST | /api/jobs/{id}/cancel | cancel a PENDING job |
| GET | /api/jobs/dead-letter | list dead-lettered jobs |
| POST | /api/jobs/{id}/replay | replay a DEAD_LETTER job |
| POST | /api/jobs/{id}/resume | resume a PAUSED or ESCALATED job |
| POST | /api/jobs/{id}/depends-on/{parentId} | add a dependency (cycles are rejected) |
| GET | /api/jobs/{id}/dependencies | list dependencies |
| GET | /api/jobs/{id}/failures | failure history and triage decisions |
| POST | /api/triage/classify | dry-run the triage on an error text (dev tool) |
| POST | /api/benchmark/run | run the benchmark (only with profile `benchmark`) |

Test switches (words in a job's payload): `slow`, `long`, `crashme`, `timeout`, `conn`, `oom`, `auth`, `bad`, `bug`, `flaky`, `fail`.

## Results
Benchmark of 48 labeled failures (details in [BENCHMARK.md](BENCHMARK.md)):

| | Blind retry | Rules only | LLM + rules, 2 s limit | LLM + rules, 5 s limit |
|---|---|---|---|---|
| Right category | n/a | 75.0% | 87.5% | 91.7% |
| Retries wasted | 84 | 0 | 0 | 0 |
| Fell back to the rules | n/a | n/a | 18.75% | 8.3% |

Also tested: two workers on 100 jobs (none ran twice), and a worker killed in the middle of a job
(another worker finished the job).

## Honest limits
Synthetic test data and a small sample. Two benchmark runs. The rules and the test cases were written by the same person.
The LLM's confidence number is not reliable, which is why a policy engine decides.
No metrics dashboard, Redis or Kafka yet.