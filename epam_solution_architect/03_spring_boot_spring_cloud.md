# 03: Spring Boot, Spring Cloud, Spring Data, AOP & Testing (Basic → Advanced)

> JD: *"Expert-level Java, Spring Boot, Spring Cloud, microservices… write core framework components."*
> Spring Security is covered in [07_api_integration_security.md](07_api_integration_security.md). Spring Kafka is covered in [06_data_messaging_kafka_rabbitmq.md](06_data_messaging_kafka_rabbitmq.md).

| Level | Questions |
|---|---|
| Basic | B1–B10 |
| Medium (Boot / Data / AOP / Test) | M1–M12 |
| Spring Cloud | SC1–SC8 |
| Advanced | A1–A7 |

---

## Basic

### B1. What are IoC and DI in Spring?
🎤 "Inversion of Control is the difference between forging your own tools and having a workshop supply them ready-made. Instead of objects instantiating their own dependencies, the Spring container creates and wires them, and Dependency Injection is how it supplies them. I always use **constructor injection**: dependencies stay explicit, fields can be `final`, unit testing works cleanly without Spring, and **circular dependencies fail fast at startup** instead of hiding."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Caller["Controller"] -->|"Calls Proxy"| Proxy["TransactionInterceptor (Begin/Commit)"]
    Proxy --> Target["Service Target Bean"]
    Target -->|"this.inner() BYPASSES Proxy"| Pitfall["REQUIRES_NEW Ignored"]
    Fix["Extract Helper Bean"] --> Proxy
```

### B2. What are the bean scopes?
🎤 "Spring bean scopes define a component's lifetime—like hotel rooms versus your permanent home. **`singleton`** is the default with one instance per context, **`prototype`** creates a fresh instance per lookup, and web apps add **`request`**, **`session`**, and **`application`** scopes. Watch the classic trap: injecting a prototype or request-scoped bean into a singleton locks in one instance forever. Bridge that mismatch with `ObjectProvider<T>`, a scoped proxy, or `@Lookup`, and keep singletons stateless or thread-safe."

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

### B3. `@Component` vs `@Bean` vs `@Configuration`?
🎤 "Think of `@Component` as labeling goods you build in-house, while `@Bean` is how you bring third-party equipment into the factory. `@Component`—and `@Service`, `@Repository`, `@Controller`—marks your own classes for component scanning. `@Bean` methods inside `@Configuration` wire **third-party classes** or custom construction logic. In full `@Configuration`, **CGLIB proxies** ensure cross-calls between `@Bean` methods return the same singleton; setting `proxyBeanMethods=false` (lite mode) skips proxying for faster startup when cross-calls aren't needed."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Caller["Controller"] -->|"Calls Proxy"| Proxy["TransactionInterceptor (Begin/Commit)"]
    Proxy --> Target["Service Target Bean"]
    Target -->|"this.inner() BYPASSES Proxy"| Pitfall["REQUIRES_NEW Ignored"]
    Fix["Extract Helper Bean"] --> Proxy
```

### B4. How does Spring Boot auto-configuration work?
🎤 "Spring Boot auto-configuration acts like a sharp stagehand who sets up a mic only if a speaker steps up without one. Boot reads candidates from `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`, each guarded by **conditions** like `@ConditionalOnClass`, `@ConditionalOnMissingBean`, and `@ConditionalOnProperty`. It configures a `DataSource` only when a driver sits on the classpath and you haven't defined one—**your beans always win**. To inspect what matched and why, pass `--debug` or check the Actuator `conditions` endpoint."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctx["Problem Context & NFRs"] --> Pattern["Architecture Pattern (ADR Trade-Offs)"]
    Pattern --> Impl["Production Guardrails (Resilience, Security, OTel)"]
```

### B5. Profiles and externalized configuration: what's the precedence?
🎤 "Externalized configuration works like dressing in layers: `application.yml` at the base, then profile-specific files, config servers or Kubernetes ConfigMaps, environment variables, and command-line arguments on top. **Later sources override earlier ones**, so CLI args and env vars beat files. I bind settings into **type-safe `@ConfigurationProperties` records** with `@Validated` so invalid config fails startup immediately. And secrets never touch YAML—they come from Vault or AWS Secrets Manager via a config import."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["Backend Service"] -->|"1. Request Data Key"| KMS["AWS KMS / CloudHSM (PKCS#11)"]
    KMS -->|"Plaintext DEK + Encrypted DEK"| App
    App -->|"2. AES-256-GCM Encrypt + Zeroize RAM"| DB[("RDS / S3
Ciphertext + Encrypted DEK")]
    SM["AWS Secrets Manager / Vault (30d Rotation)"] -->|"TLS Pull + Cache Refresh"| App
```

