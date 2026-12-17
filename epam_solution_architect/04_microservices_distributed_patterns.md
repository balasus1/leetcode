# 04: Microservices & Distributed Systems Patterns (Basic → Advanced)

> JD §2: *"Distributed, service-oriented, event-driven applications; modularization and decomposition; Circuit Breaker; Saga; choreography vs orchestration; 2PC/3PC trade-offs; CQRS; modernization."*
> STAR stories for these live in [01](01_jd_expectations_star_stories.md) (S7–S13). This file is the **question bank**.

| Level | Questions |
|---|---|
| Basic | B1–B10 |
| Medium | M1–M14 |
| Advanced | A1–A10 |

---

## Basic

### B1. Monolith vs modular monolith vs microservices?
🎤 "Think of these three as **a studio apartment, a townhouse with locked suites, and separate houses**. A monolith shares one deployable and tangled internals; a **modular monolith** keeps one deployable while enforcing strict package and database schema boundaries via ArchUnit; **microservices** split into independently deployed services owning private data. Microservices buy independent scaling and team autonomy, at the steep tax of network failures, eventual consistency, and operational overhead. I start with a modular monolith while domains evolve or teams are small, extracting microservices only when scaling or team ownership diverges—like Search versus Booking in ticketing."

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

### B2. What is a circuit breaker?
🎤 "Just like an electrical breaker trips before faulty wiring burns down your house, a **circuit breaker** stops one failing dependency from exhausting threads and cascading across your fleet. Wrapping remote calls, it tracks three states: **Closed**, where requests flow and errors or slow calls are counted; **Open**, failing fast after crossing a threshold without touching the sick downstream service; and **Half-open**, testing recovery with a few probe calls before closing again. In our scheduler, an open breaker didn't just fail fast—it cleanly rerouted job dispatches onto the Kafka channel."

#### Visual Architecture / Flow

```mermaid
stateDiagram-v2
    [*] --> CLOSED
    CLOSED --> OPEN: Failure rate exceeds 50 percent
    OPEN --> HALF_OPEN: Wait duration elapsed
    HALF_OPEN --> CLOSED: Permitted probes pass
    HALF_OPEN --> OPEN: Probes fail
```

### B3. What is the Saga pattern?
🎤 "Imagine booking a trip where flight, hotel, and car sit with separate vendors—you can't freeze all three companies under one global lock. A **Saga** solves distributed consistency without two-phase commit by chaining a **sequence of local transactions**, each emitting an event or command for the next step. When a downstream step fails—say payment declines—earlier steps run **compensating transactions** to undo their work, such as releasing the held seat. The trade-off is eventual consistency, which means designing explicit intermediate states like `PENDING` cleanly into your API and UI."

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

