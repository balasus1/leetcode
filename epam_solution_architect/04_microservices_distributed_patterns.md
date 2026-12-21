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

> Full migration playbook (strangler fig, modular monolith, data migration, cutover) and distributed-systems challenges: [system-design/13](../system-design/13_legacy_modernization_strangler_fig_modular_monolith_and_distributed_challenges.md).

### B1. Monolith vs modular monolith vs microservices?
🎤 "Think of these three as **a studio apartment, a townhouse with locked suites, and separate houses**. A monolith shares one deployable and tangled internals; a **modular monolith** keeps one deployable while enforcing strict package and database schema boundaries via ArchUnit; **microservices** split into independently deployed services owning private data. Microservices buy independent scaling and team autonomy, at the steep tax of network failures, eventual consistency, and operational overhead. I start with a modular monolith while domains evolve or teams are small, extracting microservices only when scaling or team ownership diverges—like Search versus Booking in ticketing."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Mono["Monolith: simple, one deploy"] --> Mod["Modular monolith: strict module boundaries"]
    Mod --> MS["Microservices: independent deploy + scale"]
    Mono -.->|"Start here"| Mod
    Mod -.->|"Split only when team + scale demand it"| MS
```

### B2. What is a circuit breaker?
🎤 "Just like an electrical breaker trips before faulty wiring burns down your house, a **circuit breaker** stops one failing dependency from exhausting threads and cascading across your fleet. Wrapping remote calls, it tracks three states: **Closed**, where requests flow and errors or slow calls are counted; **Open**, failing fast after crossing a threshold without touching the sick downstream service; and **Half-open**, testing recovery with a few probe calls before closing again. In our scheduler, an open breaker didn't just fail fast—it cleanly rerouted job dispatches onto the Kafka channel."

#### Visual Architecture / Flow

```mermaid
stateDiagram-v2
    [*] --> CLOSED
    CLOSED --> OPEN: failures > threshold
    OPEN --> HALF_OPEN: after wait
    HALF_OPEN --> CLOSED: probes ok
    HALF_OPEN --> OPEN: probe fails
    OPEN --> Fallback: fail fast
```

### B3. What is the Saga pattern?
🎤 "Imagine booking a trip where flight, hotel, and car sit with separate vendors—you can't freeze all three companies under one global lock. A **Saga** solves distributed consistency without two-phase commit by chaining a **sequence of local transactions**, each emitting an event or command for the next step. When a downstream step fails—say payment declines—earlier steps run **compensating transactions** to undo their work, such as releasing the held seat. The trade-off is eventual consistency, which means designing explicit intermediate states like `PENDING` cleanly into your API and UI."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant O as Order
    participant P as Payment
    participant I as Inventory
    O->>P: Charge
    P-->>O: OK
    O->>I: Reserve
    I--xO: Out of stock
    O->>P: Compensate: refund
    O-->>O: Order CANCELLED
```

### B4. What is CQRS?
🎤 "Think of a busy restaurant: the kitchen optimizes for safe order preparation, while the front counter displays a fast, readable menu board. **Command Query Responsibility Segregation** applies that split to software. You separate the **write model**, which enforces invariants, from the **read model**, which is optimized for queries—often in different stores synchronized through events. An architect picks CQRS when read and write loads or data shapes diverge significantly. The real trade-off? You gain independent scaling and query performance, at the cost of **eventual consistency** between the two models."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Cmd["Commands"] --> WM[("Write model")]
    WM --> Ev["Events"]
    Ev --> RM[("Read model(s)")]
    Q["Queries"] --> RM
