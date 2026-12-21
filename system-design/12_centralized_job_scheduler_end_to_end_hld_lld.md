# 12: Centralized Job Scheduler: End-to-End HLD, LLD, Resilience, Messaging, Data & Security

> **Purpose.** One place that walks your anchor project from the React console to the database and back. It covers HLD, LLD, circuit breaker, retries, Kafka and queues, DB and replication, API gateway, and authentication and authorization for **frontend → backend** and **backend → backend**. Section 11 adds how the scheduler connects to **remote jobs** (contract, channels, leases, backend-to-backend auth), and section 12 has Q&A for it.
>
> **Basis legend** (so you never claim what you did not build):
> - ✅ **Resume fact**, from [the anchor doc](../genai/00_anchor_project_scheduler_copilot.md): Quartz on OpenShift, pessimistic locking on state transitions, P99 680 → 210 ms, circuit breakers, dual-channel HTTP + Kafka with runtime switching, OAuth2/JWT, RBAC, tenant-aware audit, about 1.2M executions a day, about 40 tenants, about 18k job definitions.
> - 🟡 **Proposed fit**. A sound design that matches the facts above. Say "the design I would use" or "we did X" **only if it is true for you**. Section 9 has a checklist.
>
> All sizing numbers are **back-of-envelope estimates**, not measurements.

---

## 0. Where each topic already lives (and what this file adds)

| Topic | Existing document | What was missing |
|---|---|---|
| C4 / 4+1 views of the scheduler | [epam/10 A1–A2](../epam_solution_architect/10_architecture_modelling_governance.md) | Component-level write-ups and the data and security flows |
| Quartz clustering, misfire, state-machine lock | [staff/volume_03 Q21–Q30](../staff_interview_100/volume_03_job_scheduling_concurrency_quartz.md) | One consistent locking story (see 2.5) |
| Dual-channel HTTP + Kafka | [staff/volume_03 Q24](../staff_interview_100/volume_03_job_scheduling_concurrency_quartz.md) | Retry and CB policy matrix around it |
| Circuit breaker, backoff, bulkhead | [system-design/03](03_reliability_fault_tolerance_and_resilience_patterns.md) | How they compose on the scheduler's dispatch path |
| Kafka and queue internals | [system-design/07](07_messaging_streaming_and_event_driven_architectures.md), [epam/06](../epam_solution_architect/06_data_messaging_kafka_rabbitmq.md) | Topic design for this project |
| Outbox, Saga, Temporal | [epam/13](../epam_solution_architect/13_saga_2pc_temporal_outbox_cdc_implementation.md) | Wiring into the dispatch flow |
| Gateway, OAuth2, mTLS | [epam/07](../epam_solution_architect/07_api_integration_security.md), [genai/05 §4.2](../genai/05_sidecar_pattern_ai_governance.md) | FE → BE and BE → BE flows for the scheduler |
| Replication, read replicas | [epam/06 DB-M7](../epam_solution_architect/06_data_messaging_kafka_rabbitmq.md) | Why Quartz must stay on the primary |
| Estimation | [system-design/11 case study 8](11_system_design_estimations_and_infra_sizing_playbook.md) | Numbers tied to 1.2M a day |
| Webhook signing and replay defence | [staff/volume_08 Q71](../staff_interview_100/volume_08_payments_webhooks_ledgers.md) | Applied to scheduler ↔ remote callbacks (section 11.7) |

---

## 1. HLD: the platform on one page

### 1.1 Requirements that drive the design

| Functional | Non-functional (the ones interviewers probe) |
|---|---|
| One-shot, cron and chained jobs for about 40 tenants | **Exactly one execution per fire time** (no duplicates, no skips) |
| Pause, resume, stop, delete, re-run from a console and an API | State transitions are **atomic** and race-free across pods |
| Dispatch work to downstream services (billing, reporting, sync) | **A slow or down downstream must not stall the scheduler** |
| Audit who did what, per tenant | **Tenant isolation** at every layer |
| Run history and search | Availability target 99.9%+, scheduled work survives a pod, node or AZ loss |

### 1.2 Estimation (assumptions, not measurements)

| Quantity | Estimate |
|---|---|
| Executions per day | 1.2M, so about 14 per second on average |
| Peak | Cron clusters at minute and hour boundaries. Plan for about 10× average, so about 140 per second |
| Events per execution | About 4 (`dispatched`, `started`, `completed` or `failed`, `audit`), so about 5M events a day, or about 55 per second |
| Run-history rows | About 440M a year at about 0.5 KB, so about 220 GB a year. **Partition by month, archive after 13 months** |
| Kafka throughput | Trivial. **Partitions are chosen for ordering and consumer parallelism, not volume** |

### 1.3 Container view

```mermaid
flowchart LR
  subgraph Clients["Clients"]
    UI["Ops Console - React SPA"]
    TS["Tenant services and CI"]
  end
  subgraph Edge["Edge zone"]
    WAF["CDN + WAF"]
    BFF["BFF - session cookie to bearer token"]
    GW["API Gateway<br/>JWT check, per-tenant rate limit"]
  end
  IDP["IdP - OIDC and OAuth2 server"]
  subgraph Core["Scheduler platform on OpenShift, 3 zones"]
    API["Scheduler API<br/>Spring Boot resource server"]
    WRK["Quartz worker pods<br/>clustered, stateless"]
    OUT["Outbox publisher"]
  end
  subgraph Data["Data tier"]
    PG[("PostgreSQL primary<br/>Quartz tables, jobs, runs, outbox")]
    STB[("Sync standby, other AZ")]
    RR[("Async read replica<br/>console reads")]
    RD[("Redis<br/>metadata cache")]
  end
  K[("Kafka, 3 brokers")]
  DS["Downstream services<br/>billing, reporting, data sync"]
  OBS["OTel to Prometheus, Loki, Grafana"]

  UI --> WAF --> BFF --> GW --> API
  TS --> WAF
  BFF -.->|"OIDC login"| IDP
  GW -.->|"JWKS keys"| IDP
  API --> PG
  API --> RD
  API -.->|"read-only queries"| RR
  PG -->|"sync replication"| STB
  PG -->|"async replication"| RR
  WRK --> PG
  WRK -->|"HTTP via circuit breaker"| DS
  OUT --> PG
  OUT --> K
  K -->|"fallback and events"| DS
  DS -->|"results topic"| K
  K --> WRK
  API --> OBS
  WRK --> OBS
```

### 1.4 Component write-ups

