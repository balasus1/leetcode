# 🎯 20 Modern Production Scenarios & Backend Interview Deep-Dives (2026 Edition)

> **Master Architecture & Troubleshooting Guide for Senior / Lead Java Backend Engineers**  
> Covers modern production failure modes across Core Java/JVM, Spring Boot internals, Database anomalies, and Distributed Systems reliability.  
> Each question is broken down into:  
> 1. 🎙️ **2-Minute High-Impact Verbal Script**: Concise, conversational pitch for senior rounds and AI avatars.  
> 2. 🧠 **Core Engineering Basics & Internals**: Bytecode, IEEE 754 floating-point, Linux cgroups, JMM, DB MVCC, and Kafka coordinator protocols.  
> 3. 💥 **Real-World Implications & Cascading Gotchas**: Financial discrepancies, latency explosions, memory leaks, and outage triggers.  
> 4. 💻 **Production-Grade Working Code & Configs**: Runnable Java 17/21 code, SQL scripts, Spring Boot configurations, and architectural patterns.

---

## 📑 Table of Contents

- [Part 1: Core Java & the JVM (Scenarios 1–5)](#-part-1-core-java--the-jvm)
  - [01. Payment totals drift by one paisa/cent every few thousand transactions. What type holds the money?](#01-payment-totals-drift-by-one-paisacent-every-few-thousand-transactions-what-type-holds-the-money)
  - [02. new BigDecimal("2.0") and new BigDecimal("2.00") are the same amount, but equals() says false. Why?](#02-new-bigdecimal20-and-new-bigdecimal200-are-the-same-amount-but-equals-says-false-why)
  - [03. CompletableFuture.supplyAsync calls block on HTTP, and under load the whole app slows down. Which pool are they on?](#03-completablefuturesupplyasync-calls-block-on-http-and-under-load-the-whole-app-slows-down-which-pool-are-they-on)
  - [04. Your pod gets OOMKilled, but the heap graph never came close to its limit. Where did the memory go?](#04-your-pod-gets-oomkilled-but-the-heap-graph-never-came-close-to-its-limit-where-did-the-memory-go)
  - [05. Everything works on your laptop, but in production every timestamp is 5.5 hours off. Why?](#05-everything-works-on-your-laptop-but-in-production-every-timestamp-is-55-hours-off-why)
- [Part 2: Spring Boot Internals & Traps (Scenarios 6–10)](#-part-2-spring-boot-internals--traps)
  - [06. A singleton bean keeps a list in a field. Under load, users see each other's data. Why?](#06-a-singleton-bean-keeps-a-list-in-a-field-under-load-users-see-each-others-data-why)
  - [07. You inject a prototype bean into a singleton and still get the same instance every time. Why?](#07-you-inject-a-prototype-bean-into-a-singleton-and-still-get-the-same-instance-every-time-why)
  - [08. Under load, your @Async tasks start minutes late and memory keeps climbing. Why?](#08-under-load-your-async-tasks-start-minutes-late-and-memory-keeps-climbing-why)
  - [09. You return a JPA entity straight from a controller and the endpoint fails with infinite recursion. Why?](#09-you-return-a-jpa-entity-straight-from-a-controller-and-the-endpoint-fails-with-infinite-recursion-why)
  - [10. Every deploy, a few requests fail with 502. Code is fine. What happens to in-flight requests at shutdown?](#10-every-deploy-a-few-requests-fail-with-502-code-is-fine-what-happens-to-in-flight-requests-at-shutdown)
- [Part 3: Database Mechanics & Performance (Scenarios 11–13)](#-part-3-database-mechanics--performance)
  - [11. Page 1 of your list API takes 20ms. Page 5,000 takes 4 seconds. Why, and what do you use instead?](#11-page-1-of-your-list-api-takes-20ms-page-5000-takes-4-seconds-why-and-what-do-you-use-instead)
  - [12. You read the same row twice in one transaction and get two different values. Is that a bug?](#12-you-read-the-same-row-twice-in-one-transaction-and-get-two-different-values-is-that-a-bug)
  - [13. You delete 10 million old rows in one statement and replica lag jumps to an hour. What should you have done?](#13-you-delete-10-million-old-rows-in-one-statement-and-replica-lag-jumps-to-an-hour-what-should-you-have-done)
- [Part 4: Distributed Systems & Microservices (Scenarios 14–20)](#-part-4-distributed-systems--microservices)
  - [14. One bad message crashes your Kafka consumer. It restarts, reads the same message and crashes again. What do you do?](#14-one-bad-message-crashes-your-kafka-consumer-it-restarts-reads-the-same-message-and-crashes-again-what-do-you-do)
  - [15. Your Kafka consumer keeps getting kicked out of its group and reprocessing messages. Nothing crashed. Why?](#15-your-kafka-consumer-keeps-getting-kicked-out-of-its-group-and-reprocessing-messages-nothing-crashed-why)
  - [16. A downstream call succeeds 99.9% of the time. One user request calls it 50 times. How often does that request fail?](#16-a-downstream-call-succeeds-999-of-the-time-one-user-request-calls-it-50-times-how-often-does-that-request-fail)
  - [17. You save an order and publish an event. The commit succeeds and the publish fails. Now what?](#17-you-save-an-order-and-publish-an-event-the-commit-succeeds-and-the-publish-fails-now-what)
  - [18. Someone runs KEYS * on production Redis and every request freezes for seconds. Why?](#18-someone-runs-keys--on-production-redis-and-every-request-freezes-for-seconds-why)
  - [19. A scheduled job runs on all 3 instances and the daily report goes out 3 times. How do you make it run once?](#19-a-scheduled-job-runs-on-all-3-instances-and-the-daily-report-goes-out-3-times-how-do-you-make-it-run-once)
  - [20. You rename a field in your API response and every user on the old app version breaks. How should it have shipped?](#20-you-rename-a-field-in-your-api-response-and-every-user-on-the-old-app-version-breaks-how-should-it-have-shipped)

---

# ☕ Part 1: Core Java & the JVM

---

### 01. Payment totals drift by one paisa/cent every few thousand transactions. What type holds the money?

#### 🎙️ 2-Minute Verbal Script
> "The money is stored as a **`double` or `float` (primitive floating-point types)**.
> 
> Under the **IEEE 754 standard**, floating-point numbers are represented in binary scientific notation using a sign bit, exponent, and mantissa. Decimal fractions like $0.1$ or $0.01$ (one cent/paisa) have an infinite repeating binary expansion in base-2 (just like $1/3$ in base-10: $0.3333\dots$). Because the mantissa has fixed bit width (53 bits for double), values are rounded.
> 
> When executing thousands of transactions (e.g., compounding tax, split bills, currency conversion), floating-point rounding errors accumulate:
> $$0.1 + 0.2 = 0.30000000000000004$$
> Over time, the balance drifts by 1 cent/paisa, violating financial audit compliance.
> 
> **Production Fix**:
> 1. Use **`java.math.BigDecimal`** initialized with **String constructors** (`new BigDecimal("0.01")` or `BigDecimal.valueOf(0.01)`), configuring explicit rounding modes (`RoundingMode.HALF_EVEN` / Banker's Rounding).
> 2. Or use **integer arithmetic**: Store currency in the smallest fractional unit (paise/cents) as a `long` or `BigInteger` (e.g., ₹100.50 is stored as `10050L`)."

#### 💻 Production-Grade Working Code
```java
public class FinancialCalculationDemo {
    public static void main(String[] args) {
        // HAZARD: Floating-point precision drift
        double badSum = 0.0;
        for (int i = 0; i < 1000; i++) {
            badSum += 0.01; // Drifts from 10.00
        }
        System.out.println("Double total: " + badSum); // 9.999999999999831

        // SOLUTION 1: BigDecimal with String Constructor & Explicit Rounding
        BigDecimal accurateSum = BigDecimal.ZERO;
        BigDecimal oneCent = new BigDecimal("0.01");
        for (int i = 0; i < 1000; i++) {
            accurateSum = accurateSum.add(oneCent);
        }
        System.out.println("BigDecimal total: " + accurateSum); // 10.00

        // SOLUTION 2: Long Minor Unit (Cents/Paise) - Ultra High Performance
        long paiseSum = 0L;
        long onePaisa = 1L; // 1 paisa
        for (int i = 0; i < 1000; i++) {
            paiseSum += onePaisa;
        }
        System.out.println("Formatted currency: ₹" + (paiseSum / 100) + "." + (paiseSum % 100)); // ₹10.0
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Dbl["double / float: binary fraction"] -->|"Sum thousands of 0.10 values"| Drift["Off by one paisa / cent"]
    Drift --> Choice{"Pick a money type"}
    Choice -->|"Exact decimals"| BD["BigDecimal(String) + explicit RoundingMode"]
    Choice -->|"Fastest, bounded range"| Long["long minor units: Rs 100.50 stored as 10050"]
    BD --> DB["DB column NUMERIC(19,4)"]
    Long --> DB2["DB column BIGINT + currency code"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's binary floating-point rounding drift—using `double` or `float` for money causes 1-cent or 1-paisa discrepancies across thousands of transactions."
2. **How does it work internally?** "IEEE 754 stores numbers in base-2 scientific notation with a 53-bit mantissa, so base-10 fractions like `0.01` repeat infinitely in binary and get rounded on every addition or tax split."
3. **How have you used it?** "In our ledger and settlement services, we store amounts either as `BigDecimal` initialized from `String` with `RoundingMode.HALF_EVEN` or as `long` minor units (paise/cents) in `NUMERIC(19,4)` or `BIGINT` columns."
4. **What problems did you encounter?** "We caught a legacy billing job using `new BigDecimal(0.01)`—passing a `double` literal into the constructor—which baked the binary inaccuracy right into the `BigDecimal`."
5. **What alternatives did you consider?** "We compared `BigDecimal` everywhere versus `long` minor units across our high-throughput pricing engine."
6. **Why did you choose your solution?** "We use `long` minor units in hot-path settlement math for zero-allocation speed, and `BigDecimal(String)` with explicit `RoundingMode` when variable decimal precision or FX rates are needed."

---

### 02. new BigDecimal("2.0") and new BigDecimal("2.00") are the same amount, but equals() says false. Why?

#### 🎙️ 2-Minute Verbal Script
> "`BigDecimal.equals()` compares **both the mathematical value AND the scale** (`scale` = number of digits to the right of the decimal point).
> 
> For `new BigDecimal("2.0")`, `scale = 1` and `unscaledValue = 20`.  
> For `new BigDecimal("2.00")`, `scale = 2` and `unscaledValue = 200`.  
> Because their scales differ ($1 \neq 2$), `equals()` returns `false` by specification contract.
> 
> **Why this causes production bugs**:
> If you put `new BigDecimal("2.0")` in a `HashSet` or as a key in a `HashMap`, and later query with `new BigDecimal("2.00")`, `map.get()` will return `null` and `set.contains()` will return `false`.
> 
> **Production Fix**:
> 1. Use **`compareTo()`** for value equality: `val1.compareTo(val2) == 0` evaluates true because it compares mathematical magnitude regardless of scale.
> 2. When storing in collections where scale-insensitive lookup is needed, use a `TreeSet` with `Comparator.naturalOrder()` instead of a `HashSet`, or normalize scale with `.stripTrailingZeros()`."

#### 💻 Production-Grade Verification
```java
public class BigDecimalEqualityDemo {
    public static void main(String[] args) {
        BigDecimal a = new BigDecimal("2.0");
        BigDecimal b = new BigDecimal("2.00");

        System.out.println("equals(): " + a.equals(b));          // FALSE (Scale 1 != Scale 2)
        System.out.println("compareTo(): " + (a.compareTo(b) == 0)); // TRUE (Values are equal)

        // Collection Pitfall
        Set<BigDecimal> hashSet = new HashSet<>();
        hashSet.add(a);
        System.out.println("HashSet contains: " + hashSet.contains(b)); // FALSE

        Set<BigDecimal> treeSet = new TreeSet<>(BigDecimal::compareTo);
        treeSet.add(a);
        System.out.println("TreeSet contains: " + treeSet.contains(b)); // TRUE
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ref["a == b"] -->|"Compare Memory Addresses"| Ptr["True Only If Same Object"]
    Obj["a.equals(b)"] -->|"Logical Value Check"| Hash["Same hashCode Required -> Same HashMap Bucket"]
    Record["Java record: Auto equals + hashCode + toString"] --> Obj
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's `BigDecimal`'s scale-sensitive equality contract—`equals()` checks both numerical value and decimal scale, so `"2.0"` and `"2.00"` are not equal."
2. **How does it work internally?** "`BigDecimal` stores an `unscaledValue` and a `scale` (`20` with scale `1` vs `200` with scale `2`), and `equals()` requires both fields to match, whereas `compareTo()` compares mathematical magnitude."
3. **How have you used it?** "In our reconciliation and validation code, we always use `a.compareTo(b) == 0` for amount checks, and we back sorted amount sets with `TreeSet(BigDecimal::compareTo)` instead of `HashSet`."
4. **What problems did you encounter?** "We hit a subtle bug where a `HashMap<BigDecimal, Rate>` missed lookups because the DB driver returned `2.00` while the JSON payload parsed `2.0`."
5. **What alternatives did you consider?** "We considered calling `.stripTrailingZeros()` before inserting into `HashSet`/`HashMap`, or wrapping amounts in a custom `Money` record."
6. **Why did you choose your solution?** "Using `compareTo()` for comparisons and a `Money` value object that normalizes scale at construction time prevents callers from ever tripping over `HashSet` or `equals()` mismatches."

---

### 03. CompletableFuture.supplyAsync calls block on HTTP, and under load the whole app slows down. Which pool are they on?

#### 🎙️ 2-Minute Verbal Script
> "When `CompletableFuture.supplyAsync(supplier)` is called without passing an explicit `Executor`, it executes on the JVM's **`ForkJoinPool.commonPool()`**.
> 
> **Why this causes application-wide collapse**:
> 1. The default `commonPool()` is sized strictly to **`Runtime.getRuntime().availableProcessors() - 1`** (e.g., on a 4-core container, it has only 3 worker threads).
> 2. `ForkJoinPool` is designed for **CPU-bound, non-blocking, compute-heavy tasks** using work-stealing algorithms.
> 3. When you run blocking HTTP/REST calls on `commonPool()`, all 3 threads block waiting on network socket I/O.
> 4. The common pool is completely exhausted. Every other component in your JVM sharing the common pool—including **Java 8 Parallel Streams (`list.parallelStream()`), asynchronous logging, and other `CompletableFuture`s**—freezes completely.
> 
> **Production Fix**:
> Always supply a dedicated, bounded `ThreadPoolExecutor` or Java 21 Virtual Thread executor to `supplyAsync(supplier, customExecutor)`."

#### 💻 Production-Grade Solution
```java
@Configuration
public class AsyncExecutorConfig {

    // Bounded executor specifically isolated for downstream I/O
    @Bean(name = "downstreamHttpExecutor")
    public ExecutorService downstreamHttpExecutor() {
        return new ThreadPoolExecutor(
            16, 64,
            60L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1000),
            new CustomThreadFactory("http-client-pool-"),
            new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }
}

@Service
public class DownstreamService {
    @Autowired @Qualifier("downstreamHttpExecutor")
    private ExecutorService httpExecutor;

    public CompletableFuture<ApiResponse> fetchAsync(String url) {
        // ALWAYS pass dedicated executor - NEVER use default supplyAsync()
        return CompletableFuture.supplyAsync(() -> executeBlockingHttp(url), httpExecutor);
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    CF["supplyAsync without executor"] --> FJ["Common ForkJoinPool (cores - 1 threads)"]
    FJ --> Blk["Blocking HTTP calls hold threads"]
    Blk --> Slow["Whole app slows"]
    Fix["Dedicated bounded executor for I/O"] --> OK["Isolation"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's `ForkJoinPool.commonPool()` starvation—calling `CompletableFuture.supplyAsync()` without an explicit `Executor` runs blocking I/O on the shared JVM common pool."
2. **How does it work internally?** "`commonPool()` is sized to `availableProcessors() - 1` (often just 3 threads in a container) and uses work-stealing meant for CPU-bound tasks; blocking HTTP calls park those few threads and stall parallel streams and other async tasks JVM-wide."
3. **How have you used it?** "We audited every `supplyAsync` and `runAsync` call and passed a dedicated bounded `ThreadPoolExecutor` (`downstreamHttpExecutor`)—or a virtual-thread executor on Java 21—so downstream I/O stays isolated."
4. **What problems did you encounter?** "In one 4-core pod, a single slow partner endpoint blocked all 3 `commonPool()` threads, which unexpectedly froze unrelated `parallelStream()` aggregation in another module."
5. **What alternatives did you consider?** "We thought about raising `-Djava.util.concurrent.ForkJoinPool.common.parallelism` globally or switching everything to WebClient."
6. **Why did you choose your solution?** "Tuning the global common pool still leaves unrelated features sharing one blast radius; an isolated, bounded executor per downstream dependency gives clean bulkhead protection."

---

### 04. Your pod gets OOMKilled, but the heap graph never came close to its limit. Where did the memory go?

#### 🎙️ 2-Minute Verbal Script
> "When a Kubernetes Pod is terminated with exit code 137 (`OOMKilled`) while JVM Heap usage is low, the memory was consumed by **JVM Off-Heap / Native Memory**.
> 
> In Linux containers, the Linux kernel OOM-Killer monitors the **total process resident set size (RSS)** against the cgroup memory limit:
> $$\text{Total Container RAM} = \text{JVM Heap (-Xmx)} + \text{Off-Heap Native Memory}$$
> 
> **The 6 Hidden Off-Heap Culprits**:
> 1. **Thread Stacks (`-Xss`)**: Spawning 3,000 threads with default 1MB stack allocates 3GB of native memory outside the heap.
> 2. **Direct ByteBuffers (Netty / WebFlux / gRPC)**: Frameworks allocate native memory off-heap via `ByteBuffer.allocateDirect()` for zero-copy socket I/O. Unclosed buffers leak native RAM.
> 3. **Metaspace**: Loaded class metadata, dynamic CGLIB proxies, reflection stubs exceeding `-XX:MaxMetaspaceSize`.
> 4. **JIT CodeCache**: Memory used by the C1/C2 JIT compiler to store compiled native machine code (`-XX:ReservedCodeCacheSize`).
> 5. **Native C/C++ Libraries (JNI)**: Native libraries like Snappy compression, RocksDB, or image processing allocating memory via `malloc()`.
> 6. **glibc Malloc Arenas & Memory Fragmentation**: Linux glibc allocates $8 \times \text{cores}$ memory arenas, leading to severe native memory fragmentation. Setting `MALLOC_ARENA_MAX=2` fixes this.
> 
> **How to Diagnose**: Enable Native Memory Tracking: `-XX:NativeMemoryTracking=summary` and run `jcmd <pid> VM.native_memory baseline / detail`."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Pod["Pod OOMKilled, heap fine"] --> Off["Off-heap memory"]
    Off --> M["Metaspace, thread stacks"]
    Off --> D["Direct buffers (Netty, NIO)"]
    Off --> N["Native libs, code cache"]
    Fix["Set MaxRAMPercentage, NMT, leave headroom"] --> OK["Limit covers heap + off-heap"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a container `OOMKilled` (exit code 137) caused by off-heap native memory growth while the JVM heap stays well below `-Xmx`."
2. **How does it work internally?** "The Linux cgroup OOM killer tracks total process RSS—heap plus thread stacks (`-Xss`), Netty direct buffers, Metaspace, JIT CodeCache, JNI libraries, and glibc malloc arenas—and kills the process when RSS hits the pod limit."
3. **How have you used it?** "We enable `-XX:NativeMemoryTracking=summary` to diff `jcmd <PID> VM.native_memory`, set `-XX:MaxRAMPercentage=70.0` instead of 85%+, and export `MALLOC_ARENA_MAX=2` in container images."
4. **What problems did you encounter?** "In a gRPC/Netty service, unclosed direct `ByteBuffer`s pushed RSS past the 2GB pod limit even though heap usage never crossed 900MB."
5. **What alternatives did you consider?** "We initially tried bumping the Kubernetes memory limit without checking NMT, and also looked at switching to `jemalloc`."
6. **Why did you choose your solution?** "Enabling NMT and leaving 25–30% container headroom while capping `MALLOC_ARENA_MAX=2` immediately surfaced the direct-buffer leak and stopped the 137 kills."

---

### 05. Everything works on your laptop, but in production every timestamp is 5.5 hours off. Why?

#### 🎙️ 2-Minute Verbal Script
> "A 5.5-hour difference is the exact offset of **Indian Standard Time (IST, UTC+5:30) relative to Coordinated Universal Time (UTC+0:00)**.
> 
> **The Root Cause Architecture**:
> 1. Your local development laptop runs with host OS timezone set to `Asia/Kolkata` (UTC+5:30).
> 2. Production Docker containers and Kubernetes nodes run with default OS timezone set to **`UTC`**.
> 3. The code used **timezone-naive types** like `java.time.LocalDateTime` or legacy `java.util.Date`, and stored them in SQL columns of type `TIMESTAMP WITHOUT TIME ZONE`.
> 4. When saving `LocalDateTime.now()`, the JVM strips timezone information. In dev, it saves 3:30 PM (IST). In prod, it saves 10:00 AM (UTC). When reading it back without zone conversion, times display 5.5 hours in the past!
> 
> **Production Standard**:
> - Always use **`Instant`** or **`OffsetDateTime` / `ZonedDateTime`**.
> - In databases, use **`TIMESTAMPTZ` (Timestamp with Time Zone)**.
> - Force JVM timezone to UTC in container startup: `-Duser.timezone=UTC`."

#### 💻 Production-Grade Timezone Safety
```java
// HAZARD: Timezone naive
LocalDateTime badLocalTime = LocalDateTime.now(); // Ambiguous! Depends on host OS timezone

// PRODUCTION STANDARD: Unambiguous UTC Instant
Instant correctUtcTime = Instant.now(); 

// Convert to user's localized zone ONLY at presentation/UI boundary
ZonedDateTime userView = correctUtcTime.atZone(ZoneId.of("Asia/Kolkata"));
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Dev["Laptop timezone IST"] --> Mismatch["Prod container UTC"]
    Mismatch --> Off["LocalDateTime without zone: shifted 5.5 h"]
    Fix["Store Instant / UTC, convert at the edge, explicit ZoneId"] --> OK["Consistent"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a timezone-naive timestamp bug where `LocalDateTime` picks up `IST` (UTC+5:30) on a developer's laptop and `UTC` inside a production Linux container."
2. **How does it work internally?** "`LocalDateTime` stores a wall-clock date and time with no offset, so `LocalDateTime.now()` shifts by 5.5 hours depending on the host OS zone, and `TIMESTAMP WITHOUT TIME ZONE` columns persist that ambiguity."
3. **How have you used it?** "We standardize on `Instant` or `OffsetDateTime` in Java, `TIMESTAMPTZ` in PostgreSQL, and `-Duser.timezone=UTC` in our container entrypoint, converting to `ZoneId` only at the UI or API edge."
4. **What problems did you encounter?** "A scheduled billing cutoff worked in local tests and fired 5.5 hours early in prod because Hibernate wrote `LocalDateTime` using the container's UTC clock."
5. **What alternatives did you consider?** "We considered forcing `TZ=Asia/Kolkata` on all production containers so prod matched laptops."
6. **Why did you choose your solution?** "Running prod in a local timezone breaks as soon as you serve multiple regions or DST; storing UTC `Instant` in `TIMESTAMPTZ` makes every timestamp unambiguous."

---

# 🍃 Part 2: Spring Boot Internals & Traps

---

### 06. A singleton bean keeps a list in a field. Under load, users see each other's data. Why?

#### 🎙️ 2-Minute Verbal Script
> "In Spring Boot, all `@Service`, `@Controller`, and `@Component` beans are **Singletons by default**—only one instance exists in the entire `ApplicationContext`.
> 
> When Tomcat handles HTTP requests, it allocates a separate worker thread per incoming request (`http-nio-8080-exec-1`, `http-nio-8080-exec-2`). All concurrent threads invoke methods on that **exact same shared singleton bean instance**.
> 
> If the singleton bean declares a mutable instance variable (e.g., `private List<Order> userOrders = new ArrayList<>()`), multiple threads concurrently read and write to that same list in heap memory. This leads to:
> 1. **Data Leak Vulnerability**: User A's thread adds User A's order to the list, and User B's concurrent thread reads the list, displaying User A's sensitive financial data to User B.
> 2. **`ConcurrentModificationException` and Race Corruption**: `ArrayList` is not thread-safe; concurrent writes will corrupt internal array pointers.
> 
> **Production Rule**: Spring singleton beans must be **100% STATELESS**. State must reside exclusively inside local method variables (stored on thread stacks) or request-scoped DTOs."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    S["Singleton bean with List field"] --> T1["Request thread 1"]
    S --> T2["Request thread 2"]
    T1 --> Mix["Shared mutable state: data leaks across users"]
    T2 --> Mix
    Fix["Stateless beans, request-scoped data"] --> OK["Safe"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a cross-user data leak and race condition caused by storing mutable request state in a field on a Spring singleton bean."
2. **How does it work internally?** "Spring creates one instance of each `@Service` or `@Controller` per `ApplicationContext`, so concurrent Tomcat worker threads share that same `ArrayList` field, interleaving reads and writes across users."
3. **How have you used it?** "We keep all Spring singletons 100% stateless, passing data through method parameters, local variables on the thread stack, or immutable request DTOs."
4. **What problems did you encounter?** "In an early reporting service, a developer cached intermediate `Order` rows in a bean field, which caused `ConcurrentModificationException` under load and leaked one tenant's rows to another."
5. **What alternatives did you consider?** "We considered switching the bean to `@RequestScope` or wrapping the field in `Collections.synchronizedList`."
6. **Why did you choose your solution?** "Making the service stateless removes synchronization overhead and proxy complexity altogether—local variables on the stack are naturally thread-isolated."

---

### 07. You inject a prototype bean into a singleton and still get the same instance every time. Why?

#### 🎙️ 2-Minute Verbal Script
> "This is the classic **Prototype-in-Singleton Injection Trap**.
> 
> Spring resolves dependency injection **once at application startup** during bean initialization. 
> 1. When Spring creates the Singleton bean, it queries the `BeanFactory` for the Prototype dependency.
> 2. The Prototype bean is instantiated and injected into the Singleton's field.
> 3. For all subsequent HTTP requests throughout the application's entire lifetime, the Singleton bean uses that **same cached prototype instance** that was injected at startup!
> 
> **How to solve it properly**:
> 1. **Method Injection via `@Lookup`**: Spring dynamically overrides the method using CGLIB to fetch a fresh prototype instance from the `ApplicationContext` on every call.
> 2. **`ObjectProvider<MyPrototypeBean>`**: Inject `ObjectProvider<T>` and call `.getObject()` when needed.
> 3. **Provider / Factory Pattern**: Inject a `Provider<T>` (JSR-330)."

#### 💻 Production-Grade `@Lookup` & `ObjectProvider` Solution
```java
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class TokenGenerator {
    private final String tokenId = UUID.randomUUID().toString();
    public String getTokenId() { return tokenId; }
}

@Service
public class SecurityService {

    // Solution 1: ObjectProvider (Cleanest, No CGLIB bytecode generation)
    @Autowired
    private ObjectProvider<TokenGenerator> tokenGeneratorProvider;

    public String generateNewToken() {
        return tokenGeneratorProvider.getObject().getTokenId(); // Fresh instance every time!
    }

    // Solution 2: @Lookup method injection
    @Lookup
    public TokenGenerator getTokenGenerator() {
        return null; // Spring CGLIB dynamically generates implementation
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Sg["Singleton"] -->|"Injected once at creation"| P1["One prototype instance"]
    Fix["ObjectProvider / @Lookup / scoped proxy"] --> New["New instance per call"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's the prototype-in-singleton trap—injecting a `@Scope("prototype")` bean into a singleton gives you the same single instance for the life of the app."
2. **How does it work internally?** "Spring resolves constructor and `@Autowired` dependencies once when creating the singleton at startup, so it asks the `BeanFactory` for the prototype once and caches that reference."
3. **How have you used it?** "When a singleton service needs a fresh per-call object like `TokenGenerator`, we inject `ObjectProvider<TokenGenerator>` and call `getObject()` inside the method."
4. **What problems did you encounter?** "We saw a stateful builder bean marked `@Scope("prototype")` still carry stale fields from prior requests because it was injected directly into a singleton controller."
5. **What alternatives did you consider?** "We looked at `@Lookup` method injection and `ScopedProxyMode.TARGET_CLASS`."
6. **Why did you choose your solution?** "`ObjectProvider<T>` is explicit at the call site, avoids CGLIB proxy overhead on every method invocation, and is trivial to unit test."

---

### 08. Under load, your @Async tasks start minutes late and memory keeps climbing. Why?

#### 🎙️ 2-Minute Verbal Script
> "When `@Async` tasks start minutes late and memory climbs, you are experiencing **Task Queue Backlog in an Unbounded Queue**.
> 
> **What happened**:
> 1. Spring's default `@EnableAsync` configuration uses a `ThreadPoolTaskExecutor` backed by an **unbounded `LinkedBlockingQueue` (capacity `Integer.MAX_VALUE = 2.14` Billion)** or `SimpleAsyncTaskExecutor` (which spawns unthrottled threads).
> 2. Under heavy load, tasks arrive faster than the fixed pool of worker threads can process them.
> 3. Instead of rejecting tasks or applying backpressure, the executor enqueues millions of `Runnable` task objects onto the heap queue.
> 4. Memory climbs relentlessly as millions of tasks sit in memory. Tasks at the tail of the queue wait minutes before a worker thread picks them up.
> 
> **Production Fix**:
> Configure a custom `ThreadPoolTaskExecutor` with a **strictly bounded queue (e.g., 500 tasks)** and a sensible rejection policy like **`CallerRunsPolicy`** (which forces the calling web request thread to execute the task, naturally throttling incoming traffic)."

#### 💻 Production-Grade Bounded Async Config
```java
@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean(name = "taskExecutor")
    public Executor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(25);
        executor.setQueueCapacity(500); // STRICT BOUNDED QUEUE
        executor.setThreadNamePrefix("AsyncWorker-");
        // Backpressure: Calling thread runs the task if queue is full
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Load["Burst of @Async calls"] --> Q["Default executor: unbounded queue"]
    Q --> Grow["Queue grows: late tasks + memory climb"]
    Fix["Bounded ThreadPoolTaskExecutor + rejection policy + metrics"] --> OK["Backpressure"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's an unbounded `@Async` queue backlog—tasks pile up in memory during traffic bursts, delaying execution by minutes and driving heap usage up."
2. **How does it work internally?** "Spring's default `ThreadPoolTaskExecutor` uses a `LinkedBlockingQueue` of capacity `Integer.MAX_VALUE`, so when worker threads are busy, millions of `Runnable` closures accumulate on the heap instead of applying backpressure."
3. **How have you used it?** "We always define a custom `taskExecutor` bean with `setQueueCapacity(500)` and `ThreadPoolExecutor.CallerRunsPolicy()`, plus Micrometer gauges on queue depth."
4. **What problems did you encounter?** "During an email-notification spike, an unconfigured `@Async` pool queued 400,000 tasks in heap, delaying password-reset emails by 15 minutes before the pod OOM'd."
5. **What alternatives did you consider?** "We considered `AbortPolicy` (throwing `TaskRejectedException`) or offloading every `@Async` call to Kafka."
6. **Why did you choose your solution?** "For in-process async work, bounding the queue with `CallerRunsPolicy` applies natural backpressure to the caller without dropping tasks or adding broker infrastructure."

---

### 09. You return a JPA entity straight from a controller and the endpoint fails with infinite recursion. Why?

#### 🎙️ 2-Minute Verbal Script
> "When a JPA entity is returned directly from a `@RestController`, **Jackson JSON Serializer enters an infinite circular serialization loop**, throwing `StackOverflowError` (or `JsonMappingException: Direct self-reference leading to cycle`).
> 
> **The Architectural Breakdown**:
> 1. You have a bidirectional relationship: `@OneToMany List<OrderItem> items` on `Order`, and `@ManyToOne Order order` on `OrderItem`.
> 2. Jackson serializes `Order` $\to$ reads its `items` $\to$ serializes `OrderItem` $\to$ reads its parent `order` $\to$ serializes `Order` $\to$ repeats infinitely until the thread stack exhausts.
> 
> **Production Standards**:
> 1. **Never expose JPA Entities directly via REST APIs**: Always map entities to **immutable DTO Records** (`OrderResponseDTO`).
> 2. **Jackson Annotations (Hotfix)**: Place `@JsonIgnore` or `@JsonBackReference` on the child entity's parent field."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ent["JPA entity User <-> Orders"] --> Ser["Jackson serialization"]
    Ser --> Loop["User -> Orders -> User ... infinite recursion"]
    Fix["Return DTOs / @JsonIgnore"] --> OK["Stable API contract"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's an infinite JSON serialization loop (`StackOverflowError`) triggered when a controller returns a JPA entity with bidirectional `@OneToMany` / `@ManyToOne` links."
2. **How does it work internally?** "Jackson walks `Order` -> `items` -> `OrderItem` -> `order` -> `items` recursively without cycle breaking until the thread call stack overflows."
3. **How have you used it?** "In our REST controllers, we never return `@Entity` classes—we map entities to immutable Java `record` DTOs like `OrderResponseDTO` in the service or mapper layer."
4. **What problems did you encounter?** "Besides circular recursion, returning entities directly also triggered `LazyInitializationException` in prod when `open-in-view` was turned off and leaked internal DB columns."
5. **What alternatives did you consider?** "We tried `@JsonIgnore` and `@JsonManagedReference` / `@JsonBackReference` as a quick hotfix."
6. **Why did you choose your solution?** "DTO records decouple our public API contract from Hibernate proxies and schema changes, eliminating both recursion and accidental data exposure."

---

### 10. Every deploy, a few requests fail with 502. Code is fine. What happens to in-flight requests at shutdown?

#### 🎙️ 2-Minute Verbal Script
> "During a Kubernetes rolling deployment, 502 Bad Gateway errors occur due to a **race condition between Kubernetes Service Endpoint removal and JVM pod termination**.
> 
> **The Shutdown Timeline Race**:
> 1. Kubernetes sends `SIGTERM` to the old pod and simultaneously begins removing the pod IP from the Service/Ingress endpoints.
> 2. Endpoint removal takes 2–5 seconds to propagate across all kube-proxy nodes and AWS ALBs.
> 3. By default, Spring Boot immediately closes its listening HTTP port upon receiving `SIGTERM`.
> 4. Ingress/ALB continues forwarding new HTTP requests and in-flight TCP packets to the pod for the next 2 seconds. The pod rejects them with TCP `RST`, producing **HTTP 502 Bad Gateway**.
> 
> **Production Fix**:
> 1. Enable **Spring Boot Graceful Shutdown**: `server.shutdown=graceful`.
> 2. Add a Kubernetes **`preStop` lifecycle sleep hook** (`sleep 10`) to allow Ingress/kube-proxy to cleanly remove the pod from routing tables before the JVM stops accepting traffic."

#### 💻 Production Zero-Downtime Deployment Config
```yaml
# application.yml
server:
  shutdown: graceful
spring:
  lifecycle:
    timeout-per-shutdown-phase: 30s
```
```yaml
# Kubernetes Deployment Pod Spec
spec:
  containers:
    - name: api-service
      image: api-service:v2
      lifecycle:
        preStop:
          exec:
            command: ["/bin/sh", "-c", "sleep 10"] # Wait for kube-proxy endpoint drain
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant LB as Load balancer
    participant P as Pod
    LB->>P: In-flight request
    Note over P: SIGTERM, JVM exits abruptly
    P--xLB: Connection reset, 502
    Note over LB,P: Fix: graceful shutdown + preStop sleep + readiness fails first
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a rolling-deploy 502 race condition where the JVM exits on `SIGTERM` before Kubernetes finishes draining the pod IP from `kube-proxy` and the ingress/ALB."
2. **How does it work internally?** "Kubernetes sends `SIGTERM` and updates Endpoints asynchronously (taking 2–5 seconds); if Tomcat closes its socket immediately, in-flight and newly routed requests hit a TCP `RST` and the load balancer returns `502 Bad Gateway`."
3. **How have you used it?** "We enable `server.shutdown=graceful` with `timeout-per-shutdown-phase=30s` in Spring Boot and add a `preStop` `sleep 10` hook in the Kubernetes Deployment spec."
4. **What problems did you encounter?** "Every deploy used to drop 10–20 checkout requests with 502s even though readiness probes were configured, because endpoint propagation lagged behind `SIGTERM`."
5. **What alternatives did you consider?** "We tried tuning `terminationGracePeriodSeconds` alone, which didn't help because the JVM still shut down immediately on `SIGTERM`."
6. **Why did you choose your solution?** "Combining `preStop: sleep 10` (so the ALB stops sending new traffic) with `server.shutdown=graceful` (so Tomcat finishes active requests) eliminated deploy-time 502s completely."

---

# 🗄️ Part 3: Database Mechanics & Performance

---

### 11. Page 1 of your list API takes 20ms. Page 5,000 takes 4 seconds. Why, and what do you use instead?

#### 🎙️ 2-Minute Verbal Script
> "This is the **Deep Pagination Problem** caused by SQL `OFFSET`.
> 
> When executing `SELECT * FROM orders ORDER BY id LIMIT 20 OFFSET 100000`:
> The database engine **cannot jump directly to row 100,000**. It must scan the B-Tree index, fetch 100,020 rows from disk into memory, sort them, and then **discard the first 100,000 rows** to return the final 20. At Page 5,000, disk I/O and CPU explode.
> 
> **Production Fix: Keyset / Cursor-Based Pagination**:
> Instead of offset counting, remember the `id` of the last record seen on the previous page:
> `SELECT * FROM orders WHERE id > :lastSeenId ORDER BY id ASC LIMIT 20`
> This executes in **$O(\log N)$ constant time (under 10ms)** regardless of whether you are on Page 1 or Page 5,000,000 because it performs a direct B-Tree index seek."

```
OFFSET Pagination: [Scan 100,000 rows] ──► [Discard 100,000] ──► Return 20 (Takes 4000ms!)
Cursor Pagination: [B-Tree Seek to ID > 542100] ───────────────► Return 20 (Takes 10ms!)
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Off["OFFSET 100000 LIMIT 20"] --> Scan["DB scans and discards 100k rows"]
    Key["Keyset: WHERE id > :last ORDER BY id LIMIT 20"] --> Idx["Index seek, constant time"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's deep `OFFSET` pagination degradation—`LIMIT 20 OFFSET 100000` slows down linearly as the page number grows."
2. **How does it work internally?** "The database can't jump to row 100,000 in a B-Tree; it has to scan and sort all 100,020 rows and throw away the first 100,000 before returning 20."
3. **How have you used it?** "In our infinite-scroll and export APIs, we switched to keyset/cursor pagination (`WHERE id > :lastSeenId ORDER BY id ASC LIMIT 20`), returning an opaque cursor token to the client."
4. **What problems did you encounter?** "Page 5,000 of our orders endpoint hit 4 seconds and spiked DB CPU during batch exports; keyset pagination also meant we couldn't support jumping directly to arbitrary page numbers like 'Page 412'."
5. **What alternatives did you consider?** "We considered caching `OFFSET` pages in Redis or using `ROW_NUMBER()` materialized views."
6. **Why did you choose your solution?** "Keyset pagination does a direct $O(\log N)$ B-Tree seek in under 10ms at any depth with zero extra cache infrastructure."

---

### 12. You read the same row twice in one transaction and get two different values. Is that a bug?

#### 🎙️ 2-Minute Verbal Script
> "No, this is **not a bug**—it is the standard **Non-Repeatable Read anomaly**, which is completely expected under the default **`READ COMMITTED` isolation level** in PostgreSQL, Oracle, and SQL Server.
> 
> **How it occurs**:
> 1. Transaction A begins and reads row 1 (`balance = $100`).
> 2. Simultaneously, Transaction B updates row 1 (`balance = $200`) and **commits**.
> 3. Transaction A reads row 1 again. Because Transaction B has committed and Transaction A is under `READ COMMITTED`, Transaction A sees the new committed value (`$200`).
> 
> **How to guarantee identical reads in the same transaction**:
> 1. Elevate the isolation level to **`REPEATABLE READ`** (or `SERIALIZABLE`). PostgreSQL uses MVCC snapshots: Transaction A sees a static snapshot of the database taken at the start of its first query.
> 2. Or acquire a shared lock using `SELECT ... FOR SHARE`."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Tx["Single transaction"] --> R1["Read 1: 100"]
    Other["Other tx commits 200"] --> R2["Read 2: 200"]
    R2 --> NR["Non-repeatable read (READ COMMITTED default)"]
    Fix["REPEATABLE READ / SERIALIZABLE if required"] -.-> NR
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a Non-Repeatable Read—seeing two different values for the same row within one transaction under `READ COMMITTED`."
2. **How does it work internally?** "Under `READ COMMITTED` (the default in PostgreSQL and Oracle), each `SELECT` takes a fresh MVCC snapshot, so if another transaction commits an `UPDATE` between your two reads, your second `SELECT` sees the newly committed value."
3. **How have you used it?** "For financial reconciliation reports that run multiple queries over the same balance state, we set `@Transactional(isolation = Isolation.REPEATABLE_READ)` or use `SELECT ... FOR SHARE`."
4. **What problems did you encounter?** "A report job summed line items and then re-read the account balance in the same transaction, producing a mismatch whenever a concurrent deposit committed mid-report."
5. **What alternatives did you consider?** "We considered `SERIALIZABLE` everywhere or locking the whole table."
6. **Why did you choose your solution?** "`REPEATABLE READ` gives a consistent transaction-start MVCC snapshot in PostgreSQL without `SERIALIZABLE` retry overhead or blocking concurrent writers."

---

### 13. You delete 10 million old rows in one statement and replica lag jumps to an hour. What should you have done?

#### 🎙️ 2-Minute Verbal Script
> "Executing `DELETE FROM audit_logs WHERE created_at < '2025-01-01'` on 10 million rows in a single monolithic transaction causes severe database trauma:
> 1. **Massive Write-Ahead Log (WAL / Binlog) Generation**: Generates gigabytes of replication logs.
> 2. **Single-Threaded Replication Lag**: Read replicas apply replication logs sequentially. Applying 10 million deletes takes over an hour, during which read replicas serve stale data.
> 3. **Row/Table Lock Contention**: Holds exclusive locks on millions of rows, blocking other application queries.
> 
> **What should have been done**:
> 1. **Batch Chunking (Recommended for existing tables)**: Delete in small batches of 5,000 rows with a sleep interval to allow replicas to catch up:
>    `DELETE FROM audit_logs WHERE id IN (SELECT id FROM audit_logs WHERE created_at < '2025-01-01' LIMIT 5000);`
> 2. **Horizontal Range Table Partitioning (Architectural Fix)**: Partition by month (`PARTITION BY RANGE (created_at)`). Dropping 10 million old records becomes an instantaneous **$O(1)$ metadata DDL operation**: `DROP TABLE audit_logs_2024_q1;` generating zero WAL records."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Big["DELETE 10M rows in one statement"] --> Log["Giant WAL / binlog event"]
    Log --> Lag["Replica lag: 1 hour"]
    Fix["Batches of 5-10k + sleep, or drop old partition"] --> OK["Lag stays flat"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's replication lag and lock contention caused by deleting millions of rows in a single giant transaction."
2. **How does it work internally?** "A single 10M-row `DELETE` floods the WAL/binlog with gigabytes of row changes that a single-threaded replica apply loop must replay sequentially, while holding row locks on the primary."
3. **How have you used it?** "For unpartitioned tables we run a throttled loop deleting 5,000 rows per batch with a short sleep; for time-series tables like `audit_logs`, we partition by month (`PARTITION BY RANGE (created_at)`) and `DROP TABLE` old partitions."
4. **What problems did you encounter?** "A one-shot cleanup script pushed read-replica lag to an hour, causing our read-only search endpoints to serve stale order statuses."
5. **What alternatives did you consider?** "We considered running `DELETE` during off-peak hours at 3 AM or scaling up the replica instance."
6. **Why did you choose your solution?** "Chunked deletes keep replica lag flat immediately on existing tables, and range partitioning makes future retention an instant $O(1)$ metadata drop."

---

# 🌐 Part 4: Distributed Systems & Microservices

---

### 14. One bad message crashes your Kafka consumer. It restarts, reads the same message and crashes again. What do you do?

#### 🎙️ 2-Minute Verbal Script
> "This is a **Poison Pill message** causing a crash-restart loop. Because the consumer crashes before committing the offset, upon restart it fetches the exact same corrupted offset, crashing repeatedly and halting partition progress.
> 
> **Production Dead Letter Queue (DLQ) Protocol**:
> 1. Configure Spring Kafka's **`DefaultErrorHandler`** paired with a **`DeadLetterPublishingRecoverer`**.
> 2. Configure an exponential retry policy (e.g., retry 3 times with 1s, 2s backoff).
> 3. If processing fails after max retries, the `DeadLetterPublishingRecoverer` automatically publishes the failed message to a DLQ topic (`<topic-name>.DLT`), injects the exception stacktrace into Kafka headers, and **commits the original offset**, allowing partition consumption to resume."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Poison["Poison message"] --> Crash["Consumer crashes, offset not committed"]
    Crash --> Loop["Restart: same message again"]
    Fix["Error handler: bounded retries -> Dead Letter Topic"] --> OK["Partition moves on"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a Kafka poison-pill loop—one malformed or unprocessable message crashes the consumer before offset commit, so every restart re-reads and crashes on the same offset."
2. **How does it work internally?** "Because the offset isn't committed on failure, Kafka re-delivers the exact same record; Spring Kafka's `DefaultErrorHandler` with `DeadLetterPublishingRecoverer` retries N times with backoff, then routes the record + stacktrace headers to `<topic>.DLT` and commits the offset."
3. **How have you used it?** "We configure `DefaultErrorHandler` with 3 exponential retries and a `DeadLetterPublishingRecoverer` across all our Spring Kafka listeners, paired with an alert on `.DLT` lag."
4. **What problems did you encounter?** "Before adding a DLT, a single schema-mismatch event halted an entire partition for 40 minutes while Kubernetes kept crash-looping the pod."
5. **What alternatives did you consider?** "We considered catching `Exception` and silently logging-and-skipping the message."
6. **Why did you choose your solution?** "Silently dropping messages loses customer data; routing poison pills to a `.DLT` keeps healthy traffic flowing while preserving the failed payload for replay after a fix."

---

### 15. Your Kafka consumer keeps getting kicked out of its group and reprocessing messages. Nothing crashed. Why?

#### 🎙️ 2-Minute Verbal Script
> "Your consumer was evicted because its **processing time exceeded `max.poll.interval.ms` (default: 5 minutes)**.
> 
> **The Kafka Heartbeat vs Processing Heartbeat Internal**:
> - Consumers have a background heartbeat thread sending heartbeats to the broker coordinator (`heartbeat.interval.ms = 3s`). This thread was healthy, so the node was alive.
> - However, Kafka requires the main thread to call `consumer.poll()` within `max.poll.interval.ms`. If a batch of 500 messages takes 6 minutes to process (e.g., slow DB/REST calls), Kafka assumes the consumer is hung/deadlocked.
> - The coordinator triggers a **Consumer Group Rebalance**, reassigns the partition to another consumer, and reprocesses all uncommitted messages.
> 
> **Production Fix**:
> 1. Reduce batch size: `max.poll.records = 50` (instead of 500).
> 2. Increase processing window: `max.poll.interval.ms = 600000` (10 minutes).
> 3. Offload heavy processing to an internal worker thread pool."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Slow["Processing longer than max.poll.interval.ms"] --> Kick["Broker thinks consumer is dead"]
    Kick --> Rebal["Rebalance + reprocessing"]
    Fix["Smaller max.poll.records, tune interval, offload slow work"] --> OK["Stable group"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's consumer group eviction without a crash—slow batch processing exceeds `max.poll.interval.ms` (default 5 minutes), causing the broker to rebalance and reprocess messages."
2. **How does it work internally?** "Kafka's background heartbeat thread keeps the TCP session alive, but the broker also requires `poll()` to be called within `max.poll.interval.ms`; if a 500-record batch takes 6 minutes, the coordinator kicks the consumer out."
3. **How have you used it?** "We dropped `max.poll.records` from 500 to 50, tuned `max.poll.interval.ms` to 600,000ms for heavy enrichment topics, and made sure downstream HTTP calls have tight timeouts."
4. **What problems did you encounter?** "When a downstream PDF service slowed down, our consumer batch took 7 minutes, triggering continuous rebalance storms and duplicate emails."
5. **What alternatives did you consider?** "We considered just raising `max.poll.interval.ms` to 30 minutes or pausing/resuming partitions manually."
6. **Why did you choose your solution?** "Shrinking `max.poll.records` to 50 keeps each batch predictable and fast without masking slow processing behind a huge poll-interval timeout."

---

### 16. A downstream call succeeds 99.9% of the time. One user request calls it 50 times. How often does that request fail?

#### 🎙️ 2-Minute Verbal Script
> "A 99.9% ($0.999$) individual success rate seems high, but reliability degrades exponentially across multiple sequential dependencies.
> 
> **The Probability Calculation**:
> - Probability that all 50 independent calls succeed:
>   $$P(\text{All 50 Succeed}) = (0.999)^{50} \approx 0.95115 \quad (95.12\%)$$
> - Probability that the user request fails (at least one downstream failure):
>   $$P(\text{Failure}) = 1 - 0.95115 = 0.04885 \quad (\mathbf{4.88\%})$$
> 
> **Implication**: Almost **1 out of every 20 user requests (5%) will fail completely!**
> 
> **Architectural Solutions**:
> 1. **Batch API**: Replace 50 individual calls with 1 bulk call.
> 2. **Local Caching**: Cache repetitive lookups.
> 3. **Retry with Full Jitter**: Implement retries on idempotent read endpoints."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    One["Success 0.999 per call"] --> Fifty["50 calls: 0.999^50 = 0.951"]
    Fifty --> Fail["About 4.9% of requests fail"]
    Fix["Fewer calls: batch, parallelize, cache, retry with budget"] --> OK["Higher end-to-end success"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's compound reliability degradation—making 50 sequential 99.9%-reliable calls in one request yields $0.999^{50} \approx 95.1\%$, meaning nearly 5% of requests fail."
2. **How does it work internally?** "Independent failure probabilities multiply across fan-out calls, so even three-nines per-call availability collapses when a request makes dozens of uncached round trips."
3. **How have you used it?** "In our catalog and pricing aggregators, we replaced per-item N+1 HTTP loops with bulk batch endpoints, added short-TTL Caffeine/Redis caching, and used jittered retries on idempotent reads."
4. **What problems did you encounter?** "A product-list endpoint looked healthy in per-RPC metrics (99.9%), yet 1 in 20 users saw a 500 error because it called the inventory service 50 times per page load."
5. **What alternatives did you consider?** "We considered retrying every single call 3 times inside the loop, which risked retry storms and huge tail latency."
6. **Why did you choose your solution?** "Batching 50 calls into 1 bulk request plus local caching fixes both the failure math and the latency in one shot."

---

### 17. You save an order and publish an event. The commit succeeds and the publish fails. Now what?

#### 🎙️ 2-Minute Verbal Script
> "This is the classic **Dual-Write Problem** in distributed systems. Writing to a database and publishing to Kafka cannot participate in a single ACID transaction without expensive, fragile Two-Phase Commit (2PC) protocols.
> 
> **The Production Solution: Transactional Outbox Pattern**:
> 1. **Atomic DB Transaction**: When saving the `orders` record, insert an event record into an `outbox` table in the **exact same database transaction**. Either both succeed or both roll back.
> 2. **Asynchronous Reliable Relay**:
>    - **Debezium CDC (Change Data Capture)** reads PostgreSQL WAL logs and streams outbox events to Kafka with zero application polling overhead.
>    - Or a background poller queries the outbox table and publishes to Kafka with at-least-once delivery."

```
[Client Request] ──► BEGIN TRANSACTION
                       ├── INSERT INTO orders (status, total) ...
                       └── INSERT INTO outbox (event_type, payload) ...
                     COMMIT TRANSACTION (100% Atomic!)
                           │
                     [PostgreSQL WAL Log] ──► [Debezium CDC] ──► [Kafka Topic]
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant S as Service
    participant DB
    participant K as Kafka
    S->>DB: Commit order + outbox row (one tx)
    DB-->>S: ok
    Note over S,K: Publish failed in old design = lost event
    S->>K: Relay publishes from outbox (retry until ack)
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's the Dual-Write problem—updating a database and publishing to Kafka are separate systems, so if the commit succeeds and the Kafka publish fails, downstream services miss the event."
2. **How does it work internally?** "With the Transactional Outbox pattern, we insert the event into an `outbox` table inside the exact same ACID transaction as the `orders` row, and a Debezium CDC connector (reading Postgres WAL) or poller relays it to Kafka with at-least-once guarantees."
3. **How have you used it?** "In our order service we write order state and outbox rows in one `@Transactional` method and stream the `outbox` table to Kafka via Debezium CDC."
4. **What problems did you encounter?** "Before switching to the outbox, a brief Kafka broker election dropped `OrderCreated` events right after Postgres committed, leaving orders stuck in `PAID` without fulfillment."
5. **What alternatives did you consider?** "We looked at XA/2PC distributed transactions and publishing inside `@TransactionalEventListener(AFTER_COMMIT)`."
6. **Why did you choose your solution?** "`AFTER_COMMIT` still loses events if the pod crashes right after DB commit, and 2PC doesn't scale—Transactional Outbox + Debezium gives atomic durability with zero 2PC overhead."

---

### 18. Someone runs KEYS * on production Redis and every request freezes for seconds. Why?

#### 🎙️ 2-Minute Verbal Script
> "Redis uses a **Single-Threaded Event Loop** to execute all client commands.
> 
> `KEYS *` traverses the entire keyspace in **$O(N)$ linear time**. On a Redis instance with 20 million keys, executing `KEYS *` occupies the single thread for 3–5 seconds. While `KEYS *` is running, every other get, set, and lock command from all application instances queues up behind it, causing connection timeouts and freezing the entire platform.
> 
> **Production Fix**:
> 1. **Never use `KEYS` in production**: Use **`SCAN`** (cursor-based non-blocking iteration: `SCAN 0 MATCH user:* COUNT 100`).
> 2. **Disable `KEYS` in `redis.conf`**:
>    `rename-command KEYS ""` (Disables the command completely)."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Keys["KEYS * scans all keys"] --> Block["Single-threaded Redis blocked"]
    Block --> Freeze["Every request waits"]
    Fix["SCAN with cursor, or disable KEYS via ACL"] --> OK["Incremental, non-blocking"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's Redis event-loop blocking—running `KEYS *` scans the entire keyspace in $O(N)$ time on Redis's single command thread, freezing all other requests."
2. **How does it work internally?** "Because Redis executes commands sequentially on one thread, a `KEYS *` across 20 million keys monopolizes the CPU for seconds while every `GET`, `SET`, and distributed lock queues up and times out."
3. **How have you used it?** "We disabled `KEYS` in `redis.conf` (`rename-command KEYS ""`) and via Redis ACLs, and updated our cache-inspection scripts to use cursor-based `SCAN 0 MATCH user:* COUNT 100`."
4. **What problems did you encounter?** "An on-call engineer ran `KEYS session:*` during a debug session and caused a 4-second platform-wide freeze and cascading circuit-breaker trips."
5. **What alternatives did you consider?** "We considered running `KEYS` only on a read replica."
6. **Why did you choose your solution?** "Even on a replica `KEYS` stalls replication reads; blocking `KEYS` via ACL and using `SCAN` (which yields between small batches) eliminates the footgun permanently."

---

### 19. A scheduled job runs on all 3 instances and the daily report goes out 3 times. How do you make it run once?

#### 🎙️ 2-Minute Verbal Script
> "Spring's `@Scheduled` annotation is strictly **in-memory per JVM**. When you scale an application to 3 pod instances, each JVM triggers its own internal scheduler independently at 08:00 AM.
> 
> **Production Solutions**:
> 1. **ShedLock (Recommended for Spring Boot)**: Annotate the scheduled method with `@SchedulerLock(name = "dailyReportLock", lockAtMostFor = "10m")`. ShedLock acquires a distributed lock in Redis or PostgreSQL. Only the first pod acquires the lock and executes; the other 2 pods skip execution.
> 2. **Kubernetes `CronJob`**: Move the scheduled task out of the long-running web application and run it as an independent single-replica Kubernetes CronJob container."

#### 💻 Production-Grade ShedLock Configuration
```java
@Configuration
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "10m")
public class SchedulerConfig {
    @Bean
    public LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(dataSource);
    }
}

@Component
public class ReportScheduler {

    @Scheduled(cron = "0 0 8 * * ?") // Every day at 8:00 AM
    @SchedulerLock(name = "sendDailyReport", lockAtLeastFor = "30s", lockAtMostFor = "5m")
    public void runDailyReport() {
        // Runs on EXACTLY ONE pod across the entire cluster!
        generateAndEmailReport();
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Cron["@Scheduled on 3 instances"] --> Dup["Report sent 3 times"]
    Fix["ShedLock (DB / Redis lock) or K8s CronJob or leader election"] --> One["Runs once"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's duplicate `@Scheduled` execution across replicas—when 3 pods run the same Spring scheduler, daily jobs and emails fire 3 times."
2. **How does it work internally?** "`@Scheduled` is strictly local to each JVM; ShedLock wraps the method with `@SchedulerLock`, acquiring a time-bounded distributed lock in Postgres or Redis so only the winning pod executes while the others skip."
3. **How have you used it?** "In our reporting service we added ShedLock backed by `JdbcTemplateLockProvider` on PostgreSQL with `lockAtMostFor="5m"` and `lockAtLeastFor="30s"`."
4. **What problems did you encounter?** "When we scaled from 1 to 3 pods for HA, customers received triple daily summary emails until we added ShedLock; we also had to tune `lockAtLeastFor` so clock skew didn't let a second pod re-run a fast 2-second job."
5. **What alternatives did you consider?** "We considered extracting the job into a standalone Kubernetes `CronJob` or running a dedicated single-replica worker deployment."
6. **Why did you choose your solution?** "ShedLock took 15 lines of config and reused our existing Postgres database without maintaining a separate `CronJob` container lifecycle."

---

### 20. You rename a field in your API response and every user on the old app version breaks. How should it have shipped?

#### 🎙️ 2-Minute Verbal Script
> "Renaming a field in a public API response is a **Breaking Change** that violates the contract with deployed mobile apps and third-party consumers.
> 
> **How it should have shipped (The Expand & Contract / Parallel Run Pattern)**:
> 1. **Phase 1 (Expand)**: Add the new field to the response while **retaining the old field**. Both fields return identical data in parallel:
>    `{"customerId": "123", "userId": "123"}`
> 2. **Phase 2 (Deprecate & Migrate)**: Mark the old field `@Deprecated` in OpenAPI/Swagger docs and notify consumers. Upgrade mobile apps to read the new field.
> 3. **Phase 3 (Contract)**: After analytics confirm 0% traffic on legacy client versions, safely remove the old field in the next major version (`/api/v2/`)."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Old["Rename field: userName -> name"] --> Break["Old app versions break"]
    Fix["Expand-contract: add new, keep old, deprecate, remove later"] --> OK["Backward compatible"]
    Ver["Versioned API + tolerant readers"] -.-> OK
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a breaking API contract change—renaming a JSON response field in-place breaks older mobile app versions and external consumers in the wild."
2. **How does it work internally?** "With the Expand-Contract pattern, you first add the new field alongside the old one (Expand), mark the old field `@Deprecated` while clients upgrade (Migrate), and only remove the old field once telemetry confirms zero legacy traffic (Contract)."
3. **How have you used it?** "When we renamed `userName` to `name` in our user profile API, we shipped both fields populated in parallel for two mobile release cycles and tracked legacy field usage in API analytics before retiring it."
4. **What problems did you encounter?** "Earlier on, a direct field rename broke iOS users who hadn't updated from the App Store for 3 weeks, forcing an emergency hotfix."
5. **What alternatives did you consider?** "We considered spinning up a brand new `/api/v2/profile` endpoint for a single field rename."
6. **Why did you choose your solution?** "Expand-Contract avoids duplicating entire controller/service trees for minor schema evolution while keeping 100% backward compatibility."

---

## 🏆 Summary Matrix of the 20 Modern Scenarios

| # | Domain | Core Dilemma | Senior Architectural Takeaway |
|---|---|---|---|
| **1-5** | **Java/JVM** | Floating-point drift, `BigDecimal` scale, commonPool blocking, Native OOM, Timezones | Use `BigDecimal.compareTo()`, isolated ThreadPools, NMT tracking, and UTC `Instant`. |
| **6-10** | **Spring Boot** | Shared state in singletons, Prototype caching, Async queues, Recursion, 502 deploys | Enforce statelessness, use `ObjectProvider`, bounded queues, DTOs, and graceful shutdown. |
| **11-13** | **Database** | Deep `OFFSET` lag, Non-repeatable reads, Massive delete replication lag | Keyset pagination (`WHERE id > ?`), MVCC snapshots, and partitioned table drops. |
| **14-20** | **Distributed** | Kafka Poison pills, `max.poll.interval`, Compound failure math, Dual-write, Redis `KEYS *`, Multi-instance jobs, API field renames | DLQ error handlers, Transactional Outbox, `SCAN` command, ShedLock, and Expand-Contract. |