```

### B5. What is idempotency and why does it matter in distributed systems?
🎤 "Pressing an elevator call button ten times does not summon ten elevators—that is **idempotency**. An operation is idempotent if doing it twice has the exact same effect as doing it once. In distributed systems, networks time out and brokers redeliver, making retries inevitable. Without idempotency, retries cause double charges or duplicate jobs. We enforce it with **idempotency keys**, unique database constraints, processed-message tables, or naturally idempotent operations like `set status = CONFIRMED`. You pay a small state-tracking cost to make retries completely safe across unreliable networks."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Cl["Client retries (timeout)"] --> K["Idempotency-Key"]
    K --> Chk{"Seen before?"}
    Chk -->|"No"| Do["Process + store result"]
    Chk -->|"Yes"| Ret["Return stored result"]
```

### B6. What does an API gateway do?
🎤 "Think of an **API gateway** as the airport security and check-in desk for your backend. Instead of exposing every internal service directly, it acts as a **single entry point** for clients—handling routing, authentication via JWT validation, rate limiting, TLS termination, request aggregation, versioning, and analytics. Tools like Spring Cloud Gateway, AWS API Gateway, Kong, and Apigee fit right here. The golden rule is to **keep business logic out** of it. You accept one extra network hop in exchange for centralized security, traffic control, and clean client decoupling."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    C["Clients"] --> GW["API Gateway"]
    GW --> A["AuthN/Z + JWT validate"]
    GW --> R["Rate limit + quotas"]
    GW --> Rt["Routing + aggregation"]
    Rt --> S1["Service A"]
    Rt --> S2["Service B"]
```

### B7. What is a service mesh, and do you need one?
🎤 "If an API gateway is the airport front door, a **service mesh** is internal air-traffic control. Platforms like Istio, Linkerd, or OpenShift Service Mesh place a **sidecar proxy** beside each service for mTLS, retries, timeouts, traffic shifting, and telemetry without changing application code. You need one when you have many services, a zero-trust requirement, or polyglot stacks. For a handful of Java services, **Resilience4j plus platform mTLS** may be enough without sidecar overhead. And remember: never configure retries in both the mesh and the application."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    A["Service A + sidecar / eBPF"] -->|"mTLS, retries, telemetry"| B["Service B + sidecar"]
    CP["Control plane: policy, certs"] --> A
    CP --> B
    Need["Need it when: many services, zero-trust, uniform policy"] -.-> CP
```

### B8. Synchronous vs asynchronous communication: how do you choose?
🎤 "Choosing synchronous versus asynchronous calls is like picking a phone call versus a text message. Use **synchronous communication** like REST or gRPC when the caller needs the answer now to continue—like asking, "is this seat available?" Use **asynchronous messaging** with Kafka or RabbitMQ when the caller only needs to know the request was accepted, or when others react to a fact, like sending an invoice and notification after a booking is confirmed. Sync is simpler to reason about; async gives **temporal decoupling** and resilience. Long sync chains multiply latency and failure probability."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Q{"Need an answer now?"} -->|"Yes, user waiting"| Sync["Sync: REST / gRPC with timeouts"]
    Q -->|"No, can be eventual"| Async["Async: Kafka / SQS events"]
    Sync --> Risk["Temporal coupling, cascading failure"]
    Async --> Risk2["Eventual consistency, idempotency needed"]
```

### B9. What is the strangler fig pattern?
🎤 "In nature, a strangler fig grows around an old tree until it stands independently and the host fades away. The **strangler fig pattern** replaces a legacy system just as incrementally. You place a façade or gateway in front, route **one capability at a time** to the new implementation, keep data in sync during the transition, and retire the old code once traffic has moved. Architects choose it over risky big-bang rewrites because you deliver value early and keep **every migration step reversible**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Cli["Clients"] --> Fac["Strangler facade"]
    Fac -->|"old"| L["Legacy"]
    Fac -->|"new"| N["New service"]
    N -->|"grow slice by slice"| Fac
```