| Component | Responsibility | Why this choice | Failure mode and mitigation | Basis |
|---|---|---|---|---|
| **React console** | Operator UI: create, pause, resume, stop, history | Operators need an at-a-glance state view | Stale state after a pause. The API returns the new `version`, and the UI renders from the response, not from a replica read | ✅ |
| **CDN + WAF** | TLS termination, bot and OWASP rules, static assets | Cheapest place to drop bad traffic | WAF false positive. Run in detect mode first, then block | 🟡 |
| **BFF** | Holds the OAuth session server-side and issues a short-lived bearer token to the gateway | Keeps tokens **out of browser storage** (see 7.1) | Session store loss forces re-login. Keep the session in Redis with a replica | 🟡 |
| **API Gateway** | Authn at the edge (JWT signature, issuer, audience, expiry), coarse scope check, per-tenant rate limit, request size and schema limits, correlation ID | One enforcement point for cross-cutting policy | Gateway is a single point of failure. Run N replicas across zones, and keep business authz **out** of it (see 6) | ✅ OAuth2/JWT, 🟡 the rest |
| **Scheduler API** | CRUD and state transitions, validates, writes to Postgres, emits outbox events | A thin, stateless Spring Boot resource server scales horizontally | Hot tenant. Per-tenant rate limit plus a bulkhead on the DB pool | ✅ |
| **Quartz workers** | Acquire due triggers, run the state machine, dispatch to downstream | Quartz clustered JDBC store gives exactly-once fire via DB row locks | Pod crash mid-run. Another node's cluster check-in recovers the trigger. Jobs must be idempotent. See misfire in [Q27](../staff_interview_100/volume_03_job_scheduling_concurrency_quartz.md) | ✅ |
| **PostgreSQL** | System of record for Quartz tables, job definitions, runs, outbox, audit | Strong consistency and row locks. Quartz **requires** an ACID store | Primary loss. Sync standby in a second AZ promotes with no committed-data loss | ✅ Postgres, 🟡 topology |
| **Redis** | Metadata cache with pub/sub invalidation, idempotency keys, rate-limit counters | Takes read load off Postgres | Cache is **never** the source of truth. A flush means slower reads, not wrong answers | ✅ |
| **Kafka** | Async command and event backbone, fallback channel when HTTP degrades, results | Durable, replayable, decouples producers from slow consumers | Broker loss. RF=3 and `min.insync.replicas=2`. Consumer lag alerts | ✅ |
| **Outbox publisher** | Moves events from a DB table to Kafka after commit | Removes the DB-plus-Kafka dual-write problem | Poller duplicates events. Consumers must be idempotent. See [epam/13 D5–D7](../epam_solution_architect/13_saga_2pc_temporal_outbox_cdc_implementation.md) | 🟡 |
| **IdP** | Login, token issuance, JWKS | Standards-based SSO, central MFA and revocation | IdP outage blocks **new** logins only. Gateways cache JWKS so valid tokens keep working | ✅ OAuth2 |
| **Observability** | Traces, metrics, logs with `tenant_id` and `job_id` | MTTR depends on it | Cardinality blow-up. Keep `job_id` in traces and logs, **not** as a metric label | ✅ |

---

## 2. LLD: inside the scheduler

### 2.1 Job state machine

```mermaid
stateDiagram-v2
  [*] --> SCHEDULED: create
  SCHEDULED --> RUNNING: trigger fires
  RUNNING --> SCHEDULED: success and recurring, next fire computed
  RUNNING --> COMPLETED: success and one-shot
  RUNNING --> FAILED: retries exhausted
  SCHEDULED --> PAUSED: pause
  RUNNING --> PAUSED: pause, applied when the run ends
  PAUSED --> SCHEDULED: resume
  SCHEDULED --> STOPPED: stop
  RUNNING --> STOPPED: stop, cancel in-flight
  PAUSED --> STOPPED: stop
  FAILED --> SCHEDULED: manual re-run
  COMPLETED --> DELETED: soft delete
  STOPPED --> DELETED: soft delete
  FAILED --> DELETED: soft delete
  DELETED --> [*]
```

Rules worth saying out loud:
- **Only the state machine writes status.** Controllers and Quartz jobs call `transition(jobId, event)`. Nobody runs a raw `UPDATE`.
- **Illegal transitions are rejected with 409**, for example resuming a `COMPLETED` job.
- **Deletes are soft.** Run history and audit must survive.

### 2.2 Data model

```mermaid
erDiagram
  TENANT ||--o{ JOB_DEFINITION : owns
  JOB_DEFINITION ||--o{ JOB_RUN : produces
  JOB_DEFINITION ||--o{ JOB_DEPENDENCY : "parent of"
  JOB_RUN ||--o{ OUTBOX_EVENT : emits
  TENANT ||--o{ AUDIT_EVENT : records
  TENANT {
    uuid id PK
    text name
    text tier
  }
  JOB_DEFINITION {
    uuid id PK
    uuid tenant_id FK
    text name
    text schedule_expr
    text status
    bigint version
    jsonb payload
    text channel_pref
  }
  JOB_RUN {
    uuid id PK
    uuid job_id FK
    timestamptz fire_time
    text status
    int attempt
    text idempotency_key
    text error_class
  }
  OUTBOX_EVENT {
    uuid id PK
    uuid aggregate_id
    text topic
    jsonb body
    timestamptz published_at
  }
  AUDIT_EVENT {
    uuid id PK
    uuid tenant_id FK
    text actor
    text api_key_id
    text action
    timestamptz at
  }
```

Design notes:
- `version` is a **monotonic counter** for optimistic checks from API clients (`If-Match`). It is separate from the row lock in 2.5.
- `job_run (job_id, fire_time)` is **unique**. A duplicate fire attempt fails on the constraint, which is a cheap second line of defence behind Quartz.
- **Row-level security** on every tenant table: `USING (tenant_id = current_setting('app.tenant_id')::uuid)`. With a connection pool, set it with `SET LOCAL` **inside the transaction**, never on the session, or the next request inherits the wrong tenant.
- `job_run` is **range-partitioned by `fire_time`** (monthly). Dropping an old partition is instant, where a `DELETE` of millions of rows is not.
- Quartz's own `QRTZ_*` tables live in the **same database**, in their own schema.

### 2.3 Class design

```mermaid
classDiagram
  class JobController {
    +create(req)
    +pause(id, ifMatch)
    +resume(id, ifMatch)
    +stop(id)
  }
  class JobService {
    +transition(jobId, event)
  }
  class JobStateMachine {
    +canTransition(from, event)
    +apply(job, event)
  }
  class JobRepository {
    +lockById(id)
    +save(job)
  }
  class DispatchJob {
    +execute(context)
  }
  class ChannelSelector {
    +select(job) Channel
  }
  class DownstreamInvoker {
    +invokeHttp(req)
  }
  class KafkaDispatcher {
    +publish(req)
  }
  class OutboxPublisher {
    +pollAndPublish()
  }
  class AuditPublisher {
    +record(event)
  }
  class TenantContext {
    +current() TenantId
  }
  JobController --> JobService
  JobService --> JobStateMachine
  JobService --> JobRepository
  JobService --> AuditPublisher
  DispatchJob --> JobService
  DispatchJob --> ChannelSelector
  ChannelSelector --> DownstreamInvoker
  ChannelSelector --> KafkaDispatcher
  KafkaDispatcher --> OutboxPublisher
  JobService --> TenantContext
```

- **`ChannelSelector` reads the circuit breaker state.** Breaker `CLOSED` means HTTP, and `OPEN` means Kafka. That is the dual-channel switch. ✅
- **`DownstreamInvoker`** wraps the HTTP client with the Resilience4j decorators in section 3.
- **`KafkaDispatcher` never calls Kafka directly.** It writes to the outbox in the **same transaction** as the state change. 🟡

### 2.4 Sequence: one execution, including the failover branch

