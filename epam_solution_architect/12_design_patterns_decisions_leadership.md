# 12: Design Patterns (GoF + Enterprise + Cloud), Decisions Made vs Better, Leadership & Behavioural

> JD: *"Establish coding standards, architecture guidelines… mentoring… resolve critical technical challenges."* Plus EPAM's consultative and behavioural rounds.

| Section | Content |
|---|---|
| §1 GoF patterns applied in your projects | P1–P14 |
| §2 Enterprise, cloud & distributed patterns | Table + EP1–EP5 |
| §3 Decisions made, and how they could be better | Per-project retrospective table + spoken answer |
| §4 Leadership & behavioural (STAR) | L1–L14 |
| §5 Questions to ask EPAM | — |

---

## §1. GoF patterns, each tied to a real use

### P1. Strategy ✅
🎤 "Think of a GPS app: your destination never changes, but it swaps highway for side streets in real time when traffic backs up. Strategy wraps a family of **interchangeable algorithms** behind one interface, selected at runtime. In the scheduler, channel selection uses a `DispatchStrategy` with `RestDispatch` and `KafkaDispatch`, switching automatically based on **circuit-breaker state**, alongside separate executors for fire-and-forget, recurring, and chained jobs. Architects choose it to eliminate brittle `if/else` chains and keep every strategy cleanly testable in isolation."

```java
public interface DispatchStrategy { DispatchResult dispatch(JobCommand cmd); }

@Component class RestDispatch  implements DispatchStrategy { /* RestClient + Resilience4j */ }
@Component class KafkaDispatch implements DispatchStrategy { /* outbox → Kafka */ }

@Component @RequiredArgsConstructor
class ChannelSelector {
    private final RestDispatch rest; private final KafkaDispatch kafka;
    private final CircuitBreakerRegistry breakers;
    DispatchResult dispatch(JobCommand cmd) {
        var state = breakers.circuitBreaker(cmd.targetService()).getState();
        DispatchStrategy s = (state == CircuitBreaker.State.OPEN) ? kafka : rest;
        return s.dispatch(cmd);
    }
}
```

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

### P2. State ✅
🎤 "A traffic light never jumps straight from green to flashing red—strict rules govern every step. The State pattern lets an object change behaviour based on its **internal state**, which I use for both **job lifecycles** (`SCHEDULED`, `RUNNING`, `PAUSED`, `STOPPED`, `DELETED`) and **booking lifecycles** (`PENDING`, `CONFIRMED`, `FAILED`, `EXPIRED`). I model states as an enum with an allowed-transition map so illegal moves—like resuming a `DELETED` job—fail cleanly with a `409`. Paired with sealed types and pattern matching, the compiler verifies every case is handled."

```java
public enum JobState {
    SCHEDULED, RUNNING, PAUSED, STOPPED, DELETED;
    private static final Map<JobState, Set<JobState>> ALLOWED = Map.of(
        SCHEDULED, EnumSet.of(RUNNING, PAUSED, DELETED),
        RUNNING,   EnumSet.of(SCHEDULED, PAUSED, STOPPED),
        PAUSED,    EnumSet.of(SCHEDULED, STOPPED, DELETED),
        STOPPED,   EnumSet.of(SCHEDULED, DELETED),
        DELETED,   EnumSet.noneOf(JobState.class));
    public JobState transitionTo(JobState next) {
        if (!ALLOWED.get(this).contains(next)) throw new InvalidTransitionException(this, next);
        return next;
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["Domain Service"] -->|"Throws Unchecked DomainException"| Advice["@RestControllerAdvice Boundary"]
    Advice -->|"Maps Once"| RFC["RFC 9457 ProblemDetail JSON + Log Once"]
    TWR["try (Resource r = ...)"] -->|"Guaranteed close() Order"| Clean["No Leaked Sockets / Streams"]
```

### P3. Template Method ✅
🎤 "Every commercial flight follows the same pre-flight checklist and landing protocol, no matter where the plane is headed. Template Method puts the **algorithm skeleton** in a base class while subclasses supply the specific steps. In our **job execution lifecycle**, `before()` locks the job and marks it `RUNNING`, `execute()` runs job-specific logic, and `after()` and `onError()` handle results, auditing, metrics, and events consistently. In modern Spring, I often prefer composition—a `JobExecutor` with hooks—over inheritance, giving the same safety without rigid class hierarchies."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Comp["Compile-Time Binding"] -->|"Method Signature + Ref Type"| Over["Overloading & static Method Hiding"]
    Run["Runtime vtable Dispatch"] -->|"Actual Heap Object Type"| Ride["Method Overriding (Polymorphism)"]