### B10. What is an anti-corruption layer?
🎤 "When you travel abroad, a power adapter shields your laptop from foreign voltage. An **anti-corruption layer** does the same for your domain: it is a **translation layer** between your model and an external or legacy model so their concepts and quirks never leak into your codebase. I used this pattern with payment gateways and Factiva, giving each integration its own dedicated adapter that maps external responses into our internal `PaymentResult` or `ScreeningResult`. You trade a bit of mapping code to keep your **core domain clean** and swappable."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    New["New domain model"] --> ACL["Anti-corruption layer: translate + adapt"]
    ACL --> Leg["Legacy / external model"]
    Note["Keeps legacy concepts out of new code"] -.-> ACL
```

---

## Medium

### M1. How do you decompose a system into microservices?
🎤 (~1.5 min) "Carving up a system by database tables is like organizing a hospital by furniture instead of medical departments. I decompose microservices by **business capability and bounded context**, discovered through event storming with domain experts—never by technical layer or entity. For each candidate service, I test four boundaries: does it own its data, can it deploy independently, does it have a distinct scaling or change profile, and can one team own it? Then I validate by walking key user journeys and counting **synchronous cross-service calls**; if booking a seat takes six synchronous hops, the boundaries are wrong. In ticketing, that gave us Search for read-heavy caching, Inventory and Booking for consistency-critical state, Payment for external integration and PCI scope, plus async Invoicing and Notifications. Classic **bad decomposition smells** include shared databases, services forced to deploy together, and chatty CRUD services named after tables."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Dom["Business capabilities + bounded contexts"] --> ES["Event Storming"]
    ES --> Own["Data ownership per context"]
    Own --> Team["Team-aligned services"]
    Team --> Chk["Check: few sync hops, independent deploy"]
```

### M2. Why is "database per service" important, and how do you query across services?
🎤 (~1 min) "A shared database across microservices is like roommates sharing one bank account—eventually one person's change breaks everyone else. Shared databases couple services at the schema level, so one team's migration breaks another and destroys **independent deployment**. Each service must own its data and expose it strictly through APIs or events, never letting others reach into its tables. When you need cross-service queries, an architect has three clean options. First, **API composition**, where a BFF calls several services—simple to build, though latency adds up. Second, **CQRS read models**, subscribing to events to maintain a fast, denormalized view at the trade-off of eventual consistency. Third, a dedicated data platform for analytics. You trade ad-hoc SQL joins for true **team autonomy**, independent scaling, and fault isolation."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    S1["Order svc"] --> D1[("Order DB")]
    S2["Customer svc"] --> D2[("Customer DB")]
    Q["Cross-service query"] --> API["API composition"]
    Q --> CQRS["Read model via events"]
    Q -.->|"Never shared tables"| D1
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
flowchart LR
    Ch["Choreography: events, no central brain"] --> P1["Loose coupling, hard to trace"]
    Or["Orchestration: central workflow"] --> P2["Clear flow + visibility, central dependency"]
    Rule["Few steps -> choreography; complex / compensations -> orchestration"] -.-> Or
```

### M4. How do you design compensations in a Saga? What can't be compensated?
🎤 (~1.5 min) "A Saga is like a multi-leg trip without a rewind button—when the second flight cancels, you cannot un-fly the first; you book a return ticket. Each forward step in a Saga gets a **semantic inverse**: hold seat pairs with release seat, charge with refund, and create booking with cancel booking. Compensations are business actions, not database rollbacks—a refund is a brand-new transaction visible to the customer—and they must be **idempotent and retryable** because messages get redelivered. Some actions cannot be undone, such as sending an email, SMS, or calling an irreversible external API. So you **order steps by reversibility**: run compensable steps first, cross the pivot transaction, and trigger irreversible notifications last. Use semantic locks like a `PENDING` status so others ignore half-finished state, and an `UNKNOWN` state plus reconciliation for ambiguous outcomes like payment timeouts. Never compensate blindly."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Step["Each step has a compensation"] --> Rev["Refund, release, cancel (semantic undo)"]
    Rev --> Idem["Compensations are idempotent + retried"]
    Can["Cannot undo: sent email, shipped goods, external side effects"] --> Plan["Order them last, or use pending state + manual path"]
```