### B6. How do you handle errors globally in a REST API?
🎤 "Global error handling is like standardized exit signs across a building—predictable no matter which floor you're on. Using `@RestControllerAdvice` and `@ExceptionHandler`, I map domain exceptions to **RFC 9457 `ProblemDetail`** responses, supported natively in Spring 6. Clients get one consistent contract—type, title, status, detail, plus extensions like `traceId`—enabled via `spring.mvc.problemdetails.enabled=true`, while stack traces never leak outside the service."

```java
@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(SeatUnavailableException.class)
    ProblemDetail seat(SeatUnavailableException e) {
        var pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
        pd.setType(URI.create("https://api.example.com/problems/seat-unavailable"));
        pd.setProperty("seatId", e.seatId());
        return pd;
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

### B7. What is Spring Boot Actuator, and what do you expose?
🎤 "Spring Boot Actuator is the flight deck for a live service—giving operators visibility without opening the hood. In production, I enable `health` with Kubernetes liveness and readiness groups, `metrics` and `prometheus` via Micrometer, `info`, `loggers` for runtime log-level changes, and secured `threaddump` and `heapdump`. Never expose flight controls to the public: serve only what's needed on a **separate management port**, off public ingress, and behind authentication."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    JVM["JVM Process (cgroups v2 Limit)"] --> Heap["Heap: Young + Old (-XX:MaxRAMPercentage=75%)"]
    JVM --> NonHeap["Metaspace + CodeCache + DirectBuffers"]
    G1["G1GC: Regional STW (~10-50ms pauses)"]
    ZGC["Generational ZGC: Load Barriers (< 1ms pauses)"]
```

### B8. `@RestController` vs `@Controller`; how are requests mapped?
🎤 "Think of `@Controller` as rendering full web views, whereas `@RestController`—simply `@Controller` plus `@ResponseBody`—serializes return values straight to JSON via Jackson. The `DispatcherServlet` routes requests to `@GetMapping` and sibling handlers, binds `@PathVariable`, `@RequestParam`, and `@RequestBody`, validates inputs with `@Valid`, and handles content negotiation automatically."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctx["Problem Context & NFRs"] --> Pattern["Architecture Pattern (ADR Trade-Offs)"]
    Pattern --> Impl["Production Guardrails (Resilience, Security, OTel)"]
```

### B9. How does bean validation work?
🎤 "Think of **input validation as airport security at the curb**—you check the passport before anyone ever reaches the gate. In Spring Boot, we put Jakarta Bean Validation annotations like `@NotBlank`, `@Size`, `@Pattern`, and custom constraints on DTOs. Adding `@Valid` on a controller parameter or `@Validated` on a class triggers checks automatically, mapping failures to 400 problem details. As an architect, keep the **boundary sharp**: annotations enforce shape at the edge, while stateful business rules like whether a seat is already held belong in the domain layer."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctx["Problem Context & NFRs"] --> Pattern["Architecture Pattern (ADR Trade-Offs)"]
    Pattern --> Impl["Production Guardrails (Resilience, Security, OTel)"]
```

### B10. What is Spring Boot DevTools / Testcontainers for local dev?
🎤 "Imagine a chef trying to perfect a recipe in a kitchen with a broken oven and a shared stove everyone keeps bumping. **DevTools** speeds up your inner loop with fast restarts and LiveReload, strictly in development. Starting with Spring Boot 3.1, **Testcontainers at dev time** pairs with `@ServiceConnection` so launching the app locally automatically spins up real Postgres, Kafka, and Redis containers. Architects love this trade-off: you trade a few seconds of container startup for **production parity**—running the exact same infrastructure as your automated tests with zero shared dev database collisions."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["App Services"] -->|"Cache Miss"| Redis["ElastiCache Redis / Valkey"]
    App -->|"Writes"| Primary[("Aurora Primary (Multi-AZ)")]
    App -->|"Heavy Reads"| Replica[("Aurora Read Replicas")]
    Primary -->|"Async Storage Log Shipping"| Replica
