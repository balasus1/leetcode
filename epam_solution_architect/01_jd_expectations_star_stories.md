# 01: STAR Stories Mapped to Every EPAM JD Expectation

> Each JD responsibility gets a **spoken answer (1.5–2 min)**, a **STAR table**, and a **"What I'd do better"** line. The last item matters: EPAM panels reward self-critique, because it signals architectural maturity.
>
> **Legend:** ✅ = backed by a resume bullet · 🟡 = reasonable extension of a resume project. **Confirm it's true before you claim it**, or reword it as "how I would".
>
> **Canonical numbers** (keep these identical across every answer; they match [interview_prep/epam_technical_architect_50_master_qa.md](../interview_prep/epam_technical_architect_50_master_qa.md)):
>
> | Project | Numbers |
> |---|---|
> | Train ticketing | ~1M users/day, peak ~3,500 booking req/s, Redis 7-min seat hold, checkout P99 4.2 s → 240 ms, 99.99% inventory accuracy |
> | Job scheduler | Quartz on OpenShift, P99 state transition 680 ms → 210 ms, Redis metadata TTL 10 min, ~80% DB reads removed, 99.99% uptime |
> | Morgan Stanley CRM | 12M interaction records, 6 servers, 7,000 interactions/s, 4× batch-write throughput, micro-batch 500 rows / 50 ms |
> | getConsenso | 850 signed-up users, 50k+ monthly visitors, OpenAPI scanning, Java/TS/Go/Kotlin stubs, tenant-aware GDPR audit |

## Index

| # | JD expectation | Story |
|---|---|---|
| S1 | End-to-end architecture & solution blueprints | Centralized Job Scheduler blueprint |
| S2 | Translate business requirements into technical solutions | Train ticketing passenger flow |
| S3 | Enterprise-grade Java application design | Morgan Stanley CRM ingestion engine |
| S4 | Architecture discussions, technology selection, technical governance | Whiteboarding, RFPs, ADRs (Quartz vs alternatives) |
| S5 | C4 / 4+1 architectural modelling | Scheduler modelled in C4 + 4+1 |
| S6 | HLD, LLD, SAD, SARR, deployment/integration/security architectures | Ticketing document set |
| S7 | Distributed / event-driven design, modularization, decomposition | Monolith → microservices pathway |
| S8 | Circuit breaker | Scheduler dual-channel HTTP + Kafka |
| S9 | Saga | Ticketing booking Saga |
| S10 | Choreography vs orchestration | Booking (choreography) vs scheduler chains (orchestration) |
| S11 | 2PC / 3PC trade-offs | Why XA was rejected for payment + inventory |
| S12 | CQRS | Seat search read model vs booking write model |
| S13 | Application modernization | Legacy assessment → AI-enabled architecture |
| S14 | NFR definition & enforcement | NFR catalogue for ticketing |
| S15 | SLA vs SLO | Scheduler SLOs and the client SLA |
| S16 | CAP theorem | Seat inventory (CP) vs live train tracking (AP) |
| S17 | HA, fault tolerance, performance tuning | End-to-end diagnosis: Lighthouse → JMeter → EXPLAIN ANALYZE → JVM |
| S18 | REST, event-driven, streaming integration | Kafka → Spark → Hadoop/AWS lakehouse; socket streaming |
| S19 | API management, governance, EIP | getConsenso |
| S20 | Third-party / SaaS integration | Payment gateways, Factiva, GitHub/Jira/Linear |
| S21 | Security & compliance | AML platform, PKCS#11/JCA, GDPR audit |
| S22 | IAM, OAuth2, OIDC, JWT, SSO | OAuth2/JWT + RBAC on Kafka microservices |
| S23 | Hands-on coding, POCs, framework components | Circuit-breaker SDK, scheduler core, RAG agent |
| S24 | Production-grade AI (MLOps/LLMOps, serving, secure integration) | RAG Document Q&A agent → Scheduler Copilot |
| S25 | Mentoring, standards, code reviews, design assessments | Remote teams, OpenHands quality gates |
| S26 | Resolve critical challenges / bottlenecks / emerging tech adoption | 4× CRM batch writes |

---

## S1. End-to-end application architecture & solution blueprints ✅

**Likely prompt:** *"Walk me through an end-to-end solution blueprint you owned."*

### 🎤 Spoken answer (~2 min)
"Imagine an airport where every airline runs its own air-traffic tower—sooner or later, two planes land on the same runway. At **Bahwan CyberTek**, product teams ran ad-hoc cron jobs with duplicate failover runs and no audit trail.

I architected our **centralized job scheduler** end-to-end around three archetypes—fire-and-forget, recurring cron, and chained multi-step—plus pause, resume, stop, and delete with full audit. We set hard NFRs: 99.99% availability, zero duplicate pod execution, and P99 state transitions under 250 milliseconds. A React admin console uses contract-first OpenAPI over Spring Boot and **clustered Quartz on PostgreSQL** across OpenShift pods, keeping pessimistic locks strictly at state acquisition. Its **dual-channel integration** runs synchronous REST normally and switches at runtime to Kafka when a circuit breaker opens, backed by OAuth2/JWT with RBAC, Redis metadata caching, and OpenTelemetry into Prometheus and Grafana.

I captured C4, HLD, LLD, and ADRs—like Quartz over Spring Scheduled and Kafka fallback—and built the reference vertical slice. P99 dropped from 680 to 210 milliseconds at 99.99% uptime as teams onboarded via configuration."

| STAR | |
|---|---|
| **S** | Fragmented per-team schedulers; duplicate runs after failover; no central audit |
| **T** | Design and lead a shared, multi-team scheduling platform |
| **A** | Capability map → NFRs → layered blueprint (UI, core, state machine, dual-channel integration, cross-cutting) → C4/HLD/LLD/ADRs → hands-on reference slice |
| **R** | P99 **680 → 210 ms**, **99.99%** uptime, central audit, config-based onboarding |