### M5. Explain the transactional outbox pattern, and the inbox pattern.
🎤 (~1 min) "Updating a database and publishing to Kafka in two separate calls is like mailing a check and hoping you remember to record it—if the power blinks in between, your ledger lies. That is the dual-write problem. The **transactional outbox** fixes it by writing your business change and an outbox event row inside **one local transaction**. A relay—either Debezium CDC reading the WAL, or a poller—publishes outbox rows to Kafka and marks them sent, guaranteeing at-least-once delivery. On the consumer side, the **inbox pattern** prevents duplicates: the consumer records processed message IDs in its own database inside the same transaction as the side effect, using `INSERT … ON CONFLICT DO NOTHING` so repeats are ignored. Outbox plus inbox together deliver **effectively-once processing** without distributed locks."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["Service tx"] --> Biz[("Business table")]
    Svc --> Out[("Outbox table")]
    Out --> Rel["Relay / CDC"]
    Rel --> K["Kafka"]
    K --> In["Consumer: inbox table dedupes by event id"]
    In --> Do["Process once"]
```

### M6. How does two-phase commit work, and why is it usually avoided in microservices?
🎤 (~1.5 min) "Two-phase commit is like a group wedding where every guest must freeze at the altar until the officiant confirms everyone said yes. In **phase one, prepare**, a coordinator has each participant write changes durably, hold locks, and vote yes or no. In **phase two, commit or abort**, everyone commits if all voted yes, or rolls back otherwise. You get cross-resource atomicity, but the operational price is steep. First, it is **blocking**: if the coordinator fails after prepare, participants stay in doubt, holding locks until recovery. Latency takes at least two round trips with locks held, and availability couples tightly because every participant must be up. Moreover, modern resources like Kafka, REST APIs, SaaS, and most NoSQL stores do not support XA. At **3,500 booking requests per second**, network-held locks were what we were eliminating—so we chose a Saga and documented the 2PC rejection in an ADR."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant C as Coordinator
    participant P1 as Participant 1
    participant P2 as Participant 2
    C->>P1: Prepare
    C->>P2: Prepare
    P1-->>C: Vote yes
    P2-->>C: Vote yes
    C->>P1: Commit
    C->>P2: Commit
    Note over C,P2: Locks held, blocking if coordinator fails
```

### M7. What does 3PC add, and why isn't it used much?
🎤 (~1 min) "If two-phase commit stalls when a coordinator vanishes, **three-phase commit** tries to add a timeout escape hatch by splitting commit into **can-commit, pre-commit, and do-commit**. Because participants know after pre-commit that everyone voted yes, they can time out and commit on their own if the coordinator disappears rather than blocking indefinitely. So why is it rarely used in production? Because 3PC assumes a **synchronous network with bounded delays** and no partitions. Under a real network partition, two sides can decide differently and corrupt state, making it unsafe in practice. Production systems use consensus protocols like **Paxos or Raft** for strict agreement, or avoid distributed atomic commits altogether with Sagas. Know 3PC to explain the trade-off, not to propose it."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Two["2PC: prepare, commit"] --> Block["Can block on coordinator failure"]
    Three["3PC adds pre-commit phase"] --> NB["Non-blocking in theory"]
    NB --> Real["Breaks under network partitions, rarely used"]
```

### M8. When *is* 2PC acceptable?
🎤 (~45 s) "Just because two-phase commit fails at microservice scale does not mean it never belongs in your toolkit. Think of it like a transfer inside one guarded bank vault—practical when every actor is local, trusted, and unhurried. **2PC is acceptable** within a **single trusted boundary**, at modest throughput, where all resources support XA and strict correctness outweighs latency. Classic examples include a legacy application server writing atomically to one relational database and one JMS queue, or inside a distributed SQL engine like **Spanner or CockroachDB** that runs consensus-based commit internally. Even in those cases, whenever you have a choice, the **transactional outbox** is often simpler and easier to operate."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ok["2PC acceptable"] --> A["Few resources, same trust domain, XA, low latency"]
    Ok --> B["Short transactions, strong consistency required"]
    Not["Not for: cross-team microservices, cloud brokers, long flows"] -.-> Ok
```