```

### P4. Factory / Abstract Factory ✅
🎤 "When you furnish a dining room, you order a coordinated collection rather than sourcing matching chair legs and screws yourself. Factories **encapsulate object creation**, and in **getConsenso**, a `StubGeneratorFactory` generates stubs for Java, TypeScript, Go, and Kotlin—each **Abstract Factory family** producing matching client, server, and model artifacts. New languages plug in cleanly without touching callers. In Spring, injecting a `Map<String, StubGenerator>` of beans keyed by type gives you an idiomatic factory with zero boilerplate."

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

### P5. Adapter ✅
🎤 "When you travel abroad, you don't rewire your laptop—you slip a travel adapter between your plug and the foreign socket. The Adapter pattern **translates one interface** into the contract your domain actually expects. I use it for payment gateways behind `PaymentPort`, the **Factiva adapter** in our AML platform, and LLM providers like `Bedrock`, `Vertex`, and `vLLM` behind `GenAiPort`. In architecture terms, it is the code-level face of an **anti-corruption layer**, shielding your core from vendor churn."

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

### P6. Decorator ✅
🎤 "Think of dressing for winter: you layer a sweater and coat over your shirt without ever cutting or resewing the shirt. Decorator **adds behaviour by wrapping** an object while keeping its interface intact—just like classic Java I/O streams. In production, I rely on **Resilience4j decorators**: `Decorators.ofSupplier(call).withCircuitBreaker(cb).withRetry(retry).withBulkhead(bh)`, as well as caching and metrics wrappers around clients and repositories. You gain composable cross-cutting resilience without bloating core business code."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Python Object / Expression"] --> DS{"Data Model?"}
    DS -->|"Tuple / List"| Seq["Tuple Immutable Compact vs List Dynamic Over-Allocated Array"]
    DS -->|"Dict / Set"| HT["Open-Addressing Hash Table O(1) Lookup"]
    DS -->|"Generator (yield)"| Gen["Lazy State Machine O(1) Memory"]
```

### P7. Proxy ✅
🎤 "Think of an executive assistant answering a CEO's line—screening callers, logging the meeting, and passing the call through only when appropriate. A Proxy **controls access** behind the same interface. In **Spring AOP**, `@Transactional`, `@Cacheable`, security, and my custom tenant and audit aspects all run on JDK or CGLIB proxies, alongside Hibernate lazy-loading proxies and client-side stubs. Understanding that it's a proxy immediately explains the classic **self-invocation pitfall** when a class calls its own methods."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Caller["Controller"] -->|"Calls Proxy"| Proxy["TransactionInterceptor (Begin/Commit)"]
    Proxy --> Target["Service Target Bean"]
    Target -->|"this.inner() BYPASSES Proxy"| Pitfall["REQUIRES_NEW Ignored"]
    Fix["Extract Helper Bean"] --> Proxy
```

### P8. Chain of Responsibility ✅
🎤 "Think of airport security: passport check, bag scan, boarding pass—any checkpoint can inspect your ticket or stop you before the gate. Chain of Responsibility passes a request along an **ordered handler pipeline**, like servlet filters or the **Spring Security filter chain**. In **getConsenso**, our contract validation pipeline runs parse, lint rules, breaking-change checks, security rules, and reviewer policy in sequence, letting each step annotate or halt execution—the same ordered chain our AI governance sidecar uses."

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

### P9. Observer / Publish-Subscribe ✅
🎤 "When a newspaper publishes an edition, subscribers receive it automatically without the newsroom knocking on every door one by one. **Observer and Pub-Sub** decouple emitters from dependants reacting to state changes. In-process, I use Spring's `ApplicationEventPublisher` with `@TransactionalEventListener` so side effects wait for commit. Across services, `Kafka` topics fan out `BookingConfirmed` events to Invoicing and Notifications, while `Redis` pub/sub handles **cache invalidation across pods** in the scheduler without tight coupling."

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

### P10. Builder
🎤 "Ordering a custom burger happens step by step—bun, patty, toppings—instead of shouting seven boolean flags in one breath. The Builder pattern constructs **complex immutable objects** cleanly, avoiding unreadable telescoping constructors. I use it across request objects, test data builders, `ProblemDetail`, and AWS SDK requests, typically via Lombok's `@Builder` or Java **record builders**. The trade-off is slight boilerplate in exchange for self-documenting call sites where optional fields stay crystal clear."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctx["Problem Context & NFRs"] --> Pattern["Architecture Pattern (ADR Trade-Offs)"]
    Pattern --> Impl["Production Guardrails (Resilience, Security, OTel)"]
```