**What I'd do better:** "I'd introduce a durable workflow engine such as **Temporal** for the chained, long-running jobs from day one. We hand-built checkpointing and retries that Temporal gives you out of the box. I'd also have defined SLOs per job tier earlier, instead of a single platform SLO."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Architecture Vision & Domain Events"] -->|"Strangler Fig + Build vs Buy Matrix"| Design["Event-Driven Core (Kafka + Bounded Services)"]
    Design -->|"Paved Road Templates"| Exec["Incrementally Migrate & Measure SLOs"]
```

---

## S2. Translating business requirements into scalable technical solutions ✅

**Likely prompt:** *"Give an example where you converted fuzzy business needs into a concrete architecture."*

### 🎤 Spoken answer (~2 min)
"Selling train tickets at morning rush hour is like running a flash sale on musical chairs—if two people sit in the same seat, trust vanishes instantly. On our **train ticketing platform**, the business needed roughly one million users a day and 3,500 peak booking requests per second to check out under one second at P99, with **zero double-bookings** and no lost seats.

The original design locked database rows across the entire checkout, which collapsed under peak traffic. So I mapped the journey into bounded contexts—Search, Seat Inventory, Booking, Payment, Invoicing, and Notifications—and traded global locks for a **provisional seat hold in Redis with a 7-minute TTL**. An **event-driven Saga on Kafka** drives the flow from SeatReserved to payment and either BookingConfirmed or a compensating SeatReleased, while a background job expires abandoned holds. I pressure-tested the blueprint with failure scenarios like bank timeouts after debiting, adding payment reconciliation and idempotent callbacks.

The result: zero double-bookings, 99.99% inventory accuracy, and checkout P99 slashed from 4.2 seconds to 240 milliseconds."

| STAR | |
|---|---|
| **S** | Morning-rush booking failures; lock contention; P99 4.2 s |
| **T** | Convert "no double-booking, no lost seats" into an architecture |
| **A** | Quantified NFRs → bounded contexts → Redis TTL holds + Kafka Saga + compensations → failure-scenario walkthroughs with business |
| **R** | **0** double-bookings, **99.99%** accuracy, P99 **4.2 s → 240 ms** |

**What I'd do better:** "I'd add a **virtual waiting room** (queue-based admission) for extreme peaks such as festival booking openings, rather than relying only on scaling. I'd also publish the event contracts to a schema registry from day one; we added it later after a breaking change."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Hot Path"] -->|"JFR Flamegraph + Thread Dump"| Root{"Bottleneck?"}
    Root -->|"Lock Contention"| Fix1["Partition State / StampedLock / ConcurrentMap"]
    Root -->|"GC Pause Spike"| Fix2["Off-Heap Buffer / Primitive Reuse / ZGC"]
```


---

## S3. Designing enterprise-grade Java applications ✅

**Likely prompt:** *"Tell me about the most demanding Java system you designed."*

### 🎤 Spoken answer (~2 min)
"When traffic spikes in financial markets, adding more servers to a slow database pipeline is like adding more lanes onto a single tollbooth—everyone still waits in line. At **Genpact on the Morgan Stanley CRM platform**, our ingestion engine logged 12 million client interactions—emails, SMS, phone calls, and chat—across six servers, and choked during market volatility.

Profiling revealed the real culprit: **row-by-row synchronous JDBC inserts** behind synchronized blocking queues burned threads on lock contention, database round trips, and memory pressure. Instead of scaling out, I eliminated coordination. I replaced blocking queues with **bounded, non-blocking Disruptor-style ring buffers** and dedicated consumer threads. **Adaptive micro-batching** flushed JDBC batch writes every 500 records or 50 milliseconds, whichever hit first, backed by database partitioning. Because capital-markets data must be audit-ready, every write used **idempotent keys by interaction ID** so retries never duplicated records.

That delivered a **4× batch-write throughput jump**, sustaining 7,000 real-time interactions per second with zero production defects. Always measure before you redesign."

| STAR | |
|---|---|
| **S** | Ingestion spikes during market volatility; row-by-row inserts; lock contention |
| **T** | Sustain real-time ingestion on the same 6 servers |
| **A** | Profiling → ring buffers → adaptive micro-batching (500 / 50 ms) → DB partitioning → idempotent writes |
| **R** | **4×** throughput, **7,000/s**, **0** production defects |

**What I'd do better:** "Today I'd put **Kafka** in front of the writers for durability and replay. An in-memory buffer loses data if a JVM crashes before flush. We mitigated that with source re-reads, but a log is cleaner. And a small correction for anyone copying the config: for PostgreSQL the batch flag is `reWriteBatchedInserts=true`; `rewriteBatchedStatements` is the MySQL equivalent."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ingest["7,000 req/s Ingest"] -->|"Bounded RingBuffer / Queue"| Workers["ThreadPoolExecutor (CallerRunsPolicy)"]
    Workers -->|"Async Fan-Out"| CF["CompletableFuture.allOf().orTimeout(250ms)"]
    CF --> Agg["Non-Blocking Merge"]