### M9. Event sourcing vs CQRS: are they the same?
🎤 (~1 min) "People often equate **event sourcing** and **CQRS**, yet they solve different problems—like confusing a bank's full transaction ledger with your account summary screen. **CQRS** simply separates read and write models. **Event sourcing** stores state as an append-only log of events and derives current state by replaying that log. You gain a complete audit history, temporal queries, and the power to rebuild projections anytime—at the cost of complexity, event schema evolution, and snapshots. They pair well when events feed read models, but you can run CQRS over **ordinary state tables**, which is exactly what we did in ticketing. I reserve event sourcing for **audit-centric domains** like financial ledgers or AML case histories, not as a default."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    ES["Event sourcing: store events as the truth"] --> Replay["Rebuild state by replay"]
    CQRS["CQRS: split write + read models"] --> Proj["Optimized reads"]
    ES --> Combo["Often combined, but independent"]
    CQRS --> Combo
```

### M10. Timeouts, retries, bulkheads, rate limiting: how do they fit together?
🎤 (~1.5 min) "Resilience patterns work like layered defenses on a ship—no single bulkhead saves you alone. **Timeouts** come first, derived from your end-to-end latency budget, because without them nothing else works. Next come **retries**: apply them only to idempotent operations with exponential backoff and jitter, a small attempt count, one retry owner per hop, and a retry budget to prevent retry storms. Wrap a **circuit breaker** outside retries so calls stop immediately once a dependency is clearly down. Add **bulkheads**—separate thread pools or semaphores per dependency—so one slow service cannot starve the rest, alongside a rate limiter to protect yourself and honor partner quotas. Finally, serve a useful **fallback**. In our scheduler, that fallback was routing through the Kafka channel instead of returning an error."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Call"] --> RL["Rate limit"]
    RL --> BH["Bulkhead (isolated pool)"]
    BH --> TO["Timeout"]
    TO --> CB["Circuit breaker"]
    CB --> RT["Retry with backoff + jitter (idempotent only)"]
    RT --> Dep["Dependency"]
```

### M11. Distributed locking: how and when?
🎤 (~1.5 min) "Before adding a **distributed lock**, ask whether you can avoid it altogether through idempotency, database constraints, or key partitioning—a single Kafka partition already gives you a single writer per key. When locking is genuinely required, pick the simplest tool that fits. If you already use a database, a **DB row lock** via `SELECT … FOR UPDATE` or Quartz's `QRTZ_LOCKS` is simple and correct, which is what our scheduler used. Redis `SET NX PX` is fast, though Redlock remains debated because process pauses or clock drift can leave two holders thinking they own the lock. For stronger guarantees, **ZooKeeper or etcd** leases are consensus-backed. Whatever you pick, keep the critical section short with a TTL and enforce **fencing tokens**—a monotonically increasing token checked by the resource so a paused ex-holder cannot write."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant A as Worker A
    participant R as Redis
    participant B as Worker B
    A->>R: SET lock token NX PX 30000
    R-->>A: OK
    B->>R: SET lock NX
    R-->>B: nil
    A->>A: work + fencing token
    A->>R: release only if token matches
```

### M12. How do you handle duplicate and out-of-order events?
🎤 (~1 min) "Distributed events arrive like postcards from overseas—duplicates show up, and Tuesday's card can land after Thursday's. To handle **duplicates**, build idempotent consumers using an inbox table, unique constraints, or upserts. For **ordering**, remember Kafka only guarantees order within a partition, so key by the entity—such as booking ID or job ID—to keep one entity's timeline intact. Across entities, design explicitly for reordering by including a **version or sequence number** in events and ignoring stale updates with `UPDATE … WHERE version < :incoming`. Finally, enforce strict **state-machine rules**: if `PaymentSucceeded` arrives for a booking that is already `CANCELLED`, reject the invalid transition and trigger a refund rather than confirming it."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ev["Event stream"] --> Dedup["Dedupe by event id"]
    Dedup --> Ord["Order by key partition + version check"]
    Ord -->|"Old version"| Drop["Ignore / park"]
    Ord -->|"Next version"| Apply["Apply"]
```