```

---

## Medium

### M1. `@Transactional`: propagation, isolation, and the classic pitfalls? ✅
🎤 (~1.5 min) "Think of `@Transactional` as a **valet who opens a safety deposit box** when you walk through the front door and locks it when you leave. Spring implements this with a proxy around your bean, which creates four classic traps I hunt for in code reviews. First, **self-invocation** inside the same class and non-public methods bypass the proxy altogether, leaving you with no transaction—move the method to another bean. Second, only unchecked exceptions roll back by default; checked exceptions commit unless you specify `rollbackFor`. Third, never wrap remote HTTP calls inside a transaction—that caused our scheduler's lock-contention issue by holding DB connections hostage during network I/O. For propagation, I use `REQUIRED` by default, `REQUIRES_NEW` for audit logs that must survive business rollbacks, alongside `NESTED` savepoints, `MANDATORY`, or `NOT_SUPPORTED`. Isolation defaults to Postgres `READ COMMITTED`; rather than `SERIALIZABLE` everywhere, I choose explicit `SELECT ... FOR UPDATE` or `@Version`, and set `readOnly = true` on queries for flush-mode and routing optimizations."

```java
@Transactional                                   // short: DB only
public JobRun claimAndMarkRunning(long jobId) {
    var job = repo.findByIdForUpdate(jobId);     // SELECT ... FOR UPDATE (narrow lock scope)
    job.transitionTo(RUNNING);
    outbox.save(JobEvent.started(job));          // event in the same transaction (outbox)
    return job.toRun();
}                                                 // commit → lock released; downstream call happens AFTER
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Caller["Controller"] -->|"Calls Proxy"| Proxy["TransactionInterceptor (Begin/Commit)"]
    Proxy --> Target["Service Target Bean"]
    Target -->|"this.inner() BYPASSES Proxy"| Pitfall["REQUIRES_NEW Ignored"]
    Fix["Extract Helper Bean"] --> Proxy