```

---

## S4. Driving architecture discussions, technology selection & technical governance ✅

**Likely prompt:** *"How do you run technology selection and keep governance light but effective?"*

### 🎤 Spoken answer (~2 min)
"Architecture governance fails when it feels like a courtroom; it works when it feels like guardrails on a highway. At **Bahwan CyberTek**, I lead whiteboarding, scoping, pre-sales, and design reviews that turn ambiguity into **ADRs and SRS documents**.

My technology selection follows four disciplined steps. First, frame the decision with real NFRs—for our scheduler, that meant duplicate-free clustering, trigger persistence, misfires, team skills, and OpenShift fit. Second, score two or three shortlisted options—Spring Scheduled, clustered Quartz, and a workflow engine—on a weighted matrix. Third, **time-box a two-to-three-day spike** on the riskiest slice so evidence beats opinion. Fourth, write an ADR capturing context, consequences, and **explicit revisit triggers**. We chose Quartz clustered on PostgreSQL because it met clustering and misfire needs with zero new infrastructure, noting we would revisit it for long-running stateful workflows—which we later did for AI agents.

Governance stays lightweight and automated: one-page principles, repo-resident ADRs, reviews only across service boundaries or NFRs, and **CI fitness functions** enforcing contracts, dependencies, and performance budgets."

| STAR | |
|---|---|
| **S** | Multiple teams, competing opinions on scheduler technology |
| **T** | Make a defensible, durable decision quickly |
| **A** | Decision drivers → weighted matrix → hands-on spike → ADR with revisit triggers → automated fitness functions |
| **R** | Decision in **~1 week**; ADR's revisit trigger correctly anticipated the later Temporal adoption |

**What I'd do better:** "Involve operations/SRE in the scoring earlier. Operability was under-weighted in the first matrix."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prop["RFC / Blueprint"] --> Trade["Trade-Off Matrix (Cost, Latency, Security)"]
    Trade --> ARB["Architecture Review Board"]
    ARB --> ADR["Immutable Git ADR"]
    ADR --> Guard["Fitness Functions (ArchUnit, OPA, SLO)"]
```

---

## S5. Architectural modelling with C4 and 4+1 ✅🟡

**Likely prompt:** *"How do you communicate architecture to different audiences?"*

### 🎤 Spoken answer (~1.5 min)
Nobody reads a fifty-page architecture diagram, just like nobody reads an entire city blueprint just to find the subway. I use the **C4 model** as my default zoom lens because each layer speaks to a different audience.

On our scheduler, **System Context** aligns business stakeholders around ops engineers, product teams, downstream microservices, Kafka, the IdP, and monitoring. **Container** guides architects and DevOps across the React console, scheduler API, Quartz workers, PostgreSQL, Redis, Kafka, and observability. **Component** serves the core engineers—trigger manager, state machine, channel selector, circuit breaker, audit publisher—while Code level appears only where complexity demands it, like the state machine. When enterprise panels expect **4+1 views**, I map Logical to domain components, Process to clustered pod row-locking, Development to modules, Physical to OpenShift nodes and zones, and the +1 scenario to "a pod dies mid-job."

All diagrams live as **Structurizr DSL or Mermaid in the repo**, versioned in pull requests—and next, I'd auto-generate container views from deployment manifests to catch drift automatically.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Sched["Quartz Clustered Scheduler"] -->|"Acquire Batch Triggers"| DB[("Postgres QRTZ_* Tables
FOR UPDATE SKIP LOCKED")]
    Sched -->|"Channel 1: Fast Control Path"| REST["REST Webhook Dispatch"]
    Sched -->|"Channel 2: Heavy Payload"| Kafka["Kafka Job-Execution Topic"]
    Kafka --> Workers["Autoscaling Worker Pool"]
    Workers -->|"Async Status Heartbeat"| DB
```

---

## S6. Architecture artifacts: HLD, LLD, SAD, SARR, deployment / integration / security architectures ✅🟡

**Likely prompt:** *"What artifacts do you produce, and what goes in each?"*

### 🎤 Spoken answer (~2 min)
"Great architecture documentation is like a well-edited newspaper: each section exists for one reader, not to dump everything on page one. On the **ticketing platform**, I delivered a purposeful document set.

The **SRS** locked functional and non-functional scope with the business, while the **Solution Architecture Document** served as the master map—drivers, C4 views, ADRs, NFR traceability matrix, risks, and roadmap. The **HLD** defined service boundaries, data ownership, and sync-versus-async interactions, and per-service **LLDs** detailed OpenAPI contracts, event schemas, data models, state machines, and Saga failure sequences. Three specialist views covered **deployment** across clusters, zones, scaling, and CI/CD rollback; **integration** SLAs, retries, and idempotency for payment gateways, SMS, and email; and **security** trust boundaries, OAuth2 flows, encryption, secrets, and threat models. Finally, the **SARR** captured formal review findings, severities, waivers, and owners for architecture-board sign-off.

The trade-off? Heavy Word LLDs drifted within two sprints, so today I pair a lean SAD with **living docs-as-code** right beside the codebase."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```

---

## S7. Distributed / service-oriented / event-driven design, modularization & decomposition ✅

**Likely prompt:** *"How do you decide how to split a system into microservices?"*

### 🎤 Spoken answer (~2 min)
"Chopping a monolith along technical layers—UI, logic, database—is like slicing a birthday cake horizontally: nobody gets a complete piece. My rule is to **decompose by business capability and data ownership**.

I start with **event storming** to uncover bounded contexts, then test each candidate service against four questions: does it own its data, deploy independently, scale distinctly, and fit one team? On the ticketing platform, Search handled 100 times more reads and tolerated brief staleness, so it earned a read-optimized store, while Booking and Seat Inventory stayed tightly bounded around seat consistency and Notifications ran asynchronously. For legacy migrations, I apply the **strangler-fig pattern** behind a gateway, syncing data via CDC or events across an **anti-corruption layer**.