### M13. How do you trace a request across microservices?
🎤 (~45 s) "Debugging a request across microservices without tracing is like investigating a hit-and-run with zero street cameras. To follow every hop end to end, we standardize on **OpenTelemetry W3C trace context**, propagating context automatically through HTTP headers and Kafka record headers. In Java, **Micrometer Tracing** inside Spring Boot 3 instruments clients, servers, and listeners out of the box. We then correlate distributed logs by placing `traceId` in MDC. For **choreographed Sagas** where events decouple across longer timelines, technical trace IDs alone are not enough—we stamp a **business correlation ID**, such as the booking ID, onto every event and build a Saga monitor view from them."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    GW["Gateway: traceparent"] --> S1["Service A span"]
    S1 --> K["Kafka headers carry context"]
    K --> S2["Service B span"]
    S1 --> Col["OTel Collector"]
    S2 --> Col
    Col --> UI["Trace UI + log correlation by trace_id"]
```

### M14. What is a distributed monolith, and how do you spot one?
🎤 (~1 min) "A **distributed monolith** combines the network complexity of microservices with zero team independence—like cutting a car into pieces and wiring them back together with extension cords. Services deploy separately, yet they still change, deploy, and fail together. Five unmistakable **warning signs** give it away: lockstep releases, shared databases or shared domain libraries, long synchronous call chains, one service outage taking down everything, and a single change requiring PRs across five repos. To break free, realign service boundaries around **business capabilities**, shift tight call chains to asynchronous events, merge services that always change together, and adopt **consumer-driven contracts** so teams evolve safely."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Sym["Signs"] --> A["Lockstep deploys"]
    Sym --> B["Shared database"]
    Sym --> C["Long sync call chains"]
    Sym --> D["Chatty cross-service calls"]
    A --> Fix["Merge or re-draw boundaries"]
    B --> Fix
    C --> Fix
    D --> Fix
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
    participant S as Saga
    participant I as Inventory
    participant P as Payment
    participant T as Ticket
    S->>I: Hold seats (TTL)
    S->>P: Charge
    alt payment fails
        S->>I: Release seats
    else ok
        S->>T: Issue tickets
        T--xS: Fail
        S->>P: Refund
        S->>I: Release seats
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
flowchart LR
    Wf["Workflow code (deterministic)"] --> Temp["Temporal: durable state + timers"]
    Temp --> Act1["Activity: reserve (retry)"]
    Temp --> Act2["Activity: charge (retry)"]
    Act2 -->|"failure"| Comp["Compensation activities"]
```

### A3. Implement CQRS with Kafka projections: consistency and rebuilds
🎤 (~1.5 min) "Imagine keeping a live train-station departures board fast without slowing down the ticket counters. On the **write side**, services commit to Postgres alongside a transactional outbox, publishing events to Kafka keyed by aggregate ID. On the **read side**, a projector consumes those events and upserts a denormalized view—such as seat availability per train and date in Redis or OpenSearch—**idempotently**, using version checks so out-of-order events never regress state. When we need to fix a bug or rebuild a view, retained or compacted Kafka topics let us replay from offset zero into a new index and switch an alias with **zero downtime**. For consistency UX, we display "as of" timestamps, re-validate on the command side, provide read-your-writes by routing that user's next read or returning new state directly, and monitor **projection lag** as an SLO."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Cmd["Write side"] --> K["Kafka topic (events)"]
    K --> Proj["Projector (idempotent)"]
    Proj --> RM[("Read store")]
    Reb["Rebuild: replay from offset 0 into new store, then swap"] -.-> Proj
    Lag["Eventual: expose lag, read-your-writes via version token"] -.-> RM