```mermaid
sequenceDiagram
  autonumber
  participant Q as Quartz worker
  participant SM as State machine
  participant DB as PostgreSQL
  participant CS as Channel selector
  participant CB as Circuit breaker
  participant DS as Downstream service
  participant OB as Outbox and Kafka
  Q->>DB: acquire due trigger, row lock in cluster store
  Q->>SM: transition SCHEDULED to RUNNING
  SM->>DB: lock job row, check state and version, update, insert job_run
  Q->>CS: dispatch with idempotency key
  CS->>CB: is HTTP channel healthy
  alt breaker CLOSED
    CB->>DS: HTTP call with timeout and retry
    DS-->>Q: 200 result
    Q->>SM: transition to COMPLETED or back to SCHEDULED
  else breaker OPEN or call failed
    CS->>DB: write outbox row in same transaction as state change
    DB-->>OB: poller publishes to jobs.dispatch
    OB->>DS: consumer processes, dedups on idempotency key
    DS-->>OB: result on jobs.results
    OB-->>Q: result consumed, state advanced
  end
  Q->>DB: audit event with tenant and api key id
```

### 2.5 Locking: pick one story and tell it the same way every time

Your resume says **pessimistic locking on pause, resume, stop and delete**. The current Q23 answer says *optimistic version plus a Redis mutex*. An interviewer who reads your resume will notice. The most defensible single story is:

| Layer | Mechanism | Job |
|---|---|---|
| **Correctness** (✅ resume) | `SELECT ... FOR UPDATE` on the `job_definition` row inside a short transaction | Serialises pause, resume, stop and delete against the run-completion write |
| **API client safety** | `version` with `If-Match` (optimistic), returning `412` on mismatch | Stops an operator from acting on a stale screen |
| **Do not use** | A Redis lock as the *only* guard | A lock with a TTL can expire mid-operation. Without a fencing token, two writers can both believe they hold it. Redis is fine for **idempotency keys** and cache, not for correctness |

```sql
BEGIN;
SELECT status, version FROM job_definition WHERE id = :id FOR UPDATE;
-- state machine validates the transition in code, then:
UPDATE job_definition SET status = 'PAUSED', version = version + 1 WHERE id = :id;
INSERT INTO outbox_event (...) VALUES (...);
COMMIT;
```

Say it as: *"pessimistic lock for correctness on the write path, optimistic version for the human on the other end of the API."* The P99 gain from 680 to 210 ms came from **shortening the lock window and tuning cache eviction**. See [Q21–Q23](../staff_interview_100/volume_03_job_scheduling_concurrency_quartz.md).

---

## 3. Resilience: circuit breaker, retries, timeouts, bulkhead, DLQ

### 3.1 How they compose on the dispatch path

Resilience4j's default aspect order, outermost first, is **Retry → CircuitBreaker → RateLimiter → TimeLimiter → Bulkhead → call**.

```mermaid
flowchart LR
  A["Dispatch request"] --> R["Retry<br/>3 attempts, exp backoff + jitter"]
  R --> C["Circuit breaker<br/>fail fast when OPEN"]
  C --> RL["Rate limiter<br/>per downstream"]
  RL --> T["Time limiter<br/>hard timeout"]
  T --> B["Bulkhead<br/>bounded concurrency"]
  B --> H["HTTP call"]
  C -->|"OPEN"| F["Fallback<br/>write outbox, send via Kafka"]
  R -->|"exhausted"| F
  F --> K["Kafka jobs.dispatch"]
  K -->|"consumer fails N times"| D["DLT<br/>alert, replay tool"]
```

### 3.2 Policy matrix

| Mechanism | Setting (starting point) | Why | Basis |
|---|---|---|---|
| **Timeout** | Connect 500 ms, read 2 s, per-downstream override | Every network call needs a deadline. No timeout means a thread leak | 🟡 |
| **Retry** | Max 3 attempts, exponential backoff with **jitter**, `5xx`, timeouts and connect errors only | Jitter stops synchronised retry storms. **Never retry `4xx`** | 🟡 |
| **Retry safety** | Only with an **idempotency key** on the request | A retry after a lost response must not run the job twice | ✅ idempotency key |
| **Circuit breaker** | Count window of 50 calls, trip at 5% errors or 500 ms slow-call rate. Half-open with 10 probes | Matches the Q24 numbers. Stops hammering a struggling service | ✅ |
| **Breaker and retry together** | Retry sits **outside** the breaker. An open breaker throws `CallNotPermittedException`, and that exception is **not retried** | Otherwise you retry a call you already decided to skip | 🟡 |
| **Bulkhead** | Separate pool per downstream or per tenant tier. Slow billing cannot starve reporting | Isolates the blast radius ([Q25](../staff_interview_100/volume_03_job_scheduling_concurrency_quartz.md)) | ✅ |
| **Retry budget** | Cap retries at about 10% of requests per downstream | Retries multiply load exactly when the downstream is weakest | 🟡 |
| **Fallback** | Switch channel to Kafka and return `202` with a tracking ID | The caller still gets an answer. Work is durable | ✅ dual-channel |
| **DLQ / DLT** | After N failed consumer attempts, park the message with headers (error, attempts, original topic). **Alert** and keep a **replay tool** | A DLQ nobody watches is data loss with extra steps | 🟡 |

### 3.3 Retry versus fallback versus fail

| Failure | Right response |
|---|---|
| Transient network blip, single `503` | **Retry** with backoff and jitter |
| Sustained errors or latency | **Open the breaker**, fall back to Kafka |
| Validation error, `400` or `403` | **Fail now**. Retrying never helps. Mark the run `FAILED` with the error class |
| Poison message in a consumer | Retry topic, then **DLT** |
| Job's own business logic failed | Run `FAILED`, surfaced in the console. The Copilot's remediation agent handles the allow-listed classes ✅ |

---

## 4. Kafka and message queues

### 4.1 Topic design 🟡

| Topic | Key | Producer | Consumer | Notes |
|---|---|---|---|---|
| `jobs.dispatch` | `tenantId:jobId` | Outbox publisher | Downstream workers | Fallback channel. Key keeps **per-job ordering** |
| `jobs.results` | `tenantId:jobId` | Downstream workers | Scheduler workers | Completion and failure events |
| `jobs.events` | `jobId` | Outbox publisher | Audit, indexing pipeline, Copilot RAG | Lifecycle events for audit and search |
| `jobs.dispatch.retry-<n>` | same | Consumer error handler | Same consumers, delayed | Non-blocking retry tiers |
| `jobs.dispatch.dlt` | same | Error handler | Ops tooling | Parked messages with failure headers |

Key choices to defend:
- **Key by `tenantId:jobId`, not `tenantId` alone.** Keying by tenant sends a big tenant's traffic to one partition and creates a hot spot. The compound key preserves per-job order and still spreads load.
- **Partition count** is about consumer parallelism. 12 to 24 partitions is plenty for about 55 events a second and leaves headroom. You can add partitions later, but doing so **breaks key-to-partition mapping**, so over-provision a little at the start.

### 4.2 Reliability settings

| Side | Setting | Meaning |
|---|---|---|
| Broker | RF=3, `min.insync.replicas=2`, `unclean.leader.election.enable=false` | A write survives one broker loss and never goes to an out-of-date leader |
| Producer | `acks=all`, `enable.idempotence=true` | No loss and no producer-side duplicates on retry |
| Consumer | `enable.auto.commit=false`, commit **after** processing | At-least-once. Duplicates are possible, so the handler must be idempotent |
| Handler | Dedup on `idempotency_key` (Redis `SET NX EX` or a unique constraint) | Turns at-least-once delivery into **effectively once** processing |
| Errors | Retry topics with backoff, then DLT (Spring Kafka `@RetryableTopic`) | A poison message does not block its partition |

**Honest line:** Kafka's "exactly-once" holds *inside* Kafka (idempotent producer plus transactions). Once a side effect leaves Kafka, such as an HTTP call or a DB write, you need an idempotent consumer. Say that and you sound senior.

