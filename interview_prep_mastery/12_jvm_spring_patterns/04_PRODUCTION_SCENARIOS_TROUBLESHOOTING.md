# 🚨 Module 12 - Part 4: Real-World Java Production Scenarios & Incident Triage
### The 10 "What Would You Do?" Senior & Staff Backend Interview Scenarios

> **Why Candidates Fail**: Knowing *what* a concept is (definitions of GC, threads, locks, Kafka, indexes) gets you past junior screenings. Senior and Staff interviewers evaluate **what you would actually do** when production is burning, latency spikes, data corrupts, or threads lock up. 
> 
> Every scenario below provides:
> 1. **🎯 60–90 Second Verbal Delivery**: The exact spoken answer that conveys battle-tested production leadership.
> 2. **🏗️ Architecture / Triage Flow Diagram**: Mermaid visual representing the system failure mode.
> 3. **🔍 Deep-Dive Diagnostic Runbook**: Exact CLI commands (`jstack`, `jcmd`, `top -H`, `EXPLAIN ANALYZE`), APM metrics, and log queries.
> 4. **💻 Production-Grade Code & Config Remediations**: Spring Boot, Java 21, HikariCP, Kafka, Resilience4j, and SQL fixes.
> 5. **🚩 Red Flags vs. Senior Green Flags**: What gets candidates rejected vs. hired.

---

## 🧭 Navigation Matrix