### P11. Command ✅
🎤 "Think of a restaurant order ticket: once a waiter writes your order on paper, it stops being a fleeting conversation and becomes an object the kitchen can queue, prioritize, or replay if a dish burns. That is the **Command pattern**—turning a request into a self-contained object. In our centralized job scheduler, **scheduler job commands** like `TriggerJob` and `PauseJob` are serialized onto Kafka so they can be queued, retried, audited, and replayed. The trade-off is a little extra class boilerplate in exchange for decoupling the caller from execution—powering undo and redo, durable messaging, and **CQRS commands**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Input Stream / Array"] -->|"Choose Optimal Strategy"| Algo["Track Invariant / Window / Heap / Visited Set"]
    Algo -->|"Maintain Optimal Bounds"| Res["Target Answer in O(n) or O(n log n)"]
```

### P12. Singleton (and why to be careful)
🎤 "Imagine a single air-traffic control tower at an airport—everyone shares one source of truth, which works great until someone sets up a rogue radio tower in a shed. A **Singleton** guarantees one instance per JVM. In Spring, beans are container-managed singletons by default, which is the right way. I avoid hand-rolled static singletons because they create **hidden global state**, complicate testing, and trigger classloader issues. If you truly need one outside Spring, use an enum singleton or the holder idiom—and always keep **Spring singletons stateless or thread-safe**."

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

### P13. Facade ✅
🎤 "When you press a car's start button, you don't coordinate the fuel pump, starter motor, and ignition yourself—you use one clean entry point. That is the **Facade pattern**: placing a simplified interface over a complex subsystem. On our ticketing platform, the **booking façade API** shielded the front end from inventory, pricing, and payment orchestration. In modernization work, a **strangler façade** transparently routes traffic between legacy and new implementations. The trade-off is keeping that façade disciplined so it doesn't quietly grow into a bloated god service."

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

### P14. Specification / Repository
🎤 "Think of a library desk paired with a custom search filter: you want to browse records like a clean collection, yet combine filters dynamically. **Repository** in Spring Data abstracts persistence behind collection-like interfaces. **Specification**, via `JpaSpecificationExecutor`, turns query criteria into reusable, composable predicates. When an admin console needs complex filter combinations—status AND team AND date range—you avoid an explosion of combinatorial query methods. The trade-off is slightly more criteria indirection, which pays off the moment user-driven filter combinations start multiplying."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ingest["7,000 req/s Ingest"] -->|"Bounded RingBuffer / Queue"| Workers["ThreadPoolExecutor (CallerRunsPolicy)"]
    Workers -->|"Async Fan-Out"| CF["CompletableFuture.allOf().orTimeout(250ms)"]
    CF --> Agg["Non-Blocking Merge"]
```

---

## §2. Enterprise, cloud & distributed patterns