### 4.3 Queue or stream: when to use which here

| Need | Choice | Why |
|---|---|---|
| Replayable event log, many independent consumers (audit, search, Copilot) | **Kafka** ✅ | Retention plus consumer groups |
| One-off work item to one worker with per-message ack, delay or priority | **RabbitMQ / SQS** | Simple task-queue semantics, native delay and DLQ |
| Millions of tiny delayed tasks | **Not Kafka** | Kafka has no per-message delay. Use a queue or Quartz itself |

Quartz is the **time-based trigger**. Kafka carries the **event after the trigger fires**. Do not use Kafka as the scheduler.

### 4.4 Autoscaling and monitoring

- Scale consumers on **consumer lag** (HPA with a custom metric), not on CPU.
- Alert on: lag growth rate, DLT depth above zero, producer error rate, under-replicated partitions.
- Make the lag alert **per consumer group and per tenant tier**, so one tenant's backlog is visible.

---

## 5. Database, replication and caching

### 5.1 Topology 🟡 (matches the "primary + standby, Multi-AZ" statements in the repo)

```mermaid
flowchart TB
  APP["Scheduler API and workers"]
  PGB["PgBouncer<br/>transaction pooling"]
  P[("Primary<br/>AZ-a, all writes")]
  S[("Sync standby<br/>AZ-b, failover target")]
  R[("Async read replica<br/>AZ-c, console reads")]
  BK[("Backups and WAL archive<br/>point-in-time recovery")]
  APP --> PGB --> P
  P -->|"synchronous WAL"| S
  P -->|"asynchronous WAL"| R
  P --> BK
  APP -.->|"read-only history and search"| R
```

### 5.2 What goes where

| Traffic | Target | Why |
|---|---|---|
| Quartz triggers, locks and state transitions | **Primary only** | Quartz's clustered store relies on `SELECT ... FOR UPDATE` row locks. A replica cannot take them, and replica lag would break exactly-once |
| Pause, resume, stop, delete and their read-back | **Primary** | **Read-your-writes.** An operator pauses a job, refreshes, and must not see `RUNNING` |
| Run history, dashboards, search, reports | **Read replica** | Heavy and tolerant of seconds of lag |
| Hot job metadata | **Redis**, invalidated on write | About 80% fewer primary reads |

Replica rules:
- Route by **intent**, not by SQL type. The API chooses primary or replica explicitly (`@Transactional(readOnly = true)` mapped to the replica) for tolerant reads only.
- For a screen that follows a write, **read from the primary** or return the new state in the write response.
- If replica lag exceeds a threshold (for example 5 s), **fail over reads to the primary** and alert.

### 5.3 Durability and failover

| Question | Answer |
|---|---|
| Data loss on primary failure? | **Synchronous standby** means committed transactions are on two nodes. RPO is about zero for committed data. It costs a little commit latency |
| How long to recover? | RTO is on the order of tens of seconds with managed failover. **Quartz recovers** when the DNS endpoint flips, and its cluster check-in re-claims in-flight triggers |
| What about a region loss? | Cross-region async replica or snapshot copy. RPO is seconds to minutes. Decide whether the business needs it, because it is expensive |
| Backups | Daily base backup plus WAL archive for **PITR**. Test the restore. An untested backup is a hope |
| Schema change on a hot table | Expand, migrate, contract. See [Q29](../staff_interview_100/volume_03_job_scheduling_concurrency_quartz.md) |

### 5.4 Scaling the data tier, in order

1. Index and query tuning, short transactions, right-sized pool (PgBouncer).
2. Cache hot reads in Redis.
3. Move heavy reads to replicas.
4. Partition `job_run` by time and archive cold partitions to object storage.
5. Only then consider sharding **by tenant**. It is a last resort, because Quartz's clustered store assumes one database. Multiple scheduler **cells** (each with its own database) is the cleaner version.

---

## 6. API Gateway

### 6.1 What it owns, and what it must not

| Gateway does ✅ | Gateway does **not** do 🚫 |
|---|---|
| TLS termination, WAF, request size and schema limits | Business authorization such as "can this user pause *this* job" |
| JWT validation: signature (JWKS), `iss`, `aud`, `exp` | Tenant data filtering |
| Coarse scope check, for example `scheduler:write` | Orchestration or transformation of business logic |
| **Per-tenant rate limiting and quotas** (token bucket, Redis-backed) | Being the only place identity is checked |
| Routing, canary and blue-green, correlation ID injection | |
| Request and latency metrics per route and tenant | |

**Defence in depth:** the Scheduler API **re-validates** the JWT (signature and audience) and does its own authorization. If someone reaches the service directly, bypassing the gateway, they still get a `401`.

### 6.2 BFF for the React console

A **backend-for-frontend** keeps the OAuth tokens on the server and gives the browser only an `HttpOnly; Secure; SameSite` session cookie. The BFF calls the gateway with the bearer token. It removes tokens from `localStorage`, which XSS can read, and lets you **revoke a session server-side**.

---

## 7. Authentication and authorization

### 7.1 Frontend → backend: user identity

Flow: **OIDC Authorization Code with PKCE** through a BFF. PKCE protects the code exchange, and the BFF keeps the tokens off the browser.

```mermaid
sequenceDiagram
  autonumber
  participant U as Operator browser
  participant B as BFF
  participant I as IdP
  participant G as API Gateway
  participant A as Scheduler API
  U->>B: open console
  B-->>U: redirect to IdP with code challenge and state
  U->>I: login and MFA
  I-->>U: redirect back with auth code
  U->>B: auth code
  B->>I: exchange code plus code verifier
  I-->>B: ID token, access token 10 min, refresh token
  B-->>U: HttpOnly session cookie only
  U->>B: POST pause job, session cookie
  B->>G: same request with Bearer access token
  G->>G: verify signature, iss, aud, exp, scope, rate limit
  G->>A: forward with correlation ID
  A->>A: re-validate JWT, bind tenant, check role and job ownership
  A-->>U: 200 with new version
```

| Point | Setting |
|---|---|
| Access token lifetime | 5 to 15 minutes. Short, because JWTs are hard to revoke |
| Refresh token | **Rotation** with reuse detection. Held only by the BFF |
| Claims used | `sub`, `tenant_id`, `roles`, `scope`, `aud`. The `tenant_id` claim is **required**. A token without it is rejected |
| CSRF | `SameSite` cookie plus a CSRF token on state-changing calls |
| Logout and revoke | The BFF drops the session and the refresh token. IdP back-channel logout |
| Pure-SPA alternative | Without a BFF, keep the token in memory only. No `localStorage`. Accept a shorter session |

### 7.2 Backend → backend: service identity

Two different problems that people merge:

| Case | Mechanism | Standard |
|---|---|---|
| A job runs on a schedule with **no user present** and calls a downstream service | **OAuth2 Client Credentials**. The scheduler is a confidential client with its own scopes and a **per-tenant client or key** (this is where `api_key_id` in your audit trail comes from ✅) | RFC 6749 §4.4 |
| A user triggers an action and the downstream must know **who** | **Token exchange**. Swap the user's token for a narrower one with the downstream as audience. This avoids the **confused deputy** problem | RFC 8693 |
| Prove the *workload* is the genuine caller at the network layer | **mTLS** from the service mesh or pod identity. Optionally bind tokens to the cert | RFC 8705 |
| Scheduler to Kafka | **SASL/OAUTHBEARER** or mTLS, with **topic ACLs** per principal | Kafka security |
| Scheduler to DB, Redis | Short-lived credentials from a secrets manager. TLS required | |