Still, **microservices aren't free**: when a team is small or the domain is fluid, an ArchUnit-enforced **modular monolith** wins. Early on, splitting by entities like customer and order gave us a chatty distributed monolith—now I count cross-service calls per journey before committing."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Client["Web / Mobile"] --> GW["API Gateway (AuthN + Rate Limit)"]
    GW --> BFF["BFF Aggregator"]
    BFF -->|"Orders Context"| S1["Orders Service + DB"]
    BFF -->|"Inventory Context"| S2["Inventory Service + DB"]
    S1 -.->|"Async Domain Event"| Kafka["Kafka"]
    Kafka -.->|"Subscribe"| S2
```

---

## S8. Circuit Breaker to prevent cascading failures ✅

**Likely prompt:** *"Tell me how you used a circuit breaker in production."*

### 🎤 Spoken answer (~2 min)
"A cascading failure is like one stalled car blocking an entire highway interchange—pretty soon, ambulances headed nowhere near that exit are stuck too. In our **job scheduler**, slow downstream billing, reporting, and sync services tied up scheduler threads until unrelated jobs began missing their triggers.

I installed **Resilience4j circuit breakers** per downstream dependency using a count-based sliding window tracking both failure rate and **slow-call rate**, because sluggish responses exhaust pools just as fast as errors. When a breaker trips, calls fail fast, then probe in a half-open state after a cooldown, while **bulkheads** isolate each dependency's thread pool.

The real architectural twist was our **dual-channel failover**. Instead of dropping a job when the breaker opens, the scheduler switches at runtime from synchronous REST to **publishing the command onto Kafka**, stamped with an **idempotency key** so a timed-out REST call plus Kafka redelivery never executes twice.

Downstream outages stopped cascading, zero jobs were lost, and uptime held steady at 99.99%."

| STAR | |
|---|---|
| **S** | Slow downstream services exhausted scheduler threads → missed unrelated triggers |
| **T** | Contain failures and avoid losing jobs |
| **A** | Per-dependency Resilience4j breakers (failure + slow-call), bulkheads, runtime REST → Kafka switch, idempotency keys |
| **R** | **0** cascading incidents afterwards, **0** lost jobs, **99.99%** uptime |

**What I'd do better:** "Dual-channel adds two code paths to test. Today I'd make the integration **async-first** (outbox + Kafka) for jobs that don't need an immediate answer, and keep REST only for the few that do."

#### Visual Architecture / Flow

```mermaid
stateDiagram-v2
    [*] --> CLOSED
    CLOSED --> OPEN: Failure rate exceeds 50 percent
    OPEN --> HALF_OPEN: Wait duration elapsed
    HALF_OPEN --> CLOSED: Permitted probes pass
    HALF_OPEN --> OPEN: Probes fail
```

---

## S9. Saga for distributed transactions ✅

### 🎤 Spoken answer (~2 min)
"When four separate services each own their own database, expecting a single ACID transaction is like asking four independent banks to freeze time while you transfer cash. In our ticketing flow—spanning Seat Inventory, Payment, Booking, and Invoicing—I chose a **Saga** of local transactions linked by events and **compensating actions**.

On the happy path, Booking writes a PENDING record, takes a **7-minute Redis TTL seat hold**, and emits SeatReserved. Payment charges the bank gateway and emits PaymentSucceeded, triggering confirmation, invoicing, and notifications. But the real engineering lives in failure paths: failed payments emit SeatReleased, abandoned checkouts expire via TTL plus a background sweeper, and **bank timeouts** move to UNKNOWN for gateway reconciliation before we ever risk releasing a paid seat.

Three safeguards make it bulletproof: **idempotent consumers** keyed by booking ID for Kafka redeliveries, the **transactional outbox** so database state and events never diverge, and semantic PENDING locks. Result: zero double-bookings and 99.99% inventory accuracy at peak."

| STAR | |
|---|---|
| **S** | Cross-service booking with no global transaction; lost seats and double-bookings under failure |
| **T** | Guarantee consistency across 4 services |
| **A** | Kafka Saga, compensations, TTL + sweeper, UNKNOWN-state reconciliation, idempotent consumers, outbox, semantic locks |
| **R** | **0** double-bookings, **99.99%** inventory accuracy |

**What I'd do better:** "Choreography got hard to follow once we added refunds and partial cancellations. For the refund flow I'd use an **orchestrated** Saga (Temporal or a state-machine orchestrator) so the whole flow is visible in one place."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant Orch as Saga Orchestrator
    participant Inv as Inventory / Seat Service
    participant Pay as Payment Service
    Orch->>Inv: 1. Hold Seat Provisional
    Inv-->>Orch: SeatHeld
    Orch->>Pay: 2. Authorize Charge with Idempotency-Key
    alt Payment Succeeds
        Pay-->>Orch: PaymentCaptured
        Orch->>Inv: 3. Confirm Seat Booking
    else Payment Fails or Timeout
        Pay-->>Orch: PaymentFailed
        Orch->>Inv: Compensate Release Seat Hold
    end
```

---

## S10. Choreography vs orchestration ✅

### 🎤 Spoken answer (~1.5 min)
"Choosing between choreography and orchestration is like choosing between a Jazz band and a symphony orchestra—both make great music, depending on how complex the score gets.

Our ticketing **booking Saga used choreography** over Kafka: independent teams reacted to domain events with zero central bottleneck, delivering loose coupling and high throughput. The trade-off is visibility—when booking 123 stalls, you need distributed tracing and event logs to see where it stopped, and I wish we had built a **Saga monitor read model** from day one. By contrast, our **scheduler's chained jobs used orchestration**. There, the sequence itself is the product—the scheduler persists steps one, two, and three, manages retries, and lets users pause or resume.