| Pattern | Problem | Where I used / would use it |
|---|---|---|
| **Circuit breaker** | Cascading failures | Scheduler downstream calls (Resilience4j), getConsenso SDK module |
| **Bulkhead** | One dependency exhausting shared resources | Thread pools per downstream; copilot isolated from scheduler |
| **Retry with backoff + jitter** | Transient failures | Idempotent calls only, single retry owner |
| **Timeout** | Hung calls | Every outbound call |
| **Saga** | Distributed transactions | Ticketing booking (choreography), refunds (orchestration) |
| **Transactional outbox / inbox** | Dual writes, duplicates | Booking + scheduler events |
| **CQRS** | Divergent read/write loads | Seat search vs booking |
| **Event sourcing** | Full history, audit | AML case history / ledgers (selectively) |
| **Strangler fig** | Incremental legacy replacement | Monolith → microservices migrations |
| **Anti-corruption layer** | Legacy or third-party model leakage | Payment gateways, Factiva, SaaS tools |
| **API gateway / BFF** | Client-specific aggregation, edge concerns | Spring Cloud Gateway; BFF for SPA token handling |
| **Sidecar / Ambassador** | Cross-cutting concerns outside app code | Service mesh proxies; AI governance sidecar |
| **Claim check** | Large payloads on brokers | Documents in S3, reference in Kafka |
| **Competing consumers** | Parallel work processing | Kafka consumer groups, RabbitMQ workers |
| **Leader election / distributed lock** | One active worker | Quartz clustered locks; fencing tokens |
| **Cache-aside / L1-L2** | Read latency, DB load | Scheduler metadata (Caffeine + Redis) |
| **Rate limiter / throttling** | Overload, fairness | Per-user limits in RAG agent; gateway quotas |
| **Health endpoint monitoring** | Detect and route around failures | K8s readiness/liveness |
| **Idempotency key** | Safe retries | Payments, job triggers |
| **Database per service** | Coupling via schema | All microservices designs |
| **Externalized configuration** | Env-specific config | ConfigMaps, Secrets Manager, AppConfig |
| **Hexagonal architecture** | Testability, swappable adapters | Service internal structure |

### EP1. Which pattern do you see misused most?
🎤 (~1 min) "**Retries.** Teams add retries at the client, gateway and mesh, with no jitter, on non-idempotent operations. It turns a small blip into a retry storm and duplicate side effects. The fix: one retry owner per hop, idempotency keys, retry budgets, and a circuit breaker outside the retry. Second place goes to **microservices themselves**: split by entity, ending up as a distributed monolith."

### EP2. Sidecar vs library for cross-cutting concerns?
🎤 (~45 s) "Library: no extra hop, but one per language and redeploys for upgrades. Sidecar: language-agnostic and independently upgraded, at the cost of per-pod resources and a local hop. I use libraries (a Spring Boot starter) for Java-only estates, and sidecars (mesh, an AI governance sidecar) for polyglot estates or when enforcement must be outside the app's control."

### EP3. Hexagonal vs layered vs clean architecture?
🎤 (~45 s) "Layered (controller → service → repository) is simple, but the domain often leaks framework concerns. Hexagonal and Clean put the **domain at the centre** with ports, and adapters outside; dependencies point inward. I use hexagonal for services with real domain logic, enforced by ArchUnit, and keep simple CRUD services layered. Don't over-engineer."

### EP4. DDD tactical patterns you use?
🎤 (~45 s) "**Aggregates** as consistency boundaries (Booking with its passengers; modify via the root only), **value objects** (Money, SeatId, as records), **domain events** (BookingConfirmed), **repositories** per aggregate, **domain services** for logic spanning aggregates. Strategically: bounded contexts and context maps (customer/supplier, ACL, published language)."

### EP5. How do you choose between patterns in a design review?
🎤 (~45 s) "Start from the quality attributes and failure scenarios, not the pattern catalogue. Ask which problem we actually have, what's the simplest thing that solves it, and what it costs to operate. Patterns are answers. If you can't name the question, don't apply the pattern."

---

## §3. Decisions made, and how they could be better (the "self-critique" round)