```mermaid
sequenceDiagram
  autonumber
  participant W as Scheduler worker
  participant I as IdP
  participant M as Service mesh sidecar
  participant D as Downstream billing service
  W->>I: client credentials with client assertion, scope billing.run
  I-->>W: access token 5 min, aud billing, tenant claim
  W->>M: HTTP call with Bearer token
  M->>D: mutual TLS, workload identity verified
  D->>D: validate JWT aud and scope, check tenant, check idempotency key
  D-->>W: 200 result
```

### 7.3 Authorization model

| Layer | What it checks | Tool |
|---|---|---|
| **Gateway** | Token valid, coarse scope present, rate limit | Gateway policy |
| **API method** | **RBAC**: `VIEWER` read, `OPERATOR` pause and resume, `TENANT_ADMIN` create and delete, `SERVICE` machine calls ✅ | `@PreAuthorize` |
| **Object** | **Tenant match plus ownership or group.** Can this operator touch *this* job | Service code or a policy engine (OPA or Cedar) |
| **Database** | Row-level security by `tenant_id` | Postgres RLS |
| **Kafka** | Principal may produce or consume only its topics | ACLs |
| **Audit** | Every state change records `tenant_id`, actor, `api_key_id`, action, and before and after state ✅ | Audit publisher |

The key sentence: **RBAC answers "may this role do this verb". Tenant scoping and ownership answer "on *which* objects".** Most multi-tenant data leaks are missing object-level checks, not missing roles.

```mermaid
flowchart LR
  R["Request with JWT"] --> G["Gateway<br/>authn + scope + rate limit"]
  G --> A["API<br/>re-validate, RBAC"]
  A --> O["Object check<br/>tenant and ownership"]
  O --> D["DB row-level security"]
  D --> AU["Audit event"]
  O -.->|"deny"| X["403 and security alert"]
```

---

## 8. One request, end to end

**"Operator pauses a running job"**

1. Browser → BFF (cookie) → gateway (JWT, scope, rate limit) → API (re-validate, RBAC, tenant and ownership).
2. API opens a transaction: `SELECT ... FOR UPDATE` on the job row, state machine validates `RUNNING → PAUSED`, updates, writes an **outbox** row and an **audit** row, commits.
3. The Redis cache entry is invalidated by pub/sub, and the response returns the new `version`.
4. The outbox publisher emits `job.paused` to `jobs.events`. Audit and search consumers pick it up. Dedup is by event id.
5. The worker running the job finishes its current step, sees `PAUSED` under the same row lock, **records the result and does not arm the next fire time.**

**"A cron job fires and the billing service is slow"**

1. Quartz acquires the trigger under a DB row lock. One node wins.
2. The state machine moves `SCHEDULED → RUNNING` and inserts `job_run` (unique on job and fire time).
3. The call goes through retry, breaker, timeout and bulkhead. Latency crosses the threshold and the breaker opens.
4. The dispatcher writes the outbox row and the caller gets `202` with a tracking ID.
5. Kafka delivers to billing workers. The idempotency key stops a duplicate if the original HTTP call did succeed. Results return on `jobs.results`.

---

## 9. Fit to your project: what to claim, what to verify

| Area | You can say with confidence ✅ | Say only if true for your build 🟡 |
|---|---|---|
| Scheduler core | Quartz on OpenShift, cron, one-shot and chained jobs, state machine, pessimistic locking | Exact lock strategy per transition, the `job_run` unique constraint |
| Resilience | Circuit breakers, dual-channel HTTP + Kafka with runtime switching | Specific thresholds (50 calls, 5%, 500 ms), retry with jitter, retry budgets, bulkhead sizes |
| Messaging | Kafka as the backbone | Topic names, outbox poller versus CDC, retry topics, DLT process |
| Data | Postgres, Redis, P99 gain from lock and cache work | Sync standby, read-replica routing, monthly partitioning |
| Security | OAuth2/JWT, RBAC, tenant-aware audit with `tenant_id` and `api_key_id` | BFF, PKCE, token exchange, mTLS mesh, Kafka ACLs, RLS |
| Scale | About 1.2M executions a day, about 40 tenants | Peak factor, partition counts, sizing estimates (these are estimates) |

**Five questions to answer for yourself before an interview** (write the answers into your own notes):
1. When an operator pauses a job that is mid-run, **exactly** what happens in your code?
2. What did the breaker trip on (errors, latency or both), and what was the actual threshold?
3. How do you know a Kafka-delivered job did not also run over HTTP? What is the idempotency key and where is it checked?
4. Which reads hit a replica, and what happens when it lags?
5. How does a scheduled job authenticate to a downstream service when no user is logged in?

**Consistency fixes recommended in the existing docs** (not applied, because they change your stated story):
- [staff/volume_03 Q23](../staff_interview_100/volume_03_job_scheduling_concurrency_quartz.md) leads with optimistic versioning plus a Redis mutex. Align it with the resume (pessimistic row lock) using the table in 2.5.
- [genai/05](../genai/05_sidecar_pattern_ai_governance.md) and [epam/10](../epam_solution_architect/10_architecture_modelling_governance.md) mention Temporal as a later adoption. Keep that framed as "evaluated or planned" unless you shipped it.

---

## 10. Spoken answers (about 1.5 to 2 minutes each)

### S1. "Walk me through the architecture of your job scheduler."

> "Think of the scheduler as an airport control tower: its job is not to fly the planes, but to make sure every one takes off exactly once, on time, and never collides with another. Operators work in a React console; requests pass a gateway that checks identity and rate limits per tenant, then reach a stateless Spring Boot API.
>
> The heart is a clustered Quartz engine on OpenShift, backed by PostgreSQL. The database row locks guarantee that when a trigger is due, exactly one pod wins it. A state machine owns every transition, scheduled, running, paused, stopped, completed, and we serialize those transitions with pessimistic locks, which is how we cut P99 on state changes from 680 to 210 milliseconds.
>
> Workers call downstream services over HTTP behind a circuit breaker. If a downstream degrades, we switch the channel to Kafka at runtime, so work is queued durably rather than lost. Everything is tenant-scoped and audited. About forty tenants, a million-plus executions a day, and the design goal throughout was simple: a slow neighbour must never stop the clock."

### S2. "How do retries, circuit breakers and Kafka work together?"

> "Retries, breakers and queues are three answers to three different questions. A retry asks: was that a blip? A circuit breaker asks: is this dependency sick? A queue asks: can this work wait safely?
>
> For a transient error, we retry, but only three times, with exponential backoff and jitter so clients don't stampede together, and only when the request carries an idempotency key. Never on a four-hundred.
>
> If failures or latency keep climbing, the breaker opens and we stop calling at all, because hammering a struggling service is how outages spread. At that moment we don't fail the job. We write it to an outbox in the same transaction as the state change, and Kafka carries it to the consumer, returning a tracking ID to the caller.
>
> The catch is duplicates, so the consumer checks the idempotency key first. Poison messages go through retry topics and finally a dead-letter topic that someone is actually paged for."

### S3. "How does authentication work from the browser and between services?"