My rule of thumb: use **choreography for short, stable cross-team flows**, and **orchestration for long, complex, or shifting workflows** needing timeouts, visibility, and human steps. In practice, resilient enterprises run **hybrid**: orchestrators inside bounded contexts, events between them."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant Orch as Saga Orchestrator
    participant Inv as Inventory / Seat Service
    participant Pay as Payment Service
    Orch->>Inv: 1. Hold Seat Provisional
    Inv-->>Orch: SeatHeld
    Orch->>Pay: 2. Authorize Charge with Idempotency-Key
    alt Payment Succeeds
        Pay-->>Orch: PaymentCaptured
        Orch->>Inv: 3. Confirm Seat Booking
    else Payment Fails or Timeout
        Pay-->>Orch: PaymentFailed
        Orch->>Inv: Compensate Release Seat Hold
    end
```

---

## S11. Evaluating 2PC / 3PC ✅🟡

### 🎤 Spoken answer (~1.5 min)
"Using two-phase commit across high-traffic microservices is like making every wedding guest hold their breath at the altar until the caterer confirms the cake arrived—one delay freezes the whole room. During ticketing design, we evaluated **XA two-phase commit** across seat inventory and payment, and rejected it in an ADR.

At 3,500 requests a second, 2PC fails on three fronts: participants **hold database locks** between prepare and commit, the coordinator becomes a **blocking single point of failure**, and neither our external payment gateway nor Kafka even participates in XA. **Three-phase commit** tries to avoid blocking with timeouts, yet assumes bounded network delays and still breaks under real network partitions—leaving it largely academic.

Instead, we chose a **Saga with compensations, idempotency, and explicit PENDING states**, trading instant atomicity for scale. Where does 2PC still fit? Low-throughput legacy apps inside one trusted boundary with a single database and JMS queue—though even there, the **outbox pattern** usually wins cleanly."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant Orch as Saga Orchestrator
    participant Inv as Inventory / Seat Service
    participant Pay as Payment Service
    Orch->>Inv: 1. Hold Seat Provisional
    Inv-->>Orch: SeatHeld
    Orch->>Pay: 2. Authorize Charge with Idempotency-Key
    alt Payment Succeeds
        Pay-->>Orch: PaymentCaptured
        Orch->>Inv: 3. Confirm Seat Booking
    else Payment Fails or Timeout
        Pay-->>Orch: PaymentFailed
        Orch->>Inv: Compensate Release Seat Hold
    end
```

---

## S12. CQRS ✅🟡

### 🎤 Spoken answer (~1.5 min)
"Imagine running a stadium where ten thousand fans check seat maps every second while only a hundred actually buy tickets—you wouldn't send both crowds through the exact same turnstile. On ticketing, **search traffic ran 100 times heavier than bookings**, demanding sub-100-millisecond reads that tolerated a second of staleness, while writes demanded strict single-seat consistency.

That asymmetry justified **CQRS**. Our **command side**—booking and inventory on PostgreSQL—enforced invariants and emitted domain events. Our **query side** projected those events into a denormalized availability view in Redis, backed by CDN and client caching for static schedules, without needing event sourcing.

The trade-off is **eventual consistency**: a seat might briefly look open after someone grabs it. We solved that in both UX and domain—the command side re-validates at hold time, turning races into a polite "seat just taken" prompt, never a double-booking. Because CQRS adds projections, replays, and lag monitoring, I only use it where read and write models truly diverge—and I'd expose **projection lag as a first-class SLO**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    User["Global User"] --> Edge["CDN Edge PoP (< 20ms RTT)"]
    Edge -->|"Cache Hit (Cache-Control: immutable)"| User
    Edge -->|"Origin Shield Miss + OAC"| Origin["Private S3 / ALB Origin"]
```

---

## S13. Application modernization ✅

### 🎤 Spoken answer (~2 min)
"Modernizing a legacy system doesn't mean bulldozing the building just because the lobby looks dated. Instead of defaulting to "rewrite everything in microservices," I run a three-step **value-driven modernization** playbook.

First, I **assess capabilities across four lenses**: business change frequency, technical health, operational pain, and security or end-of-life risk. Second, I assign a **6R/7R strategy per capability**—retain, retire, rehost, replatform, refactor, re-architect, or replace with SaaS. In one engagement, we replatformed stable batch jobs onto OpenShift containers as-is, re-architected fast-changing booking into services, and retired two unused reports. Third, we **execute incrementally** using the strangler fig behind an API gateway, characterization tests, CDC or event sync, and feature flags for safe rollback.

Even for **AI enablement**, modernization mostly means exposing clean APIs, audit events, and structured telemetry—that's what let our scheduler copilot plug in safely. Next time, I'd quantify **cost of delay and incident cost** upfront so modernization survives budget freezes."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["Microservice"] -->|"Single ACID TX:
INSERT entity + INSERT outbox"| PG[("PostgreSQL WAL")]
    PG -->|"Replication Slot"| Deb["Debezium CDC Connector"]
    Deb -->|"At-Least-Once Publish"| Kafka["Apache Kafka Topic"]
    Kafka --> Cons["Idempotent Consumer (processed_events PK)"]
```


---

## S14. Defining & enforcing NFRs ✅🟡

### 🎤 Spoken answer (~1.5 min)
"Saying a system must be "fast and reliable" is like telling a builder to make a bridge "strong"—useless without load numbers. I treat **NFRs as testable contracts with numbers and owners**.

On ticketing, our catalogue read like engineering physics: **3,500 peak booking requests per second** scaling linearly to 2×, checkout P99 under one second, search P95 under 200 milliseconds, 99.95% monthly availability, RPO under one minute, RTO under 30 minutes, **zero double-bookings**, OAuth2 with minimized PCI scope and end-to-end encryption, and independent deployments under 30 minutes from merge to production.