```

### A4. Modernization assessment: monolith to microservices or cloud-native. Walk me through it ✅
🎤 (~2 min) "Modernizing a monolith is like renovating an airport while planes keep landing—you never shut down the runways for a big-bang rewrite. I follow a **six-step assessment**. First, **discovery**: map business capabilities, inspect git change frequency, analyze incidents, run static and runtime coupling analysis, clarify data ownership, and identify NFR gaps. Second, decide per capability with the **7Rs**: retain, retire, rehost, replatform onto OpenShift or EKS, refactor, re-architect, or replace with SaaS. Third, define both the target and **production transition architectures** so you never leap blindly. Fourth, build platform foundations first: CI/CD, observability, security baseline, and an API gateway acting as the strangler façade. Fifth, carve out the highest value-to-risk capability using an anti-corruption layer, Debezium CDC or event sync, dual-run or shadow traffic, and feature flags. Finally, measure **DORA metrics**—deployment frequency, lead time, change-failure rate, MTTR—plus cost and incident trends across microservices, cloud-native, and AI-enabled transitions."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    A["Assess: domains, coupling, data, team skills"] --> B["Prioritize by value + risk"]
    B --> C["Strangler slices + CDC"]
    C --> D["Platform: CI/CD, observability, IaC"]
    D --> E["Measure: DORA, cost, SLOs"]
```

### A5. How do you guarantee "exactly-once" in an event-driven system?
🎤 (~1.5 min) "Imagine mailing a letter and swearing it will be delivered and read exactly once—across two postal systems, that is impossible. In distributed systems, end-to-end **exactly-once delivery** does not exist across arbitrary boundaries. What we actually build is **effectively-once processing**: at-least-once delivery paired with idempotent effects. Inside Kafka, turning on the idempotent producer via `enable.idempotence=true` blocks broker-side duplicates, and **Kafka transactions**—using `read_committed` consumers with `sendOffsetsToTransaction`—give true exactly-once for consume-transform-produce loops inside Kafka itself. The moment your side effect leaves Kafka to touch a database or external API, that guarantee stops. You must record an **inbox or idempotency key**, or atomically commit business state and consumer offset in one database transaction. I always challenge teams on this in design reviews, because saying 'we turned on EOS' often hides a non-idempotent database write."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer: idempotent, acks=all"] --> Br["Kafka"]
    Br --> Cons["Consumer: dedupe + transactional write of result + offset"]
    Cons --> Eff["Effectively-once outcome"]
    Note["Exactly-once = at-least-once + idempotent processing"] -.-> Cons
```

### A6. Designing for partial failure: what happens when Kafka itself is down?
🎤 (~1 min) "If the post office closes for an hour, you do not stop writing letters—you stack them in your outbox until the courier returns. When Kafka goes down, producers using the **transactional outbox** keep committing local business transactions without blinking. The outbox table simply buffers the backlog and drains smoothly once Kafka recovers, so zero events are lost and the customer path stays up. By contrast, producers publishing directly to Kafka face a tough trade-off: maintain a risky local buffer or fail the user request outright. Meanwhile, consumers simply pause until brokers return. The key operational habit is monitoring **outbox age** as a first-class SLI so silent backlogs never surprise you. That exact resilience is why our scheduler's REST-to-Kafka fallback wrote to the outbox rather than publishing straight to the broker."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Down["Kafka unavailable"] --> Buf["Outbox keeps events in DB"]
    Buf --> Back["Backlog drains on recovery"]
    Down --> Deg["Degrade: sync fallback, queue locally, shed non-critical"]
    Back --> Lag["Watch consumer lag + replay"]
```