> "I separate two identities: the human and the workload. For the human, the React console signs in through OIDC, Authorization Code with PKCE, and a backend-for-frontend keeps the tokens server-side so the browser only holds an HttpOnly cookie. Access tokens live ten minutes, refresh tokens rotate.
>
> At the gateway we verify signature, issuer, audience, expiry and scope. But we don't trust the gateway alone: the API validates again, applies role-based access, and then checks the object, does this operator's tenant own this job. Postgres row-level security is the last net.
>
> When a scheduled job calls another service with no human present, it uses OAuth client credentials, a per-tenant identity that lands in our audit trail. When a user action must flow downstream, we exchange the token so the downstream sees the user, not an all-powerful service account. Mutual TLS proves the caller is the genuine workload."

### S4. "Why not use read replicas for the scheduler?"

> "We do use them, just not where it would hurt. Imagine an operator pauses a job, refreshes, and the screen still says running. That's replication lag, and it erodes trust in the whole tool.
>
> So we route by intent. Anything that changes or immediately re-reads state goes to the primary. Quartz in particular must stay on the primary, because its clustered mode relies on row locks that a replica can't give, and lag would break the exactly-once guarantee. Run history, dashboards and reports go to an asynchronous replica, where a few seconds of staleness is invisible.
>
> For durability, a synchronous standby in a second availability zone means committed transactions exist on two nodes, so failover loses nothing. And if replica lag crosses a threshold, reads fall back to the primary and we get alerted. Replicas are for scale, and the primary is for truth."

### S5. "How do you make sure a job never runs twice, or never at all?"

> "There are three places a job can be duplicated or dropped, and I defend each one. First, the trigger: Quartz's clustered store uses a database row lock, so when a trigger is due only one node acquires it, and a unique constraint on job and fire time is a second line of defence.
>
> Second, the dispatch: every execution carries an idempotency key, so a retry or a Kafka redelivery is recognised and dropped by the receiver. We assume at-least-once delivery everywhere and make the handler safe, instead of chasing a mythical exactly-once.
>
> Third, the misses: if the database is saturated and a trigger misfires, we have an explicit misfire policy per job type, fire once now for payments, skip for idempotent syncs. Add monitoring on lateness and a replay tool, and you get an honest guarantee: never twice in effect, and never silently skipped."

---

## 11. Connecting the central scheduler to remote jobs

The scheduler does **not** contain the business logic of every job. Billing, reporting and data-sync logic lives in **remote services**, owned by other teams, often in other clusters or networks. The scheduler owns **when, who, state, retries and audit**. The remote service owns **what the job does**. The whole design is the contract between them.

> **Basis.** The dual-channel HTTP + Kafka dispatch is ✅ on your resume. The registry, lease and heartbeat protocol, pull agents and run-scoped tokens below are 🟡 proposed. They are the standard way to make that dispatch safe. Use them as "the design I'd use" unless you built them. I do not know how your remote jobs were actually wired, so confirm with the checklist in 11.9.

### 11.1 From the UI to a remote execution

A user never types a raw URL. They pick a **job type** that a remote team **registered in advance**, and fill a form generated from that job type's schema.

```mermaid
flowchart LR
  UI["Ops console<br/>pick job type, fill form, set schedule"] --> API["Scheduler API"]
  REG[("Job type registry<br/>name, version, schema,<br/>target, auth profile, limits")]
  API -->|"validate params against schema,<br/>check RBAC for this job type"| REG
  API --> DB[("PostgreSQL<br/>job definition, Quartz trigger")]
  DB --> WRK["Quartz worker fires"]
  WRK --> SEL{"Channel per job type"}
  SEL -->|"push"| HTTP["HTTP execute endpoint"]
  SEL -->|"event"| KF["Kafka command topic"]
  SEL -->|"pull"| AG["Remote agent polls for work"]
  HTTP --> REM["Remote job service"]
  KF --> REM
  AG --> REM
  REM -->|"result, heartbeat"| WRK
```

| Registry field | Why it exists |
|---|---|
| `jobType`, `version` | Stable name and a versioned contract. A breaking change is a new version, not an edit |
| `paramsSchema` (JSON Schema) | The UI renders the form from it, and the API validates every submit against it |
| `target` | Base URL, topic or agent pool. **Only the owning team can set it**, never a scheduling user |
| `authProfile` | Which client identity, audience and scopes to use (a **reference**, never a secret) |
| `defaultTimeout`, `retryPolicy`, `maxConcurrency` | Safe defaults that tenants can only tighten |
| `idempotent: true or false` | Decides whether the scheduler may auto-retry after an unknown outcome |
| `owners`, `allowedTenants`, `requiredRole` | Who may schedule this job type |

This also answers a security question for free. Because the target comes from the registry, a tenant cannot point the scheduler at an internal address. That is the **SSRF** risk in "user-configured URL" designs.

### 11.2 Three ways to reach a remote job

| Model | How | Use when | Trade-off |
|---|---|---|---|
| **Push (HTTP)** | Scheduler calls the remote `execute` endpoint, which returns `202` with a run reference | Remote service is reachable from the scheduler and wants low latency | Needs inbound access to the remote. Breaker needed ✅ |
| **Event (Kafka)** | Scheduler publishes a command to `jobs.dispatch.<service>`. Remote consumes and publishes to `jobs.results` | Remote may be slow or briefly down, or you need a durable buffer | Eventual. Needs idempotent consumers. Also the failover channel ✅ |
| **Pull (agent)** | A small agent inside the remote network long-polls the scheduler for work and reports back, **outbound only** | Remote sits behind a firewall, on-prem or in a customer network | More moving parts. The scheduler must manage leases |

Default recommendation: **push for internal microservices, Kafka for bursty or slow work, pull for anything across a trust or network boundary.** One job type uses one primary channel, and Kafka is the runtime fallback when the HTTP breaker opens ✅.

### 11.3 The execution contract

Every channel carries the **same envelope**, so remote teams implement one thing.

```json
{
  "runId": "9f1c...e2",
  "jobId": "INV-RECON-0419",
  "jobType": "billing.invoice-run",
  "jobTypeVersion": 3,
  "tenantId": "acme",
  "fireTime": "2026-12-18T06:00:00Z",
  "attempt": 1,
  "idempotencyKey": "acme:INV-RECON-0419:2026-12-18T06:00:00Z",
  "deadline": "2026-12-18T06:30:00Z",
  "params": { "invoiceBatch": "2026-12" },
  "callback": { "report": "https://scheduler.internal/v1/runs/9f1c...e2", "heartbeatSeconds": 30 }
}
```

| Rule | Why |
|---|---|
| `idempotencyKey` is **derived from job and fire time**, and **identical across retries** | A retry or a Kafka redelivery must be recognisable and dropped |
| The remote returns `202 Accepted` immediately, then works | A scheduler thread is never held for a ten-minute job |
| Remote reports `heartbeat`, optional `progress`, and exactly one terminal `result` | The scheduler tracks liveness and the final outcome |
| Terminal result is `SUCCEEDED`, `FAILED` (with `errorClass`, `retryable`) or `CANCELLED` | Lets the scheduler decide retry versus fail without parsing text |
| Remote exposes `GET /runs/{runId}` and `POST /runs/{runId}/cancel` | Needed for reconciliation and for "Stop" from the UI |
| Remote must **dedupe on `idempotencyKey`** | Part of onboarding. A job type that cannot is marked `idempotent: false` and is never auto-retried after an unknown outcome |

### 11.4 Run lifecycle