| Project | Decision made | Why it was right then | What I'd do better now |
|---|---|---|---|
| Job scheduler | **Quartz clustered on PostgreSQL** | Persistence, misfires, clustering, team skills, no new infra | Durable workflow engine (**Temporal**) for long-running chained/agent workflows; per-tier SLOs |
| Job scheduler | **Pessimistic locks on state transitions** | Correctness for concurrent pause/delete | `FOR UPDATE SKIP LOCKED` for worker claiming + optimistic `@Version` for admin edits; lock timeouts from day one |
| Job scheduler | **Dual channel REST + Kafka** | Keep critical jobs flowing during outages | **Async-first via outbox** for jobs not needing immediate answers; fewer code paths to test |
| Ticketing | **Choreographed Kafka Saga** | Few steps, cross-team, high throughput | **Orchestrate** refund/cancellation flows; Saga monitor read model from day one |
| Ticketing | **Redis TTL holds** | Removed DB lock contention at 3,500 req/s | Add **virtual waiting room** for festival peaks; schema registry from day one |
| Ticketing | **Java socket real-time push** | Low latency, full control, CDN + caching | Managed **WebSocket/SSE** gateway or MQTT, less custom connection code |
| Lakehouse | **Spark → HBase/Hive on Hadoop**, later AWS | Mature stack, team skills, volume | **Iceberg on S3** + Spark/Flink + Athena/Trino; decouple storage/compute |
| Morgan Stanley CRM | **In-memory ring buffers + micro-batching** | 4× throughput on fixed hardware | **Kafka in front** for durability and replay; partition by client ID |
| getConsenso | **Node/Next.js, few services, self-managed observability** | Solo founder speed; low cost | Postgres **RLS** earlier; managed observability to save ops time |
| RAG agent | **Fixed chunking + vector-only** initially | Fast to ship | Structure-aware chunking + **hybrid** search + golden set from day one |
| General | **Word/Visio LLDs** | Client expectation | **Docs-as-code**, diagrams-as-code, lean SAD |

### 🎤 "Tell me about an architecture decision you regret, or would change." (~2 min)
"The one I reflect on most is the **dual-channel REST plus Kafka** design in the scheduler. The decision was sound: during downstream outages, jobs failed and cascaded. Adding a circuit breaker with a runtime switch to Kafka kept jobs flowing, and uptime held at 99.99%.

But in hindsight it doubled our integration surface. Every downstream service had to support both a REST endpoint and a Kafka consumer, with the same idempotency semantics. Our test matrix doubled. And subtle issues appeared: a REST call that timed out but actually succeeded, followed by the Kafka redelivery, which is why idempotency keys became mandatory.

If I designed it today, I'd ask which jobs **actually need a synchronous answer**. For most, like report generation or data syncs, they don't. I'd make those **async-first** through the transactional outbox and Kafka from the start, and keep synchronous REST only for the few jobs where the caller needs an immediate result. Same resilience, half the code paths.

What I learned is to question whether a requirement is really 'synchronous' before designing around it, and I now put a 'revisit when' trigger in every ADR, so decisions get re-examined when the context changes."

---

## §4. Leadership & behavioural (STAR, 1–2 min each)

### L1. Tell me about yourself (90 s) ✅
🎤 "I bridge two worlds that rarely meet: **boardroom architecture and production code**. Over 16+ years in IT—including about 10 years of hands-on Java, Spring Boot, and React delivery and over 8 years at Bahwan CyberTek in architecture roles—I've built secure, scalable on-prem and cloud platforms using contract-first REST APIs, Kafka event-driven microservices, resilience patterns, and observability, while staying hands-on in code and reviews.

Three highlights: on a **train ticketing platform** serving about 1 million users a day, I designed the passenger flow and moved booking to a Kafka Saga—eliminating double-bookings and cutting checkout P99 from 4.2 seconds to 240 milliseconds. On OpenShift, my **centralized job scheduler** used circuit breakers and dual-channel failover to cut state-transition P99 from 680 to 210 milliseconds. Earlier at Genpact for Morgan Stanley, an ingestion engine sustained 7,000 interactions per second with a 4x batch-write improvement.

I also built **getConsenso** (API governance SaaS, 850 users), a production RAG agent, and ZeroMem, an open-source agent-memory MCP server—taking GenAI from POC to production with **evals, guardrails, and governance**. That blend fits EPAM's Solution Architect role."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Input Stream / Array"] -->|"Choose Optimal Strategy"| Algo["Track Invariant / Window / Heap / Visited Set"]
    Algo -->|"Maintain Optimal Bounds"| Res["Target Answer in O(n) or O(n log n)"]