### A7. Microservice versioning and backward compatibility across services and events
🎤 (~1 min) "Think of API and event versioning like renovating a busy bridge without ever halting traffic. For synchronous APIs, keep changes strictly additive within a version and build **tolerant readers** that ignore unknown fields. When a breaking change is unavoidable, introduce a new major version like `/v2` alongside a clear deprecation window and `Sunset` headers, backed by automated breaking-change detection in CI—our getConsenso approach. For asynchronous events, enforce **BACKWARD** or **FULL** compatibility in an Avro or Protobuf schema registry, never reuse field numbers or names with new meanings, and write upcasters to translate older event payloads. The golden deployment rule never changes: **deploy consumers before producers** start emitting new fields, so nobody chokes on an unfamiliar message while an old reader is still in flight."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Pub["Publisher v2"] --> Add["Additive changes only, optional fields"]
    Add --> Reg["Schema registry: BACKWARD / FULL"]
    Reg --> Old["Old consumers keep working"]
    Brk["Breaking change: new versioned topic / endpoint"] -.-> Pub
```

### A8. When would you NOT use microservices? Decisions that could have been better ✅
🎤 (~1.5 min) "Microservices are like owning a fleet of food trucks: great at scale, absurd when you are one chef testing a menu. I skip microservices for early-stage products with fuzzy domain boundaries, teams under roughly 10 engineers, missing CI/CD or observability maturity, or tight cross-entity transactional needs. That is why getConsenso is deliberately a small set of Node and Next.js services, not dozens—I am one engineer. Looking back, I have made my share of over-engineering mistakes. In one migration, we split by entity too early, created a **chatty distributed monolith**, and later had to merge services back together. In our booking Saga, choreography grew tangled once refunds and partial cancellations arrived; **orchestration** would have been far clearer. Finally, supporting dual-channel REST plus Kafka doubled our test matrix—**async-first** via an outbox would have been much cleaner."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q{"Do you need microservices?"} -->|"Small team, unclear domain"| Mod["Modular monolith"]
    Q -->|"Independent scaling + teams + clear boundaries"| MS["Microservices"]
    Mod --> Les["Lesson: premature splitting -> distributed monolith"]
```

### A9. Service granularity: how small is too small?
🎤 (~45 s) "Think of microservices like kitchen stations: if a chef cannot plate a dish without walking to three other counters, the split is wrong. A service is **too small** when one business change forces edits across several repos, when it cannot do useful work without synchronous sibling calls, or when operational overhead outweighs the agility gained. My rule of thumb is one service per **bounded context** or sub-capability, owned by one team, independently deployable, exposing a meaningful business API rather than thin CRUD over a single table."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Big["Too coarse: team bottleneck, scale all"] --> Right["Right size: one team, one business capability, owns data"]
    Tiny["Too fine: chatty calls, many deploys"] --> Right
    Right --> Test["Test: can deploy alone, change reasons are few"]
```

### A10. How do you design a highly concurrent reservation system (seats, inventory, slots) generically?
🎤 (~1.5 min) "When thousands of fans rush the same concert seat at once, you do not let everyone scribble on the seating chart—you hand out a timed ticket at the door. Every high-concurrency reservation system follows **reserve, confirm, release**. The reservation is a short-lived **atomic claim** on the contended unit: either Redis `SET NX PX`, or a conditional database update like `UPDATE seat SET held_by=?, held_until=? WHERE id=? AND (held_by IS NULL OR held_until < now())`, checking affected rows to prove you won. To spread hot spots, **partition by the contended key**, such as train-date. Confirm the booking through a Saga once payment clears, and release abandoned holds via TTL plus a background sweeper. Put an admission queue or virtual waiting room ahead of flash peaks, keep the database as source of truth while cache accelerates, and instrument holds created, expired, confirmed, and conflicts."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Reserve seat"] --> Cache["Redis atomic hold: SET NX PX"]
    Cache --> DB["DB: unique(seat, show) or optimistic version"]
    DB --> Pay["Confirm on payment"]
    TTL["TTL expiry releases hold"] -.-> Cache
    Queue["Waiting room smooths peaks"] -.-> Req
```