| # | Production Scenario | Primary Bottleneck Domain | Key Tools & Patterns |
|---|---|---|---|
| **1** | [API Suddenly Becomes Slow](#scenario-1-your-api-suddenly-becomes-slow-what-do-you-check-first) | Traffic / Latency / Downstream | Golden Signals, APM Trace Waterfall, HikariCP, GC |
| **2** | [CPU Normal, Response Time High](#scenario-2-cpu-is-normal-but-response-time-is-high-where-could-the-bottleneck-be) | Off-CPU Blocking / Thread Contention | `jstack`, Socket I/O, DB Pool Exhaustion, Thread States |
| **3** | [Two Users Update Same Record](#scenario-3-two-users-update-the-same-record-simultaneously-how-do-you-prevent-data-loss) | Concurrency & Data Consistency | Optimistic Locking (`@Version`), Pessimistic Write, Redisson |
| **4** | [Too Many Threads Under Heavy Traffic](#scenario-4-your-application-creates-too-many-threads-under-heavy-traffic-what-happens) | OS / JVM Resource Saturation | Context Switch Thrashing, Native OOM, Virtual Threads |
| **5** | [Memory Growth Even After GC](#scenario-5-a-java-service-keeps-consuming-memory-even-after-gc-what-would-you-investigate) | Heap Leaks & Off-Heap Native Memory | Heap Dumps, Eclipse MAT, NMT (`-XX:NativeMemoryTracking`) |
| **6** | [DB Query Suddenly Takes 10 Seconds](#scenario-6-one-database-query-suddenly-takes-10-seconds-in-production-whats-your-debugging-approach) | Database Indexing / Locks / Skew | `EXPLAIN ANALYZE`, Parameter Sniffing, Lock Contention, Stats |
| **7** | [Kafka Consumer Processes Duplicate Message](#scenario-7-your-kafka-consumer-processes-the-same-message-twice-how-do-you-handle-it) | Distributed Systems Messaging | Idempotent Consumer, DB Unique Constraint, Poll Tuning |
| **8** | [Third-Party API Degradation](#scenario-8-a-third-party-api-becomes-slow-how-do-you-stop-it-from-affecting-your-service) | Cascading Failures & Timeouts | Resilience4j Circuit Breaker, Bulkhead, Strict Timeouts |
| **9** | [Works in Staging, Fails in Production](#scenario-9-your-application-works-perfectly-in-staging-but-fails-in-production-what-do-you-compare) | Environment & Scale Parity | Data Cardinality, Config Drift, Connection Pools, Topology |
| **10** | [Production Issue with No Exceptions](#scenario-10-a-production-issue-has-no-obvious-exception-in-the-logs-what-do-you-check-next) | Silent Failures & Infrastructure | Actuator Loggers, APM Spans, Ingress/ALB, OOMKilled Pods |

---

## Scenario 1: Your API suddenly becomes slow. What do you check first?

### 🎯 1-Minute Verbal Pitch for Interviews
> When an API suddenly slows down, restarting blindly destroys the crime scene. I anchor my triage on Google’s Four Golden Signals: Latency, Traffic, Errors, and Saturation. First, I narrow the blast radius—is this hitting every endpoint or one route, a single pod, an availability zone, or a specific tenant? Next, I open APM distributed tracing in Datadog or Jaeger and inspect the P99 trace waterfall. Within seconds, that reveals whether time is spent in application logic, a slow database query, or a stalled downstream call. In parallel, I check host CPU and memory, JVM Stop-the-World GC pauses, and HikariCP metrics like hikaricp.connections.pending to see if Tomcat threads are queuing behind database contention. Finally, I check our last 30 minutes of deployments, canary rollouts, and feature flags—if anything changed, we roll back first and investigate in staging.

### 🏗️ Diagnostic Waterfall Diagram
```mermaid
flowchart TD
    A["API Latency Spike Alert (P99 > 2s)"] --> B{"Scope & Blast Radius"}
    B -->|All Endpoints & Pods| C["Check Ingress / Network / DB Saturation"]
    B -->|Single Endpoint| D["Inspect APM Trace Waterfall"]
    
    D --> E{"Where is time spent?"}
    E -->|Database Span 80%+| F["Slow Query / DB Lock Contention / Connection Pool Starvation"]
    E -->|Downstream HTTP Span 80%+| G["Third-Party Service Timeout / Cascading Failure"]
    E -->|Application Span 80%+| H["JVM Garbage Collection Pause / Thread Lock Contention"]
    
    C --> I["Check Recent Deployments / Feature Flags"]
    I -->|Recent Deployment Found| J["⚡ IMMEDIATE CANARY ROLLBACK"]
    I -->|No Deployments| K["Check Traffic Spike (DDoS, Flash Sale, Retry Storm)"]
```

### 🔍 Systematic Triage Runbook
1. **Scope and Blast Radius**:
   - Check API Gateway / ALB access metrics: did incoming RPS spike 5x (traffic surge/retry storm)?
   - Compare pod-to-pod metrics: is only pod-3 failing while pod-1 and pod-2 are healthy (bad node/memory leak)?
2. **APM Trace Waterfall**:
   - Trace P99 latency: Look at span breakdowns. 
   - `HTTP POST /checkout` (2,400ms) $\to$ `HikariPool.getConnection()` (1,800ms) $\to$ indicates connection pool exhaustion!
3. **JVM Runtime Metrics (Actuator & Prometheus)**:
   - `jvm.gc.pause`: Are G1GC mixed collections stalling for 800ms?
   - `jvm.threads.live`: Are active threads hitting Tomcat's `max-threads` (200)?
   - `hikaricp.connections.active` vs `hikaricp.connections.pending`: If pending $> 0$, threads are queued waiting for DB connections.
4. **Fast Mitigation**:
   - If a deployment coincided: **Rollback immediately**.
   - If traffic surge: Enable rate limiting / load shedding at the API gateway.

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a structured, evidence-first triage loop built around the Four Golden Signals—latency, traffic, errors, and saturation—so we isolate a slow API before anyone restarts a pod."
2. **How does it work internally?** "Distributed tracing stitches OpenTelemetry span timings across the gateway, JVM, and database, while Micrometer exposes `hikaricp.connections.pending` and `jvm.gc.pause` to show whether threads are computing, garbage-collecting, or queued."
3. **How have you used it?** "In our production checkout service, a P99 trace waterfall showed 1.8 seconds of a 2.4-second call sitting inside `HikariPool.getConnection()`, which immediately pointed us to a slow query holding connections rather than CPU starvation."
4. **What problems did you encounter?** "Early on, engineers restarted pods during spikes, which wiped out live thread dumps and heap state; we also had unindexed spans that hid downstream timeouts."
5. **What alternatives did you consider?** "We tried auto-scaling pods on CPU first, and we also considered throwing a cache in front of the endpoint without profiling the trace."
6. **Why did you choose your solution?** "Scaling pods didn't help when the database connection pool was the bottleneck—our trace-plus-Actuator runbook let us roll back a bad query in under three minutes with zero guesswork."

---

## Scenario 2: CPU is normal, but response time is high. Where could the bottleneck be?

### 🎯 1-Minute Verbal Pitch for Interviews
> Normal CPU paired with high latency is the classic signature of an Off-CPU bottleneck: threads are not burning compute—they are parked waiting on I/O or locks. I immediately hunt four suspects. First, database pool exhaustion, where Tomcat workers block in HikariPool.getConnection() because all 10 connections are busy, stalling up to the 30-second connectionTimeout. Second, synchronous downstream HTTP or gRPC calls missing tight read timeouts. Third, lock contention—threads queuing behind a synchronized block, a ReentrantLock, or a database row lock like SELECT ... FOR UPDATE. Fourth, thread pool queue saturation in the OS backlog or Tomcat executor queue. Instead of guessing, I capture three thread dumps 5 seconds apart with jstack or jcmd. Seeing 150 threads in WAITING (parking) inside HikariPool.getConnection() or SocketInputStream.socketRead0 pinpoints the exact bottleneck without touching production code.

### 🏗️ Thread State Off-CPU Visualization
```mermaid
sequenceDiagram
    participant Client
    participant TomcatThread as Tomcat Worker Thread
    participant Pool as HikariCP Connection Pool (Max=10)
    participant Database as PostgreSQL
    
    Client->>TomcatThread: HTTP GET /orders/summary
    Note over TomcatThread: CPU active (0.5ms) - Parse request
    TomcatThread->>Pool: getConnection()
    Note over Pool: All 10 connections in use by long queries!
    Note over TomcatThread: 🛑 THREAD BLOCKED (Off-CPU) State: WAITING (parking)
    Note over TomcatThread: Waits 10,000ms until timeout or release
    Pool-->>TomcatThread: Connection granted after 8,500ms
    TomcatThread->>Database: Execute query (15ms)
    Database-->>TomcatThread: Return result
    TomcatThread-->>Client: 200 OK (Total Latency: 8,515ms, CPU used: < 1%)
```

### 🔍 Diagnostic Commands & Thread Dump Inspection
```bash
# Capture 3 thread dumps spaced 5 seconds apart
jcmd <PID> Thread.print > threaddump_1.txt
sleep 5
jcmd <PID> Thread.print > threaddump_2.txt
sleep 5
jcmd <PID> Thread.print > threaddump_3.txt

# Search for threads parked on HikariCP pool
grep -A 5 "HikariPool.getConnection" threaddump_1.txt

# Search for threads blocked on network socket read
grep -A 5 "java.net.SocketInputStream.socketRead0" threaddump_1.txt
```

#### Typical Thread Dump Finding:
```text
"http-nio-8080-exec-42" #128 daemon prio=5 os_prio=0 cpu=12.4ms elapsed=420s tid=0x00007f nid=0x4a12 waiting on condition [0x00007f]
   java.lang.Thread.State: TIMED_WAITING (parking)
	at jdk.internal.misc.Unsafe.park(java.base@21.0.1/Native Method)
	- parking to wait for  <0x0000000712345678> (a java.util.concurrent.locks.AbstractQueuedSynchronizer$ConditionObject)
	at com.zaxxer.hikari.pool.HikariPool.getConnection(HikariPool.java:188)
```
**Interpretation**: The thread consumed barely 12ms of CPU time over 420 seconds of lifetime, but was parked waiting on HikariCP. 

### 💻 Code Fix: Asynchronous I/O and Sized Pools
```properties
# Fix: Tune HikariCP connection timeout from 30s default to 3s fail-fast
spring.datasource.hikari.connection-timeout=3000
spring.datasource.hikari.maximum-pool-size=30
spring.datasource.hikari.leak-detection-threshold=4000
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's an off-CPU bottleneck where Tomcat worker threads are parked waiting on I/O, locks, or pool leases instead of burning CPU cycles."
2. **How does it work internally?** "When `HikariPool.getConnection()` or `SocketInputStream.socketRead0()` blocks, the OS deschedules the thread into `WAITING` or `TIMED_WAITING` via `Unsafe.park()`, so host CPU stays low while request latency climbs."
3. **How have you used it?** "We ran `jcmd <PID> Thread.print` three times five seconds apart during an incident and found 150 threads parked on `HikariPool.getConnection()`, then dropped `connection-timeout` to 3 seconds and turned on `leak-detection-threshold=4000`."
4. **What problems did you encounter?** "Before we tuned `connection-timeout` down from the 30-second default, slow queries silently backed up all 200 Tomcat threads and triggered 504s across unrelated endpoints."
5. **What alternatives did you consider?** "We considered bumping Tomcat `max-threads` and scaling out more pods, or switching the whole service to WebFlux."
6. **Why did you choose your solution?** "Adding Tomcat threads only increased database contention—capturing thread dumps and failing fast on HikariCP exposed the real leak without a full reactive rewrite."

---

## Scenario 3: Two users update the same record simultaneously. How do you prevent data loss?

### 🎯 1-Minute Verbal Pitch for Interviews
> Two concurrent writes overwriting each other is the classic Lost Update Anomaly, and solving it cleanly means matching your locking strategy to contention. In 90% of web workloads with high reads and moderate writes, I use Optimistic Locking via JPA's @Version column. The SQL update checks the version—UPDATE account SET balance = ?, version = version + 1 WHERE id = ? AND version = ?—and throws OptimisticLockException if another commit won, letting us notify the user or retry with exponential backoff. Under extreme contention, like flash-sale inventory decrements, optimistic retries trigger storms. There, I use Atomic In-Database Operations—UPDATE inventory SET stock = stock - 1 WHERE id = ? AND stock > 0—relying on the database row latch with zero app-level locking overhead. For cross-service workflows, a Redis Distributed Lock via Redisson with a lease TTL enforces single-writer exclusivity.

### 🏗️ Optimistic vs. Pessimistic Locking Flow
```mermaid
sequenceDiagram
    participant UserA as User A (Browser)
    participant UserB as User B (Browser)
    participant App as Spring Boot Service
    participant DB as PostgreSQL Database
    
    UserA->>App: Read Order No. 100 (version=1, status=DRAFT)
    UserB->>App: Read Order No. 100 (version=1, status=DRAFT)
    
    UserA->>App: Submit Update (status=CONFIRMED, version=1)
    App->>DB: UPDATE orders SET status='CONFIRMED', version=2 WHERE id=100 AND version=1
    Note over DB: Rows affected = 1 (SUCCESS)
    DB-->>App: OK
    App-->>UserA: 200 OK
    
    UserB->>App: Submit Update (status=CANCELLED, version=1)
    App->>DB: UPDATE orders SET status='CANCELLED', version=2 WHERE id=100 AND version=1
    Note over DB: Rows affected = 0 (VERSION MISMATCH!)
    DB-->>App: Rows affected = 0
    Note over App: Throws OptimisticLockException
    App-->>UserB: 409 Conflict: "Record was modified by another user. Please refresh."
```

### 💻 Production Implementation Patterns

#### Pattern 1: JPA Optimistic Locking with `@Retryable`
```java
@Entity
@Table(name = "accounts")
public class Account {
    @Id
    private Long id;
    private BigDecimal balance;

    @Version
    private Long version; // Managed automatically by Hibernate
}

@Service
public class AccountService {
    @Autowired
    private AccountRepository accountRepo;

    @Retryable(
        retryFor = {OptimisticLockException.class, ObjectOptimisticLockingFailureException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 100, multiplier = 2.0, random = true)
    )
    @Transactional
    public void deposit(Long accountId, BigDecimal amount) {
        Account account = accountRepo.findById(accountId)
            .orElseThrow(() -> new EntityNotFoundException("Account not found"));
        account.setBalance(account.getBalance().add(amount));
        accountRepo.save(account);
    }
}
```

#### Pattern 2: Atomic SQL Update (Zero Retry Overhead)
```java
@Repository
public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    @Modifying
    @Query("UPDATE Inventory i SET i.stock = i.stock - :quantity " +
           "WHERE i.id = :id AND i.stock >= :quantity")
    int decrementStockAtomic(@Param("id") Long id, @Param("quantity") int quantity);
}
// Service checks: if (rowsUpdated == 0) throw new InsufficientStockException();
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's preventing the lost-update anomaly when two concurrent transactions read the same row and try to overwrite each other's changes."
2. **How does it work internally?** "JPA `@Version` appends `AND version = ?` to the `UPDATE` and throws `OptimisticLockException` if zero rows match, whereas an atomic `UPDATE ... WHERE stock >= :quantity` lets the database's row latch serialize the decrement in one round trip."
3. **How have you used it?** "In our account service we paired `@Version` with `@Retryable` exponential backoff for normal profile/balance updates, and used an atomic `@Modifying` query for flash-sale inventory decrements."
4. **What problems did you encounter?** "When we first used `@Version` on a hot SKU during a flash sale, hundreds of threads hit `OptimisticLockException` simultaneously and created a retry storm."
5. **What alternatives did you consider?** "We looked at Java `synchronized` methods (useless across multiple pods) and `SELECT ... FOR UPDATE` pessimistic locks everywhere."
6. **Why did you choose your solution?** "Matching the mechanism to contention gave us the best of both worlds: optimistic locking keeps reads fast on normal rows, while atomic SQL updates eliminate retry storms on hot inventory."

---

## Scenario 4: Your application creates too many threads under heavy traffic. What happens?

### 🎯 1-Minute Verbal Pitch for Interviews
> More threads do not equal more throughput—unbounded thread creation triggers a three-layer collapse. First, CPU context switching thrashes: cores spend their cycles swapping registers, flushing caches, and running the OS scheduler until CPU hits 100% while useful throughput drops to zero. Second, native memory runs out: each Java platform thread reserves an off-heap stack, typically 1MB via -Xss, so 3,000 threads burn 3 GB outside the JVM heap and crash with java.lang.OutOfMemoryError: unable to create new native thread. Third, 3,000 concurrent threads stampede HikariCP, exhaust database connections, and hit OS file descriptor limits with Too many open files. To prevent this, I enforce bounded thread pools, bounded queues, and backpressure policies like CallerRunsPolicy. And for heavy I/O workloads on Java 21+, I migrate to Virtual Threads from Project Loom, decoupling concurrency from OS threads.

### 🏗️ Thread Saturation & Context Switching Breakdown
```mermaid
graph LR
    subgraph TrafficSpike ["Surge: 10,000 Requests"]
        R1["Req 1"]
        R2["Req 2"]
        R3["... Req 10,000"]
    end

    subgraph UnboundedThreads ["Unbounded Thread Creation (new Thread() / CachedThreadPool)"]
        T1["Thread 1 (1MB Stack)"]
        T2["Thread 2 (1MB Stack)"]
        T3["Thread 3000 (1MB Stack)"]
    end

    subgraph FailurePoints ["Cascading Collapse"]
        F1["💥 OS Context Switch Storm (CPU 100% in sys/kernel)"]
        F2["💥 OOM: unable to create new native thread"]
        F3["💥 OS Error: Too many open files / ulimit breach"]
        F4["💥 HikariCP Connection Starvation"]
    end

    TrafficSpike --> UnboundedThreads
    UnboundedThreads --> F1
    UnboundedThreads --> F2
    UnboundedThreads --> F3
    UnboundedThreads --> F4
```

### 🔍 Diagnostic Metrics to Monitor
- `vmstat 1`: Check the `cs` (context switches) column. Normal is 5,000–20,000/sec; during a thread storm, `cs` spikes to 200,000+/sec while `sy` (system CPU) spikes above 40%.
- `ulimit -u`: Maximum user process/thread limit set by the OS.

### 💻 Production Hardening Configuration

#### Proper Bounded Executor
```java
@Configuration
public class ThreadPoolConfig {

    @Bean("orderProcessingExecutor")
    public ExecutorService orderProcessingExecutor() {
        int corePool = Runtime.getRuntime().availableProcessors() * 2;
        int maxPool = corePool * 4;
        
        return new ThreadPoolExecutor(
            corePool,
            maxPool,
            60L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1000), // STRICT BOUND: Never use LinkedBlockingQueue without capacity
            new ThreadFactoryBuilder().setNameFormat("order-proc-%d").build(),
            new ThreadPoolExecutor.CallerRunsPolicy() // Graceful backpressure: runs in caller thread to slow ingestion
        );
    }
}
```

#### Java 21 Virtual Threads (Spring Boot 3.2+)
```properties
# Enable lightweight virtual threads for web request handling and async tasks
spring.threads.virtual.enabled=true
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's thread saturation—spawning so many OS platform threads under load that context switching, off-heap `-Xss` stacks, and file descriptors collapse the JVM."
2. **How does it work internally?** "Each platform thread reserves roughly 1MB of native stack memory and forces the kernel scheduler to swap registers and flush CPU caches; on Java 21+, Virtual Threads instead park their lightweight continuations in heap and unmount from carrier threads during blocking I/O."
3. **How have you used it?** "In our order-processing service we replaced an unbounded `CachedThreadPool` with a bounded `ThreadPoolExecutor` backed by `ArrayBlockingQueue(1000)` and `CallerRunsPolicy`, and enabled `spring.threads.virtual.enabled=true` on our I/O-heavy Spring Boot 3.2 services."
4. **What problems did you encounter?** "We hit `OutOfMemoryError: unable to create new native thread` at 3,000 threads before bounding our pools, and with virtual threads we had to watch out for `synchronized` blocks pinning carrier threads on JDK 21."
5. **What alternatives did you consider?** "We considered bumping `-Xss` down to 256KB and raising `ulimit -u`, or rewriting the pipeline in Project Reactor."
6. **Why did you choose your solution?** "Bounded pools with `CallerRunsPolicy` give us predictable backpressure today, and Virtual Threads let us scale blocking JDBC/HTTP calls without the complexity of reactive debugging."

---

## Scenario 5: A Java service keeps consuming memory even after GC. What would you investigate?

### 🎯 1-Minute Verbal Pitch for Interviews
> When memory climbs past Garbage Collection, the first question is where the leak lives: inside the JVM Heap or in Off-Heap Native Memory. I compare JVM heap telemetry against the container's OS RSS using ps aux or top. If the heap stays full after Full GCs, I capture a live dump with jcmd <PID> GC.heap_dump /tmp/heap.hprof and inspect the Dominator Tree and Leak Suspects Report in Eclipse MAT. The usual culprits are unbounded static collections acting as caches, ThreadLocal variables left on pooled threads, or unclosed streams and listeners. Conversely, if heap usage stays healthy at 500MB while OS Resident Set Size climbs until Kubernetes kills the pod with OOMKilled Exit Code 137, the leak is off-heap. I enable -XX:NativeMemoryTracking=detail and audit Metaspace classloader leaks from CGLIB, Groovy, or reflection, unfreed Netty or NIO direct byte buffers, and native JNI or RocksDB malloc() leaks.

### 🏗️ Memory Anatomy & Leak Triage Flow
```mermaid
flowchart TD
    A["Memory Keeps Growing Alert"] --> B{"Is Heap or Off-Heap leaking?"}
    B -->|"Heap High after Full GC (GC logs flatline at top)"| C["Heap Leak Triage"]
    B -->|"Heap Low, but Container RSS Growing until OOMKilled"| D["Off-Heap / Native Leak Triage"]

    C --> E["Capture Heap Dump via jcmd"]
    E --> F["Analyze in Eclipse MAT"]
    F --> G["Identify Dominator Tree Roots: Static Maps, ThreadLocals, Unclosed Resources"]

    D --> H["Enable Native Memory Tracking (-XX:NativeMemoryTracking=summary)"]
    H --> I{"Inspect NMT Sections"}
    I -->|Metaspace High| J["Classloader Leak / Dynamic CGLIB Proxies"]
    I -->|Internal / Direct Byte Buffers High| K["Netty Off-Heap Buffers Unreleased"]
    I -->|NMT Doesn't Account for RSS| L["Native C Library (JNI / glibc malloc fragmentation)"]
```

### 🔍 Diagnostic Runbook Commands
```bash
# 1. Inspect live histogram of top 20 memory-consuming classes
jcmd <PID> GC.class_histogram | head -n 25

# 2. Capture a live heap dump
jcmd <PID> GC.heap_dump /var/log/heap_dump.hprof

# 3. For off-heap diagnosis, launch JVM with:
# -XX:NativeMemoryTracking=summary

# 4. Compare NMT baseline vs current state
jcmd <PID> VM.native_memory baseline
# (wait 30 minutes while memory grows)
jcmd <PID> VM.native_memory detail.diff
```

### 💻 Code Example: The Classic ThreadLocal Leak & Solution
```java
// ❌ LEAK: Retained by Tomcat pooled thread indefinitely
public class UserContextHolder {
    private static final ThreadLocal<UserContext> context = new ThreadLocal<>();
    public static void set(UserContext u) { context.set(u); }
    public static UserContext get() { return context.get(); }
    // No remove()! When thread returns to pool, context survives forever!
}

// ✅ FIXED: Always clean up in a Servlet Filter / HandlerInterceptor finally block
public class ContextCleanupFilter implements Filter {
    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) 
            throws IOException, ServletException {
        try {
            UserContextHolder.set(extractUser(req));
            chain.doFilter(req, res);
        } finally {
            UserContextHolder.clear(); // Mandatory: context.remove()
        }
    }
}
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a memory leak where live references—either inside the JVM heap or in off-heap native memory—survive Full GCs until the container hits `OOMKilled`."
2. **How does it work internally?** "Heap leaks pin objects to GC roots like static maps or `ThreadLocal` slots on pooled Tomcat threads, while off-heap leaks grow Netty direct buffers, Metaspace classloaders, or JNI `malloc()` arenas outside `-Xmx`."
3. **How have you used it?** "When a service kept getting `Exit Code 137` with a flat heap graph, we turned on `-XX:NativeMemoryTracking=summary` and diffed `jcmd <PID> VM.native_memory detail.diff`, and for heap leaks we took `.hprof` dumps via `jcmd` into Eclipse MAT."
4. **What problems did you encounter?** "A missing `ThreadLocal.remove()` in a servlet filter silently pinned user session objects on pooled threads for days, and in another service CGLIB proxy generation leaked Metaspace."
5. **What alternatives did you consider?** "We initially tried raising `-Xmx` and switching from G1GC to ZGC, which only delayed the crash."
6. **Why did you choose your solution?** "Separating heap from RSS first and using MAT Dominator Tree plus NMT diffs pinpointed the exact root cause in one afternoon instead of masking it with bigger pods."

---

## Scenario 6: One database query suddenly takes 10 seconds in production. What's your debugging approach?

### 🎯 1-Minute Verbal Pitch for Interviews
> A query does not jump to 10 seconds at random—something shifted underneath it. I run a five-step forensic check. First, I pull the exact SQL and bind parameters from the Slow Query Log or APM trace. Second, I run EXPLAIN ANALYZE on a read-replica to see if the planner flipped from an Index Scan to a Sequential or Full Table Scan, or if Estimated versus Actual Rows diverge due to stale statistics. Third, I test for parameter sniffing and data skew—perhaps a massive enterprise tenant with 10 million rows destroyed index selectivity. Fourth, I separate execution time from lock waits by checking SHOW ENGINE INNODB STATUS in MySQL or pg_stat_activity and pg_locks in PostgreSQL for uncommitted transactions holding row locks. Finally, I audit recent DDL and code changes for dropped indexes, missed autovacuum thresholds, or functions like WHERE DATE(created_at) = ... disabling the index.

### 🏗️ Query Regression Diagnostic Tree
```mermaid
flowchart TD
    A["Query Takes 10s Alert"] --> B["Extract Exact SQL & Bind Params from Slow Log"]
    B --> C["Run EXPLAIN (ANALYZE, BUFFERS)"]
    
    C --> D{"Explain Output Findings"}
    D -->|"Seq Scan instead of Index Scan"| E{"Why was Index ignored?"}
    E -->|"Function on column: WHERE UPPER(email)"| F["Create Functional Index / Rewrite Query"]
    E -->|"Stale Optimizer Statistics"| G["Run ANALYZE TABLE / Update Statistics"]
    E -->|"Implicit Type Conversion (VARCHAR vs INT)"| H["Fix Application Parameter Binding Types"]
    
    D -->|"Index Scan used, but Buffer Misses high"| I["Cold Data / Buffer Pool Eviction"]
    
    C --> J{"Execution Time vs Wait Time"}
    J -->|"Execution time is 5ms, Wait time is 9.99s"| K["Row Lock / Table Lock Contention"]
    K --> L["Check pg_locks / SHOW ENGINE INNODB STATUS for Blocking Transaction"]
```

### 🔍 Practical Diagnostic Queries (PostgreSQL & MySQL)
```sql
-- PostgreSQL: Find blocking queries
SELECT 
    blocked_locks.pid     AS blocked_pid,
    blocking_locks.pid    AS blocking_pid,
    blocked_activity.query AS blocked_statement,
    blocking_activity.query AS current_statement_in_blocking_process
FROM  pg_catalog.pg_locks         blocked_locks
JOIN pg_catalog.pg_stat_activity blocked_activity ON blocked_activity.pid = blocked_locks.pid
JOIN pg_catalog.pg_locks         blocking_locks 
    ON blocking_locks.locktype = blocked_locks.locktype
    AND blocking_locks.database IS NOT DISTINCT FROM blocked_locks.database
    AND blocking_locks.relation IS NOT DISTINCT FROM blocked_locks.relation
    AND blocking_locks.pid != blocked_locks.pid
JOIN pg_catalog.pg_stat_activity blocking_activity ON blocking_activity.pid = blocking_locks.pid
WHERE NOT blocked_locks.granted;
```

### 💻 Code Fix: Avoiding Index Invalidation
```sql
-- ❌ BAD: Function on indexed column forces Full Table Scan
SELECT id, amount FROM orders 
WHERE DATE(created_at) = '2026-10-11';

-- ✅ OPTIMIZED: Sargs-compliant range scan uses idx_orders_created_at
SELECT id, amount FROM orders 
WHERE created_at >= '2026-10-11 00:00:00' 
  AND created_at <  '2026-10-12 00:00:00';
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a query latency regression where a previously fast SQL statement suddenly stalls for seconds due to a plan flip, stale stats, data skew, or lock contention."
2. **How does it work internally?** "The query planner picks a Sequential Scan over an Index Scan when a function like `DATE(created_at)` breaks sargability, stats go stale, or a skewed tenant makes the optimizer expect fewer rows; alternatively, `pg_locks` shows the query sitting blocked behind another uncommitted transaction."
3. **How have you used it?** "In production we grab the exact SQL and bind values from the slow log, run `EXPLAIN (ANALYZE, BUFFERS)` on a replica, and check `pg_stat_activity` joined with `pg_locks` to separate CPU execution from lock waits."
4. **What problems did you encounter?** "We had a reporting query wrap `created_at` in `DATE()` that worked fine on 10k rows and blew up to 10 seconds at 50 million rows, and we also hit parameter sniffing where one huge enterprise tenant poisoned the cached plan."
5. **What alternatives did you consider?** "We considered throwing a read-through Redis cache in front of the query or blindly adding composite indexes on every filter column."
6. **Why did you choose your solution?** "Rewriting the predicate to a sargable range scan and running `ANALYZE` fixed the root cause in minutes without extra cache invalidation complexity or write amplification."

---

## Scenario 7: Your Kafka consumer processes the same message twice. How do you handle it?

### 🎯 1-Minute Verbal Pitch for Interviews
> In distributed streaming, duplicate messages are not a bug—they are physics. Kafka guarantees At-Least-Once delivery by default, meaning network blips, node restarts, or rebalances past max.poll.interval.ms will replay records. Since you cannot outlaw duplicates at the broker, you must make consumers strictly idempotent. In production, I enforce three safeguards. First, an Idempotency Key backed by a database unique constraint: we insert the eventId or orderId into a processed_events table inside the exact same local transaction, so any replay triggers a unique-key violation and rolls back cleanly. Second, conditional state-machine updates like UPDATE orders SET status = 'PAID' WHERE id = :id AND status = 'PENDING', where duplicates affect zero rows. Third, tuning max.poll.interval.ms—say to 300,000ms—so it comfortably exceeds the processing time of max.poll.records, such as 50 records, preventing false rebalances.

### 🏗️ Idempotent Consumer Pattern Flow
```mermaid
sequenceDiagram
    participant Kafka as Kafka Broker (Partition 2)
    participant Consumer as Spring Kafka Consumer
    participant DB as Postgres (ACID Transaction)
    
    Kafka->>Consumer: Poll message: OrderCreated (EventID: "evt_123", OrderID: 99)
    Consumer->>DB: BEGIN TRANSACTION
    Consumer->>DB: INSERT INTO processed_events (event_id, processed_at) VALUES ('evt_123', NOW())
    Note over DB: Insert Success
    Consumer->>DB: UPDATE orders SET status = 'PAID' WHERE id = 99
    Consumer->>DB: COMMIT TRANSACTION
    Consumer->>Kafka: Commit Offset
    
    Note over Kafka,Consumer: ⚡ Network glitch: Offset commit dropped! Partition rebalances!
    
    Kafka->>Consumer: Re-delivers same message (EventID: "evt_123")
    Consumer->>DB: BEGIN TRANSACTION
    Consumer->>DB: INSERT INTO processed_events (event_id) VALUES ('evt_123')
    Note over DB: 💥 UNIQUE CONSTRAINT VIOLATION!
    Consumer->>DB: ROLLBACK TRANSACTION
    Note over Consumer: Log as benign duplicate & acknowledge offset safely
    Consumer->>Kafka: Commit Offset (Acknowledge)
```

### 💻 Production Implementation: Idempotent Consumer
```java
@Component
public class OrderEventConsumer {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OrderService orderService;

    @KafkaListener(topics = "orders-topic", groupId = "order-fulfillment-group")
    @Transactional
    public void consume(ConsumerRecord<String, OrderEvent> record, Acknowledgment ack) {
        String eventId = record.value().getEventId();

        // Step 1: Idempotency guard using atomic database insert
        try {
            jdbcTemplate.update(
                "INSERT INTO processed_events (event_id, received_at) VALUES (?, NOW())",
                eventId
            );
        } catch (DuplicateKeyException ex) {
            log.warn("Benign duplicate event detected and discarded: {}", eventId);
            ack.acknowledge();
            return;
        }

        // Step 2: Execute actual business logic safely
        orderService.fulfillOrder(record.value().getOrderId());
        ack.acknowledge();
    }
}
```

#### Kafka Consumer Configuration:
```properties
spring.kafka.consumer.enable-auto-commit=false
spring.kafka.listener.ack-mode=MANUAL_IMMEDIATE
spring.kafka.consumer.max-poll-records=50
spring.kafka.consumer.properties.max.poll.interval.ms=300000
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's an idempotent consumer design that handles Kafka's at-least-once delivery so replayed messages never double-process orders or payments."
2. **How does it work internally?** "Before running business logic, the consumer inserts the `event_id` into a `processed_events` table with a unique constraint inside the same `@Transactional` boundary; a duplicate throws `DuplicateKeyException`, rolls back cleanly, and acknowledges the offset."
3. **How have you used it?** "In our order-fulfillment consumer we combined manual `MANUAL_IMMEDIATE` acks, the `processed_events` unique-key guard, and `max-poll-records=50` with `max.poll.interval.ms=300000`."
4. **What problems did you encounter?** "Before tuning `max.poll.records` down from 500, slow batches exceeded `max.poll.interval.ms`, kicked the consumer out of the group, and triggered rebalance loops that replayed the same batch over and over."
5. **What alternatives did you consider?** "We looked at Kafka's `exactly_once_v2` transactions and a Redis `SETNX` dedup key."
6. **Why did you choose your solution?** "Kafka EOS only covers Kafka-to-Kafka pipelines, and Redis `SETNX` can drift from Postgres commits—a local DB unique constraint in the same ACID transaction is atomic and zero-dependency."

---

## Scenario 8: A third-party API becomes slow. How do you stop it from affecting your service?

### 🎯 1-Minute Verbal Pitch for Interviews
> One sluggish partner API can take down your entire platform. If an external payment gateway stalls for 30 seconds, incoming traffic piles up on Tomcat worker threads and database connections until your core service starves. To isolate that blast radius, I build a five-layer defense-in-depth shield. First, never trust defaults—I enforce a 500ms connectTimeout and a 2-second readTimeout on every HTTP client. Second, a Resilience4j Circuit Breaker opens when failure or slow-call rates pass 50% over a sliding window, failing fast in 0ms. Third, a Bulkhead caps downstream concurrency—say 15 concurrent slots via semaphore or dedicated pool—leaving core threads untouched. Fourth, Graceful Degradation serves cached responses or a streamlined fallback UX. Finally, when immediate consistency isn't mandatory, I offload work to an outbox or queue, return 202 Accepted immediately, and settle downstream asynchronously.

### 🏗️ Cascading Failure vs. Circuit Breaker Isolation
```mermaid
flowchart TD
    subgraph WithoutProtection ["❌ Unprotected: Cascading Failure"]
        C1["Incoming Requests (1,000 req/s)"] --> T1["Tomcat Worker Pool (Max 200)"]
        T1 -->|"Holds Thread & DB Conn for 30s"| EXT1["Slow Third-Party API"]
        T1 -->|"Pool Exhausted! 0 Available Threads"| FAIL["💥 Entire Service Crashes (504 Gateway Timeout)"]
    end

    subgraph WithResilience ["✅ Protected: Resilience4j Circuit Breaker + Bulkhead"]
        C2["Incoming Requests"] --> T2["Tomcat Worker Pool"]
        T2 --> BH["Bulkhead (Max 15 concurrent calls)"]
        BH --> CB{"Circuit Breaker"}
        CB -->|CLOSED| EXT2["Third-Party API (Timeout: 2s)"]
        CB -->|"OPEN: Short Circuit (0ms)"| FB["Fallback: Return Cached / Async Queue"]
        BH -->|"Excess > 15 rejected"| FB
    end
```

### 💻 Production Resilience4j Configuration & Code
```yaml
# application.yml
resilience4j.circuitbreaker:
  instances:
    paymentGateway:
      slidingWindowSize: 20
      failureRateThreshold: 50
      slowCallRateThreshold: 50
      slowCallDurationThreshold: 2000ms
      waitDurationInOpenState: 10000ms
      permittedNumberOfCallsInHalfOpenState: 5

resilience4j.bulkhead:
  instances:
    paymentGateway:
      maxConcurrentCalls: 15
      maxWaitDuration: 100ms
```

```java
@Service
public class PaymentClient {

    @CircuitBreaker(name = "paymentGateway", fallbackMethod = "paymentFallback")
    @Bulkhead(name = "paymentGateway", fallbackMethod = "paymentFallback")
    public PaymentResponse processPayment(PaymentRequest request) {
        // RestClient configured with connectTimeout=500ms, readTimeout=2000ms
        return restClient.post()
            .uri("https://api.external-payment.com/v1/charge")
            .body(request)
            .retrieve()
            .body(PaymentResponse.class);
    }

    // Graceful degradation fallback
    public PaymentResponse paymentFallback(PaymentRequest request, Throwable t) {
        log.error("Payment gateway degraded or open circuit. Enqueueing offline payment: {}", t.getMessage());
        offlinePaymentQueue.enqueue(request);
        return PaymentResponse.pendingReview(request.getOrderId());
    }
}
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's fault isolation—using strict timeouts, circuit breakers, bulkheads, and fallbacks so one slow third-party API can't exhaust our Tomcat threads and take down the whole platform."
2. **How does it work internally?** "Resilience4j tracks failure and slow-call rates over a sliding window (`failureRateThreshold=50`, `slowCallDurationThreshold=2000ms`), trips `OPEN` to fail fast in 0ms, and pairs with a `Bulkhead` (`maxConcurrentCalls=15`) so excess calls never pile up."
3. **How have you used it?** "We wrapped our external `paymentGateway` `RestClient` with a 500ms connect / 2s read timeout, a Resilience4j `@CircuitBreaker` + `@Bulkhead`, and a fallback that queues requests to `offlinePaymentQueue` and returns a pending status."
4. **What problems did you encounter?** "Before we added the bulkhead, a partner gateway hanging for 30 seconds saturated all 200 Tomcat threads and caused health-check probes to fail across unrelated endpoints."
5. **What alternatives did you consider?** "We considered simply raising our HTTP client timeouts or adding aggressive Spring `@Retry` loops."
6. **Why did you choose your solution?** "Retries without a circuit breaker just amplify load on a struggling partner; combining tight timeouts, bulkheads, and an async queue fallback kept our core checkout up during partner brownouts."

---

## Scenario 9: Your application works perfectly in staging but fails in production. What do you compare?

### 🎯 1-Minute Verbal Pitch for Interviews
> When code passes staging and breaks in production, the bug is rarely the logic—it is a hidden gap in data, environment, or scale. I audit five dimensions systematically. First, data volume and cardinality: an N+1 query or missing index finishes in 2ms across 5,000 staging rows, then triggers full table scans across 50 million production rows. Second, configuration and secrets—comparing environment variables, Vault profiles, pool sizes, timeouts, and flags like ddl-auto=update versus none. Third, network topology: staging often shares one subnet, whereas production introduces firewalls, VPC peering, proxies, TLS or mTLS termination, and ALB idle timeouts killing long-lived connections. Fourth, real concurrency exposes race conditions, cache invalidation storms, and connection starvation that synthetic staging tests miss. Finally, I verify the Git commit hash and Docker image digest to ensure bit-for-bit artifact parity.

### 🏗️ Environmental Parity Comparison Matrix
```mermaid
graph TD
    A["Fails in Production, Works in Staging"] --> B["Audit 5 Parity Vectors"]
    B --> C["1. Data & Scale Parity<br>• Row Counts (5k vs 50M)<br>• Data Skew & Edge Cases<br>• Buffer Pool Warmth"]
    B --> D["2. Config & Property Parity<br>• Diff application.yml<br>• Connection Pool Sizes<br>• Feature Flag States"]
    B --> E["3. Infrastructure Parity<br>• Network Firewalls / VPC<br>• Load Balancer Timeouts<br>• TLS/mTLS Handshakes"]
    B --> F["4. Resource Sizing<br>• CPU / Memory Limits<br>• OS File Descriptors (ulimit)<br>• DB max_connections"]
    B --> G["5. Artifact Digest<br>• Verify Docker Image SHA<br>• Canary Deploy Drift"]
```

### 🔍 Concrete Audit Checklist
| Dimension | Staging | Production | How to Check |
|---|---|---|---|
| **Data Size** | Small test datasets | Tens of millions of rows | `SELECT reltuples FROM pg_class` |
| **Config Diff** | `spring.profiles.active=staging` | `spring.profiles.active=prod` | Actuator `/actuator/env` comparison |
| **Connection Pool** | HikariCP max=10, 1 user | HikariCP max=10, 500 req/s | APM Pool metrics / Prometheus |
| **Load Balancer** | Direct internal access | AWS ALB with 60s idle timeout | CloudWatch / ALB 504 logs |
| **OS Limits** | Default developer VM | Restricted container limits | `ulimit -n`, cgroup CPU quotas |

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's an environment-parity gap where code passes in staging but breaks in production due to differences in data scale, config, network topology, or artifact versions."
2. **How does it work internally?** "An N+1 query or missing index hides behind 5,000 cached staging rows and explodes at 50 million prod rows, while prod's AWS ALB 60s idle timeout, mTLS, or smaller HikariCP pool ratio exposes timeouts and connection starvation."
3. **How have you used it?** "Whenever we hit a prod-only bug, we diff `/actuator/env` across profiles, check `pg_class.reltuples` for table skew, verify Docker image SHA digests, and compare ALB/ingress timeouts against Tomcat keep-alive."
4. **What problems did you encounter?** "We once spent hours debugging a 502 in prod that never happened in staging because the prod ALB idle timeout was 60s while Spring's keep-alive was longer, causing half-closed socket races."
5. **What alternatives did you consider?** "We tried reproducing the bug by replaying synthetic JMeter scripts in staging with small datasets."
6. **Why did you choose your solution?** "Synthetic staging tests miss real data skew and network boundaries—running a structured 5-vector parity audit found the config and infrastructure drift in minutes."

---

## Scenario 10: A production issue has no obvious exception in the logs. What do you check next?

### 🎯 1-Minute Verbal Pitch for Interviews
> Silent failures are the hardest incidents because there is no stack trace to follow. When logs stay quiet, I work through six checkpoints. First, I check recent PR diffs for swallowed exceptions—empty catch blocks or code catching Throwable and quietly returning null. Second, if logging is clamped to ERROR, I use Spring Boot Actuator via POST /actuator/loggers/com.example to flip packages to DEBUG dynamically without restarting. Third, I check ALB, Nginx, or API Gateway access logs for HTTP 499, 413, or 504 responses, since traffic rejected at the edge never reaches the JVM. Fourth, I run kubectl describe pod and inspect dmesg for Exit Code 137 OOMKilled, because Linux kill -9 leaves no trace. Fifth, I take three jstack thread dumps to spot deadlocked or BLOCKED threads. Finally, I inspect OpenTelemetry or Datadog spans for truncated traces.

### 🏗️ Silent Incident Triage Workflow
```mermaid
flowchart TD
    A["No Exceptions in App Logs"] --> B{"Did Request Reach the App?"}
    
    B -->|NO| C["Check Ingress / ALB / API Gateway Logs"]
    C --> D["Look for 413 (Payload Too Large), 499 (Client Timeout), 502/504"]
    
    B -->|YES| E{"Did JVM Crash or Die?"}
    E -->|Pod Restarted| F["Check Kubernetes: Exit Code 137 (OOMKilled) via kubectl describe pod"]
    
    E -->|Process Running| G{"Are Threads Hanging or Blocked?"}
    G -->|YES| H["Capture Thread Dump (jstack): Identify Deadlocks & Parking Threads"]
    
    G -->|NO| I{"Is Logging Suppressed or Swallowed?"}
    I --> J["Change Log Level via Actuator: POST /actuator/loggers/{pkg} -> DEBUG"]
    I --> K["Inspect Git Diffs for: catch (Exception e) { return null; }"]
    I --> L["Inspect APM Traces for Spans with HTTP 200 but Empty Response"]
```

### 🔍 Actuator Dynamic Log Level Modification (Zero Restart)
```bash
# Check current log level of target package
curl -X GET http://localhost:8080/actuator/loggers/com.example.paymentservice

# Dynamically elevate log level to DEBUG in production
curl -X POST http://localhost:8080/actuator/loggers/com.example.paymentservice \
     -H "Content-Type: application/json" \
     -d '{"configuredLevel": "DEBUG"}'
```

### 💻 Antipattern to Hunt in Git Diffs
```java
// ❌ SILENT KILLER: Swallowing exception without logging
try {
    paymentService.charge(card);
} catch (Exception e) {
    // Empty block or returns boolean - zero logs generated!
    return false;
}

// ✅ FIXED: Always log context, or rethrow custom domain exception
try {
    paymentService.charge(card);
} catch (PaymentException e) {
    log.error("Payment failed for order: {} with reason: {}", orderId, e.getErrorCode(), e);
    throw new OrderProcessingException("Payment declined", e);
}
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a silent production failure where requests fail or hang without leaving any exception stack trace in the application logs."
2. **How does it work internally?** "Either traffic is rejected at the edge (ALB 499/502/504/413) before reaching the JVM, the kernel kills the pod with `Exit Code 137` (`OOMKilled`), a `catch` block swallows the exception, or log levels are clamped to `ERROR`."
3. **How have you used it?** "We check ingress logs for 499/504s and `kubectl describe pod` for `OOMKilled`, flip package log levels to `DEBUG` at runtime via `POST /actuator/loggers/{pkg}`, and take `jstack` dumps if threads are hung."
4. **What problems did you encounter?** "In one incident, a swallowed `catch (Exception e) { return false; }` in a recent PR silently dropped payments for 20 minutes with zero error logs."
5. **What alternatives did you consider?** "We could have added `DEBUG` logs in code and redeployed, or restarted pods hoping the issue cleared."
6. **Why did you choose your solution?** "Redeploying wipes out live JVM state and takes too long; Actuator dynamic logging, ingress logs, and git-diff inspection let us diagnose the silent failure in-place without downtime."

---

## 🏆 Summary Checklist: Junior vs. Senior Response Mindset

| Scenario | Junior / Mid-Level Instinct ❌ | Senior / Staff Architect Mindset ✅ |
|---|---|---|
| **1. Slow API** | "I will restart the application or add more CPU." | Formulate Golden Signals, inspect APM trace waterfall, check HikariCP pool saturation, check canary diff. |
| **2. High Latency, Low CPU** | "It must be doing heavy computation." | Off-CPU bottleneck! Capture 3 thread dumps, inspect thread states for lock contention, DB pool starvation, or socket read I/O. |
| **3. Concurrent Update** | "I'll put `synchronized` on the Java method." | Method `synchronized` fails in multi-pod deployments. Use `@Version` optimistic locking, atomic SQL math, or Redis distributed locks. |
| **4. Thread Saturation** | "Java creates threads automatically, it's fine." | Warn of context-switch storms, off-heap native stack OOM (`-Xss`), use bounded thread pools with backpressure or Java 21 Virtual Threads. |
| **5. Memory High Post-GC** | "Increase `-Xmx` heap size." | Distinguish Heap vs Off-Heap RSS. Capture `.hprof` for Eclipse MAT dominator analysis; inspect NMT for Metaspace/DirectBuffer leaks. |
| **6. Slow DB Query** | "Add an index to every column." | Run `EXPLAIN ANALYZE`, check table statistics, test for parameter sniffing/skew, examine row lock wait time. |
| **7. Duplicate Kafka Message** | "Configure Kafka for zero duplicates." | Acknowledge At-Least-Once reality. Guarantee consumer idempotency via unique constraints, idempotency keys, and poll interval tuning. |
| **8. Slow Third-Party** | "Increase our HTTP client timeout." | Fast-fail! Enforce strict connect/read timeouts, Resilience4j Circuit Breaker, thread bulkhead isolation, and fallbacks. |
| **9. Staging vs Production** | "Clear cache and redeploy." | Audit data cardinality (5k vs 50M rows), config/pool drift, network boundaries/ALB idle timeouts, and Docker image digests. |
| **10. Silent Issue** | "Add more logs and wait for next deployment." | Check ALB/ingress logs, elevate logging dynamically via Spring Actuator, inspect thread dumps for deadlocks, and check for OOMKilled pods. |