```


### L2. Mentoring a senior developer into an architect role ✅🟡
🎤 (~1.5 min) "The fastest way to stunt a future architect is to step in front of the microphone for them. On the scheduler team, a strong senior developer wanted to grow into architecture, yet had never owned a cross-team decision—and we couldn't afford to slow delivery.

I handed them full ownership of our **chained-jobs design**. They authored the ADR, ran the design review, and presented trade-offs to stakeholders. Beforehand, I coached with pointed questions—like what happens if a pod dies mid-chain—reviewed their drafts, and paired on one tough **lock-contention** problem so they learned our diagnostic method. In the meeting, I backed them rather than taking over.

Within two quarters, the chained-jobs design shipped and they were leading design reviews independently. The team's dependency on me for decisions dropped—and that is how I **measure mentoring success**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### L3. Disagreement with a stakeholder or client ✅
🎤 (~1.5 min) "When someone insists on an unscalable design, they aren't being stubborn—they're protecting something real. On our ticketing platform, a stakeholder pushed to wrap inventory and payment in a **distributed XA transaction** because it 'guarantees consistency.'

Instead of dismissing their worry, I reframed the debate around **shared criteria**: zero double-bookings, checkout under 1 second at 3,500 requests per second, and payment-gateway constraints. Together we saw that XA holds locks across network calls—and the external payment gateway couldn't participate anyway. Then I walked through the Saga failure matrix, including payment timeouts with reconciliation, directly answering their real concern.

We agreed on the **Saga**, recorded in an ADR with their exact concerns turned into acceptance tests. Production saw zero double-bookings, and that stakeholder became a vocal advocate for the design."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### L4. A production crisis you led ✅
🎤 (~1.5 min) "In a cascading failure, one slow neighbor turns a minor hiccup into city-wide gridlock. During a critical batch window, our scheduler started missing triggers for completely unrelated jobs because a single downstream service had slowed down.

My rule is **stabilize first, diagnose second**. I paused the jobs targeting that slow service, immediately freeing worker threads so unrelated triggers recovered within the hour. Thread dumps confirmed workers were blocking on that service with no effective timeout. Short term, we tightened timeouts. Structurally, I added **per-dependency circuit breakers and bulkheads**, introduced our Kafka fallback channel with idempotency keys, and led a blameless post-incident review.

After those fixes, later downstream outages stayed isolated and never cascaded. System uptime held steady at **99.99%**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    DNS["GeoDNS / Anycast IP"] --> L4["L4 NLB (TCP Pass-Through, Ultra-Low Latency)"]
    L4 --> L7["L7 ALB / Envoy (TLS Terminate, Path Route, WAF, Sticky)"]
    L7 -->|"Health Probe /healthz"| Back["Healthy App Instances"]
```

### L5. Delivering with a remote, cross-geography team ✅
🎤 (~1 min) "A distributed team breaks down the moment decisions evaporate into unrecorded calls. Having worked fully remote across time zones for **8+ years**, I anchor delivery in a **written-first culture**.

Every decision lives in ADRs, design docs, and decision logs—never trapped only in a meeting. We guard our overlap hours strictly for discussions needing real-time debate, while running async reviews with clear SLAs, recorded demos, and CI automation so code quality never depends on who is awake at the same time. With Jira, Teams, and Slack, structured documentation kept alignment and code quality consistent across geographies."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Input Stream / Array"] -->|"Choose Optimal Strategy"| Algo["Track Invariant / Window / Heap / Visited Set"]
    Algo -->|"Maintain Optimal Bounds"| Res["Target Answer in O(n) or O(n log n)"]
```

### L6. Introducing a new technology to a skeptical team ✅
🎤 (~1 min) "Never ask a skeptical engineering team to trust hype—give them a scoreboard. When introducing **GenAI capabilities**, engineers rightly worried about hallucinations and security.

Instead of pushing autonomous actions on day one, I proposed a **read-only, eval-gated** starter use case—failure triage—backed by citations and a measurable quality target. We built a golden dataset from real production incidents so the team could inspect the accuracy numbers themselves, while keeping humans firmly in control. Only after metrics earned trust did we design guarded actions. In enterprise engineering, **evidence always beats enthusiasm**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### L7. A time you were wrong ✅
🎤 (~1 min) "An architect who claims they've never drawn the wrong box on a whiteboard isn't shipping real software. Early in the ticketing migration, I pushed to split services **by data entity**—creating separate Customer, Order, and Seat services.

That boundary spawned chatty synchronous calls across services, driving up latency and coupling. I owned the mistake openly in the retrospective, measured cross-service calls per journey, and merged the services along **business capability lines**. Today, I never lock service boundaries until I validate them against **real user journeys** end to end."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    DNS["GeoDNS / Anycast IP"] --> L4["L4 NLB (TCP Pass-Through, Ultra-Low Latency)"]
    L4 --> L7["L7 ALB / Envoy (TLS Terminate, Path Route, WAF, Sticky)"]
    L7 -->|"Health Probe /healthz"| Back["Healthy App Instances"]
```