```mermaid
stateDiagram-v2
  [*] --> QUEUED: trigger fired
  QUEUED --> DISPATCHED: sent via channel
  DISPATCHED --> RUNNING: remote accepted and first heartbeat
  RUNNING --> SUCCEEDED: terminal result ok
  RUNNING --> FAILED: terminal result failed
  RUNNING --> LEASE_EXPIRED: heartbeats stopped
  DISPATCHED --> LEASE_EXPIRED: no accept in time
  LEASE_EXPIRED --> RUNNING: reconcile says still running
  LEASE_EXPIRED --> DISPATCHED: reconcile says unknown, retry with same key
  LEASE_EXPIRED --> UNKNOWN: not idempotent, needs operator
  FAILED --> DISPATCHED: retryable and attempts left
  RUNNING --> CANCELLED: stop requested and acknowledged
  SUCCEEDED --> [*]
  FAILED --> [*]
  CANCELLED --> [*]
  UNKNOWN --> [*]
```

A run has its own state, separate from the **job** state in 2.1. The job goes `SCHEDULED → RUNNING → SCHEDULED`, while each run walks the diagram above.

### 11.5 Async push with heartbeat, callback and cancel

```mermaid
sequenceDiagram
  autonumber
  participant UI as Ops console
  participant S as Scheduler worker
  participant DB as PostgreSQL
  participant R as Remote job service
  participant W as Lease reconciler
  S->>DB: insert run QUEUED with idempotency key, lease 90 s
  S->>R: POST execute, envelope, run token
  R-->>S: 202 Accepted
  S->>DB: run DISPATCHED
  loop every 30 s
    R->>S: heartbeat with progress
    S->>DB: extend lease
  end
  R->>S: POST result SUCCEEDED
  S->>DB: run SUCCEEDED, job back to SCHEDULED, audit
  Note over UI,R: Stop requested from the UI
  UI->>S: stop job
  S->>R: POST cancel
  R-->>S: 200 cancelling
  R->>S: result CANCELLED
  Note over S,W: If heartbeats stop
  W->>DB: find runs with expired lease
  W->>R: GET run status
  R-->>W: RUNNING or SUCCEEDED or unknown
  W->>DB: resume tracking, or retry with same key
```

### 11.6 The pull-agent model (remote behind a firewall)

```mermaid
sequenceDiagram
  autonumber
  participant A as Remote agent
  participant G as Gateway
  participant S as Scheduler API
  participant DB as PostgreSQL
  A->>G: long-poll for work, agent token, pool name
  G->>S: forward after token check
  S->>DB: claim next run for this pool, set lease, skip locked rows
  S-->>A: envelope with run token
  A->>A: execute job locally
  loop every 30 s
    A->>S: heartbeat
  end
  A->>S: result with run token
  S->>DB: close run, release lease
```

- **Outbound only.** The remote network opens no inbound port, which is the point.
- Claiming uses `SELECT ... FOR UPDATE SKIP LOCKED`, so many agents can poll without double-claiming the same run.
- A crashed agent stops heartbeating, the lease expires, and the run is re-offered. The same idempotency rules apply.

### 11.7 Authentication between the two backends

There are **two directions**, and each needs its own proof.

| Direction | What proves identity | What limits power |
|---|---|---|
| **Scheduler → Remote** (dispatch, cancel, status) | OAuth2 **client credentials**. Token `aud` = that remote service. **mTLS** at the transport layer | Scopes `job:execute`, `job:cancel`, `job:status`. **Tenant bound into the token** (per-tenant client, or a tenant claim the remote enforces) so a shared scheduler identity cannot be used across tenants. This is the confused-deputy guard, and where `api_key_id` in audit comes from ✅ |
| **Remote → Scheduler** (heartbeat, result) | Remote's own client credentials, `aud` = scheduler, plus mTLS | Scope `scheduler:report` **plus a run token** minted at dispatch |
| **Legacy remote** with no OIDC | **HMAC-SHA256** signature over `timestamp + body`, with a 5-minute replay window and per-service secret from the secrets manager | Rotate secrets, reject old timestamps. Same idea as webhook signing in [staff/volume_08 Q71](../staff_interview_100/volume_08_payments_webhooks_ledgers.md) |
| **Kafka path** | SASL/OAUTHBEARER or mTLS per service principal | **ACLs are topic-granular**, so use a topic **per remote service** (`jobs.dispatch.billing`). A service can read only its own topic and write only `jobs.results` |
| **Pull agent** | Agent credential per pool, short-lived | Can claim only runs for its pool. Cannot read other pools |

**The run token** is the detail that stands out. At dispatch the scheduler mints a short-lived signed token with `sub = runId`, `tenant`, `aud = scheduler`, `exp = deadline + grace`. A callback is accepted only if it carries a valid run token, **and** the calling client is the registered owner of that job type. So a compromised or buggy remote service cannot report results for someone else's run, or for another tenant.

```mermaid
sequenceDiagram
  autonumber
  participant S as Scheduler worker
  participant I as IdP
  participant M as Mesh sidecar
  participant R as Remote billing service
  S->>I: client credentials, aud billing, scopes execute and cancel, tenant acme
  I-->>S: access token, 5 min
  S->>S: mint run token, sub runId, aud scheduler, exp deadline plus grace
  S->>M: POST execute with Bearer token and envelope
  M->>R: mutual TLS, caller workload verified
  R->>R: verify JWT aud and scope, tenant match, dedupe on idempotency key
  R-->>S: 202 Accepted
  R->>I: client credentials, aud scheduler, scope report
  I-->>R: access token
  R->>S: POST heartbeat and result, Bearer token plus run token
  S->>S: verify token, verify run token matches runId and owner, then apply
```

Network and secrets, briefly:
- Private connectivity (VPC peering, PrivateLink, VPN) and an **egress allow-list**. The scheduler can reach only registered targets.
- Credentials live in a secrets manager and are **referenced by id** from the registry. A job's `params` never contain secrets, and payloads with PII are encrypted or redacted before logging ✅ tenant-aware audit.

### 11.8 Failure scenarios and answers

| Scenario | What happens |
|---|---|
| Remote is down at dispatch | Retry with backoff and jitter. The breaker opens, so the Kafka fallback takes over ✅. The run stays `QUEUED` and is visible in the UI |
| Remote accepts, then crashes mid-job | Heartbeats stop, the lease expires, the reconciler asks `GET /runs/{id}`. If unknown and `idempotent: true`, **redispatch with the same key**. If not idempotent, mark `UNKNOWN` and alert |
| Result callback is lost | The reconciler's status poll recovers it, and a heartbeat after completion is ignored. **Callbacks are not trusted as the only signal** |
| Duplicate callback | Terminal state is **write-once**. A second result for a closed run gets `409` and is logged |
| Scheduler pod dies while the remote runs | The run row and lease are in Postgres. Another pod's reconciler picks it up. The remote does not need to know |
| Operator clicks Stop | Scheduler sends `cancel`. The run goes `CANCELLED` only after the remote **acknowledges**. If it never does, the lease expires into `UNKNOWN`, **never a silent success** |
| Remote needs 3 hours | A long lease with heartbeats, a per-job-type `deadline`, and no thread held on the scheduler |
| Remote contract changes | New `jobTypeVersion`. Running definitions stay pinned to their version until migrated |
| Clock skew | Leases use **server-side timestamps** the scheduler writes, never remote clocks |

### 11.9 Questions to answer for yourself on this part