### B4. What is CQRS?
🎤 "Think of a busy restaurant: the kitchen optimizes for safe order preparation, while the front counter displays a fast, readable menu board. **Command Query Responsibility Segregation** applies that split to software. You separate the **write model**, which enforces invariants, from the **read model**, which is optimized for queries—often in different stores synchronized through events. An architect picks CQRS when read and write loads or data shapes diverge significantly. The real trade-off? You gain independent scaling and query performance, at the cost of **eventual consistency** between the two models."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Part{"Network Partition P?"}
    Part -->|"Yes -> Choose CP"| CP["CP (Ledgers): Reject Without Quorum (R + W > N)"]
    Part -->|"Yes -> Choose AP"| AP["AP (Cart/Feed): Local Writes + CRDT Merge"]
    Part -->|"No (Else)"| EL["Trade Off Latency vs Consistency
Async Replica vs Sync Quorum"]
```

### B5. What is idempotency and why does it matter in distributed systems?
🎤 "Pressing an elevator call button ten times does not summon ten elevators—that is **idempotency**. An operation is idempotent if doing it twice has the exact same effect as doing it once. In distributed systems, networks time out and brokers redeliver, making retries inevitable. Without idempotency, retries cause double charges or duplicate jobs. We enforce it with **idempotency keys**, unique database constraints, processed-message tables, or naturally idempotent operations like `set status = CONFIRMED`. You pay a small state-tracking cost to make retries completely safe across unreliable networks."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Client["Client + Idempotency-Key"] --> API["API Service"]
    API --> Lock{"INSERT idempotency_keys
ON CONFLICT DO NOTHING"}
    Lock -->|"Inserted (New)"| Work["Execute TX + Save Response"]
    Lock -->|"Conflict (Retry)"| Cached["Return Saved Response (No Duplicate)"]
    Kafka["Kafka (acks=all, enable.idempotence=true)"] -->|"PID + Seq #"| Broker["Broker Deduplicates Retries"]
```

### B6. What does an API gateway do?
🎤 "Think of an **API gateway** as the airport security and check-in desk for your backend. Instead of exposing every internal service directly, it acts as a **single entry point** for clients—handling routing, authentication via JWT validation, rate limiting, TLS termination, request aggregation, versioning, and analytics. Tools like Spring Cloud Gateway, AWS API Gateway, Kong, and Apigee fit right here. The golden rule is to **keep business logic out** of it. You accept one extra network hop in exchange for centralized security, traffic control, and clean client decoupling."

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

### B7. What is a service mesh, and do you need one?
🎤 "If an API gateway is the airport front door, a **service mesh** is internal air-traffic control. Platforms like Istio, Linkerd, or OpenShift Service Mesh place a **sidecar proxy** beside each service for mTLS, retries, timeouts, traffic shifting, and telemetry without changing application code. You need one when you have many services, a zero-trust requirement, or polyglot stacks. For a handful of Java services, **Resilience4j plus platform mTLS** may be enough without sidecar overhead. And remember: never configure retries in both the mesh and the application."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant SvcA as Order Service Pod
    participant EnA as Envoy Sidecar A
    participant EnB as Envoy Sidecar B
    participant SvcB as Ledger Service Pod
    SvcA->>EnA: Plain HTTP localhost:8080
    EnA->>EnB: mTLS 1.3 with SPIFFE X.509 SVID
    Note over EnA,EnB: Auto-rotated 24h certs and L7 AuthorizationPolicy
    EnB->>SvcB: HTTP with X-Forwarded-Client-Cert
    SvcB-->>SvcA: 200 OK over mTLS tunnel
```

### B8. Synchronous vs asynchronous communication: how do you choose?
🎤 "Choosing synchronous versus asynchronous calls is like picking a phone call versus a text message. Use **synchronous communication** like REST or gRPC when the caller needs the answer now to continue—like asking, "is this seat available?" Use **asynchronous messaging** with Kafka or RabbitMQ when the caller only needs to know the request was accepted, or when others react to a fact, like sending an invoice and notification after a booking is confirmed. Sync is simpler to reason about; async gives **temporal decoupling** and resilience. Long sync chains multiply latency and failure probability."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Client["API Trigger"] -->|"Start Workflow"| TS["Temporal Server (Event History)"]
    TS -->|"Poll Task Queue"| WK["Workflow Worker (Deterministic Replay)"]
    WK -->|"Dispatch Activity + Retries"| ACT["Activity Worker (Payment / API / LLM)"]
    ACT -->|"Crash Recovery: Replay History"| WK
```

### B9. What is the strangler fig pattern?
🎤 "In nature, a strangler fig grows around an old tree until it stands independently and the host fades away. The **strangler fig pattern** replaces a legacy system just as incrementally. You place a façade or gateway in front, route **one capability at a time** to the new implementation, keep data in sync during the transition, and retire the old code once traffic has moved. Architects choose it over risky big-bang rewrites because you deliver value early and keep **every migration step reversible**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    P1["1. EXPAND
Add nullable new_col"] --> P2["2. DUAL-WRITE
Write old + new, Backfill"]
    P2 --> P3["3. SWITCH READS
Verify parity"]
    P3 --> P4["4. CONTRACT
Drop old_col, Add NOT NULL"]
```

### B10. What is an anti-corruption layer?
🎤 "When you travel abroad, a power adapter shields your laptop from foreign voltage. An **anti-corruption layer** does the same for your domain: it is a **translation layer** between your model and an external or legacy model so their concepts and quirks never leak into your codebase. I used this pattern with payment gateways and Factiva, giving each integration its own dedicated adapter that maps external responses into our internal `PaymentResult` or `ScreeningResult`. You trade a bit of mapping code to keep your **core domain clean** and swappable."

#### Visual Architecture / Flow

```mermaid
classDiagram
    class PaymentRouter {
        -Map strategies
        +route(type, order)
    }
    class PaymentStrategy {
        <<interface>>
        +execute(order)
    }
    class CardStrategy
    class AchStrategy
    PaymentRouter --> PaymentStrategy
    PaymentStrategy <|.. CardStrategy
    PaymentStrategy <|.. AchStrategy
```

---

## Medium

### M1. How do you decompose a system into microservices?
🎤 (~1.5 min) "Carving up a system by database tables is like organizing a hospital by furniture instead of medical departments. I decompose microservices by **business capability and bounded context**, discovered through event storming with domain experts—never by technical layer or entity. For each candidate service, I test four boundaries: does it own its data, can it deploy independently, does it have a distinct scaling or change profile, and can one team own it? Then I validate by walking key user journeys and counting **synchronous cross-service calls**; if booking a seat takes six synchronous hops, the boundaries are wrong. In ticketing, that gave us Search for read-heavy caching, Inventory and Booking for consistency-critical state, Payment for external integration and PCI scope, plus async Invoicing and Notifications. Classic **bad decomposition smells** include shared databases, services forced to deploy together, and chatty CRUD services named after tables."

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

### M2. Why is "database per service" important, and how do you query across services?
🎤 (~1 min) "A shared database across microservices is like roommates sharing one bank account—eventually one person's change breaks everyone else. Shared databases couple services at the schema level, so one team's migration breaks another and destroys **independent deployment**. Each service must own its data and expose it strictly through APIs or events, never letting others reach into its tables. When you need cross-service queries, an architect has three clean options. First, **API composition**, where a BFF calls several services—simple to build, though latency adds up. Second, **CQRS read models**, subscribing to events to maintain a fast, denormalized view at the trade-off of eventual consistency. Third, a dedicated data platform for analytics. You trade ad-hoc SQL joins for true **team autonomy**, independent scaling, and fault isolation."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```


### M3. Choreography vs orchestration: trade-offs?
🎤 (~1.5 min)

| | Choreography | Orchestration |
|---|---|---|
| Control | Each service reacts to events | A central orchestrator issues commands |
| Coupling | Loose; services know events, not each other | Services coupled to the orchestrator's commands |
| Visibility | Implicit; needs tracing and a Saga monitor | Explicit; flow is in one place |
| Change | Adding a step touches several services | Change the orchestrator |
| Failure handling | Distributed compensation logic | Centralized retries, timeouts, compensation |
| Risk | Cyclic event dependencies, "event spaghetti" | Orchestrator becomes a god service or bottleneck |
| Fit | Short, stable flows across teams | Long, complex, changing flows, human steps, timers |

"Ticketing booking was choreographed: four steps, different teams, high throughput. The scheduler's chained jobs are orchestrated: the sequence *is* the product. The refund flow I'd orchestrate today with Temporal or Camunda. Hybrid is common: orchestration inside a bounded context, events between contexts."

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

### M4. How do you design compensations in a Saga? What can't be compensated?
🎤 (~1.5 min) "A Saga is like a multi-leg trip without a rewind button—when the second flight cancels, you cannot un-fly the first; you book a return ticket. Each forward step in a Saga gets a **semantic inverse**: hold seat pairs with release seat, charge with refund, and create booking with cancel booking. Compensations are business actions, not database rollbacks—a refund is a brand-new transaction visible to the customer—and they must be **idempotent and retryable** because messages get redelivered. Some actions cannot be undone, such as sending an email, SMS, or calling an irreversible external API. So you **order steps by reversibility**: run compensable steps first, cross the pivot transaction, and trigger irreversible notifications last. Use semantic locks like a `PENDING` status so others ignore half-finished state, and an `UNKNOWN` state plus reconciliation for ambiguous outcomes like payment timeouts. Never compensate blindly."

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

### M5. Explain the transactional outbox pattern, and the inbox pattern.
🎤 (~1 min) "Updating a database and publishing to Kafka in two separate calls is like mailing a check and hoping you remember to record it—if the power blinks in between, your ledger lies. That is the dual-write problem. The **transactional outbox** fixes it by writing your business change and an outbox event row inside **one local transaction**. A relay—either Debezium CDC reading the WAL, or a poller—publishes outbox rows to Kafka and marks them sent, guaranteeing at-least-once delivery. On the consumer side, the **inbox pattern** prevents duplicates: the consumer records processed message IDs in its own database inside the same transaction as the side effect, using `INSERT … ON CONFLICT DO NOTHING` so repeats are ignored. Outbox plus inbox together deliver **effectively-once processing** without distributed locks."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["Microservice"] -->|"Single ACID TX:
INSERT entity + INSERT outbox"| PG[("PostgreSQL WAL")]
    PG -->|"Replication Slot"| Deb["Debezium CDC Connector"]
    Deb -->|"At-Least-Once Publish"| Kafka["Apache Kafka Topic"]
    Kafka --> Cons["Idempotent Consumer (processed_events PK)"]
```

### M6. How does two-phase commit work, and why is it usually avoided in microservices?
🎤 (~1.5 min) "Two-phase commit is like a group wedding where every guest must freeze at the altar until the officiant confirms everyone said yes. In **phase one, prepare**, a coordinator has each participant write changes durably, hold locks, and vote yes or no. In **phase two, commit or abort**, everyone commits if all voted yes, or rolls back otherwise. You get cross-resource atomicity, but the operational price is steep. First, it is **blocking**: if the coordinator fails after prepare, participants stay in doubt, holding locks until recovery. Latency takes at least two round trips with locks held, and availability couples tightly because every participant must be up. Moreover, modern resources like Kafka, REST APIs, SaaS, and most NoSQL stores do not support XA. At **3,500 booking requests per second**, network-held locks were what we were eliminating—so we chose a Saga and documented the 2PC rejection in an ADR."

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

### M7. What does 3PC add, and why isn't it used much?
🎤 (~1 min) "If two-phase commit stalls when a coordinator vanishes, **three-phase commit** tries to add a timeout escape hatch by splitting commit into **can-commit, pre-commit, and do-commit**. Because participants know after pre-commit that everyone voted yes, they can time out and commit on their own if the coordinator disappears rather than blocking indefinitely. So why is it rarely used in production? Because 3PC assumes a **synchronous network with bounded delays** and no partitions. Under a real network partition, two sides can decide differently and corrupt state, making it unsafe in practice. Production systems use consensus protocols like **Paxos or Raft** for strict agreement, or avoid distributed atomic commits altogether with Sagas. Know 3PC to explain the trade-off, not to propose it."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Part{"Network Partition P?"}
    Part -->|"Yes -> Choose CP"| CP["CP (Ledgers): Reject Without Quorum (R + W > N)"]
    Part -->|"Yes -> Choose AP"| AP["AP (Cart/Feed): Local Writes + CRDT Merge"]
    Part -->|"No (Else)"| EL["Trade Off Latency vs Consistency
Async Replica vs Sync Quorum"]
```

### M8. When *is* 2PC acceptable?
🎤 (~45 s) "Just because two-phase commit fails at microservice scale does not mean it never belongs in your toolkit. Think of it like a transfer inside one guarded bank vault—practical when every actor is local, trusted, and unhurried. **2PC is acceptable** within a **single trusted boundary**, at modest throughput, where all resources support XA and strict correctness outweighs latency. Classic examples include a legacy application server writing atomically to one relational database and one JMS queue, or inside a distributed SQL engine like **Spanner or CockroachDB** that runs consensus-based commit internally. Even in those cases, whenever you have a choice, the **transactional outbox** is often simpler and easier to operate."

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

### M9. Event sourcing vs CQRS: are they the same?
🎤 (~1 min) "People often equate **event sourcing** and **CQRS**, yet they solve different problems—like confusing a bank's full transaction ledger with your account summary screen. **CQRS** simply separates read and write models. **Event sourcing** stores state as an append-only log of events and derives current state by replaying that log. You gain a complete audit history, temporal queries, and the power to rebuild projections anytime—at the cost of complexity, event schema evolution, and snapshots. They pair well when events feed read models, but you can run CQRS over **ordinary state tables**, which is exactly what we did in ticketing. I reserve event sourcing for **audit-centric domains** like financial ledgers or AML case histories, not as a default."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    E1["Event N-1"] -->|"Hash H(N-1)"| E2["Event N Payload + Timestamp + Actor"]
    HSM["KMS / HMAC Key"] --> E2
    E2 -->|"H(N) = HMAC(H(N-1) || Payload)"| WORM[("Append-Only WORM Ledger / S3 Object Lock")]
    WORM --> Ver["Nightly Verifier Walks Chain"]
```

### M10. Timeouts, retries, bulkheads, rate limiting: how do they fit together?
🎤 (~1.5 min) "Resilience patterns work like layered defenses on a ship—no single bulkhead saves you alone. **Timeouts** come first, derived from your end-to-end latency budget, because without them nothing else works. Next come **retries**: apply them only to idempotent operations with exponential backoff and jitter, a small attempt count, one retry owner per hop, and a retry budget to prevent retry storms. Wrap a **circuit breaker** outside retries so calls stop immediately once a dependency is clearly down. Add **bulkheads**—separate thread pools or semaphores per dependency—so one slow service cannot starve the rest, alongside a rate limiter to protect yourself and honor partner quotas. Finally, serve a useful **fallback**. In our scheduler, that fallback was routing through the Kafka channel instead of returning an error."

#### Visual Architecture / Flow

```mermaid
stateDiagram-v2
    [*] --> CLOSED
    CLOSED --> OPEN: Failure rate exceeds 50 percent
    OPEN --> HALF_OPEN: Wait duration elapsed
    HALF_OPEN --> CLOSED: Permitted probes pass
    HALF_OPEN --> OPEN: Probes fail
```

### M11. Distributed locking: how and when?
🎤 (~1.5 min) "Before adding a **distributed lock**, ask whether you can avoid it altogether through idempotency, database constraints, or key partitioning—a single Kafka partition already gives you a single writer per key. When locking is genuinely required, pick the simplest tool that fits. If you already use a database, a **DB row lock** via `SELECT … FOR UPDATE` or Quartz's `QRTZ_LOCKS` is simple and correct, which is what our scheduler used. Redis `SET NX PX` is fast, though Redlock remains debated because process pauses or clock drift can leave two holders thinking they own the lock. For stronger guarantees, **ZooKeeper or etcd** leases are consensus-backed. Whatever you pick, keep the critical section short with a TTL and enforce **fencing tokens**—a monotonically increasing token checked by the resource so a paused ex-holder cannot write."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### M12. How do you handle duplicate and out-of-order events?
🎤 (~1 min) "Distributed events arrive like postcards from overseas—duplicates show up, and Tuesday's card can land after Thursday's. To handle **duplicates**, build idempotent consumers using an inbox table, unique constraints, or upserts. For **ordering**, remember Kafka only guarantees order within a partition, so key by the entity—such as booking ID or job ID—to keep one entity's timeline intact. Across entities, design explicitly for reordering by including a **version or sequence number** in events and ignoring stale updates with `UPDATE … WHERE version < :incoming`. Finally, enforce strict **state-machine rules**: if `PaymentSucceeded` arrives for a booking that is already `CANCELLED`, reject the invalid transition and trigger a refund rather than confirming it."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### M13. How do you trace a request across microservices?
🎤 (~45 s) "Debugging a request across microservices without tracing is like investigating a hit-and-run with zero street cameras. To follow every hop end to end, we standardize on **OpenTelemetry W3C trace context**, propagating context automatically through HTTP headers and Kafka record headers. In Java, **Micrometer Tracing** inside Spring Boot 3 instruments clients, servers, and listeners out of the box. We then correlate distributed logs by placing `traceId` in MDC. For **choreographed Sagas** where events decouple across longer timelines, technical trace IDs alone are not enough—we stamp a **business correlation ID**, such as the booking ID, onto every event and build a Saga monitor view from them."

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

### M14. What is a distributed monolith, and how do you spot one?
🎤 (~1 min) "A **distributed monolith** combines the network complexity of microservices with zero team independence—like cutting a car into pieces and wiring them back together with extension cords. Services deploy separately, yet they still change, deploy, and fail together. Five unmistakable **warning signs** give it away: lockstep releases, shared databases or shared domain libraries, long synchronous call chains, one service outage taking down everything, and a single change requiring PRs across five repos. To break free, realign service boundaries around **business capabilities**, shift tight call chains to asynchronous events, merge services that always change together, and adopt **consumer-driven contracts** so teams evolve safely."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

---

## Advanced

### A1. Design the ticketing booking Saga end-to-end, including its failure matrix ✅
🎤 (~2 min) "Think of our ticketing booking Saga as a relay race where every runner logs a receipt so no baton ever drops. Five services coordinate—Booking, Inventory, Payment, Invoicing, and Notification—over Kafka topics keyed by `bookingId`, with an **outbox in every producer** and an **inbox in every consumer**. On the happy path, `POST /bookings` arrives with an idempotency key and creates a `PENDING` booking. Inventory acquires a **7-minute Redis hold** via `SET seat:{train}:{seat} {bookingId} NX PX 420000`, records the hold, and publishes `SeatHeld`. Payment then calls the gateway with `bookingId` as its idempotency key and publishes `PaymentSucceeded`. Booking transitions to `CONFIRMED` and emits `BookingConfirmed`, which Invoicing and Notification consume. Crucially, **Notification runs last** because sending a customer message is irreversible."

| Failure | Detection | Handling |
|---|---|---|
| Seat already held | `SET NX` fails | Immediate 409 "choose another seat"; no Saga started |
| Payment declined | Gateway response | `PaymentFailed` → Inventory releases hold → Booking FAILED |
| Payment timeout | No response in 30 s | Payment UNKNOWN → reconciliation job queries gateway → success or fail path; **never release blindly** |
| User abandons | Hold TTL expires | Sweeper publishes `HoldExpired` → Booking EXPIRED |
| Payment succeeds after hold expired | Late `PaymentSucceeded` | Try re-hold; if seat taken → auto-refund + apology notification |
| Duplicate events | Inbox table | Ignored |
| Consumer crash mid-step | Offset not committed | Redelivered; idempotent handlers |
| Invoicing down | Lag grows | Booking still CONFIRMED; invoice generated on recovery (not on critical path) |

"Result: zero double-bookings and 99.99% inventory accuracy at about 3,500 req/s, with checkout P99 from 4.2 s to 240 ms."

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

### A2. Implement an orchestrated Saga in Java (Temporal or a hand-rolled orchestrator)
🎤 (~1.5 min) "When a workflow involves messy branching—like multi-step refunds or partial cancellations—choreography quickly turns into hidden spaghetti. For those flows, I prefer an **orchestrated Saga** with a central conductor. Think of **Temporal** as an indestructible flight recorder for your Java business logic: your workflow code *is* the Saga. As you execute forward steps, activities are **retried automatically**, compensations are registered cleanly as you go, and execution state **survives process crashes**—meaning if a worker dies mid-refund, another picks up right where it stopped and unwinds in reverse order. You trade adding a workflow runtime for explicit control flow, deterministic recovery, and clear visibility when failures hit."

```java
public class RefundWorkflowImpl implements RefundWorkflow {
    private final RefundActivities acts = Workflow.newActivityStub(RefundActivities.class,
            ActivityOptions.newBuilder().setStartToCloseTimeout(Duration.ofSeconds(30))
                    .setRetryOptions(RetryOptions.newBuilder().setMaximumAttempts(5).build()).build());

    @Override
    public RefundResult refund(RefundRequest r) {
        Saga saga = new Saga(new Saga.Options.Builder().setParallelCompensation(false).build());
        try {
            acts.markBookingRefundPending(r.bookingId());
            saga.addCompensation(acts::restoreBookingConfirmed, r.bookingId());

            acts.releaseSeat(r.bookingId());
            saga.addCompensation(acts::reholdSeat, r.bookingId());

            String refundId = acts.refundPayment(r.bookingId(), r.amount());   // idempotency key = bookingId
            acts.markBookingRefunded(r.bookingId(), refundId);
            acts.notifyCustomer(r.bookingId());                              // irreversible → last
            return RefundResult.ok(refundId);
        } catch (ActivityFailure e) {
            saga.compensate();
            return RefundResult.failed(e.getMessage());
        }
    }
}
```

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

### A3. Implement CQRS with Kafka projections: consistency and rebuilds
🎤 (~1.5 min) "Imagine keeping a live train-station departures board fast without slowing down the ticket counters. On the **write side**, services commit to Postgres alongside a transactional outbox, publishing events to Kafka keyed by aggregate ID. On the **read side**, a projector consumes those events and upserts a denormalized view—such as seat availability per train and date in Redis or OpenSearch—**idempotently**, using version checks so out-of-order events never regress state. When we need to fix a bug or rebuild a view, retained or compacted Kafka topics let us replay from offset zero into a new index and switch an alias with **zero downtime**. For consistency UX, we display "as of" timestamps, re-validate on the command side, provide read-your-writes by routing that user's next read or returning new state directly, and monitor **projection lag** as an SLO."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### A4. Modernization assessment: monolith to microservices or cloud-native. Walk me through it ✅
🎤 (~2 min) "Modernizing a monolith is like renovating an airport while planes keep landing—you never shut down the runways for a big-bang rewrite. I follow a **six-step assessment**. First, **discovery**: map business capabilities, inspect git change frequency, analyze incidents, run static and runtime coupling analysis, clarify data ownership, and identify NFR gaps. Second, decide per capability with the **7Rs**: retain, retire, rehost, replatform onto OpenShift or EKS, refactor, re-architect, or replace with SaaS. Third, define both the target and **production transition architectures** so you never leap blindly. Fourth, build platform foundations first: CI/CD, observability, security baseline, and an API gateway acting as the strangler façade. Fifth, carve out the highest value-to-risk capability using an anti-corruption layer, Debezium CDC or event sync, dual-run or shadow traffic, and feature flags. Finally, measure **DORA metrics**—deployment frequency, lead time, change-failure rate, MTTR—plus cost and incident trends across microservices, cloud-native, and AI-enabled transitions."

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

### A5. How do you guarantee "exactly-once" in an event-driven system?
🎤 (~1.5 min) "Imagine mailing a letter and swearing it will be delivered and read exactly once—across two postal systems, that is impossible. In distributed systems, end-to-end **exactly-once delivery** does not exist across arbitrary boundaries. What we actually build is **effectively-once processing**: at-least-once delivery paired with idempotent effects. Inside Kafka, turning on the idempotent producer via `enable.idempotence=true` blocks broker-side duplicates, and **Kafka transactions**—using `read_committed` consumers with `sendOffsetsToTransaction`—give true exactly-once for consume-transform-produce loops inside Kafka itself. The moment your side effect leaves Kafka to touch a database or external API, that guarantee stops. You must record an **inbox or idempotency key**, or atomically commit business state and consumer offset in one database transaction. I always challenge teams on this in design reviews, because saying 'we turned on EOS' often hides a non-idempotent database write."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Client["Client + Idempotency-Key"] --> API["API Service"]
    API --> Lock{"INSERT idempotency_keys
ON CONFLICT DO NOTHING"}
    Lock -->|"Inserted (New)"| Work["Execute TX + Save Response"]
    Lock -->|"Conflict (Retry)"| Cached["Return Saved Response (No Duplicate)"]
    Kafka["Kafka (acks=all, enable.idempotence=true)"] -->|"PID + Seq #"| Broker["Broker Deduplicates Retries"]
```

### A6. Designing for partial failure: what happens when Kafka itself is down?
🎤 (~1 min) "If the post office closes for an hour, you do not stop writing letters—you stack them in your outbox until the courier returns. When Kafka goes down, producers using the **transactional outbox** keep committing local business transactions without blinking. The outbox table simply buffers the backlog and drains smoothly once Kafka recovers, so zero events are lost and the customer path stays up. By contrast, producers publishing directly to Kafka face a tough trade-off: maintain a risky local buffer or fail the user request outright. Meanwhile, consumers simply pause until brokers return. The key operational habit is monitoring **outbox age** as a first-class SLI so silent backlogs never surprise you. That exact resilience is why our scheduler's REST-to-Kafka fallback wrote to the outbox rather than publishing straight to the broker."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### A7. Microservice versioning and backward compatibility across services and events
🎤 (~1 min) "Think of API and event versioning like renovating a busy bridge without ever halting traffic. For synchronous APIs, keep changes strictly additive within a version and build **tolerant readers** that ignore unknown fields. When a breaking change is unavoidable, introduce a new major version like `/v2` alongside a clear deprecation window and `Sunset` headers, backed by automated breaking-change detection in CI—our getConsenso approach. For asynchronous events, enforce **BACKWARD** or **FULL** compatibility in an Avro or Protobuf schema registry, never reuse field numbers or names with new meanings, and write upcasters to translate older event payloads. The golden deployment rule never changes: **deploy consumers before producers** start emitting new fields, so nobody chokes on an unfamiliar message while an old reader is still in flight."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### A8. When would you NOT use microservices? Decisions that could have been better ✅
🎤 (~1.5 min) "Microservices are like owning a fleet of food trucks: great at scale, absurd when you are one chef testing a menu. I skip microservices for early-stage products with fuzzy domain boundaries, teams under roughly 10 engineers, missing CI/CD or observability maturity, or tight cross-entity transactional needs. That is why getConsenso is deliberately a small set of Node and Next.js services, not dozens—I am one engineer. Looking back, I have made my share of over-engineering mistakes. In one migration, we split by entity too early, created a **chatty distributed monolith**, and later had to merge services back together. In our booking Saga, choreography grew tangled once refunds and partial cancellations arrived; **orchestration** would have been far clearer. Finally, supporting dual-channel REST plus Kafka doubled our test matrix—**async-first** via an outbox would have been much cleaner."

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

### A9. Service granularity: how small is too small?
🎤 (~45 s) "Think of microservices like kitchen stations: if a chef cannot plate a dish without walking to three other counters, the split is wrong. A service is **too small** when one business change forces edits across several repos, when it cannot do useful work without synchronous sibling calls, or when operational overhead outweighs the agility gained. My rule of thumb is one service per **bounded context** or sub-capability, owned by one team, independently deployable, exposing a meaningful business API rather than thin CRUD over a single table."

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

### A10. How do you design a highly concurrent reservation system (seats, inventory, slots) generically?
🎤 (~1.5 min) "When thousands of fans rush the same concert seat at once, you do not let everyone scribble on the seating chart—you hand out a timed ticket at the door. Every high-concurrency reservation system follows **reserve, confirm, release**. The reservation is a short-lived **atomic claim** on the contended unit: either Redis `SET NX PX`, or a conditional database update like `UPDATE seat SET held_by=?, held_until=? WHERE id=? AND (held_by IS NULL OR held_until < now())`, checking affected rows to prove you won. To spread hot spots, **partition by the contended key**, such as train-date. Confirm the booking through a Saga once payment clears, and release abandoned holds via TTL plus a background sweeper. Put an admission queue or virtual waiting room ahead of flash peaks, keep the database as source of truth while cache accelerates, and instrument holds created, expired, confirmed, and conflicts."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Python Object / Expression"] --> DS{"Data Model?"}
    DS -->|"Tuple / List"| Seq["Tuple Immutable Compact vs List Dynamic Over-Allocated Array"]
    DS -->|"Dict / Set"| HT["Open-Addressing Hash Table O(1) Lookup"]
    DS -->|"Generator (yield)"| Gen["Lazy State Machine O(1) Memory"]
```