### L8. Balancing tech debt and delivery ✅
🎤 (~1 min) "Technical debt works like a credit card: it's fine if you track the interest rate, fatal if you ignore the statement. I make debt **visible and costed** in a register linking every shortcut to real incidents or slowed delivery, tied to business outcomes.

I reserve a steady **15–20% capacity share** for paydown, attach refactoring to features touching messy areas, and log intentional debt in ADRs with clear revisit triggers. On our scheduler, **lock contention** sat unaddressed until we proved it threatened the batch SLA—once priced, it was prioritized immediately."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### L9. Raising engineering standards across teams ✅
🎤 (~1 min) "Policing developers with 40-page guidelines never scales; teams always route around friction. Instead, I **automate standards into a paved road**.

We built a shared **Spring Boot starter** bundling logging, error handling, security, and metrics, backed by CI gates for coverage, scanning, ArchUnit rules, and API breaking changes. Code-review checklists could then focus on failure handling, just as I added pre-merge security and quality gates in my OpenHands work. Adoption was effortless because taking the **paved road** was faster than going around it."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### L10. Pre-sales / RFP success ✅
🎤 (~1 min) "Great pre-sales isn't about dazzling slides—it's about **de-risking the client's real concern**. Leading whiteboarding, scoping, and RFPs with business stakeholders, I start by unpacking the evaluation criteria and turning business goals into measurable success criteria.

Then I propose a phased plan—discovery, MVP, and increments—backed by a credible architecture with solid non-functional requirement answers. I make every assumption explicit and bring hard proof: **reference implementations and prior metrics**. Clients don't buy wishful diagrams; they buy clarity, honesty, and **verifiable evidence**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### L11. Handling an underperforming team member
🎤 (~1 min) "When a teammate underperforms, jumping straight to blame misses the root cause. First, I diagnose with empathy: is it **skills, clarity, motivation, or personal circumstances**?

Once we know why, I set clear, specific expectations, pair directly on the work, and share regular feedback grounded in concrete examples. Together we agree on a short, supportive improvement plan while involving their manager early and documenting progress. Most engineers rebound quickly with **clarity and support**—and if they don't, we can escalate fairly."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```


### L12. How do you stay hands-on as an architect? ✅
🎤 (~1 min) "An architect who stops touching code slowly loses gravity—their diagrams look great until someone tries to compile them. I stay sharp by building the **riskiest POCs and reference slices** myself, reviewing PRs on critical components, and pairing on the hardest bugs.

I also keep shipping my own products: **getConsenso**, the RAG agent, System Design Studio, and ZeroMem. That keeps my estimates honest and my designs implementable—which is why EPAM's view of **not a purely theoretical architecture role** matches exactly how I work."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

### L13. Why EPAM? ✅
🎤 (~1 min) "Three things draw me to EPAM. First, an **engineering-first culture** that values architects who code, matching how I already lead.

Second, the **breadth of clients and industries**—financial services, travel, and hi-tech—maps directly to my background in capital markets, AML, ticketing, and SaaS. Third, EPAM is investing heavily in **AI-enabled engineering**. I bring hands-on production RAG, agent governance, and LLMOps experience—not just POCs—and want to help client teams turn AI experiments into **reliable production systems**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

### L14. Where do you see yourself in 3–5 years?
🎤 (~45 s) "In three to five years, I want to be leading architecture across **EPAM's largest client programmes**—combining distributed systems with production AI. Alongside delivery, I'll be mentoring the next generation of architects and building **reusable accelerators**, from reference architectures to governance frameworks, that help every EPAM engagement ship faster and safer."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

---

## §5. Questions to ask the EPAM panel
1. "What does the client's current architecture look like, and what's the biggest constraint you want this role to solve in the first 90 days?"
2. "How is the split between hands-on engineering and architecture governance expected to look week to week?"
3. "Where is the client on AI: POCs, early production, or scaling? What's blocking production today?"
4. "Which architecture artifacts and review processes does the client's enterprise architecture board require (SAD, SARR, specific templates)?"
5. "How do EPAM architects share accelerators and reference architectures across accounts?"