Crucially, every NFR had a **verification mechanism and a traceability matrix** in the SAD—for instance, zero double-bookings traced directly to Redis TTL holds, our Saga, and idempotent consumers. We ran JMeter load tests at **1.5× peak**, chaos drills, DR exercises, and static coverage gates before major releases, backed by **automated CI performance budgets**, production SLO dashboards, and mandatory reviews whenever a change touches an NFR."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    User["Global User"] --> Edge["CDN Edge PoP (< 20ms RTT)"]
    Edge -->|"Cache Hit (Cache-Control: immutable)"| User
    Edge -->|"Origin Shield Miss + OAC"| Origin["Private S3 / ALB Origin"]
```


---

## S15. SLAs vs SLOs ✅🟡

### 🎤 Spoken answer (~1.5 min)
"Think of an SLI, SLO, and SLA like a car speedometer, your personal speed target, and the legal speed limit—you never want your warning buzzer set at the exact number that triggers a ticket.

An **SLI** is the raw measurement, like the percentage of job triggers fired within five seconds of schedule. An **SLO** is our internal engineering target—say 99.95% over 30 days. An **SLA** is the external contract—say 99.9%—carrying customer credits if breached. On our scheduler, we measured what users feel: trigger punctuality, state-transition P99 under 250 milliseconds, API availability, and job completion excluding downstream business failures.

Keeping the SLO tighter than the SLA gives us an **error budget**. When we burn it fast, we freeze features and invest in reliability; when we have headroom, we ship faster. Using **burn-rate alerting** instead of noisy static thresholds cut alert fatigue dramatically. Setting SLA equal to SLO is a classic trap—it erases your early warning before a breach."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["App Services (traceparent)"] -->|"OTLP"| Col["OTel Collector (Tail Sample + PII Scrub)"]
    Col --> Metrics["Prometheus (RED + Burn-Rate Alerts)"]
    Col --> Traces["Tempo / Jaeger Span Waterfall"]
    Logs["Fluent Bit"] --> Loki["Loki / OpenSearch Logs"]
```

---

## S16. CAP theorem in practice ✅

### 🎤 Spoken answer (~1.5 min)
"The **CAP theorem** isn't an abstract exam question—it's a decision about what hurts least when the network splits. Inside the exact same **train ticketing platform**, I made opposite CAP choices for different data.

For **seat inventory**, we chose **CP**. During a partition, rejecting or delaying a booking beats selling the same seat twice every single time. Holds routed strictly through primary Redis and PostgreSQL, returning "try again" rather than guessing. For **live train movement and schedules**, we chose **AP**. Showing a train location that's ten seconds stale beats showing a blank screen, so that stream ran over our socket-based layer with client and server caches plus CDN clustering to stay online even during partial backend degradation.