1. Did your remote jobs get **dispatched over HTTP**, **Kafka**, or both, and **which one was the default**?
2. How does the scheduler learn that a remote job **finished**: callback, polling, a result topic or all three?
3. What happens when a remote job is running and the scheduler pod dies?
4. How do the two backends **authenticate each other** in your system (OAuth2 client credentials, mTLS, API key)?
5. Can a user type a **target URL** in the UI, or choose from registered job types?

---

## 12. Remote jobs: interview questions and spoken answers

### R1. "How does your central scheduler run jobs that live in other systems?"

> "A scheduler that tries to contain every job's logic becomes the system nobody dares to change. So ours owns the *when*, and the remote service owns the *what*. Teams register a job type in a catalogue: its name, version, a JSON schema for parameters, its endpoint, and the identity we should use. The UI builds its form from that schema, so a user picks a job and fills in parameters. They never type a URL.
>
> When the trigger fires, the worker builds one envelope: run id, tenant, fire time, parameters, and an idempotency key derived from job plus fire time. It sends it over HTTP, or onto a Kafka topic if the breaker is open, and the remote answers 202 straight away.
>
> From then on the remote heartbeats and finally reports one terminal result. The scheduler owns the state, the retries and the audit trail. The remote just does the work, safely, once."

### R2. "How do the two backends authenticate each other?"

> "I treat it as two directions, because trust is not symmetric. When the scheduler calls a remote service, it uses OAuth client credentials: a token whose audience is that service, with narrow scopes like execute and cancel, and the tenant bound into it, so one shared identity can't be used across tenants. Mutual TLS from the mesh proves the workload itself.
>
> The return path is where people get lazy. The remote reports results using its own client credentials, but I add one more lock: at dispatch we mint a short-lived run token, bound to that run id and tenant. A callback is only accepted if both the service token and the run token check out. So even a compromised remote cannot report on someone else's job.
>
> Legacy systems without OAuth get HMAC-signed requests with a five-minute replay window. Same principle: prove who, limit what."

### R3. "How do you handle long-running remote jobs, and know when they finish?"

> "You never hold a thread on a ten-minute job, and you never trust a single signal. The remote returns 202 immediately and takes out a lease: the scheduler records a ninety-second lease in the database, and every thirty-second heartbeat extends it. The final result arrives as one callback or a Kafka event.
>
> The safety net is a reconciler. If heartbeats stop, the lease expires, and the reconciler doesn't guess; it asks the remote for the run's status. Still running? Keep waiting. Finished? Record it. Truly unknown? If the job is idempotent we redispatch with the same key; if not, we mark it unknown and page a human.
>
> So a lost callback, a crashed pod or a restarted scheduler all converge on the same answer: the database holds the truth, and the remote can always be asked."

### R4. "What if the remote system is behind a firewall or on-prem?"

> "Then I flip the direction of the connection. Instead of the scheduler reaching in, a small agent inside that network reaches out: it long-polls the scheduler for work, executes locally, heartbeats and reports back. The remote team opens no inbound port, which security teams love.
>
> On our side the claim is an atomic database operation, a select-for-update with skip-locked, so many agents can poll one pool without double-claiming a run. Each agent has its own short-lived credential scoped to a pool, so it can claim only its own work.
>
> The rest is identical: same envelope, same idempotency key, same lease and heartbeat. If an agent dies, its lease expires and the run is offered again. Push for internal services, pull for anything across a trust boundary."

### R5. "Users configure jobs from the UI. What stops them pointing the scheduler somewhere dangerous?"

> "The answer is: users configure parameters, never destinations. A destination is a platform decision. Every target lives in a registry, and only the owning team can edit it, so a tenant can't aim the scheduler at an internal address. That one choice removes the whole server-side request forgery class of bugs.
>
> Parameters are validated against the job type's JSON schema on every submit. Permissions are checked per job type, so a viewer can't schedule billing runs. Credentials are never in the parameters; the registry holds a reference and the secrets manager holds the value, with rotation.
>
> Underneath, there's an egress allow-list, so even a bug in our code can't call an unregistered host. Layers: registry, schema, role, network."

### R6. "An operator clicks Stop on a job that's running remotely. What happens?"

> "Stop is a request, not a fact, so we model it honestly. The scheduler marks the run as cancel-requested and sends a cancel call to the remote. A well-behaved job checks for cancellation at safe points, finishes its current step cleanly and reports CANCELLED. Only then does the run move to CANCELLED, and the next fire time is disarmed under the same row lock we use for pause.
>
> If the remote never acknowledges, we don't pretend. The lease expires, the run becomes unknown, and an operator is alerted, because claiming 'stopped' while a payment batch is still running is worse than admitting uncertainty.
>
> Cancellation is part of the contract every remote team signs up to: execute, status, cancel. A job type that can't cancel is flagged in the console, so nobody is surprised."

### R7. "A remote service times out, but the job actually ran. How do you avoid running it twice?"

> "That ambiguity is the heart of distributed systems: a timeout means 'I don't know', not 'it failed'. So every dispatch carries an idempotency key derived from the job and its fire time, and it is identical across every retry and every channel.
>
> The remote's first act is to check that key. If it has already seen it, it returns the existing run instead of starting another. That's what makes it safe for the breaker to flip us from HTTP to Kafka in the middle of an attempt: if the HTTP call did succeed, the Kafka copy is recognised and dropped.
>
> For job types that can't dedupe, we flag them as non-idempotent, and the scheduler refuses to auto-retry after an unknown outcome. It marks the run for a human instead. Safe by default, automatic only when proven."

### R8. "How do you onboard a new remote job and change its contract safely?"

> "Onboarding is a checklist, not a meeting. A team registers a job type with a versioned schema and proves five things in a contract test: it accepts the envelope and returns 202; it dedupes on the idempotency key; it heartbeats and reports one terminal result; it supports status and cancel; and it validates our token's audience and tenant.
>
> Versioning is where platforms break. A change that isn't backward compatible becomes a new job type version, and existing job definitions stay pinned to the old one until their owners migrate, with the console showing which tenants still use it.
>
> Finally, limits are the platform's, not the team's: default timeouts, max concurrency and a bulkhead per job type, so a new onboard with a bug can only hurt itself."

---

## 13. Quick reference

| Question | One-line answer |
|---|---|
| Why is Quartz on the primary? | Its clustered store needs `SELECT ... FOR UPDATE` row locks, and replica lag would break exactly-once |
| Retry outside or inside the breaker? | **Outside**, and never retry `CallNotPermittedException` |
| Why compound Kafka key? | Per-job ordering without a per-tenant hot partition |
| Exactly-once? | Inside Kafka only. End to end means idempotent consumers |
| Why a BFF? | Tokens stay off the browser, and sessions can be revoked server-side |
| Client credentials versus token exchange? | No user present versus act on the user's behalf |
| RBAC enough? | No. Add tenant and object checks, then RLS as the last net |
| Redis lock for correctness? | No. Use it for idempotency keys and cache. Correctness lives in the DB |
| How does the scheduler run a job in another system? | Registered job type, one envelope, `202` then heartbeat and one terminal result, over HTTP, Kafka or a pull agent |
| Why a run token as well as a service token? | A remote can then report **only** on the run it was given, for that tenant |
| Timeout means failed? | No. It means unknown. Same idempotency key on every retry, reconcile by asking the remote |
| Remote behind a firewall? | Pull agent, outbound only, claim with `FOR UPDATE SKIP LOCKED` |
| User-configured target URL? | Never. Users pick a registered job type, so there is no SSRF |