```

### M2. How does Spring AOP work? JDK proxy vs CGLIB, and its limits?
🎤 (~1 min) "Picture **Spring AOP as a concierge standing in the lobby**—every guest who enters through the front door gets checked, logged, and routed, while anyone sneaking through a back hallway slips right past. Spring wraps managed beans in a proxy: a JDK dynamic proxy for interface-based proxying, or a **CGLIB subclass proxy** by default in Spring Boot. That design keeps runtime overhead low without changing bytecode, which is why `@Transactional`, `@Cacheable`, Resilience4j, metrics, tenant binding, and auditing all rely on it. The trade-off is clear: proxies cannot intercept self-invocation, `private` or `final` methods, or non-Spring objects—for those, you need AspectJ weaving. When chaining aspects, I enforce execution sequence explicitly with `@Order`, ensuring tenant binding always runs before audit logging."

```java
@Aspect @Component @Order(1)
class AuditAspect {
    @AfterReturning(pointcut = "@annotation(audited)", returning = "result")
    void audit(JoinPoint jp, Audited audited, Object result) {
        auditLog.record(audited.action(), TenantContext.current(), jp.getArgs(), result);
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Caller["Controller"] -->|"Calls Proxy"| Proxy["TransactionInterceptor (Begin/Commit)"]
    Proxy --> Target["Service Target Bean"]
    Target -->|"this.inner() BYPASSES Proxy"| Pitfall["REQUIRES_NEW Ignored"]
    Fix["Extract Helper Bean"] --> Proxy
```

### M3. JPA/Hibernate: the N+1 problem and how you fix it?
🎤 (~1 min) "Imagine ordering a hundred grocery items online and watching a separate delivery driver arrive for each single apple. That is the **N+1 query problem**: load a hundred bookings, lazily touch `booking.getPassengers()` in a loop, and Hibernate quietly fires 1 plus 100 database round-trips. In my teams, we catch it early using SQL logging and Hibernate statistics inside tests that assert exact query counts. Depending on the screen, I pick one of three fixes: a **fetch join** or `@EntityGraph` for targeted object graphs, `hibernate.default_batch_fetch_size=50` for clean batched loading, or **DTO projections** for read views—usually my favorite because you fetch only the columns you actually need. Never flip relationships to `EAGER` globally; that simply spreads unnecessary joins everywhere."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Input Stream / Array"] -->|"Choose Optimal Strategy"| Algo["Track Invariant / Window / Heap / Visited Set"]
    Algo -->|"Maintain Optimal Bounds"| Res["Target Answer in O(n) or O(n log n)"]
```

### M4. Optimistic vs pessimistic locking in Spring Data? ✅
🎤 (~1.5 min) "Locking is how you choose between a **polite check-in counter and a locked vault**. **Optimistic locking** uses a `@Version` column so updates append `WHERE version = ?`—if someone else edited the row first, Hibernate throws `OptimisticLockException`, letting you retry or warn the user. That fits low-contention workflows like an admin editing a job definition. **Pessimistic locking** via `@Lock(PESSIMISTIC_WRITE)` emits `SELECT ... FOR UPDATE`, forcing concurrent callers to wait in line. In our scheduler, state transitions—pause, resume, stop, delete—demanded pessimistic locks so two operators or pods could never corrupt the same job. The critical lesson was to **lock briefly**: acquire, transition, commit. Combining tight lock scope with metadata caching dropped P99 latency from 680 ms to 210 ms, backed by `jakarta.persistence.lock.timeout` so stalled waits fail fast."

```java
public interface JobRepository extends JpaRepository<Job, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "2000"))
    @Query("select j from Job j where j.id = :id")
    Job findByIdForUpdate(@Param("id") Long id);
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Opt["Optimistic Locking
(version column + Retry on Conflict)"] -->|"Low Contention / High Read"| Commit["Commit If version Unchanged"]
    Pess["Pessimistic Locking
(SELECT FOR UPDATE / SKIP LOCKED)"] -->|"High Contention / Seat or Inventory"| Serial["Serialize Row Access in DB"]
```

### M5. Caching with Spring: `@Cacheable`, L1/L2, invalidation? ✅
🎤 (~1.5 min) "Think of two-tier caching like keeping your most-used tools in your pocket while the warehouse sits down the hall. **L1 is in-process Caffeine** inside each pod, serving reads in microseconds; **L2 is shared Redis** across the cluster. In our scheduler, caching job definitions and cron metadata with roughly a 10-minute TTL eliminated about 80% of repetitive database reads. When an admin edits a job, we evict Redis and broadcast via **Redis pub/sub** so every pod drops its stale L1 entry immediately. To stop cache stampedes, I combine Caffeine's `refreshAfterWrite`, single-flight loading, and jittered TTLs. My architectural rule is strict: put the tenant in every key, enforce size limits, watch hit ratios, and never cache data that cannot tolerate staleness—a booking hold on seat availability must always verify the source of truth."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    UI["React Component"] -->|"Batch / GraphQL / Aggregated BFF"| Net["Deduplicated Network Call (-80% Requests)"]
    Net --> Cache["TanStack Query Server Cache (TTL + Tag Invalidate)"]
    Local["Zustand Minimal UI Store"] --> UI
```

### M6. How do you test Spring Boot apps (slices, Testcontainers, contracts)?
🎤 (~1.5 min) "Testing without a **layered pyramid** is like crash-testing every car exclusively in a hurricane—slow, noisy, and blind to root causes. At the base, plain JUnit 5 and Mockito verify domain logic with zero Spring context. Above that, slice tests—`@WebMvcTest`, `@DataJpaTest`, and `@JsonTest`—validate wiring and serialization quickly. For full integration, I pair `@SpringBootTest` with **Testcontainers running real Postgres, Kafka, and Redis**—never H2, because SQL dialects and row-locking semantics diverge, and real locking bugs only appear on real Postgres. At service boundaries, we run **contract and OpenAPI validation** (the getConsenso philosophy) via Spring Cloud Contract or Pact, enforce layer rules with ArchUnit, and gate CI coverage with JaCoCo. To keep builds fast, avoid `@MockBean` sprawl so Spring reuses contexts, and share Testcontainers singletons across suites."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["App Services"] -->|"Cache Miss"| Redis["ElastiCache Redis / Valkey"]
    App -->|"Writes"| Primary[("Aurora Primary (Multi-AZ)")]
    App -->|"Heavy Reads"| Replica[("Aurora Read Replicas")]
    Primary -->|"Async Storage Log Shipping"| Replica
```

### M7. Spring MVC vs WebFlux, now that virtual threads exist?
🎤 (~1.5 min) "Choosing between WebFlux and MVC today is like picking between a **custom Formula One gearbox and a modern automatic** that hits almost the same lap times. WebFlux is non-blocking and reactive, handling massive concurrency on a handful of threads with built-in backpressure. That shines for streaming like SSE, proxies, and gateways—Spring Cloud Gateway itself is reactive. Yet the architectural cost is steep: reactive debugging is harder, and you need end-to-end reactive drivers like R2DBC and reactive Kafka because a single blocking call stalls the event loop. With **virtual threads on Spring MVC**, you get comparable I/O scalability while keeping straightforward imperative code and the mature JDBC ecosystem. Today, **MVC plus virtual threads is my default**, reserving WebFlux for gateways, streaming endpoints, or deeply reactive teams."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    VT["100,000 Virtual Threads (Heap Frames)"] -->|"M:N ForkJoinPool"| CT["8 Carrier OS Threads"]
    CT -->|"I/O Socket Wait: Unmount in ~100ns"| VT
    Pin["Trap: synchronized + I/O Pins Carrier"] --> Fix["Use ReentrantLock Instead"]
```

### M8. `RestTemplate` vs `WebClient` vs `RestClient` vs OpenFeign vs HTTP interfaces?
🎤 (~1 min) "Picking an HTTP client in Spring is like choosing the right wrench—pick the wrong one and you fight the framework on every call. `RestTemplate` is now in maintenance mode, so new services shouldn't start there. For synchronous services on virtual threads, Spring 6.1's **`RestClient`** gives a clean, fluent API, while **`WebClient`** handles reactive, non-blocking flows. If you prefer declarative clients without third-party dependencies, Spring's built-in **`@HttpExchange` HTTP interfaces** replace much of what OpenFeign traditionally did across Spring Cloud estates. Regardless of client choice, my architectural checklist never changes: enforce explicit connect and read **timeouts**, pool connections, wrap calls in Resilience4j, and propagate trace and auth headers on every hop."

```java
@HttpExchange("/v1/jobs")
interface JobClient {
    @PostExchange("/{id}/trigger") TriggerResult trigger(@PathVariable String id, @RequestHeader("Idempotency-Key") String key);
}
@Bean JobClient jobClient(RestClient.Builder b) {
    var rc = b.baseUrl("http://billing").requestFactory(ClientHttpRequestFactories.get(
            ClientHttpRequestFactorySettings.DEFAULTS.withConnectTimeout(Duration.ofSeconds(1))
                                                    .withReadTimeout(Duration.ofSeconds(3)))).build();
    return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(rc)).build().createClient(JobClient.class);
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

### M9. How do you make Spring Boot startup and memory lean?
🎤 (~1 min) "Making Spring Boot lean is like **packing a carry-on instead of checking three trunks**—every unused starter adds weight you pay for on every pod. I start simple: strip unused starters and auto-configurations, apply lazy initialization selectively, and tune `MaxRAMPercentage` alongside thread pool sizes. From there, we match the runtime optimization to the workload. **AppCDS** (Class Data Sharing) or **CRaC** checkpoint-restore trims JVM startup with minimal friction. When cold start and footprint truly dominate, **Spring AOT plus GraalVM native image** boots in tens of milliseconds with dramatically lower RAM, trading away fast builds and reflection-free simplicity. That trade-off paid off directly on the AI governance sidecar I designed, where multiplying per-pod memory across the fleet made native image the clear winner."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### M10. How do you schedule work in Spring: `@Scheduled` vs Quartz vs a workflow engine? ✅
🎤 (~1.5 min) "Scheduling across a cluster without coordination is like **five people setting the same morning alarm**—everyone wakes up and sends the same email twice. `@Scheduled` is purely in-process; across multiple pods it fires duplicates unless you bolt on ShedLock or leader election, and it lacks persistence or misfire recovery. For our centralized scheduler, I chose **Quartz in clustered JDBC mode** because it persists triggers, uses database row locks (`QRTZ_LOCKS`) so exactly one node fires each trigger, and natively handles calendars and misfires—letting us layer fire-and-forget, recurring, and chained jobs cleanly on top. **Workflow engines** like Temporal, Camunda, or Step Functions solve a different problem: long-running, stateful orchestrations with timers, retries, and human approvals. Meanwhile, **Spring Batch** owns restartable bulk chunks—and Quartz often pulls the trigger to start it."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Client["API Trigger"] -->|"Start Workflow"| TS["Temporal Server (Event History)"]
    TS -->|"Poll Task Queue"| WK["Workflow Worker (Deterministic Replay)"]
    WK -->|"Dispatch Activity + Retries"| ACT["Activity Worker (Payment / API / LLM)"]
    ACT -->|"Crash Recovery: Replay History"| WK
```

### M11. Spring Batch: when do you use it?
🎤 (~1 min) "If you try to load a million-row migration into memory at once, you don't have a job—you have an outage. **Spring Batch** solves this like an assembly line moving pallets instead of single boxes: a reader, processor, and writer operate in **checkpointed chunks**, committing one transaction per chunk. A `JobRepository` persists exact progress alongside skip and retry policies, so if a job crashes at 80%, it restarts right from the last committed chunk rather than starting over. Partitioning or remote chunking lets you scale horizontally across workers. I reach for it on nightly reconciliations, data migrations, or re-embedding a document corpus for RAG—whereas continuous real-time streams belong on Kafka."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

### M12. How do you implement idempotent REST endpoints in Spring?
🎤 (~1 min) "Think of **idempotency like a signed check number**—if the bank sees the same check twice, it doesn't charge your account a second time. In Spring, clients send an `Idempotency-Key` header on POST requests, and a filter or aspect **atomically claims** that key using a database unique constraint or Redis `SET NX` alongside a request hash, status, and response with a TTL. If a timed-out client retries with the same key and matching payload, we simply **replay the stored response**. If the key matches but the body differs, we reject it with HTTP 422. The small storage overhead is well worth it for payments and job triggers where network retries are guaranteed."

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

---

## Spring Cloud

### SC1. What does Spring Cloud give you, and what do you still need it for on Kubernetes?
🎤 (~1.5 min) "Spring Cloud provides the distributed-systems plumbing: **Gateway**, **Config**, service discovery (**Eureka**, Consul or Kubernetes), **Circuit Breaker** (an abstraction over Resilience4j), **OpenFeign**, **Stream** (a binder abstraction over Kafka and RabbitMQ), **Bus**, and **Contract**. On Kubernetes or OpenShift, some of it overlaps with the platform. Service discovery comes from **Kubernetes DNS and Services**, config from **ConfigMaps and Secrets** (via Spring Cloud Kubernetes, or plain env vars), and traffic management, mTLS and retries can come from a **service mesh**. So on OpenShift I typically keep Spring Cloud Gateway (when we need Java-level routing logic), Circuit Breaker/Resilience4j, Stream or Spring Kafka, and Contract, and drop Eureka and Config Server. I document that split in an ADR so teams don't do retries in both the mesh *and* the app, which multiplies retries."

### SC2. Spring Cloud Gateway: what do you use it for?
🎤 (~1 min) "It's a reactive API gateway with routes, predicates and filters. I use it for **JWT validation** at the edge, routing and versioning, **rate limiting** (Redis-backed `RequestRateLimiter`), request and response header manipulation, circuit breaker filters with fallbacks, and a **BFF**-style aggregation layer. On AWS, if we just need authentication, throttling and keys, a managed gateway (API Gateway) may be enough. I use SCG when routing logic is complex or needs custom Java filters."

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: booking
          uri: lb://booking-service
          predicates: [ Path=/api/v1/bookings/** ]
          filters:
            - name: RequestRateLimiter
              args: { redis-rate-limiter.replenishRate: 50, redis-rate-limiter.burstCapacity: 100, key-resolver: "#{@userKeyResolver}" }
            - name: CircuitBreaker
              args: { name: booking, fallbackUri: forward:/fallback/booking }
```

### SC3. Config Server vs Kubernetes ConfigMaps vs AWS AppConfig/Parameter Store?
🎤 (~1 min) "**Config Server** is Git-backed with versioning and refresh via Bus. Good for VM estates or many environments. **ConfigMaps/Secrets** are native to Kubernetes and GitOps-friendly via ArgoCD, but changes typically need a rolling restart unless you watch them. **AWS AppConfig / Parameter Store / Secrets Manager** are managed, with validation, gradual rollout and automatic rollback for feature flags. My rule: static config in ConfigMaps via GitOps, **secrets** in Vault or Secrets Manager (never ConfigMaps in plain text), and **runtime flags** in a flag service."

### SC4. Service discovery: Eureka vs Kubernetes DNS?
🎤 (~45 s) "Eureka is client-side discovery with a registry and client-side load balancing. Useful outside Kubernetes. On Kubernetes, Services give a stable DNS name with kube-proxy or mesh load balancing, so Eureka is redundant there. I avoid running both."

### SC5. Spring Cloud Circuit Breaker / Resilience4j configuration you'd defend? ✅
🎤 (~1.5 min) "Per dependency, not global. A **count-based sliding window** of around 50 calls with a minimum number of calls before it evaluates, so low traffic doesn't trip it. **Failure-rate threshold** around 50% and, importantly, a **slow-call threshold**: calls over X seconds count as failures, because slowness is what cascades. **Wait duration in open state** around 20–30 seconds, then half-open with a few permitted calls. Combine it with a **TimeLimiter** (the breaker needs calls to end), **bulkhead** per dependency, and **retry only for idempotent operations, with jitter**, ordered so retry sits inside the circuit breaker, otherwise retries hammer a failing service. Plus a fallback that degrades usefully, as in the scheduler's switch to the Kafka channel. Expose breaker states as metrics and alert on 'open'."

```yaml
resilience4j:
  circuitbreaker:
    instances:
      billing:
        sliding-window-type: COUNT_BASED
        sliding-window-size: 50
        minimum-number-of-calls: 20
        failure-rate-threshold: 50
        slow-call-duration-threshold: 2s
        slow-call-rate-threshold: 60
        wait-duration-in-open-state: 20s
        permitted-number-of-calls-in-half-open-state: 5
  timelimiter:
    instances: { billing: { timeout-duration: 3s } }
  bulkhead:
    instances: { billing: { max-concurrent-calls: 40, max-wait-duration: 20ms } }
```

### SC6. Spring Cloud Stream vs Spring Kafka directly?
🎤 (~1 min) "**Stream** abstracts the broker behind functional `Supplier`/`Function`/`Consumer` beans and binders. It's portable between Kafka and RabbitMQ and quick to start. **Spring Kafka** gives full control over transactions, error handlers, DLT, seeking and batch listeners. For platform-critical flows like the Saga and outbox relays I use **Spring Kafka** for explicit control. For simple event consumers, Stream's brevity is fine."

### SC7. Distributed tracing in Spring Boot 3?
🎤 (~45 s) "Spring Cloud Sleuth is replaced by **Micrometer Tracing** with an OpenTelemetry or Brave bridge. Trace context propagates through RestClient, WebClient, Kafka and @Async (with context propagation), and log lines get `traceId`/`spanId` via MDC. Export via OTLP to Jaeger, Tempo or X-Ray. The Observation API gives you a metric and a span from one instrumentation point."

### SC8. Spring Cloud Contract / consumer-driven contracts: when?
🎤 (~1 min) "When many consumers depend on a provider and you want to catch breaking changes **before deployment**. Consumers define expectations, the provider build verifies them, and stubs are published for consumer tests. It complements OpenAPI-based governance (my getConsenso work): OpenAPI defines the agreed shape, and contracts verify the behaviour that real consumers use."

---

## Advanced

### A1. Build a custom Spring Boot starter as a platform component (e.g., tenant + audit + observability)
🎤 (~1.5 min) "An architecture mandate in a wiki is just wishful thinking; **a custom starter turns standards into the path of least resistance**. By shipping an internal `platform-starter`, twenty teams inherit production guardrails simply by adding one dependency. Out of the box, auto-configuration registers a servlet filter that extracts tenant and correlation IDs from the JWT into MDC and context, an **audit aspect** emitting structured events, unified `ProblemDetail` error responses, Micrometer common tags, Resilience4j defaults, and shared Jackson settings. The secret to adoption without resentment is escape hatches: every bean is guarded with `@ConditionalOnProperty` and `@ConditionalOnMissingBean` so teams can override cleanly when needed. Treat the starter like an internal product—versioned, tested, with a clear changelog—and standards scale effortlessly without policing."

```java
@AutoConfiguration
@ConditionalOnWebApplication
@EnableConfigurationProperties(PlatformProperties.class)
public class PlatformAutoConfiguration {

    @Bean @ConditionalOnMissingBean
    FilterRegistrationBean<TenantContextFilter> tenantFilter(PlatformProperties p) {
        var reg = new FilterRegistrationBean<>(new TenantContextFilter(p.tenantClaim()));
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return reg;
    }

    @Bean @ConditionalOnProperty(prefix = "platform.audit", name = "enabled", matchIfMissing = true)
    AuditAspect auditAspect(AuditPublisher publisher) { return new AuditAspect(publisher); }

    @Bean MeterRegistryCustomizer<MeterRegistry> commonTags(PlatformProperties p) {
        return r -> r.config().commonTags("service", p.serviceName(), "team", p.team());
    }
}
// register in META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### A2. Multi-tenancy in Spring/Hibernate: strategies and choice ✅
🎤 (~1.5 min) "Multi-tenancy is the classic trade-off between **apartment buildings and private estates**. Database-per-tenant gives airtight isolation and simple per-tenant backup and restore, but explodes in cost and operational drag at hundreds of tenants. Schema-per-tenant—using Hibernate's `MultiTenantConnectionProvider` and `CurrentTenantIdentifierResolver`—sits in the middle, though schema migrations multiply. A shared schema with `tenant_id` scales cheaply to thousands of tenants, provided you never trust application `WHERE` clauses alone; I enforce isolation inside the database using **PostgreSQL row-level security** (`SET LOCAL app.tenant_id`) alongside Hibernate 6's `@TenantId`. In practice, I design a **tiered model**: shared schema with RLS for standard tenants, and dedicated schemas or databases for regulated or massive accounts. Every layer—cache keys, logs, metrics, and audits like getConsenso's `tenant_id` and `api_key_id` trail—carries tenant context, verified by automated cross-tenant leak tests in CI."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Req["Request + JWT (tenant_id=t_123)"] --> GW["Gateway Sets Signed X-Tenant-Id"]
    GW --> App["Service Interceptor
SET LOCAL app.tenant_id = 't_123'"]
    App --> Pool["HikariCP Connection (Reset on Return)"]
    Pool --> DB[("PostgreSQL RLS Policy
USING tenant_id = current_setting('app.tenant_id')")]
    DB -->|"Zero Cross-Tenant Leak"| Res["Isolated Tenant Rows"]
```

### A3. Zero-downtime deployments and DB schema changes with Spring Boot
🎤 (~1.5 min) "Zero-downtime deployment is like **changing a jet engine mid-flight**—old and new versions must fly side by side before you unbolt the old part. On the Spring Boot side, we configure `server.shutdown=graceful`, add a Kubernetes `preStop` sleep so load balancers drain traffic first, keep readiness probes failing until warm, and roll out via rolling, blue-green, or canary releases. The harder part is the database, where I enforce **expand–contract** with Flyway or Liquibase. First, expand by adding nullable, backward-compatible columns. Next, deploy code that dual-writes both columns while reading the old one, and backfill existing rows using throttled batch jobs—never inside the migration transaction. Finally, flip reads to the new column, stop writing the old, and contract by dropping it in a separate release."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    DNS["GeoDNS / Anycast IP"] --> L4["L4 NLB (TCP Pass-Through, Ultra-Low Latency)"]
    L4 --> L7["L7 ALB / Envoy (TLS Terminate, Path Route, WAF, Sticky)"]
    L7 -->|"Health Probe /healthz"| Back["Healthy App Instances"]
```

### A4. Event publishing inside Spring transactions: the dual-write problem
🎤 (~1.5 min) "Writing to a database and immediately calling `kafkaTemplate.send()` is like mailing a contract before the ink dries—if your pod crashes between the two steps, the database and Kafka fall permanently out of sync. `@TransactionalEventListener(phase = AFTER_COMMIT)` improves timing, yet a crash right after commit still drops the event, and syncing Kafka with DB transactions isn't truly atomic across two resources. That's why my default for critical flows—like booking events and scheduler job events—is the **transactional outbox**. We insert the domain state and the event into an `outbox` table inside the **exact same database transaction**. A relay—either Debezium CDC or a lightweight poller—then publishes reliably to Kafka. The trade-off is at-least-once delivery, so every downstream consumer must be idempotent."

```java
@Transactional
public void confirm(Booking b) {
    b.confirm();
    bookings.save(b);
    outbox.save(new OutboxEvent(UUID.randomUUID(), "booking", b.id(), "BookingConfirmed", json(b), Instant.now()));
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["Microservice"] -->|"Single ACID TX:
INSERT entity + INSERT outbox"| PG[("PostgreSQL WAL")]
    PG -->|"Replication Slot"| Deb["Debezium CDC Connector"]
    Deb -->|"At-Least-Once Publish"| Kafka["Apache Kafka Topic"]
    Kafka --> Cons["Idempotent Consumer (processed_events PK)"]
```

### A5. Diagnosing a Spring Boot service slow under load ✅
🎤 (~1.5 min) "When a Spring Boot service crawls under load, guessing in the dark wastes hours—I walk a **metrics-first triage checklist**. First, check Hikari: if `hikaricp.connections.pending` climbs above zero, threads are starving for database connections, either from an undersized pool, long transactions holding connections over remote calls, or `spring.jpa.open-in-view` still enabled by default—which I always turn off. Next, I look at `http.server.requests` percentiles and thread dumps for saturated Tomcat threads stuck on downstream calls missing timeouts, N+1 query storms, bloated entity serialization, synchronous debug logging, or `jvm.gc.pause` spikes. After reading SQL execution plans and pinpointing the bottleneck, I apply the fix and **re-run the exact JMeter load profile** to prove latency and throughput actually recovered."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["40 EKS Pods (HikariCP Max=10)"] -->|"400 App Conns"| Proxy["AWS RDS Proxy / PgBouncer
(Transaction Multiplexing)"]
    Proxy -->|"40-80 Persistent DB Conns
(2*Cores + Spindles)"| RDS[("Aurora PostgreSQL Primary")]
    App -->|"Hold TX ONLY During SQL"| Note["Never Wrap HTTP Calls Inside @Transactional"]
```

### A6. Spring decisions you made that could be better?
🎤 (~1 min) "Good architecture is mostly **scar tissue turned into defaults**. Early on, leaving `open-in-view` at its default caused connection starvation under load, so our platform starter now disables it globally. Leaving Feign on default timeouts once hung an entire thread pool, making explicit connect and read timeouts mandatory in every service template. On another system, enabling retries in both the Feign client and the service mesh multiplied outage traffic into a self-inflicted storm—so we codified **one retry owner per hop** in an ADR. Finally, running H2 in tests hid a Postgres row-locking bug until staging exposed it; we banned H2 and standardized on **Testcontainers** so test behavior matches production."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["App Services"] -->|"Cache Miss"| Redis["ElastiCache Redis / Valkey"]
    App -->|"Writes"| Primary[("Aurora Primary (Multi-AZ)")]
    App -->|"Heavy Reads"| Replica[("Aurora Read Replicas")]
    Primary -->|"Async Storage Log Shipping"| Replica
```


### A7. How would you structure a Spring Boot microservice codebase (hexagonal)?
🎤 (~1 min) "If your business rules import JPA annotations and HTTP headers, changing a database or transport becomes open-heart surgery. That's why I structure core microservices using **hexagonal ports and adapters**. At the center, the `domain` package holds entities, value objects, and domain services with zero Spring dependencies. Surrounding it, `application` defines use cases—owning transaction boundaries—alongside port interfaces. On the outside, `adapters/in` wires REST controllers and Kafka listeners, while `adapters/out` implements JPA repositories, REST clients, and Kafka publishers. **Every dependency points strictly inward**, enforced automatically in CI with ArchUnit. The payoff is immediate: domain logic unit-tests in milliseconds without Spring, channels swap cleanly—like REST versus Kafka in our scheduler—and legacy integrations stay safely isolated behind ports."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```