I also lean on **PACELC**, because partitions are rare while latency trade-offs happen every millisecond: even in healthy operation, cached search trades slight staleness for low latency, while booking pays the latency price for strict consistency."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Part{"Network Partition P?"}
    Part -->|"Yes -> Choose CP"| CP["CP (Ledgers): Reject Without Quorum (R + W > N)"]
    Part -->|"Yes -> Choose AP"| AP["AP (Cart/Feed): Local Writes + CRDT Merge"]
    Part -->|"No (Else)"| EL["Trade Off Latency vs Consistency
Async Replica vs Sync Quorum"]
```

---

## S17. High availability, fault tolerance & performance tuning ✅

### 🎤 Spoken answer (~2 min)
"When a production dashboard slows to a crawl, guessing at fixes is like replacing spark plugs before checking if the car has gas. I diagnose end-to-end with **Lighthouse, JMeter, JVM profiling, and EXPLAIN ANALYZE**, proving every fix with before-and-after numbers.

On a slow booking dashboard, **Lighthouse** caught bloated JavaScript and render-blocking calls first, which we fixed via code splitting and lazy loading. To isolate backend latency, I ran **JMeter at 1.5× peak load**: API P99 climbed sharply while CPU stayed moderate—classic "waiting, not working." A **JVM thread dump** showed threads starved on database connections, and **EXPLAIN ANALYZE** exposed an ORM N+1 query plus a sequential scan on bookings lacking a status-and-date index. Adding a composite index, a fetch-join, right-sized connection pools, and reference-data caching solved it, verified by re-running the exact JMeter test.

For **high availability**, I design assuming failure: multi-zone replicas, stateless services, graceful shutdown readiness probes, automated DB failover, timeouts, and circuit breakers everywhere."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Shell["Host App Shell (Auth + Router)"] -->|"Dynamic import()"| Chunk1["Lazy Route Chunk"]
    Shell -->|"remoteEntry.js"| MFE["Independent Remote MFE"]
    Shared["Shared React + UI Singleton"] --> Shell
    Shared --> MFE
```


---

## S18. RESTful, event-driven & streaming architectures ✅

### 🎤 Spoken answer (~1.5 min)
"Choosing between REST, events, and streaming is like picking between a phone call, a group text, and a live radio broadcast—the interaction semantics decide the wire.

I use **contract-first OpenAPI REST** when callers need an immediate answer, like our scheduler and booking APIs. I use **event-driven Kafka** when decoupled services react to facts, like the booking Saga and scheduler async failover. And I use **streaming** for continuous high-volume data: at **Bahwan CyberTek**, I designed **Apache Spark ELT pipelines** streaming Kafka into a Hadoop lakehouse on HBase and Hive—later migrated to AWS—tuning Spark SQL and RDD/DataFrame partitioning and monitoring via Ambari, Grafana, and CloudWatch. For live train movement, I built **Java socket real-time push** with client/server caching and CDN clustering.

Modernizing those today, I'd swap raw Java sockets for **managed WebSockets, SSE, or MQTT** to avoid custom connection overhead, and replace HBase and Hive with **Apache Iceberg on S3**."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant Browser
    participant Server as Next.js Node/Edge Server
    participant DB as Backend / DB
    Browser->>Server: GET /dashboard
    Server->>DB: Server Component Query 0KB Client Bundle
    Server-->>Browser: Stream Shell HTML + RSC Payload
    Server-->>Browser: Stream Suspense Widget Chunk
    Browser->>Browser: Selective Hydration on User Interaction
```

---

## S19. API management, governance & enterprise integration patterns ✅

### 🎤 Spoken answer (~2 min)
"Nothing slows an enterprise down faster than "API drift"—when a team quietly tweaks a payload and breaks downstream consumers in production. That's why I built **getConsenso**, a contract-first API governance SaaS, as founder and sole engineer, growing it to **850 signed-up users and over 50,000 monthly visitors**.

getConsenso scans OpenAPI specs and GitHub repos, runs automated **linting and breaking-change validation**, orchestrates developer, reviewer, and admin approvals, generates client and server stubs in **Java, TypeScript, Go, and Kotlin**, and integrates with **GitHub, Jira, and Linear**.

From that experience, I bring practical enterprise governance: **contract-first design**, machine-enforced style guides with **RFC 9457** problem details, CI breaking-change gates, sunset deprecation headers, a central API catalogue, and an **API gateway** handling auth, rate limits, quotas, and analytics. Across service boundaries, I apply **Enterprise Integration Patterns** deliberately—content-based routing, message translators, idempotent receivers, dead-letter channels, claim check for big payloads, and anti-corruption layers."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prop["RFC / Blueprint"] --> Trade["Trade-Off Matrix (Cost, Latency, Security)"]
    Trade --> ARB["Architecture Review Board"]
    ARB --> ADR["Immutable Git ADR"]
    ADR --> Guard["Fitness Functions (ArchUnit, OPA, SLO)"]
```

---

## S20. Integrating with enterprise systems, third-party platforms & SaaS ✅

### 🎤 Spoken answer (~1.5 min)
"Integrating third parties is like inviting guests into your house—you stay polite, but you never hand over the keys to the safe. Across my career, three integrations shaped my playbook.

In ticketing, **payment gateways** demanded idempotency keys, signed callbacks, per-gateway circuit breakers, and an **UNKNOWN timeout state with reconciliation** so money and seats never drifted. At **Detica**, I built the **Watchlist and Scenario Manager** modules on an AML platform integrating **Factiva** for sanctions and adverse-media screening, where every external hit required full auditor traceability. And in **getConsenso**, OAuth apps and webhooks for **GitHub, Jira, and Linear** required signature verification, async processing, deduplication, and backoff under rate limits.

Today my integration checklist is non-negotiable: wrap every partner in an **anti-corruption adapter**, enforce timeouts, jittered retries, circuit breakers, and idempotency, run **sandbox contract tests**, store secrets in a vault, and track **per-partner observability** so you bring hard evidence when a vendor claims "not us.""

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Pay["Inbound Payment / Entity"] --> Norm["Normalize + Transliterate"]
    Norm --> Match["Fuzzy + Exact Match vs OFAC / Factiva"]
    Match -->|"Score > Threshold"| Hold["Hold Payment + Open Compliance Case"]
    Match -->|"Clear"| Settle["Release Settlement < 50ms"]
```

---

## S21. Enterprise security standards & compliance ✅

### 🎤 Spoken answer (~1.5 min)
"Bolt-on security before an audit is like installing seatbelts while driving down the highway—expensive, frantic, and usually too late. **Security and compliance** have been built into my architecture work from day one.

At the **IBM Java Technology Centre**, I integrated IBM Tivoli security APIs using **PKCS#11 and JCA/JCE** cryptography on z/OS hardware security modules, where key-handling errors are unforgivable. At **Detica**, I built regulated credit-card **anti-money-laundering** modules; at **Morgan Stanley**, every record stayed audit-ready; and in **getConsenso**, I designed GDPR **tenant-aware audit logging** keyed by tenant_id and api_key_id.

For every enterprise solution, I identify frameworks early—**GDPR, PCI-DSS, SOC 2, ISO 27001**—and bake controls straight into the blueprint and CI pipeline: data classification, **KMS encryption at rest and TLS in transit**, least-privilege IAM, vault secrets, centralized audit logs, **STRIDE threat modelling**, dependency and container scanning, and automated audit evidence. Compliance becomes effortless when the pipeline enforces it automatically."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    E1["Event N-1"] -->|"Hash H(N-1)"| E2["Event N Payload + Timestamp + Actor"]
    HSM["KMS / HMAC Key"] --> E2
    E2 -->|"H(N) = HMAC(H(N-1) || Payload)"| WORM[("Append-Only WORM Ledger / S3 Object Lock")]
    WORM --> Ver["Nightly Verifier Walks Chain"]
```

---

## S22. Authentication & authorization: IAM, OAuth2, OIDC, JWT, SSO ✅🟡

### 🎤 Spoken answer (~2 min)
"Enterprise authentication is like airport security: you check the passport once at the gate, then verify boarding passes at every door without sending people back to the terminal. I designed **Kafka event-driven services with OAuth2/JWT security and RBAC** around a clean layered model.

A central IdP—Keycloak, Okta, Azure AD, or Cognito—handles **OIDC login and SSO**. React SPAs use **Authorization Code flow with PKCE**, ideally behind a **backend-for-frontend** holding httpOnly cookies so tokens never touch browser storage. Spring Security **resource servers** verify JWT signatures against JWKS, issuer, audience, and 5-to-15-minute expiries with refresh-token rotation.

Authorization layers coarse **RBAC** at the gateway with fine-grained PreAuthorize domain checks and data-level tenant isolation via token claims, like tenant_id in getConsenso. Service calls use client credentials, mesh mTLS, or **token exchange** to preserve user identity; Kafka enforces **SASL/OAuth or mTLS with topic ACLs**, and AWS pods use **IAM roles for service accounts** with zero static keys."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    autonumber
    actor User as Browser SPA
    participant BFF as API Gateway / BFF
    participant IdP as Okta / IdP
    participant API as Resource Service
    User->>BFF: GET /auth/login
    BFF->>IdP: Redirect with code_challenge S256 and state
    IdP-->>User: Login and MFA then return auth code
    User->>BFF: GET /callback with code and state
    BFF->>IdP: POST /token with code, code_verifier and client_secret
    IdP-->>BFF: ID Token, Access JWT and Refresh Token
    BFF-->>User: Set-Cookie __Host-sid HttpOnly Secure SameSite=Lax
    User->>BFF: API Request with HttpOnly Cookie
    BFF->>API: Forward with Authorization Bearer AccessJWT
    API->>API: Verify JWKS signature, iss, aud, exp and tenant_id
```

---

## S23. Hands-on coding, POCs & core framework components ✅

### 🎤 Spoken answer (~1.5 min)
"An architect who never touches code is like a chef who never tastes the soup—eventually the menu loses touch with the kitchen. I stay **hands-on in code and reviews** where it carries the highest leverage.

In **getConsenso**, I wrote the validation engine, stub generators, and a **contract SDK circuit-breaker module** with full Vitest coverage. On our scheduler, I built the **reference vertical slice**—the lock-scoped state machine and REST-to-Kafka channel selector—for the team to extend. I also built a containerised **production RAG Document Q&A agent** with event-driven orchestration, step-level observability, retries, throttling, and per-user rate limits, plus **ZeroMem**, an open-source agent-memory orchestrator with an MCP server.

My rule is purposeful coding: build **POCs to retire the biggest risk first**, ship **reference implementations** that encode logging, security, error handling, and tests, pair on deadlocks or performance cliffs, and focus code reviews on design and failure handling—leaving formatting to linters."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Tenant API Request"] --> Lua["Atomic Redis Lua Script
Refill Tokens + Check >= 1"]
    Lua -->|"Allowed"| Up["Upstream + X-RateLimit-Remaining"]
    Lua -->|"Empty"| R429["429 Too Many Requests + Retry-After"]
```

---

## S24. Production-grade AI: MLOps/LLMOps, model serving, secure enterprise AI ✅🟡

### 🎤 Spoken answer (~2 min)
Anyone can wire an LLM demo over a weekend; turning it into an enterprise system is like taking a prototype glider and certifying it for commercial flight. I built a **production RAG Document Q&A agent** for PDFs with event-driven orchestration, step-level observability, retries, throttling, and per-user rate limits, and architected a **GenAI copilot on our Bahwan CyberTek scheduler** for failure triage and guarded remediation.

Six pillars separate production AI from a POC. First, an **eval-gated LLMOps pipeline** versioning prompts and models, gating CI via a golden dataset on retrieval recall, faithfulness, and schema validity with canary rollback. Second, **model serving** via Bedrock, Vertex, or vLLM behind provider abstractions with smart small-to-large routing. Third, **security**: pre-embedding PII redaction, tenant-isolated retrieval, private endpoints, prompt-injection guardrails, and user-scoped agent permissions. Fourth, trace-level **observability** of tokens, cost, latency, and retrieval scores. Fifth, **resilience** with timeouts, breakers, and degraded modes. Sixth, **governance**: approved models, inventory, audit, and a kill switch.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```

---

## S25. Mentoring, coding standards, code reviews, design assessments ✅

### 🎤 Spoken answer (~1.5 min)
"Think of engineering standards like a pilot's pre-flight checklist—they clear away routine noise so human judgment shines. After eight-plus years in fully remote, cross-geography teams, I lean on **written standards and automation** over meetings. Teams get a concise engineering handbook—covering error handling, logging, API style, the testing pyramid, and security basics—plus copyable reference implementations. Next, **automation acts as the first reviewer**. Just like the security gates (dependency scanning, input-validation checks) and Jest and JUnit 5 quality gates I built in my OpenHands agent work, CI runs formatting, lint, coverage, vulnerability scans, and ArchUnit rules so humans focus on design, failure handling, naming, and tests. In code reviews, I ask questions like 'what happens if this call times out?' and explain the why. I mentor senior developers into architects by coaching their ADRs and design reviews while handing over ownership, and run lightweight **design assessments** rating NFRs, security, operability, and cost by severity. Success is when the team makes great calls without me in the room."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

---

## S26. Resolving critical challenges & eliminating bottlenecks ✅

### 🎤 Spoken answer (~1.5 min)
"Adding highway lanes before a tollbooth only packs cars in faster—you have to fix the tollbooth. On the Morgan Stanley CRM ingestion engine, we boosted batch-write throughput 4x to a sustained **7,000 interactions per second** using a five-step playbook I apply to every critical bottleneck. First, stabilise: shed load or scale temporarily so the business keeps running. Second, **measure, don't guess**: use metrics, thread dumps, profilers, and query plans. In CRM, the culprit wasn't CPU—it was lock contention and network round trips. Third, **fix the constraint**, not the symptom: instead of adding servers, we removed coordination with micro-batching, lock-free buffers, and partitioning. Fourth, prove it: replay the exact load profile and compare latency percentiles. Fifth, prevent recurrence: lock in the metric, the alert, and a CI performance test. I apply that same evidence-first discipline to emerging tech: when adopting GenAI, we started with a read-only, eval-gated use case before allowing any agent to take actions."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```
