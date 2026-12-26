# 🎯 30 Scenario-Based Senior Java Backend & Distributed Systems Deep-Dives

> **Master Guide for Senior / Lead / Principal Java Backend Interviews**  
> Each scenario is broken down into:  
> 1. 🎙️ **2-Minute High-Impact Verbal Script**: Conversational pitch for interviewers and AI avatars.  
> 2. 🧠 **Core Engineering Basics & Internals**: JMM, JVM bytecode, OS kernel, database engines, network protocols.  
> 3. 💥 **Real-World Failure Modes & Cascading Implications**: What breaks, why it breaks, and trade-offs.  
> 4. 💻 **Production-Grade Working Code & Architecture**: Runnable Java, Spring Boot, SQL, Kafka, and AWS configurations.

---

## 📑 Table of Contents

- [Part 1: Java & Concurrency (Scenarios 1–5)](#-part-1-java--concurrency)
  - [01. Multiple threads access a HashMap. What can go wrong?](#01-multiple-threads-access-a-hashmap-what-can-go-wrong)
  - [02. A race condition causes duplicate payments. How would you solve it?](#02-a-race-condition-causes-duplicate-payments-how-would-you-solve-it)
  - [03. Thousands of threads are created and CPU usage spikes. What would you do?](#03-thousands-of-threads-are-created-and-cpu-usage-spikes-what-would-you-do)
  - [04. A REST API takes 30 seconds because of 3 downstream calls. How would you optimize it?](#04-a-rest-api-takes-30-seconds-because-of-3-downstream-calls-how-would-you-optimize-it)
  - [05. Multiple threads update the same record. How would you maintain consistency?](#05-multiple-threads-update-the-same-record-how-would-you-maintain-consistency)
- [Part 2: Spring Boot & JPA/Hibernate (Scenarios 6–10)](#-part-2-spring-boot--jpahibernate)
  - [06. Startup time increases from 15 seconds to 2 minutes. How would you investigate?](#06-startup-time-increases-from-15-seconds-to-2-minutes-how-would-you-investigate)
  - [07. Circular dependency appears after deployment. How would you resolve it?](#07-circular-dependency-appears-after-deployment-how-would-you-resolve-it)
  - [08. API works locally but fails in production with LazyInitializationException.](#08-api-works-locally-but-fails-in-production-with-lazyinitializationexception)
  - [09. Transaction partially updates data even though rollback was expected. Why?](#09-transaction-partially-updates-data-even-though-rollback-was-expected-why)
  - [10. Application suddenly throws OutOfMemoryError. How would you debug it?](#10-application-suddenly-throws-outofmemoryerror-how-would-you-debug-it)
- [Part 3: Microservices & Distributed Architecture (Scenarios 11–15)](#-part-3-microservices--distributed-architecture)
  - [11. Service A → B → C, and C is down. How do you prevent cascading failure?](#11-service-a--b--c-and-c-is-down-how-do-you-prevent-cascading-failure)
  - [12. Same payment gets processed twice. How do you prevent duplicate processing?](#12-same-payment-gets-processed-twice-how-do-you-prevent-duplicate-processing)
  - [13. One microservice becomes slow and affects the entire system. What patterns would you use?](#13-one-microservice-becomes-slow-and-affects-the-entire-system-what-patterns-would-you-use)
  - [14. How would you trace a request across 15 microservices?](#14-how-would-you-trace-a-request-across-15-microservices)
  - [15. REST, Kafka or gRPC — which would you choose and why?](#15-rest-kafka-or-grpc--which-would-you-choose-and-why)
- [Part 4: Apache Kafka & Event-Driven Systems (Scenarios 16–20)](#-part-4-apache-kafka--event-driven-systems)
  - [16. Kafka consumer processes the same message twice. How would you handle it?](#16-kafka-consumer-processes-the-same-message-twice-how-would-you-handle-it)
  - [17. One partition has much higher traffic than others. How would you fix it?](#17-one-partition-has-much-higher-traffic-than-others-how-would-you-fix-it)
  - [18/19. A message fails repeatedly during processing. What should happen next?](#1819-a-message-fails-repeatedly-during-processing-what-should-happen-next)
  - [20. How would you guarantee message ordering for a customer?](#20-how-would-you-guarantee-message-ordering-for-a-customer)
- [Part 5: Database Engineering & SQL Optimization (Scenarios 21–25)](#-part-5-database-engineering--sql-optimization)
  - [21. A query that took 50 ms now takes 10 seconds. How would you troubleshoot it?](#21-a-query-that-took-50-ms-now-takes-10-seconds-how-would-you-troubleshoot-it)
  - [22. Database CPU reaches 100% during peak hours. What steps would you take?](#22-database-cpu-reaches-100-during-peak-hours-what-steps-would-you-take)
  - [23. Two transactions update the same row simultaneously. How would you handle concurrency?](#23-two-transactions-update-the-same-row-simultaneously-how-would-you-handle-concurrency)
  - [24. A table has hundreds of millions of records. How would you improve performance?](#24-a-table-has-hundreds-of-millions-of-records-how-would-you-improve-performance)
  - [25. Optimistic or pessimistic locking for an inventory system — which one and why?](#25-optimistic-or-pessimistic-locking-for-an-inventory-system--which-one-and-why)
- [Part 6: System Design, AWS & Production Reliability (Scenarios 26–30)](#-part-6-system-design-aws--production-reliability)
  - [26. API receives 100,000 requests/minute. How would you scale it?](#26-api-receives-100000-requestsminute-how-would-you-scale-it)
  - [27. Users are abusing your API. How would you implement rate limiting?](#27-users-are-abusing-your-api-how-would-you-implement-rate-limiting)
  - [28. Redis crashes unexpectedly. How should your application behave?](#28-redis-crashes-unexpectedly-how-should-your-application-behave)
  - [29. EC2 needs secure access to S3. How would you configure it without storing credentials?](#29-ec2-needs-secure-access-to-s3-how-would-you-configure-it-without-storing-credentials)
  - [30. A deployment causes increased latency. How would you find the root cause and roll back safely?](#30-a-deployment-causes-increased-latency-how-would-you-find-the-root-cause-and-roll-back-safely)

---

# ☕ Part 1: Java & Concurrency

---

### 01. Multiple threads access a HashMap. What can go wrong?

#### 🎙️ 2-Minute Verbal Script
> "Standard `java.util.HashMap` is fundamentally not thread-safe. When multiple threads perform concurrent write operations or concurrent read/writes without external synchronization, three major catastrophic failure modes occur:
> 1. **Data Loss and Silent Corruption**: Concurrent `put()` operations computing the same bucket index will overwrite the internal node reference, causing one entry to disappear silently without throwing any exception.
> 2. **Broken Internal State (`size` drift and null returns)**: The internal `size` counter is non-atomic (`size++`). Simultaneous increments lead to lost updates, corrupting threshold calculations. Reads (`get()`) during table resizing can traverse partially linked buckets and return `null` even when the key exists.
> 3. **Infinite Loops & 100% CPU (Java 7 Legacy & Treeify Race in Java 8+)**: In Java 7, concurrent rehashing used head-insertion which created circular linked lists (`Node.next = Node`), causing infinite loops during `get()`. In Java 8+, while tail-insertion fixed the circular linked list bug, concurrent restructuring during Red-Black Tree treeification (`treeifyBin`) can corrupt the tree structure (`TreeNode` parent/left/right pointers), throwing `ClassCastException` or spinning indefinitely.
> 
> In production, never synchronize around a raw `HashMap`. Use `ConcurrentHashMap`, which leverages lock-free CAS on empty bucket heads and fine-grained `synchronized` locks per bucket head, providing $O(1)$ lock striping without locking the entire map."

#### 🧠 Core Engineering Basics & Internals
- **Memory Visibility**: `HashMap` fields (`table`, `size`, `modCount`) are NOT marked `volatile`. Modifications in CPU L1/L2 cache on Core 0 are not guaranteed to be visible to Core 1 under the Java Memory Model (JMM) without a happens-before edge.
- **Resize Race Condition**: When `size > threshold` (`capacity * 0.75`), `resize()` allocates a new table and transfers nodes. Concurrent callers create duplicate tables or overwrite bucket pointers midway.

#### 💻 Production-Grade Solution
```java
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public class ThreadSafeCacheService {
    // ConcurrentHashMap uses CAS for new buckets and synchronized on bucket head for updates
    private final Map<String, Long> userRequestCounts = new ConcurrentHashMap<>();

    // ATOMIC compound operation: never do containsKey + put
    public void incrementRequest(String userId) {
        userRequestCounts.compute(userId, (key, currentVal) -> (currentVal == null) ? 1L : currentVal + 1L);
    }

    public long getCount(String userId) {
        return userRequestCounts.getOrDefault(userId, 0L);
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    T1["Thread 1 put()"] --> HM["HashMap (not thread-safe)"]
    T2["Thread 2 resize()"] --> HM
    HM --> Bug["Lost updates, infinite loop (Java 7), corrupted view"]
    Fix["ConcurrentHashMap / external lock / immutable snapshot"] --> OK["Safe"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's concurrent mutation corruption—sharing an unsynchronized `HashMap` across threads leads to lost updates, stale reads, and structural bucket corruption."
2. **How does it work internally?** "`HashMap` fields (`table`, `size`, `modCount`) aren't `volatile` and `put()`/`resize()` aren't atomic, so concurrent writes overwrite bucket heads, lose `size++` increments, or corrupt Java 8 `TreeNode` pointers during `treeifyBin()`."
3. **How have you used it?** "In our rate-counter and feature-flag caches we always use `ConcurrentHashMap` with atomic `compute()` or `computeIfAbsent()`, never `containsKey()` followed by `put()`."
4. **What problems did you encounter?** "We once caught a thread-safety bug where a `HashMap` cache returned `null` for existing keys during a concurrent `resize()` under peak traffic."
5. **What alternatives did you consider?** "We looked at `Collections.synchronizedMap(new HashMap<>())` and `ReadWriteLock`."
6. **Why did you choose your solution?** "`synchronizedMap` locks the entire map on every read and write, whereas `ConcurrentHashMap` gives lock-free CAS on empty buckets and per-bin `synchronized` locking for near-linear read/write scaling."

---

### 02. A race condition causes duplicate payments. How would you solve it?

#### 🎙️ 2-Minute Verbal Script
> "Duplicate payments occur due to a classic **Check-Then-Act (TOCTOU - Time of Check to Time of Use)** race condition: two concurrent HTTP requests arrive simultaneously (e.g., user double-clicks, network retry), both query `SELECT status FROM payment WHERE order_id = ?`, both see `PENDING`, and both trigger the payment gateway charge.
> 
> To solve this at senior engineering standards, we implement a **Defense-in-Depth Idempotency Architecture** spanning 3 tiers:
> 1. **Client/Gateway Tier (Idempotency Key)**: The client generates a unique UUID `Idempotency-Key` passed in the HTTP header. An API Gateway or filter checks a distributed Redis cache using an atomic `SETNX` (Set if Not Exists) with a 60-second TTL.
> 2. **Database Tier (Unique Constraint & State Machine)**: The database `payments` table has a `UNIQUE (idempotency_key)` or `UNIQUE (order_id)` constraint. The record starts in `PROCESSING` state. The second insert fails immediately with `DataIntegrityViolationException`.
> 3. **Payment Gateway Tier**: When calling Stripe/PayPal/Adyen, we forward the same idempotency key to the external gateway so the downstream processor also deduplicates the charge."

#### 🧠 Core Engineering Basics & Internals
```
[Client Request 1 & 2] 
       │ (Headers: Idempotency-Key: pay_abc123)
       ▼
[Redis SETNX pay_abc123 "IN_PROGRESS" EX 60]
 ├── Request 1: OK (Acquires Lock) ──► Insert DB PENDING ──► Call Stripe ──► DB SUCCESS
 └── Request 2: FAILS (Lock Held)  ──► Wait / Return HTTP 409 Conflict or Cached Result
```

#### 💻 Production-Grade Solution
```java
@Service
public class PaymentProcessingService {

    @Autowired private PaymentRepository paymentRepo;
    @Autowired private StringRedisTemplate redisTemplate;
    @Autowired private PaymentGatewayClient gatewayClient;

    @Transactional
    public PaymentResponse processPayment(String idempotencyKey, BigDecimal amount, String customerId) {
        // 1. Distributed Lock / In-Flight Deduplication via Redis
        Boolean acquired = redisTemplate.opsForValue()
            .setIfAbsent("lock:payment:" + idempotencyKey, "PROCESSING", Duration.ofSeconds(60));

        if (Boolean.FALSE.equals(acquired)) {
            // Check if already completed and return cached response
            return paymentRepo.findByIdempotencyKey(idempotencyKey)
                .map(p -> new PaymentResponse(p.getId(), p.getStatus(), "Existing transaction returned"))
                .orElseThrow(() -> new PaymentConflictException("Payment request currently in progress"));
        }

        try {
            // 2. DB Level Idempotency Record (Unique Index prevents concurrent inserts)
            PaymentEntity payment = new PaymentEntity(idempotencyKey, amount, customerId, PaymentStatus.PROCESSING);
            paymentRepo.saveAndFlush(payment);

            // 3. Call External Gateway with Idempotency Key
            GatewayResult result = gatewayClient.charge(idempotencyKey, amount, customerId);

            // 4. Update Status to COMPLETED
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setGatewayTxnId(result.transactionId());
            paymentRepo.save(payment);

            return new PaymentResponse(payment.getId(), PaymentStatus.SUCCESS, "Charged successfully");
        } catch (DataIntegrityViolationException ex) {
            throw new PaymentConflictException("Duplicate payment detected at DB boundary");
        } finally {
            redisTemplate.delete("lock:payment:" + idempotencyKey);
        }
    }
}
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant A as Request A
    participant DB
    participant B as Request B
    A->>DB: read balance / check processed?
    B->>DB: read balance / check processed?
    A->>DB: charge
    B->>DB: charge (duplicate)
    Note over A,B: Fix: idempotency key unique constraint + atomic update
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a Check-Then-Act (TOCTOU) race condition where two concurrent payment requests both read `PENDING` and double-charge the customer."
2. **How does it work internally?** "Without an atomic lock or unique constraint, two threads interleave between `SELECT` and `INSERT/UPDATE`; we stop that with Redis `SETNX` (`setIfAbsent` with TTL) at the edge, a `UNIQUE (idempotency_key)` constraint in the DB, and forwarding the same key to the payment gateway."
3. **How have you used it?** "In our payment service, the client sends a UUID `Idempotency-Key` header, we acquire a 60s Redis `setIfAbsent` lock, `saveAndFlush` the `PROCESSING` row under a unique index, and forward the key to Stripe."
4. **What problems did you encounter?** "Early on we only checked Redis `SETNX`, and when Redis evicted a key or a retry arrived after 60s, a second charge slipped through until we added the DB unique constraint."
5. **What alternatives did you consider?** "We considered distributed Redlock alone or pessimistic `SELECT ... FOR UPDATE` on the order row."
6. **Why did you choose your solution?** "Defense-in-depth across Redis (fast in-flight deduplication), DB unique constraint (hard ACID guarantee), and gateway idempotency ensures zero double charges even if any one layer resets."

---

### 03. Thousands of threads are created and CPU usage spikes. What would you do?

#### 🎙️ 2-Minute Verbal Script
> "When thousands of platform threads are spawned, CPU spikes are primarily caused by **thread contention, massive OS context switching overhead, and JVM Garbage Collection pressure**—not useful business execution.
> 
> Each OS thread on Linux allocates a ~1MB thread stack (`-Xss1m`). Spawning 5,000 threads consumes 5GB of non-heap native memory alone. The Linux kernel scheduler spends all CPU time swapping registers and cache lines (`L1/L2/L3` thrashing) rather than executing instructions.
> 
> **Troubleshooting & Remediation Plan**:
> 1. **Immediate Triage**: Run `top -H -p <pid>` to identify high-CPU threads. Run `jstack <pid>` or `jcmd <pid> Thread.print` to convert thread IDs (hex) and inspect thread names and stack traces (e.g., look for unbounded `new Thread()` or `Executors.newCachedThreadPool()`).
> 2. **Architectural Fix**: Replace unbounded thread pools with a strictly bounded `ThreadPoolExecutor` using an explicit `ArrayBlockingQueue` and a sensible `RejectedExecutionHandler` (`CallerRunsPolicy` or `AbortPolicy`).
> 3. **Modern Java 21 Migration**: If the workload is I/O-bound (REST/DB calls), switch to **Virtual Threads (Project Loom)** via `Executors.newVirtualThreadPerTaskExecutor()`. Virtual threads run on a small pool of carrier threads (equal to CPU cores) and yield execution via `Continuation.yield()` when blocking on socket I/O, eliminating OS context switching."

#### 🧠 Core Engineering Sizing Formula
$$\text{Max Threads} = \text{CPU Cores} \times \text{Target CPU Utilization} \times \left(1 + \frac{\text{Wait Time (I/O)}}{\text{Compute Time (CPU)}}\right)$$

#### 💻 Production-Grade Solution
```java
@Configuration
public class ConcurrencyConfig {

    // For CPU-bound or bounded legacy workloads
    @Bean(name = "boundedTaskExecutor")
    public Executor boundedTaskExecutor() {
        int cores = Runtime.getRuntime().availableProcessors();
        return new ThreadPoolExecutor(
            cores,                      // Core pool size
            cores * 2,                  // Max pool size
            60L, TimeUnit.SECONDS,      // Keep alive time
            new ArrayBlockingQueue<>(500), // STRICT BOUNDED QUEUE
            new CustomThreadFactory("app-worker-"),
            new ThreadPoolExecutor.CallerRunsPolicy() // Backpressure: calling thread executes task
        );
    }

    // Java 21+ Virtual Threads for high-concurrency I/O workloads
    @Bean(name = "virtualThreadExecutor")
    public ExecutorService virtualThreadExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Burst["Thread per task, unbounded"] --> Cpu["Thousands of threads: context switching, memory"]
    Fix["Bounded ThreadPoolExecutor + queue + rejection policy"] --> Calm["Stable CPU"]
    VT["Or virtual threads for blocking I/O"] -.-> Fix
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's platform thread explosion—spawning thousands of OS threads triggers kernel context-switch thrashing, native `-Xss` memory exhaustion, and GC pressure."
2. **How does it work internally?** "Each Linux thread reserves ~1MB of off-heap stack, so 5,000 threads burn 5GB outside the heap and force the scheduler to constantly flush CPU caches; bounded `ThreadPoolExecutor` caps concurrency, while Java 21 Virtual Threads park continuations in heap and unmount on blocking I/O."
3. **How have you used it?** "We ran `top -H -p <pid>` and `jcmd <pid> Thread.print` to track down an unbounded `newCachedThreadPool()`, replaced it with an `ArrayBlockingQueue(500)` + `CallerRunsPolicy` pool, and moved I/O-bound callers to `Executors.newVirtualThreadPerTaskExecutor()`."
4. **What problems did you encounter?** "We hit `OutOfMemoryError: unable to create new native thread` during a downstream retry storm before we bounded our executors."
5. **What alternatives did you consider?** "We considered raising container RAM and `ulimit -u`, or rewriting the service in reactive WebFlux."
6. **Why did you choose your solution?** "Bounded executors give immediate backpressure, and Virtual Threads let us keep clean, debuggable imperative code while scaling high-concurrency I/O."

---

### 04. A REST API takes 30 seconds because of 3 downstream calls. How would you optimize it?

#### 🎙️ 2-Minute Verbal Script
> "A 30-second response time with 3 downstream calls indicates **sequential blocking execution** (10s + 10s + 10s) with excessive socket timeouts and zero caching or circuit breaking.
> 
> To reduce latency from 30s to under 500ms:
> 1. **Parallel Async Execution**: Execute independent downstream calls concurrently using `CompletableFuture.allOf()` backed by a dedicated custom thread pool or Java 21 Virtual Threads. Total response time drops from the sum of latencies ($T_1 + T_2 + T_3$) to $\max(T_1, T_2, T_3)$.
> 2. **Strict Timeout Budgets**: Downstream clients (e.g., Spring `RestClient`, `WebClient`, or `HttpClient`) must enforce strict connect (1s) and read timeouts (2s).
> 3. **Resilience & Fallbacks**: Wrap downstream calls in Resilience4j Circuit Breakers. If a non-critical downstream service (e.g., user recommendations) times out, return a cached or degraded default response instead of failing the parent request.
> 4. **Caching**: Store static or slow-changing downstream data in Redis or an L1 Caffeine cache."

#### 💻 Production-Grade Solution
```java
@Service
public class AggregatorService {

    private final RestClient restClient;
    private final ExecutorService downstreamPool;

    public AggregatorService(RestClient.Builder builder) {
        this.restClient = builder
            .requestFactory(new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(1))
                .build()))
            .build();
        this.downstreamPool = Executors.newVirtualThreadPerTaskExecutor(); // Java 21+
    }

    public DashboardResponse aggregateDashboard(String userId) {
        CompletableFuture<UserProfile> profileFuture = CompletableFuture.supplyAsync(
            () -> fetchWithFallback("https://user-svc/users/" + userId, UserProfile.class, UserProfile.DEFAULT),
            downstreamPool
        );

        CompletableFuture<List<Order>> ordersFuture = CompletableFuture.supplyAsync(
            () -> fetchWithFallback("https://order-svc/orders/" + userId, List.class, Collections.emptyList()),
            downstreamPool
        );

        CompletableFuture<AccountBalance> balanceFuture = CompletableFuture.supplyAsync(
            () -> fetchWithFallback("https://bank-svc/balance/" + userId, AccountBalance.class, AccountBalance.ZERO),
            downstreamPool
        );

        // Wait with global deadline (e.g., max 3 seconds total)
        try {
            CompletableFuture.allOf(profileFuture, ordersFuture, balanceFuture)
                .get(3, TimeUnit.SECONDS);

            return new DashboardResponse(profileFuture.join(), ordersFuture.join(), balanceFuture.join());
        } catch (TimeoutException | InterruptedException | ExecutionException e) {
            // Partial degradation
            return new DashboardResponse(
                profileFuture.getNow(UserProfile.DEFAULT),
                ordersFuture.getNow(Collections.emptyList()),
                balanceFuture.getNow(AccountBalance.ZERO)
            );
        }
    }

    private <T> T fetchWithFallback(String uri, Class<T> clazz, T fallback) {
        try {
            return restClient.get().uri(uri).retrieve().body(clazz);
        } catch (Exception ex) {
            // Log warning & return fallback
            return fallback;
        }
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Seq["3 sequential calls: 10 s + 10 s + 10 s"] --> Par["Parallelize with CompletableFuture"]
    Par --> Cache["Cache stable responses"]
    Par --> TO["Timeouts + fallbacks"]
    Cache --> Fast["About 10 s -> under 1-2 s"]
    TO --> Fast
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's sequential blocking latency—making 3 independent 10-second downstream calls back-to-back adds up to 30 seconds instead of running in parallel."
2. **How does it work internally?** "`CompletableFuture.allOf()` on a dedicated pool or Virtual Threads dispatches all 3 HTTP calls concurrently so total latency becomes $\max(T_1, T_2, T_3)$, bounded by strict connect/read timeouts and a global `.get(3, SECONDS)` deadline."
3. **How have you used it?** "In our dashboard aggregator, we fanned out profile, order, and balance calls concurrently with `CompletableFuture.supplyAsync(..., virtualThreadPool)`, strict 1s/2s timeouts, and `getNow(DEFAULT)` fallbacks."
4. **What problems did you encounter?** "When we first used `supplyAsync` without a custom executor, blocking HTTP calls starved `ForkJoinPool.commonPool()` and slowed down unrelated endpoints."
5. **What alternatives did you consider?** "We considered moving to Spring WebFlux `Mono.zip()` or introducing a BFF GraphQL gateway."
6. **Why did you choose your solution?** "`CompletableFuture` on Virtual Threads with per-call fallbacks cut P99 latency from 30s to under 1.5s without rewriting our MVC stack."

---

### 05. Multiple threads update the same record. How would you maintain consistency?

#### 🎙️ 2-Minute Verbal Script
> "When multiple threads concurrently modify the same record, we face the **Lost Update** anomaly. There are three industry-standard strategies depending on write contention:
> 1. **Optimistic Locking (Low-to-Medium Contention)**: Add a `@Version` integer column to the JPA entity. When updating, JPA generates `UPDATE account SET balance = ?, version = version + 1 WHERE id = ? AND version = ?`. If another thread committed first, the update affects 0 rows, triggering `OptimisticLockException`. We catch this and retry with exponential backoff.
> 2. **Pessimistic Locking (High Contention & Financial Records)**: Use `SELECT ... FOR UPDATE` via `@Lock(LockModeType.PESSIMISTIC_WRITE)`. The database acquires an exclusive row lock at the engine level, serializing concurrent transactions.
> 3. **Atomic DB Expression (High-Throughput Simple Arithmetic)**: Avoid in-memory read-modify-write entirely. Issue atomic SQL: `UPDATE account SET balance = balance + :amount WHERE id = :id AND (balance + :amount) >= 0`."

#### 💻 Production-Grade Solution
```java
// Option 1: Optimistic Locking with JPA
@Entity
public class AccountEntity {
    @Id private Long id;
    private BigDecimal balance;

    @Version
    private Long version; // Managed automatically by Hibernate
}

// Option 2: Atomic In-Database Update (Highest Throughput)
public interface AccountRepository extends JpaRepository<AccountEntity, Long> {

    @Modifying
    @Transactional
    @Query("UPDATE AccountEntity a SET a.balance = a.balance - :debitAmount " +
           "WHERE a.id = :accountId AND a.balance >= :debitAmount")
    int atomicDebit(@Param("accountId") Long accountId, @Param("debitAmount") BigDecimal debitAmount);

    // Option 3: Pessimistic Write Lock
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM AccountEntity a WHERE a.id = :id")
    Optional<AccountEntity> findByIdForUpdate(@Param("id") Long id);
}
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Q{"Concurrent updates"} -->|"Rare conflicts"| Opt["Optimistic @Version"]
    Q -->|"Frequent conflicts"| Pes["Pessimistic row lock"]
    Q -->|"Counters"| Atom["Atomic UPDATE x = x + 1"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's write-skew / lost-update prevention when multiple threads concurrently modify the same database row."
2. **How does it work internally?** "Optimistic `@Version` appends `AND version = ?` and fails with `OptimisticLockException` on conflict; pessimistic `SELECT ... FOR UPDATE` locks the row upfront; atomic SQL (`balance = balance - :amt WHERE balance >= :amt`) serializes the delta inside the DB engine in one round trip."
3. **How have you used it?** "We use `@Version` with `@Retryable` for low-contention entity edits, `PESSIMISTIC_WRITE` for multi-step ledger transfers, and single-statement `atomicDebit` queries for wallet balances."
4. **What problems did you encounter?** "Using `@Version` on a hot merchant wallet caused retry storms under concurrent webhooks, whereas `PESSIMISTIC_WRITE` held locks too long when external calls sat inside the transaction."
5. **What alternatives did you consider?** "We considered JVM `synchronized` blocks (which break across multiple pods) and Redis distributed locks for every row update."
6. **Why did you choose your solution?** "Atomic SQL updates for simple arithmetic and `@Version` for general entities avoid distributed lock overhead while guaranteeing strict ACID consistency."

---

# 🍃 Part 2: Spring Boot & JPA/Hibernate

---

### 06. Startup time increases from 15 seconds to 2 minutes. How would you investigate?

#### 🎙️ 2-Minute Verbal Script
> "A dramatic jump in Spring Boot startup time is typically caused by blocking network operations in bean initialization, heavy database migrations, eager bean instantiation, or classpath scanning bloat.
> 
> **Step-by-Step Investigation**:
> 1. **Spring Boot Startup Flight Recorder**: Enable `BufferingApplicationStartup` in `SpringApplication.setApplicationStartup()` and query the Actuator endpoint `/actuator/startup`. It outputs the exact millisecond duration of every single bean creation and `BeanPostProcessor`.
> 2. **Check Blocking `@PostConstruct` and `InitializingBean`**: Developers often execute blocking HTTP calls or large cache warmups inside `@PostConstruct` or `@EventListener(ApplicationReadyEvent.class)`. Move these to asynchronous background threads.
> 3. **Database Migration Bottlenecks (Flyway/Liquibase)**: Inspect whether a new migration script added an unindexed column to a table with 50M rows, locking the table on startup.
> 4. **Auto-Configuration & Classpath Scan**: Check if `@ComponentScan` is scanning root packages (`com.*`), loading hundreds of unintended configurations."

#### 💻 Production-Grade Debugging Setup
```java
public class Application {
    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(Application.class);
        // Record startup metrics (queryable via /actuator/startup)
        app.setApplicationStartup(new BufferingApplicationStartup(2048));
        app.run(args);
    }
}
```
```properties
# application.properties optimization levers
# 1. Enable lazy initialization in local/dev to isolate slow beans
spring.main.lazy-initialization=false

# 2. Expose startup endpoint
management.endpoints.web.exposure.include=health,info,startup
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Slow["Startup 15 s -> 2 min"] --> Prof["Actuator startup endpoint / -Dlogging debug"]
    Prof --> Beans["Heavy bean init, component scan size"]
    Prof --> Conn["Blocking connections at boot (DB, remote)"]
    Prof --> Cls["Classpath bloat"]
    Beans --> Fix["Lazy init, narrow scan, async warmup"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's Spring Boot startup regression—something like blocking `@PostConstruct` calls, broad `@ComponentScan`, or a heavy Flyway migration inflated boot time from 15s to 2m."
2. **How does it work internally?** "`BufferingApplicationStartup` records nanosecond timings for every bean instantiation and `BeanPostProcessor` phase and exposes them at `/actuator/startup` so you can pinpoint the exact slow bean."
3. **How have you used it?** "When a release tripled our pod startup time and failed Kubernetes readiness probes, we enabled `BufferingApplicationStartup(2048)` in staging, inspected `/actuator/startup`, and found a `@PostConstruct` synchronously warming a 500k-entry Redis cache."
4. **What problems did you encounter?** "In another incident, `@SpringBootApplication` scanned a shared `com.company` root package, pulling in dozens of unintended auto-configurations."
5. **What alternatives did you consider?** "We considered bumping Kubernetes `initialDelaySeconds` on the startup probe or turning on global `spring.main.lazy-initialization=true` in production."
6. **Why did you choose your solution?** "Global lazy-init just shifts latency to the first user request and hides broken beans; profiling with `/actuator/startup` and moving warmups to `ApplicationReadyEvent` `@Async` fixed the root cause."

---

### 07. Circular dependency appears after deployment. How would you resolve it?

#### 🎙️ 2-Minute Verbal Script
> "A circular dependency occurs when `ServiceA` requires `ServiceB` in its constructor, and `ServiceB` requires `ServiceA` (or through a cycle $A \to B \to C \to A$). During context startup, Spring detects a cycle and throws `BeanCurrentlyInCreationException`.
> 
> Starting in Spring Boot 2.6+, circular references are disabled by default. Setting `spring.main.allow-circular-references=true` is an anti-pattern that hides severe architectural coupling.
> 
> **Proper Resolution Strategies**:
> 1. **Refactor & Extract (Single Responsibility Principle - Recommended)**: The circularity proves that both services share a third common responsibility. Extract that shared logic into a new `ServiceC` or `EventPublisher`, breaking the cycle ($A \to C$ and $B \to C$).
> 2. **Event-Driven Decoupling**: Replace the direct synchronous bean call with Spring's `ApplicationEventPublisher`. `ServiceA` publishes `OrderCompletedEvent`, and `ServiceB` listens via `@EventListener`.
> 3. **Field/Setter Injection with `@Lazy` (Tactical Hotfix)**: Annotate one dependency injection point with `@Lazy`. Spring injects a CGLIB dynamic proxy instead of the real bean, delaying resolution until the first method invocation."

#### 💻 Production-Grade Solution (Event Decoupling)
```java
// BEFORE: Circular Dependency
// OrderService -> PaymentService -> OrderService

// AFTER: Decoupled via ApplicationEvents
@Service
public class OrderService {
    private final ApplicationEventPublisher eventPublisher;

    public OrderService(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void completeOrder(String orderId) {
        // Business logic...
        eventPublisher.publishEvent(new OrderCompletedEvent(orderId));
    }
}

@Service
public class NotificationService {
    @EventListener
    public void onOrderCompleted(OrderCompletedEvent event) {
        // Process notification without holding a reference to OrderService
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    A["Bean A needs B"] --> B["Bean B needs A"]
    B --> A
    Fix1["Redesign: extract shared component"] --> OK["Acyclic graph"]
    Fix2["Event / @Lazy break (last resort)"] --> OK
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a bean dependency cycle ($A \to B \to A$) that Spring Boot 2.6+ rejects at startup with `BeanCurrentlyInCreationException`."
2. **How does it work internally?** "With constructor injection, Spring cannot instantiate `ServiceA` before `ServiceB` and vice versa; breaking it with `@Lazy` injects a CGLIB proxy, while decoupling via `ApplicationEventPublisher` removes the direct reference completely."
3. **How have you used it?** "When `OrderService` and `NotificationService` developed a cycle after a feature merge, we decoupled them using `ApplicationEventPublisher.publishEvent(new OrderCompletedEvent(...))` and `@EventListener`."
4. **What problems did you encounter?** "Someone initially suggested setting `spring.main.allow-circular-references=true`, which masked the coupling and caused subtle initialization-order NPEs in tests."
5. **What alternatives did you consider?** "We considered `@Lazy` on one constructor parameter or merging both classes into one giant service."
6. **Why did you choose your solution?** "Extracting shared logic or switching to Spring `ApplicationEvent`s keeps the dependency graph acyclic, enforces Single Responsibility, and makes unit testing clean."

---

### 08. API works locally but fails in production with LazyInitializationException.

#### 🎙️ 2-Minute Verbal Script
> "`LazyInitializationException: could not initialize proxy - no Session` occurs when code attempts to access a lazily-fetched Hibernate association (`fetch = FetchType.LAZY`) after the underlying Hibernate `Session` / database transaction has already closed.
> 
> **Why it works locally but fails in production**:
> In local development, Spring Boot enables **Open Session in View (OSIV)** by default (`spring.jpa.open-in-view=true`). OSIV keeps the database connection and Hibernate session open throughout the entire HTTP request lifecycle—even during JSON serialization in the controller. In production, OSIV is usually disabled (or should be) because holding DB connections during slow HTTP responses starves the HikariCP connection pool.
> 
> **How to fix it properly**:
> 1. Keep OSIV disabled (`spring.jpa.open-in-view=false`).
> 2. Use **JPQL `JOIN FETCH`** or **Spring Data `@EntityGraph`** in the repository layer to eagerly load the exact relations required for the use case in a single SQL query.
> 3. Use **DTO Projections** to select only the required fields directly from the database into record classes."

#### 💻 Production-Grade Solution
```java
public interface OrderRepository extends JpaRepository<OrderEntity, Long> {

    // Solution 1: JOIN FETCH in JPQL
    @Query("SELECT o FROM OrderEntity o JOIN FETCH o.orderItems WHERE o.id = :id")
    Optional<OrderEntity> findByIdWithItems(@Param("id") Long id);

    // Solution 2: @EntityGraph (dynamic fetch plan)
    @EntityGraph(attributePaths = {"orderItems", "customer"})
    @Query("SELECT o FROM OrderEntity o WHERE o.id = :id")
    Optional<OrderEntity> findByIdEagerly(@Param("id") Long id);

    // Solution 3: Direct DTO Projection (Best Performance)
    @Query("SELECT new com.app.dto.OrderSummaryDTO(o.id, o.total, c.email) " +
           "FROM OrderEntity o JOIN o.customer c WHERE o.id = :id")
    Optional<OrderSummaryDTO> findSummaryById(@Param("id") Long id);
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Tx["Transaction ends, session closed"] --> Lazy["Controller touches lazy collection"]
    Lazy --> Err["LazyInitializationException"]
    Fix["DTO projection / JOIN FETCH / EntityGraph in service layer"] --> OK["Data loaded inside tx"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's `LazyInitializationException`—touching a `FetchType.LAZY` Hibernate collection in the controller after the `@Transactional` service method closed the `Session`."
2. **How does it work internally?** "Local dev often has `spring.jpa.open-in-view=true` (OSIV), which keeps the DB connection open through Jackson serialization; production disables OSIV to protect HikariCP, so uninitialized proxies throw `no Session`."
3. **How have you used it?** "We keep `spring.jpa.open-in-view=false` everywhere and explicitly load needed associations inside the service using JPQL `JOIN FETCH`, `@EntityGraph`, or direct DTO constructor projections."
4. **What problems did you encounter?** "Before disabling OSIV in staging, devs didn't notice N+1 lazy queries during JSON serialization until production HikariCP pools saturated."
5. **What alternatives did you consider?** "We considered turning OSIV back on in production or changing associations to `FetchType.EAGER`."
6. **Why did you choose your solution?** "`FetchType.EAGER` causes N+1/cartesian explosions across unrelated queries, and OSIV starves connection pools—explicit `JOIN FETCH` and DTO projections load only what each endpoint needs in one query."

---

### 09. Transaction partially updates data even though rollback was expected. Why?

#### 🎙️ 2-Minute Verbal Script
> "When a `@Transactional` method partially commits data despite an exception, it is almost always due to one of four Spring AOP and transaction manager mechanics:
> 1. **Self-Invocation (Proxy Bypass)**: Calling `@Transactional public void methodB()` from `methodA()` inside the same class bypasses the Spring CGLIB dynamic proxy. The transactional interceptor is never invoked, so `methodB()` runs without a transaction.
> 2. **Checked Exceptions vs Unchecked Exceptions**: By default, Spring transactions roll back **only on `RuntimeException` and `Error`**, NOT on checked exceptions (`java.lang.Exception`, `IOException`, `SQLException`). If a checked exception is thrown, the transaction commits! You must explicitly specify `@Transactional(rollbackFor = Exception.class)`.
> 3. **Swallowed Exceptions (Catch Block)**: Catching an exception inside the method with `try-catch` without rethrowing or invoking `TransactionAspectSupport.currentTransactionStatus().setRollbackOnly()` signals to Spring that the error was handled, allowing the transaction to commit.
> 4. **`Propagation.REQUIRES_NEW`**: A nested helper method annotated with `REQUIRES_NEW` creates an independent physical transaction that commits immediately, regardless of the outer transaction rolling back."

#### 💻 Production-Grade Solution
```java
@Service
public class OrderService {

    @Autowired private OrderRepository orderRepo;
    @Autowired private AuditRepository auditRepo;

    // RULE 1: Always specify rollbackFor = Exception.class
    @Transactional(rollbackFor = Exception.class)
    public void processOrder(OrderDTO dto) throws BusinessException {
        orderRepo.save(new OrderEntity(dto));

        try {
            callThirdPartyService(dto);
        } catch (Exception ex) {
            // RULE 2: If swallowing exception, explicitly mark transaction as ROLLBACK ONLY
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            throw new BusinessException("Order processing failed", ex);
        }
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ex["Checked exception thrown"] --> Def["@Transactional default: rollback only on unchecked"]
    Self["Self-invocation or private method"] --> NoTx["No proxy: no transaction"]
    Fix["rollbackFor = Exception.class, call via another bean"] --> OK["Expected rollback"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a partial commit inside a `@Transactional` flow where an exception fails to roll back earlier database writes."
2. **How does it work internally?** "Spring AOP only intercepts external calls through the proxy (so `this.helper()` self-invocation bypasses `@Transactional`), and by default it only rolls back on unchecked `RuntimeException`/`Error`, committing on checked exceptions or swallowed `catch` blocks."
3. **How have you used it?** "We enforce `@Transactional(rollbackFor = Exception.class)` across service methods, extract inner transactional methods into separate beans, and call `setRollbackOnly()` if a `catch` block handles an error."
4. **What problems did you encounter?** "We hit a partial-commit bug where a checked `BusinessException` was thrown after saving an order, and Spring committed the half-finished order because `rollbackFor` wasn't set."
5. **What alternatives did you consider?** "We considered wrapping everything in `TransactionTemplate.execute()` or avoiding checked exceptions everywhere."
6. **Why did you choose your solution?** "Explicit `rollbackFor = Exception.class` and proper bean separation keep declarative `@Transactional` clean while eliminating proxy-bypass and checked-exception surprises."

---

### 10. Application suddenly throws OutOfMemoryError. How would you debug it?

#### 🎙️ 2-Minute Verbal Script
> "When an `OutOfMemoryError` strikes, the first step is identifying the exact OOM sub-type from the stack trace:
> - `java.lang.OutOfMemoryError: Java heap space`: Object allocation exceeded `-Xmx` due to memory leaks, unbounded cache growth, or huge batch queries.
> - `java.lang.OutOfMemoryError: Metaspace`: Class metadata exceeded `-XX:MaxMetaspaceSize` due to dynamic proxy generation (CGLIB/ByteBuddy/reflection leaks).
> - `java.lang.OutOfMemoryError: GC Overhead limit exceeded`: JVM spent >98% of CPU time in GC and freed <2% of heap.
> 
> **Production Debugging Protocol**:
> 1. Ensure JVM flags `-XX:+HeapDumpOnOutOfMemoryError` and `-XX:HeapDumpPath=/var/log/dumps/heap.hprof` are enabled in production.
> 2. Open the `.hprof` file in **Eclipse Memory Analyzer Tool (MAT)** or **IntelliJ Profiler**.
> 3. Run the **Dominator Tree** and **Leak Suspects Report**. Check for retained heap sizes held by `ThreadLocal` variables (Tomcat worker thread pools), unbounded static HashMaps, unpaged database queries (`findAll()` returning 10M rows), or unclosed I/O streams."

#### 💻 JVM Production Diagnostic Configuration
```bash
# Recommended Production JVM Flags for Troubleshooting
java -XX:+UseG1GC \
     -Xms4g -Xmx4g \
     -XX:+HeapDumpOnOutOfMemoryError \
     -XX:HeapDumpPath=/var/log/app/heap_dump.hprof \
     -XX:+ExitOnOutOfMemoryError \
     -jar app.jar
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    OOM["OutOfMemoryError"] --> Which{"Which area?"}
    Which -->|"Heap"| H["Heap dump -> MAT dominator tree"]
    Which -->|"Metaspace"| M["Class leak / redeploy loader leak"]
    Which -->|"Native / direct"| N["NMT + MaxDirectMemory"]
    Which -->|"Threads"| T["Too many threads / stack size"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's an `OutOfMemoryError` (`Java heap space`, `Metaspace`, or `GC Overhead limit exceeded`) where the JVM exhausts a memory region."
2. **How does it work internally?** "When live objects can't be reclaimed by GC, `-XX:+HeapDumpOnOutOfMemoryError` writes a `.hprof` snapshot so Eclipse MAT's Dominator Tree can trace the exact GC roots retaining the memory."
3. **How have you used it?** "We bake `-XX:+HeapDumpOnOutOfMemoryError -XX:+ExitOnOutOfMemoryError` into our prod JVM flags, mount a persistent volume for `.hprof` dumps, and inspect the Dominator Tree in Eclipse MAT."
4. **What problems did you encounter?** "In one incident, an unpaged `repository.findAll()` on a growing audit table blew through a 4GB heap; in another, `ThreadLocal` values on Tomcat threads leaked."
5. **What alternatives did you consider?** "We considered just doubling `-Xmx` from 4GB to 8GB or restarting pods on a cron."
6. **Why did you choose your solution?** "Raising `-Xmx` only delays a leak; automatic heap dumps plus `ExitOnOutOfMemoryError` let Kubernetes restart the unhealthy pod fast while preserving the `.hprof` evidence for MAT."

---

# 🌐 Part 3: Microservices & Distributed Architecture

---

### 11. Service A → B → C, and C is down. How do you prevent cascading failure?

#### 🎙️ 2-Minute Verbal Script
> "In a distributed call chain ($A \to B \to C$), when downstream Service C fails or hangs, Service B's worker threads block waiting for socket reads. Service B rapidly exhausts its thread pool, causing Service B to fail, which in turn exhausts Service A's thread pool—bringing down the entire ecosystem.
> 
> To prevent cascading failures, we implement a **Four-Layer Resilience Strategy**:
> 1. **Timeouts (Connect & Read)**: Set aggressive timeouts on Service B's HTTP client (e.g., 500ms connect, 1500ms read). Never leave default infinite timeouts.
> 2. **Circuit Breaker (Resilience4j)**: Wrap calls to Service C in a Circuit Breaker. If the error rate exceeds 50% over a 10-call sliding window, the circuit trips to **OPEN** state. All subsequent calls fail-fast immediately without creating network sockets.
> 3. **Bulkhead Isolation**: Allocate a separate, dedicated thread pool or semaphore for calls to Service C so that a hang in C cannot consume threads needed for other services.
> 4. **Graceful Fallback**: Return cached data, a degraded empty response, or enqueue the request to a dead-letter queue."

#### 💻 Production-Grade Resilience4j Configuration
```yaml
# application.yml
resilience4j:
  circuitbreaker:
    instances:
      serviceC:
        slidingWindowType: COUNT_BASED
        slidingWindowSize: 20
        minimumNumberOfCalls: 10
        failureRateThreshold: 50.0
        slowCallRateThreshold: 50.0
        slowCallDurationThreshold: 2000ms
        waitDurationInOpenState: 10000ms
        permittedNumberOfCallsInHalfOpenState: 5
  bulkhead:
    instances:
      serviceC:
        maxConcurrentCalls: 20
        maxWaitDuration: 20ms
```
```java
@Service
public class ServiceBClient {

    @Autowired private RestClient restClient;

    @CircuitBreaker(name = "serviceC", fallbackMethod = "fallbackForServiceC")
    @Bulkhead(name = "serviceC")
    public ServiceCData callServiceC(String param) {
        return restClient.get()
            .uri("https://service-c/api/data?param=" + param)
            .retrieve()
            .body(ServiceCData.class);
    }

    public ServiceCData fallbackForServiceC(String param, Throwable ex) {
        // Fallback returns stale cache or safe default
        return ServiceCData.defaultDegraded();
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    A["Service A"] --> B["Service B"]
    B --> C["Service C (down)"]
    B --> CB["Circuit breaker + timeout"]
    CB --> Fb["Fallback / cached response"]
    CB --> BH["Bulkhead isolates B's threads"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a cascading failure in an $A \to B \to C$ chain—when C goes down or hangs, B's threads block waiting on sockets until B and A both collapse."
2. **How does it work internally?** "Strict connect/read timeouts cap socket wait, a Resilience4j `@CircuitBreaker` trips `OPEN` when failure/slow-call rates exceed 50% to fail fast in 0ms, and a `@Bulkhead` caps concurrent calls to C so B's remaining threads stay free."
3. **How have you used it?** "We configured Resilience4j `circuitbreaker` (`slidingWindowSize=20`, `slowCallDurationThreshold=2000ms`) and `bulkhead` (`maxConcurrentCalls=20`) on `ServiceBClient` with a degraded cached fallback."
4. **What problems did you encounter?** "Before adding the bulkhead, a slow downstream C tied up all 200 Tomcat threads in B, causing B's Kubernetes readiness probe to fail and taking down unrelated endpoints."
5. **What alternatives did you consider?** "We considered simple Spring `@Retry` loops or raising timeouts."
6. **Why did you choose your solution?** "Retries alone amplify load on a dying service; timeouts + circuit breaker + bulkhead + fallback contain the blast radius to just the C integration."

---

### 12. Same payment gets processed twice. How do you prevent duplicate processing?

#### 🎙️ 2-Minute Verbal Script
> "Duplicate payment processing occurs due to network retries, client double-submissions, or message replay in event-driven systems.
> 
> To guarantee **Exactly-Once Processing Semantics at the Application Layer**:
> 1. **Idempotent Token Verification**: Every payment mutation requires a unique `idempotency_key` generated by the initiator.
> 2. **Two-Phase Idempotency Table with Row-Level Atomic Insert**:
>    - Step 1: Execute `INSERT INTO idempotency_records (key, status, response_payload) VALUES ('key123', 'IN_PROGRESS', NULL) ON CONFLICT (key) DO NOTHING`.
>    - Step 2: If rows inserted is 0, query the record. If status is `IN_PROGRESS`, return HTTP 409 Conflict. If `COMPLETED`, return the stored `response_payload`.
>    - Step 3: If rows inserted is 1, process the payment with the gateway.
>    - Step 4: Update status to `COMPLETED` and persist the JSON response payload atomically within the same transaction."

#### 💻 Production-Grade Solution
```java
@Repository
public class IdempotencyRepository {
    @Autowired private JdbcTemplate jdbcTemplate;

    public boolean startProcessing(String key) {
        String sql = "INSERT INTO idempotency_keys (idempotency_key, status, created_at) " +
                     "VALUES (?, 'IN_PROGRESS', NOW()) ON CONFLICT (idempotency_key) DO NOTHING";
        return jdbcTemplate.update(sql, key) > 0;
    }

    public void complete(String key, String responseJson) {
        String sql = "UPDATE idempotency_keys SET status = 'COMPLETED', response = ? WHERE idempotency_key = ?";
        jdbcTemplate.update(sql, responseJson, key);
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Pay["Payment request + idempotency key"] --> Chk{"Key seen?"}
    Chk -->|"Yes"| Ret["Return stored result"]
    Chk -->|"No"| Do["Process + store key + result in one tx"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's application-layer exactly-once payment semantics using a two-phase idempotency table so retries and replays never double-charge."
2. **How does it work internally?** "`INSERT INTO idempotency_keys ... ON CONFLICT (idempotency_key) DO NOTHING` atomically claims the key; duplicates either get `409 Conflict` if `IN_PROGRESS` or the cached `response` JSON if `COMPLETED`, updated in the same transaction."
3. **How have you used it?** "In our payment gateway service, every `POST /payments` requires an `idempotency_key` backed by `IdempotencyRepository.startProcessing()` and `complete()`."
4. **What problems did you encounter?** "We had to handle the edge case where a pod crashed mid-flight leaving a key stuck in `IN_PROGRESS`—we added a `created_at` expiry sweep so stale locks don't block legitimate retries forever."
5. **What alternatives did you consider?** "We looked at Redis-only `SETNX` locks or relying solely on the external payment provider's idempotency."
6. **Why did you choose your solution?** "A Postgres `ON CONFLICT DO NOTHING` table gives ACID durability and lets us return the exact original `response` payload deterministically on client retries."

---

### 13. One microservice becomes slow and affects the entire system. What patterns would you use?

#### 🎙️ 2-Minute Verbal Script
> "When one microservice slows down (e.g., due to slow DB queries or GC pauses), upstream services back up as threads wait on blocked I/O sockets.
> 
> We apply five architectural patterns to isolate and contain the slowness:
> 1. **Bulkhead Pattern**: Isolate thread pools per downstream service. If Service C is slow, only its 10 allocated threads in Service B are exhausted; Service B's remaining 190 threads continue serving other clients.
> 2. **Circuit Breaker with Slow Call Rate Thresholding**: Resilience4j flags calls taking >2s as slow. If >50% of calls are slow, it trips the circuit to OPEN, failing fast.
> 3. **Reactive Backpressure / Rate Limiting**: Use Token Bucket rate limiters at the API Gateway to shed excess load (HTTP 429).
> 4. **Asynchronous Decoupling**: Transition synchronous REST calls to Kafka or AWS SQS event queues.
> 5. **Client-Side Load Balancing with Outlier Detection**: Using Envoy or Spring Cloud LoadBalancer, automatically evict slow instance pods from the routing pool."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Slow["Slow service X"] --> Pat["Timeouts, bulkheads, circuit breaker, rate limit, async queue, caching"]
    Pat --> Iso["Failure stays contained"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's blast-radius containment—preventing one slow microservice from exhausting upstream thread pools and degrading the entire platform."
2. **How does it work internally?** "We combine Bulkheads (dedicated thread/semaphore pools per dependency), slow-call Circuit Breakers, Token-Bucket rate limiting (`HTTP 429`), async Kafka/SQS decoupling, and outlier detection in Envoy/LoadBalancer to eject slow pods."
3. **How have you used it?** "When our PDF-generation service slowed down during end-of-month billing, we moved its trigger to an async Kafka queue and added a Resilience4j bulkhead + slow-call circuit breaker on the status endpoint."
4. **What problems did you encounter?** "Synchronous retries from 10 upstream callers turned a 2-second GC pause in one pod into a 30-second outage across the mesh."
5. **What alternatives did you consider?** "We considered auto-scaling the slow service's pods aggressively, which only pushed the bottleneck onto its database."
6. **Why did you choose your solution?** "Bulkheads, slow-call circuit breakers, and async queues isolate the slow dependency immediately without over-provisioning downstream databases."

---

### 14. How would you trace a request across 15 microservices?

#### 🎙️ 2-Minute Verbal Script
> "To trace a transaction traversing 15 microservices, we implement **Distributed Tracing using the W3C TraceContext standard and OpenTelemetry (OTel)**.
> 
> **How it works behind the scenes**:
> 1. **Trace ID & Span ID Generation**: When a request enters the API Gateway, the gateway generates a global 128-bit `TraceId` and an initial `SpanId`.
> 2. **Context Propagation via HTTP Headers**: When making downstream REST/gRPC/Kafka calls, the OpenTelemetry instrumentation injects standard W3C HTTP headers: `traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01` (Version, TraceId, ParentSpanId, TraceFlags).
> 3. **MDC Logging Injection**: Micrometer Tracing automatically binds the `TraceId` to Logback/Log4j2's `MDC` (Mapped Diagnostic Context), prefixing every log line with `[service-name,traceId,spanId]`.
> 4. **Telemetry Collector**: The OpenTelemetry agent exports spans asynchronously over gRPC/Protobuf to an observability backend like **Grafana Tempo, Jaeger, or AWS X-Ray** for timeline visualization."

#### 💻 Production Logback Configuration with MDC Tracing
```xml
<!-- logback-spring.xml -->
<configuration>
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] [%X{traceId:-},%X{spanId:-}] %-5level %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>
</configuration>
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    GW["Gateway: traceparent / correlation id"] --> S1["Service 1"]
    S1 --> S2["Service 2 ... 15"]
    S1 --> Col["OTel Collector"]
    S2 --> Col
    Col --> UI["Jaeger / Tempo"]
    MDC["trace_id in logs (MDC)"] -.-> S1
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's end-to-end distributed tracing across 15 microservices using W3C TraceContext (`traceparent`) and OpenTelemetry."
2. **How does it work internally?** "The API Gateway generates a 128-bit `traceId` and `spanId`, OTel instrumentation propagates `traceparent` across HTTP/gRPC/Kafka headers, Micrometer binds `traceId` into Logback MDC (`%X{traceId}`), and spans export asynchronously to Jaeger/Tempo."
3. **How have you used it?** "We enabled Micrometer Tracing + OTel across all Spring Boot services and added `[%X{traceId:-},%X{spanId:-}]` to `logback-spring.xml` so we can jump straight from a Jaeger waterfall to exact pod logs."
4. **What problems did you encounter?** "Context propagation broke across `@Async` boundaries and Kafka consumers until we wrapped our `Executor` with `ContextPropagatingTaskDecorator` and enabled OTel Kafka header propagation."
5. **What alternatives did you consider?** "We considered passing a custom `X-Correlation-Id` header manually in every `RestClient` and `KafkaListener`."
6. **Why did you choose your solution?** "W3C `traceparent` with OpenTelemetry gives us standardized span timings, flamegraphs, and automatic MDC correlation across 15 services without boilerplate header code."

---

### 15. REST, Kafka or gRPC — which would you choose and why?

#### 🎙️ 2-Minute Verbal Script
> "The choice depends on communication synchronicity, payload format, latency constraints, and decoupling needs:
> 
> | Dimension | REST (HTTP/1.1 or HTTP/2 JSON) | gRPC (HTTP/2 Protocol Buffers) | Apache Kafka (Binary Event Streaming) |
> |---|---|---|---|
> | **Primary Use Case** | Public APIs, Web/Mobile frontends, CRUD | Internal Microservice-to-Microservice RPC | Asynchronous Event-Driven Architecture |
> | **Communication** | Synchronous Request/Response | Synchronous / Bidirectional Streaming | Asynchronous Publish/Subscribe |
> | **Payload** | Human-readable Text/JSON (Higher overhead) | Compact Binary Protobuf (5-10x faster) | Schema-backed Binary (Avro / Protobuf) |
> | **Coupling** | Temporal Coupling (Both services must be UP) | Temporal Coupling | Fully Decoupled (Durable storage on disk) |
> 
> **Decision Rule**:
> - Use **REST** for public customer-facing APIs and third-party integrations.
> - Use **gRPC** for internal, low-latency, high-throughput synchronous service-to-service RPC calls where both services must participate in real-time.
> - Use **Kafka** for domain events (e.g., `OrderPlaced`), state synchronization, audit logging, and asynchronous eventual consistency."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Q{"Interaction"} -->|"Public / simple CRUD"| R["REST"]
    Q -->|"Internal low latency, streaming"| G["gRPC"]
    Q -->|"Async, decoupled, replay"| K["Kafka"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's choosing the right inter-service communication protocol—REST, gRPC, or Kafka—based on coupling, latency, and durability needs."
2. **How does it work internally?** "REST uses text/JSON over HTTP with broad compatibility; gRPC uses binary Protobuf over HTTP/2 multiplexing for low-latency RPC; Kafka persists binary Avro/Protobuf events to an append-only log for decoupled pub/sub and replay."
3. **How have you used it?** "We expose REST/JSON at the public API Gateway, use gRPC for internal sub-10ms pricing/auth RPCs, and publish domain events like `OrderPlaced` to Kafka for fulfillment and analytics."
4. **What problems did you encounter?** "Using REST for internal high-QPS fan-out wasted CPU on JSON serialization, and using synchronous REST for order fulfillment coupled checkout availability to email/analytics uptime."
5. **What alternatives did you consider?** "We considered standardizing on REST everywhere for simplicity or gRPC everywhere including public clients."
6. **Why did you choose your solution?** "Matching each hop to its strengths—REST for external clients, gRPC for internal hot paths, Kafka for async decoupled events—keeps latency low and uptime high."

---

# 📬 Part 4: Apache Kafka & Event-Driven Systems

---

### 16. Kafka consumer processes the same message twice. How would you handle it?

#### 🎙️ 2-Minute Verbal Script
> "Kafka guarantees **at-least-once delivery** by default. Duplicate processing happens when:
> 1. A consumer processes a message successfully, but crashes before committing the offset.
> 2. The consumer takes longer to process a batch than `max.poll.interval.ms`. Kafka marks the consumer dead, triggers a **rebalance**, and assigns the partition to another consumer who re-processes the uncommitted offset.
> 
> **Solution: Idempotent Consumer Design**:
> 1. **Idempotency Key & Deduplication Store**: Extract a business unique key (e.g., `orderId`, `eventId`) from the Kafka message header or payload.
> 2. **Transactional Outbox / State Guard**: Check a Redis or PostgreSQL deduplication table before executing business logic.
> 3. **Kafka Configuration Tuning**: Disable auto-commit (`enable.auto.commit=false`), use manual immediate acknowledgment (`AckMode.RECORD` or `AckMode.MANUAL_IMMEDIATE`), and tune `max.poll.interval.ms` to accommodate processing time."

#### 💻 Production-Grade Spring Kafka Idempotent Listener
```java
@Component
public class OrderEventConsumer {

    @Autowired private ProcessedEventRepository processedEventRepo;
    @Autowired private OrderService orderService;

    @KafkaListener(topics = "order-events", groupId = "order-processor-group")
    @Transactional
    public void consume(ConsumerRecord<String, OrderEvent> record, Acknowledgment ack) {
        String eventId = record.value().getEventId();

        // 1. Atomic Deduplication Check (DB Unique constraint or insert check)
        boolean isNew = processedEventRepo.insertIfAbsent(eventId, record.partition(), record.offset());
        if (!isNew) {
            ack.acknowledge(); // Skip already-processed message
            return;
        }

        // 2. Business Execution
        orderService.processOrder(record.value());

        // 3. Manual Acknowledgment
        ack.acknowledge();
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Msg["Redelivered message"] --> Id{"Already processed? (id in DB)"}
    Id -->|"Yes"| Skip["Skip + ack"]
    Id -->|"No"| Do["Process + record id (same tx)"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's an idempotent Kafka consumer—ensuring at-least-once redeliveries after crashes or rebalances never execute business side effects twice."
2. **How does it work internally?** "With `enable.auto.commit=false` and `MANUAL_IMMEDIATE` acks, the listener atomically inserts `eventId` into `processed_events` (`insertIfAbsent`) inside the same `@Transactional` boundary as `orderService.processOrder()`, skipping and acking duplicates."
3. **How have you used it?** "In our `OrderEventConsumer`, we guard every message with `processedEventRepo.insertIfAbsent(eventId, partition, offset)` before running order logic and calling `ack.acknowledge()`."
4. **What problems did you encounter?** "Before switching to manual acks with a DB deduplication table, a consumer rebalance after `max.poll.interval.ms` replayed uncommitted batches and created duplicate shipments."
5. **What alternatives did you consider?** "We considered Kafka's `exactly_once` transactions or a Redis `SETNX` dedup cache."
6. **Why did you choose your solution?** "DB-backed `insertIfAbsent` inside the business transaction is atomic with the order state change, whereas Redis can drift from Postgres and Kafka EOS doesn't span external databases."

---

### 17. One partition has much higher traffic than others. How would you fix it?

#### 🎙️ 2-Minute Verbal Script
> "A single partition experiencing abnormally high traffic is called **Partition Skew (Hot Partition)**. In Kafka, ordering and partition routing are determined by `murmur2(key) % total_partitions`. A hot partition occurs when:
> - A default key has high cardinality imbalance (e.g., a massive merchant like Amazon generates 80% of all orders with `merchantId` as key).
> - Messages are published with `null` keys in older Kafka clients, or the same constant key is passed by mistake.
> 
> **How to fix it**:
> 1. **Key Salting (Compound Key)**: Append a bounded random salt to the key: `key = merchantId + "_" + (random.nextInt(5))`. This distributes the merchant's traffic evenly across 5 partitions.
> 2. **Separate Dedicated Topics for Whales**: Route mega-merchants to a dedicated high-capacity topic while smaller tenants share standard topics.
> 3. **Custom Partitioner**: Implement Kafka's `Partitioner` interface to apply custom routing algorithms.
> 4. **No Key for Non-Ordered Data**: If strict ordering is not required, pass `key = null` so the Kafka producer uses the **Sticky Partitioner** (round-robin per batch), ensuring perfectly uniform distribution."

#### 💻 Production-Grade Custom Partitioner
```java
public class SaltedKeyPartitioner implements Partitioner {

    @Override
    public int partition(String topic, Object key, byte[] keyBytes, Object value, byte[] valueBytes, Cluster cluster) {
        List<PartitionInfo> partitions = cluster.partitionsForTopic(topic);
        int numPartitions = partitions.size();

        String rawKey = (String) key;
        if (isHeavyTenant(rawKey)) {
            // Salt heavy tenants across a sub-range of partitions
            int salt = ThreadLocalRandom.current().nextInt(5);
            return Math.abs((rawKey + "_" + salt).hashCode()) % numPartitions;
        }

        // Standard Murmur2 hash for regular keys
        return Math.abs(Utils.murmur2(keyBytes)) % numPartitions;
    }

    private boolean isHeavyTenant(String key) {
        return "MERCHANT_VIP_001".equals(key);
    }

    @Override public void close() {}
    @Override public void configure(Map<String, ?> configs) {}
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Hot["Hot key to one partition"] --> Fix1["Salt key: key#bucket"]
    Hot --> Fix2["Custom partitioner"]
    Hot --> Fix3["More partitions + split heavy tenant"]
    Fix1 --> Even["Balanced load"]
    Fix2 --> Even
    Fix3 --> Even
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's Kafka Partition Skew (Hot Partition)—one partition gets overwhelmed because `murmur2(key) % N` routes a whale tenant or constant key to a single partition."
2. **How does it work internally?** "Since Kafka hashes the message key to pick a partition, a `SaltedKeyPartitioner` appends a bounded random salt (`merchantId + "_" + salt`) for heavy tenants to spread their load across multiple partitions, or uses `key=null` Sticky Partitioning when order isn't needed."
3. **How have you used it?** "When a VIP merchant generated 80% of our order volume and pegged one consumer pod at 100% CPU, we implemented a `SaltedKeyPartitioner` that salts `MERCHANT_VIP_001` across 5 partitions."
4. **What problems did you encounter?** "Key salting breaks strict per-merchant global ordering, so we had to make sure downstream consumers only needed per-order ordering (or re-keyed by `orderId`)."
5. **What alternatives did you consider?** "We considered simply adding more partitions to the topic (which doesn't fix single-key skew) or splitting whales onto a dedicated topic."
6. **Why did you choose your solution?** "Salting heavy-tenant keys across a bounded sub-range evened out consumer lag immediately without provisioning separate topic infrastructure."

---

### 18/19. A message fails repeatedly during processing. What should happen next?

#### 🎙️ 2-Minute Verbal Script
> "A message that fails repeatedly is a **Poison Pill**. If a consumer retries synchronously in-line without bounds, it blocks the partition, halts offset progression, causes consumer lag to explode, and may trigger rebalance storms.
> 
> **Production Dead Letter Queue (DLQ) Architecture**:
> 1. **Non-Blocking Retry Topics with Exponential Backoff**:
>    - `order-topic` (Main topic - immediate processing)
>    - `order-topic-retry-10s` (First retry after 10s)
>    - `order-topic-retry-60s` (Second retry after 60s)
>    - `order-topic-dlq` (Dead Letter Queue after max attempts)
> 2. **Header Enrichment**: When routing to the DLQ, inject error metadata into Kafka Record Headers: `X-Exception-Message`, `X-Exception-Stacktrace`, `X-Original-Topic`, `X-Retry-Count`.
> 3. **Alerting & Replay Tooling**: Trigger PagerDuty/Datadog alerts on DLQ messages and provide an administrative CLI/UI to fix the root cause and replay DLQ records back to the main topic."

#### 💻 Production-Grade Spring Kafka DLQ Configuration
```java
@Configuration
public class KafkaRetryConfig {

    @Bean
    public DefaultErrorHandler errorHandler(KafkaTemplate<String, Object> template) {
        // DeadLetterPublishingRecoverer routes failed messages to <topic>.DLT
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(template,
            (record, ex) -> new TopicPartition(record.topic() + ".DLT", record.partition()));

        // Exponential backoff: 1s initial, 2.0x multiplier, max 3 retries
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(3);
        backOff.setInitialInterval(1000L);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(10000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        // Do not retry fatal deserialization or validation errors
        handler.addNotRetryableExceptions(IllegalArgumentException.class, DeserializationException.class);
        return handler;
    }
}
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a non-blocking retry and Dead Letter Queue (`.DLT`) pipeline for handling poison-pill messages that fail repeatedly."
2. **How does it work internally?** "`DefaultErrorHandler` with `ExponentialBackOffWithMaxRetries` retries transient errors, skips retries on fatal ones (`DeserializationException`), and delegates to `DeadLetterPublishingRecoverer` to publish to `<topic>.DLT` with exception headers and commit the offset."
3. **How have you used it?** "We wired a `DefaultErrorHandler` bean with 3 exponential retries (1s, 2x, 10s max) and a `DeadLetterPublishingRecoverer` across our order topics, backed by Datadog alerts on `.DLT` lag."
4. **What problems did you encounter?** "Earlier, inline blocking retries stalled an entire partition during a downstream outage; we also had to mark `IllegalArgumentException` non-retryable so bad payloads wouldn't waste 3 retries."
5. **What alternatives did you consider?** "We considered separate `retry-10s` / `retry-60s` topics (`@RetryableTopic`) or logging and dropping failed records."
6. **Why did you choose your solution?** "`DefaultErrorHandler` + `DeadLetterPublishingRecoverer` unblocks partitions cleanly while preserving full stacktraces and headers in `.DLT` for safe replay."

---

### 20. How would you guarantee message ordering for a customer?

#### 🎙️ 2-Minute Verbal Script
> "Kafka guarantees strict message ordering **only within a single partition, never across multiple partitions**.
> 
> To guarantee end-to-end message ordering for a customer:
> 1. **Consistent Partition Key**: Always set the Kafka record key to `customerId`. All events for that customer will hash to the exact same partition.
> 2. **Producer Configuration (In-Flight Requests)**:
>    - Set `enable.idempotence=true`.
>    - Set `max.in.flight.requests.per.connection=5` (with idempotence enabled) or `1` (without idempotence) to prevent out-of-order writes when retrying batch failures over the network.
> 3. **Consumer Single-Threaded Processing**: Ensure that the consumer processes events sequentially for that partition. Never dispatch partition records to an asynchronous uncoordinated thread pool."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Key["Key = customer id"] --> One["Same partition"]
    One --> Ord["Order preserved"]
    Cons["Single consumer per partition, max.in.flight=1 or idempotent producer"] -.-> Ord
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's per-customer strict FIFO ordering in Kafka, which only guarantees order within a single partition."
2. **How does it work internally?** "Setting `customerId` as the record key routes all events for that customer to the same partition; on the producer, `enable.idempotence=true` with `max.in.flight.requests.per.connection <= 5` prevents retry reordering, and a single-threaded partition consumer preserves sequence."
3. **How have you used it?** "In our account-lifecycle topic we key every event by `customerId`, enable idempotent producers, and process each partition sequentially without handing records off to an unordered worker pool."
4. **What problems did you encounter?** "A teammate once added an `@Async` executor inside the `@KafkaListener`, which immediately scrambled `CREATED` and `UPDATED` events for the same customer."
5. **What alternatives did you consider?** "We considered stamping sequence numbers on events and buffering/reordering them in the consumer database."
6. **Why did you choose your solution?** "Partition-keyed ordering with `enable.idempotence=true` and sequential per-partition consumption gives native Kafka ordering with zero application-side buffering."

---

# 🗄️ Part 5: Database Engineering & SQL Optimization

---

### 21. A query that took 50 ms now takes 10 seconds. How would you troubleshoot it?

#### 🎙️ 2-Minute Verbal Script
> "When a fast query degrades from 50ms to 10s, it is rarely random—it points to query plan regression, index degradation, lock contention, or table bloat.
> 
> **Systematic Troubleshooting Protocol**:
> 1. **Run `EXPLAIN (ANALYZE, BUFFERS)` in PostgreSQL or `EXPLAIN FORMAT=JSON` in MySQL**: Check if the optimizer shifted from an **Index Scan** to a **Sequential Scan** (Full Table Scan).
> 2. **Check for Parameter Sniffing / Data Volume Crossing**: As tables cross thresholds, the query optimizer may decide an index scan is more expensive than a sequential scan if statistics are stale. Run `ANALYZE <table>` to refresh cost estimates.
> 3. **Inspect Active Lock Contention**: Query `pg_stat_activity` / `information_schema.innodb_locks` to see if the query is blocked on exclusive row locks (`EXCLUSIVE` / `RowShareLock`) held by an uncommitted long-running transaction.
> 4. **Check Table Bloat & Dead Tuples**: In PostgreSQL, heavy updates/deletes create dead tuples. If autovacuum cannot keep up, an index scan traverses millions of dead pages."

#### 💻 Diagnostic SQL Commands
```sql
-- 1. Inspect execution plan with memory and buffer usage
EXPLAIN (ANALYZE, BUFFERS, SETTINGS)
SELECT * FROM orders WHERE customer_id = 45281 AND created_at >= '2026-01-01';

-- 2. Check for blocking locks and running queries (PostgreSQL)
SELECT 
    pid, now() - pg_stat_activity.query_start AS duration, 
    query, state, wait_event_type, wait_event
FROM pg_stat_activity
WHERE state != 'idle' AND (now() - pg_stat_activity.query_start) > interval '5 seconds';
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Slow["50 ms -> 10 s"] --> Plan["EXPLAIN ANALYZE"]
    Plan --> Idx["Missing / unused index"]
    Plan --> Stat["Stale statistics, bad row estimates"]
    Plan --> Lock["Lock waits / bloat"]
    Idx --> Fix["Fix + verify"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's troubleshooting a sudden query latency regression—from 50ms to 10s—caused by plan flips, stale statistics, lock waits, or table bloat."
2. **How does it work internally?** "`EXPLAIN (ANALYZE, BUFFERS)` reveals if the planner switched from an Index Scan to a Sequential Scan or hit buffer misses, while `pg_stat_activity` shows `wait_event_type` when blocked on row locks from uncommitted transactions."
3. **How have you used it?** "When our `orders` lookup jumped to 10s, we ran `EXPLAIN (ANALYZE, BUFFERS, SETTINGS)` on a replica and checked `pg_stat_activity` for queries running over 5 seconds, finding stale stats after a bulk import."
4. **What problems did you encounter?** "In PostgreSQL, heavy update/delete churn created dead tuples faster than autovacuum could clean, forcing index scans to wade through bloated pages."
5. **What alternatives did you consider?** "We considered adding a Redis cache in front of the query or throwing more vCPUs at the RDS instance."
6. **Why did you choose your solution?** "Running `ANALYZE`, fixing the index, and tuning autovacuum resolved the 10s regression at the source without extra caching layers or hardware spend."

---

### 22. Database CPU reaches 100% during peak hours. What steps would you take?

#### 🎙️ 2-Minute Verbal Script
> "When database CPU reaches 100%, the database is on the verge of connection timeouts and cascading application crashes.
> 
> **Emergency Incident Mitigation Protocol**:
> 1. **Immediate Kill of Runaway Queries**: Query `pg_stat_activity` / `SHOW FULL PROCESSLIST`, locate long-running analytical queries or unindexed scans, and terminate them using `pg_terminate_backend(pid)` or `KILL <id>`.
> 2. **Enable Read Replicas (CQRS Split)**: Direct all read-heavy traffic (`@Transactional(readOnly = true)`) to read replicas via Spring Routing DataSource / AWS Aurora Reader Endpoints.
> 3. **Implement Redis Caching for Hot Keys**: Cache the top 5 most frequently executed query results with short TTLs (30s) to absorb peak read spikes.
> 4. **Connection Pool Clamping**: If 500 app instances open 50 connections each, 25,000 DB connections cause severe CPU context thrashing. Put **AWS RDS Proxy** or **PgBouncer** in front to multiplex connections to a size matching `CPU Cores * 2`."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    CPU["DB CPU 100%"] --> Top["Top queries (pg_stat_statements)"]
    Top --> Opt["Index / rewrite / cache"]
    CPU --> Con["Connection storm -> pooler"]
    CPU --> Read["Offload reads to replicas"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's emergency database CPU saturation (100%) during peak traffic, risking connection timeouts and cascading service failure."
2. **How does it work internally?** "We inspect `pg_stat_statements` / `pg_stat_activity` to terminate runaway queries (`pg_terminate_backend`), route `@Transactional(readOnly = true)` traffic to read replicas, cache hot keys in Redis, and multiplex thousands of app connections through PgBouncer/RDS Proxy."
3. **How have you used it?** "During a peak-hour CPU spike, we killed two unindexed ad-hoc queries via `pg_terminate_backend(pid)`, put hot catalog lookups behind a 30s Redis TTL, and routed read-only endpoints to Aurora Reader replicas."
4. **What problems did you encounter?** "With 200 pods each opening 25 HikariCP connections, 5,000 idle/active DB connections caused severe Postgres context-switching overhead until we added RDS Proxy."
5. **What alternatives did you consider?** "We considered vertically scaling the primary instance immediately (which requires a failover/reboot)."
6. **Why did you choose your solution?** "Killing runaway queries, offloading reads to replicas, and multiplexing connections with RDS Proxy stabilized CPU in minutes without a primary failover."

---

### 23. Two transactions update the same row simultaneously. How would you handle concurrency?

#### 🎙️ 2-Minute Verbal Script
> "When two transactions modify the same row, database transaction isolation levels determine behavior:
> - Under **Read Committed**, Transaction B blocks on the row lock until Transaction A commits, then overwrites Transaction A's change (Lost Update).
> - Under **Repeatable Read / Serializable**, Transaction B throws a serialization failure (`could not serialize access due to concurrent update`).
> 
> **Production Solutions**:
> 1. **Optimistic Locking**: Best for high-read, low-write contention. Check `@Version` column.
> 2. **Pessimistic Locking (`SELECT ... FOR UPDATE`)**: Best for financial balance deductions where conflicts must queue sequentially.
> 3. **Atomic Delta SQL Updates**: Execute `UPDATE wallet SET balance = balance - 50 WHERE id = 1 AND balance >= 50`. The database engine applies row locks internally for microseconds, achieving maximum throughput."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    T1["Tx 1 update row"] --> Row["Same row"]
    T2["Tx 2 update row"] --> Row
    Row --> Opt["Optimistic: version check, retry loser"]
    Row --> Pes["Pessimistic: second waits for lock"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's row-level concurrency control when two transactions update the same record simultaneously."
2. **How does it work internally?** "Under `READ COMMITTED`, the second writer blocks on the row lock and then overwrites the first commit (Lost Update); we prevent that with `@Version` optimistic checks, `SELECT ... FOR UPDATE` pessimistic locks, or atomic delta SQL (`balance = balance - 50 WHERE balance >= 50`)."
3. **How have you used it?** "We use `@Version` on low-contention user/order entities, `SELECT ... FOR UPDATE` for multi-table financial settlements, and atomic delta `UPDATE`s for wallet debits."
4. **What problems did you encounter?** "Holding `SELECT ... FOR UPDATE` locks while making an external HTTP call inside the same transaction caused lock-wait timeouts across unrelated requests."
5. **What alternatives did you consider?** "We considered elevating the entire database to `SERIALIZABLE` isolation."
6. **Why did you choose your solution?** "Combining atomic SQL deltas for balance math with `@Version` for general entities prevents lost updates without `SERIALIZABLE` retry overhead."

---

### 24. A table has hundreds of millions of records. How would you improve performance?

#### 🎙️ 2-Minute Verbal Script
> "When a table grows to hundreds of millions of rows, standard B-Trees exceed memory (RAM) and queries become disk I/O bound.
> 
> **Database Scaling Playbook**:
> 1. **Horizontal Table Partitioning**: Partition the table by range (e.g., `PARTITION BY RANGE (created_at)`) into monthly or yearly tables. Query pruning skips all non-relevant partitions.
> 2. **Keyset (Cursor-Based) Pagination**: Replace `OFFSET 1000000 LIMIT 20` (which scans and discards 1M rows) with `WHERE id > :lastSeenId ORDER BY id ASC LIMIT 20` ($O(1)$ index seek).
> 3. **Covering Indexes**: Create composite indexes containing all queried columns (`INCLUDE` clause) to achieve Index-Only Scans without table page lookups.
> 4. **Cold Data Archiving**: Move records older than 1 year to AWS S3 Parquet / Apache Iceberg for BigQuery/Athena querying."

#### 💻 Partitioning & Keyset SQL
```sql
-- 1. Table Partitioning by Range
CREATE TABLE orders (
    id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    total_amount DECIMAL(10,2)
) PARTITION BY RANGE (created_at);

CREATE TABLE orders_2026_q1 PARTITION OF orders
    FOR VALUES FROM ('2026-01-01') TO ('2026-04-01');

-- 2. Fast Keyset Pagination (Avoids OFFSET)
SELECT id, customer_id, total_amount 
FROM orders 
WHERE customer_id = 101 AND id > 54829100 
ORDER BY id ASC 
LIMIT 20;
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Raw["Kafka / S3 Bronze"] --> Spark["Spark Streaming
(Salted Keys + Broadcast Small Tables)"]
    Spark --> Silver["Silver Iceberg / Delta (Z-Order Parquet)"]
    Silver --> Gold["Gold Aggregated Marts"]
    Gold --> Query["Athena / Databricks SQL (Partition Pruning)"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's scaling a multi-hundred-million-row table where B-Trees no longer fit in RAM and queries become disk-I/O bound."
2. **How does it work internally?** "Range partitioning (`PARTITION BY RANGE (created_at)`) lets the planner prune irrelevant partitions; keyset pagination (`WHERE id > :last`) avoids `OFFSET` scans; covering `INCLUDE` indexes enable Index-Only Scans; and cold data moves to S3 Parquet/Iceberg."
3. **How have you used it?** "On our 400M-row `orders` table, we partitioned by quarter (`orders_2026_q1`), switched list APIs to keyset pagination, and archived records older than 1 year to S3 Parquet."
4. **What problems did you encounter?** "Queries that forgot to include `created_at` in the `WHERE` clause couldn't partition-prune and scanned every child partition."
5. **What alternatives did you consider?** "We considered horizontal application-level sharding across multiple Postgres clusters."
6. **Why did you choose your solution?** "Native range partitioning + keyset pagination + S3 cold archiving gave us sub-20ms OLTP queries without the operational complexity of cross-shard joins and distributed transactions."

---

### 25. Optimistic or pessimistic locking for an inventory system — which one and why?

#### 🎙️ 2-Minute Verbal Script
> "In a high-contention flash sale (e.g., 10,000 users attempting to buy 50 iPhone units in 2 seconds), **Optimistic Locking fails catastrophically**.
> 
> **Why Optimistic Locking Fails Here**:
> With 10,000 concurrent updates on 50 units, 1 request succeeds and 9,999 fail with `OptimisticLockException`. If clients retry, it creates an exponential **Retry Storm**, saturating CPU and DB connections while accomplishing almost zero progress.
> 
> **The Optimal Solution**:
> 1. **Pessimistic Locking or Atomic SQL Decrement**: Use atomic database updates: `UPDATE inventory SET stock = stock - :qty WHERE item_id = :id AND stock >= :qty`.
> 2. **Redis In-Memory Pre-Allocation (High Scale)**: Decrement inventory in Redis using an atomic Lua script (`DECRBY`). Only forward successful allocations to Kafka for asynchronous DB persistence."

#### 💻 High-Throughput Redis Lua Script for Flash Sales
```lua
-- Atomically checks stock and decrements if available
local stock = tonumber(redis.call('get', KEYS[1]))
local requested = tonumber(ARGV[1])

if stock and stock >= requested then
    redis.call('decrby', KEYS[1], requested)
    return 1 -- SUCCESS
else
    return 0 -- OUT OF STOCK
end
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Q{"Inventory contention"} -->|"Low / many SKUs"| O["Optimistic + retry"]
    Q -->|"Hot SKU, flash sale"| P["Pessimistic or atomic decrement in Redis + DB reconcile"]
    O --> Why["No lock waits"]
    P --> Why2["Avoids retry storms"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's choosing the right locking strategy for inventory—optimistic locking collapses under flash-sale contention, so high-contention SKUs need atomic decrements or Redis pre-allocation."
2. **How does it work internally?** "With 10,000 buyers hitting 50 units, optimistic `@Version` fails 9,999 requests and triggers a retry storm; instead, atomic SQL (`stock = stock - :qty WHERE stock >= :qty`) or a Redis Lua `DECRBY` script serializes decrements in microseconds."
3. **How have you used it?** "For normal catalog SKUs we use `@Version`, and for flash-sale drops we pre-load stock into Redis and run an atomic Lua script that decrements stock and emits an order event to Kafka."
4. **What problems did you encounter?** "Using `@Version` during a product launch saturated HikariCP with 99% failed optimistic retries, and we had to reconcile Redis-to-DB stock if a downstream payment failed."
5. **What alternatives did you consider?** "We considered `SELECT ... FOR UPDATE` pessimistic locking on the primary DB for flash sales."
6. **Why did you choose your solution?** "Redis Lua pre-allocation handles tens of thousands of concurrent decrements in-memory with zero DB lock contention, while Kafka persists confirmed orders asynchronously."

---

# ☁️ Part 6: System Design, AWS & Production Reliability

---

### 26. API receives 100,000 requests/minute. How would you scale it?

#### 🎙️ 2-Minute Verbal Script
> "100,000 requests per minute is approximately **1,667 requests per second (RPS)** average, with peak spikes around **5,000 RPS**.
> 
> **End-to-End Architectural Blueprint**:
> 1. **Edge Tier**: Route traffic through **AWS CloudFront CDN** (for caching static responses) and **AWS WAF** (DDoS mitigation).
> 2. **Load Balancing & Compute Tier**: Route traffic via **Application Load Balancer (ALB)** across an **AWS ECS Fargate / EKS cluster** with Target Tracking Auto Scaling based on CPU (60%) and ALB RequestCountPerTarget.
> 3. **Application Tier**: Stateless Spring Boot instances with Java 21 Virtual Threads and embedded Caffeine L1 cache.
> 4. **Caching Tier**: Multi-node **Redis Cluster (AWS ElastiCache)** for distributed session and hot data caching.
> 5. **Database Tier**: **AWS Aurora PostgreSQL** with 1 Primary Writer and 2 Reader instances with Auto-scaling, sitting behind **RDS Proxy** for connection pooling."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["100k req/min (about 1,700/s)"] --> LB["Load balancer"]
    LB --> Pods["Stateless pods + HPA"]
    Pods --> Cache["Cache"]
    Pods --> DB[("DB + replicas")]
    Pods --> Async["Queue for heavy work"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's scaling a Spring Boot API to 100,000 req/min (~1,667 RPS average, ~5,000 RPS peak) across edge, compute, cache, and database tiers."
2. **How does it work internally?** "CloudFront/WAF absorbs static and malicious traffic, an ALB distributes load across auto-scaled stateless pods using Java 21 Virtual Threads, Caffeine + Redis Cluster absorb hot reads, and Aurora Primary/Readers sit behind RDS Proxy."
3. **How have you used it?** "In our high-traffic API tier we combined Target-Tracking HPA/ECS scaling, Caffeine L1 + ElastiCache Redis L2 caching, RDS Proxy connection pooling, and SQS/Kafka offloading for heavy async writes."
4. **What problems did you encounter?** "At 4,000 RPS, pod auto-scaling outran our DB `max_connections` until we introduced RDS Proxy, and cold-start pods caused brief latency spikes before we added pre-warming."
5. **What alternatives did you consider?** "We considered vertical scaling with huge monolith instances or sharding the primary database upfront."
6. **Why did you choose your solution?** "Stateless horizontal scaling with L1/L2 caching, read replicas, and RDS Proxy handles 5,000+ RPS cleanly with minimal operational complexity."

---

### 27. Users are abusing your API. How would you implement rate limiting?

#### 🎙️ 2-Minute Verbal Script
> "To prevent API abuse and DDoS attacks, we implement a **Distributed Token Bucket / Sliding Window Counter algorithm** at both the API Gateway and service layers.
> 
> **Implementation Architecture**:
> 1. **Key Identifier**: Rate limit by `API-Key` (authenticated users), `JWT Subject`, or Client IP (unauthenticated).
> 2. **Distributed Rate Limiting via Redis**: Use **Bucket4j with Redis** or a Redis Lua script executing an atomic sliding window counter.
> 3. **HTTP 429 Response Headers**: When a client exceeds limits, return `HTTP 429 Too Many Requests` with RFC standard headers:
>    - `X-RateLimit-Limit`: Maximum requests allowed per window.
>    - `X-RateLimit-Remaining`: Remaining request quota.
>    - `Retry-After`: Milliseconds before client can retry."

#### 💻 Production-Grade Spring Cloud Gateway Rate Limiter Config
```yaml
# application.yml
spring:
  cloud:
    gateway:
      routes:
        - id: payment_route
          uri: lb://payment-service
          predicates:
            - Path=/api/v1/payments/**
          filters:
            - name: RequestRateLimiter
              args:
                redis-rate-limiter.replenishRate: 100   # 100 tokens per second
                redis-rate-limiter.burstCapacity: 200   # Max 200 tokens burst
                key-resolver: "#{@userKeyResolver}"
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Request"] --> Key["Key: API key / user / IP"]
    Key --> TB["Token bucket (Redis Lua)"]
    TB -->|"Allowed"| Svc["Service"]
    TB -->|"Denied"| R429["429 + Retry-After"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's distributed API rate limiting using Token Bucket / Sliding Window algorithms in Redis to stop abuse and return `HTTP 429`."
2. **How does it work internally?** "Each request resolves a key (API key, JWT `sub`, or IP), runs an atomic Redis Lua script (like Spring Cloud Gateway's `RequestRateLimiter` or Bucket4j) to check/consume tokens, and emits `X-RateLimit-*` and `Retry-After` headers."
3. **How have you used it?** "We configured Spring Cloud Gateway's Redis `RequestRateLimiter` (`replenishRate: 100`, `burstCapacity: 200`) keyed by authenticated `userKeyResolver`, backed by AWS WAF IP rules at the edge."
4. **What problems did you encounter?** "Early on, an in-memory per-pod rate limiter let abusers multiply their quota by the number of pods, and NATed corporate IPs got unfairly throttled until we keyed by JWT subject."
5. **What alternatives did you consider?** "We considered relying solely on AWS WAF rate rules or API Gateway's built-in usage plans."
6. **Why did you choose your solution?** "Redis-backed Token Bucket at the gateway gives per-user burst tolerance and sub-millisecond distributed enforcement across all pods."

---

### 28. Redis crashes unexpectedly. How should your application behave?

#### 🎙️ 2-Minute Verbal Script
> "When Redis crashes, the application must **never crash or hard-fail customer traffic**. It must execute a **Resilient Fail-Open Strategy with Thundering Herd Protection**:
> 
> 1. **Fail-Open Policy**: Wrap Redis calls in a `try-catch` and Resilience4j Circuit Breaker. If Redis times out or throws `RedisConnectionException`, catch it, log a metric, and fall back to the primary database.
> 2. **Thundering Herd / Cache Stampede Protection**: If 10,000 concurrent threads bypass the dead cache and hit the database simultaneously, the DB will collapse. Protect the database using:
>    - **In-Memory Local L1 Cache (Caffeine)** with a 60-second TTL.
>    - **Semaphore / Singleflight Locks**: Allow only 1 thread per entity key to query the DB while other threads wait for the result."

#### 💻 Production-Grade Fallback with Cache Stampede Guard
```java
@Service
public class ProductService {

    @Autowired private StringRedisTemplate redisTemplate;
    @Autowired private ProductRepository productRepo;
    private final Cache<Long, ProductDTO> l1Cache = Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofSeconds(60))
        .maximumSize(10_000)
        .build();

    public ProductDTO getProduct(Long id) {
        // 1. Check L1 Memory Cache first (Survives Redis crash)
        ProductDTO l1Val = l1Cache.getIfPresent(id);
        if (l1Val != null) return l1Val;

        // 2. Try Redis with Fail-Open try-catch
        try {
            String redisVal = redisTemplate.opsForValue().get("product:" + id);
            if (redisVal != null) {
                ProductDTO dto = deserialize(redisVal);
                l1Cache.put(id, dto);
                return dto;
            }
        } catch (Exception ex) {
            log.warn("Redis unavailable, falling back to database for product {}", id);
        }

        // 3. Fallback to Database and populate L1
        ProductDTO dbVal = productRepo.findById(id).map(ProductDTO::new).orElse(null);
        if (dbVal != null) l1Cache.put(id, dbVal);
        return dbVal;
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Redis["Redis down"] --> Cb["Circuit breaker"]
    Cb --> DB["Fall back to DB with load limits"]
    Cb --> Deg["Degrade features, serve stale"]
    Rec["Warm cache gradually on recovery (no stampede)"] -.-> DB
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a Fail-Open Redis strategy with thundering-herd protection so a Redis crash degrades gracefully instead of taking down the database."
2. **How does it work internally?** "Requests check an in-process Caffeine L1 cache first, wrap Redis calls in a `try-catch` + Circuit Breaker to fail open on `RedisConnectionException`, and use singleflight/semaphore guards so only one thread per key hits the DB."
3. **How have you used it?** "In `ProductService`, we layered a 60-second `Caffeine` L1 cache in front of `StringRedisTemplate` with a fail-open `try-catch` fallback to `ProductRepository`."
4. **What problems did you encounter?** "During an ElastiCache failover before we added Caffeine L1, 10,000 concurrent requests bypassed Redis simultaneously and stampeded Postgres."
5. **What alternatives did you consider?** "We considered failing closed (returning 503s when Redis is down) or keeping all data in-memory without Redis."
6. **Why did you choose your solution?** "L1 Caffeine + fail-open Redis circuit breaking keeps customer traffic flowing during Redis outages while protecting the primary DB from stampedes."

---

### 29. EC2 needs secure access to S3. How would you configure it without storing credentials?

#### 🎙️ 2-Minute Verbal Script
> "Never store hardcoded `AWS_ACCESS_KEY_ID` and `AWS_SECRET_ACCESS_KEY` in properties files, environment variables, or Git repositories.
> 
> **Zero-Credential IAM Configuration**:
> 1. **AWS IAM Role & Instance Profile**: Create an IAM Role (e.g., `AppS3ReaderRole`) with a least-privilege policy allowing `s3:GetObject` on the specific bucket ARN.
> 2. **Attach to EC2**: Attach the IAM Role to the EC2 instance via an **Instance Profile**.
> 3. **AWS Security Token Service (STS) & IMDSv2**: The AWS SDK for Java uses the `DefaultCredentialsProvider` chain. It automatically queries the **EC2 Instance Metadata Service v2 (IMDSv2)** at `http://169.254.169.254/latest/meta-data/iam/security-credentials/`, fetching short-lived, auto-rotating temporary credentials.
> 4. **Application Code**: Simply instantiate `S3Client.create()`. The SDK handles authentication transparently."

#### 💻 Production-Grade AWS SDK v2 Code & IAM Policy
```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": ["s3:GetObject", "s3:PutObject"],
      "Resource": "arn:aws:s3:::my-production-bucket/*"
    }
  ]
}
```
```java
@Configuration
public class AwsS3Config {

    @Bean
    public S3Client s3Client() {
        // Automatically resolves credentials from EC2 Instance Profile IMDSv2
        return S3Client.builder()
            .region(Region.US_EAST_1)
            .credentialsProvider(DefaultCredentialsProvider.create())
            .build();
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    EC2["EC2 instance"] --> Prof["Instance profile (IAM role)"]
    Prof --> STS["Temporary credentials via IMDSv2"]
    STS --> S3["S3 with least-privilege policy"]
    No["No access keys in code or env"] -.-> EC2
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's zero-credential AWS S3 access from EC2 using IAM Roles, Instance Profiles, and IMDSv2 temporary STS tokens."
2. **How does it work internally?** "The EC2 Instance Profile attaches a least-privilege IAM Role (`s3:GetObject`, `s3:PutObject`), and `DefaultCredentialsProvider` in AWS SDK v2 fetches auto-rotating STS credentials from `169.254.169.254` via IMDSv2."
3. **How have you used it?** "We configure `S3Client.builder().credentialsProvider(DefaultCredentialsProvider.create())` in Spring Boot, attach an Instance Profile to EC2/ECS tasks, and enforce IMDSv2-only on our launch templates."
4. **What problems did you encounter?** "We had to explicitly enforce IMDSv2 (`HttpTokens=required`) after a security audit flagged SSRF risk on legacy IMDSv1, and set `hop-limit=2` for containerized workloads."
5. **What alternatives did you consider?** "We considered injecting rotated IAM user keys via Kubernetes Secrets or AWS Secrets Manager."
6. **Why did you choose your solution?** "IAM Roles + Instance Profiles eliminate static secret storage, rotation scripts, and leak blast radius completely."

---

### 30. A deployment causes increased latency. How would you find the root cause and roll back safely?

#### 🎙️ 2-Minute Verbal Script
> "When a production deployment triggers a latency spike, the primary objective is **Mean Time to Recovery (MTTR)**—mitigate first, diagnose deeply second.
> 
> **Deployment Latency Incident Protocol**:
> 1. **Automated Canary Analysis & Immediate Rollback**: If using Blue/Green or Canary deployments (via Argo Rollouts / AWS CodeDeploy), check the automated health metrics. If p99 latency exceeds 500ms or error rates exceed 1%, immediately roll back traffic 100% to the previous stable revision.
> 2. **Differential APM Trace Comparison**: In Datadog/Dynatrace/Grafana, compare the service latency flamegraph of the new deployment against the previous build:
>    - Did database query duration spike? (Missing index in migration, N+1 query regression).
>    - Did JVM GC pause time spike? (Memory leak or high allocation rate in new code).
>    - Did lock contention increase? (Synchronized block or database row locks).
> 3. **Thread Dump & Async-Profiler Analysis**: On a canary pod, run `async-profiler` to identify CPU flamegraph hotspots or lock bottlenecks before destroying the container."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Dep["Deploy"] --> Alert["Latency up"]
    Alert --> Cmp["Compare metrics before / after + traces"]
    Cmp --> RB["Rollback to previous digest"]
    RB --> RCA["Root cause in staging, add canary + SLO gate"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a deploy-triggered latency incident playbook prioritizing fast MTTR via canary rollback before deep root-cause profiling."
2. **How does it work internally?** "Automated Canary Analysis (Argo Rollouts / CodeDeploy) watches P99 latency and error SLOs to roll back 100% of traffic to the previous digest, while differential APM flamegraphs and `async-profiler` isolate new slow queries, GC spikes, or lock hotspots."
3. **How have you used it?** "When a deploy pushed P99 from 120ms to 900ms, we rolled back traffic in under 2 minutes via Argo Rollouts, compared before/after Datadog traces, and spotted an accidental N+1 query in the new release."
4. **What problems did you encounter?** "In an earlier incident, engineers spent 25 minutes debugging live pods before rolling back, extending customer impact unnecessarily."
5. **What alternatives did you consider?** "We considered SSHing in to tweak feature flags or hot-patching the jar in place."
6. **Why did you choose your solution?** "Rolling back to the last known-good digest restores SLOs immediately, and differential APM + `async-profiler` lets us fix the regression safely in staging."

---

## 🏆 Summary Checklist for Scenario Interviews

| # | Scenario Domain | Core Principle / Silver Bullet |
|---|---|---|
| **1-5** | **Java & Concurrency** | Use `ConcurrentHashMap`, Idempotency keys, Bounded ThreadPools/Virtual Threads, and Atomic DB expressions. |
| **6-10** | **Spring Boot & JPA** | Profile via `/actuator/startup`, Event-driven cycle breaking, `JOIN FETCH`/DTO projections, and `-XX:+HeapDumpOnOutOfMemoryError`. |
| **11-15** | **Microservices** | Circuit Breakers, Bulkheads, 2-Phase Idempotency tables, W3C Distributed Tracing, and Protocol optimization. |
| **16-20** | **Apache Kafka** | Idempotent consumers, Salted partition keys, Non-blocking retry topics/DLQ, and Partition-keyed ordering. |
| **21-25** | **Databases & SQL** | `EXPLAIN (ANALYZE, BUFFERS)`, Connection pooling via PgBouncer/RDS Proxy, Range Partitioning, and Redis Lua pre-allocation. |
| **26-30** | **System Design & AWS** | Auto-scaled ECS/Fargate, Redis sliding window rate limiters, Fail-open caching, and IAM EC2 Instance Profiles. |
