# Volume 1: Low-Level Java Concurrency, Memory Model & JVM Tuning (Q1 - Q10)
*Targeting Staff / Principal Full-Stack Interviews (Mercor, micro1, FAANG)*
*Candidate Context: Balasubramanian Shanmugham (16+ Years, Morgan Stanley CRM Batch Ingestion, SCJP 5.0, JCA/JCE)*

---

## Question 1: High-Throughput Ingestion (7,000 writes/sec) via Bounded Ring Buffers
**Interviewer:** *"On your resume, you note that at Morgan Stanley CRM you scaled batch writes 4x to sustain 7,000 interactions per second across 6 servers with zero production defects. Why didn't you just use standard Spring `@Async` or an `ExecutorService`? Walk me through the exact concurrency architecture, how you batched writes, and how you protected database connection pools from exhaustion."*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most engineers reach for Spring `@Async` under heavy traffic—in reality, an unbounded `ThreadPoolTaskExecutor` at 7,000 requests per second is a recipe for JVM OutOfMemory crashes and database exhaustion. Every brief database slowdown piles millions of interaction objects into `LinkedBlockingQueue`, triggering brutal garbage collection pauses until the node dies. To sustain 7,000 interactions per second across 6 nodes—roughly 1,200 writes per second per machine—I decoupled HTTP ingestion from PostgreSQL writes using a memory-bounded ring buffer inspired by LMAX Disruptor, backed by a fixed-capacity Java `ArrayBlockingQueue`.
>
> Email, SMS, and chat events are validated and enqueued in under 2 milliseconds. Background workers call `drainTo()` and flush in bulk via JDBC batching at an optimal batch size of 500 records per round-trip with PostgreSQL `rewriteBatchedStatements=true`, while HikariCP stays capped at 20 connections per node. At 80% queue capacity, we throttle non-critical channels and return HTTP 429 at the API gateway using a sliding window.
>
> To protect the 50ms in-memory buffer against hardware crashes, we keep the external message broker offset uncommitted until the JDBC batch commits to PostgreSQL disk."

### Working Java Code
```java
package com.bala.crm.ingestion;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import javax.sql.DataSource;

public class HighThroughputBatchIngestor {
    private final BlockingQueue<InteractionRecord> buffer;
    private final ScheduledExecutorService flusher;
    private final DataSource dataSource;
    private static final int BATCH_SIZE = 500;
    private static final int MAX_BUFFER_CAPACITY = 20_000;

    public record InteractionRecord(String interactionId, String customerId, String channel, String payload, long timestamp) {}

    public HighThroughputBatchIngestor(DataSource dataSource) {
        this.dataSource = dataSource;
        this.buffer = new ArrayBlockingQueue<>(MAX_BUFFER_CAPACITY);
        this.flusher = Executors.newScheduledThreadPool(4, r -> {
            Thread t = new Thread(r, "batch-writer");
            t.setDaemon(true);
            return t;
        });

        // Flush every 50ms or when batch size is reached
        for (int i = 0; i < 4; i++) {
            flusher.scheduleWithFixedDelay(this::flushBatch, 10, 50, TimeUnit.MILLISECONDS);
        }
    }

    public boolean ingest(InteractionRecord record) {
        return buffer.offer(record); // Non-blocking backpressure
    }

    private void flushBatch() {
        List<InteractionRecord> batch = new ArrayList<>(BATCH_SIZE);
        buffer.drainTo(batch, BATCH_SIZE);
        if (batch.isEmpty()) return;

        String sql = "INSERT INTO customer_interactions (interaction_id, customer_id, channel, payload, created_at) " +
                     "VALUES (?, ?, ?, ?, ?) ON CONFLICT (interaction_id) DO NOTHING";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            conn.setAutoCommit(false);
            for (InteractionRecord rec : batch) {
                ps.setString(1, rec.interactionId());
                ps.setString(2, rec.customerId());
                ps.setString(3, rec.channel());
                ps.setString(4, rec.payload());
                ps.setLong(5, rec.timestamp());
                ps.addBatch();
            }
            ps.executeBatch();
            conn.commit();
        } catch (SQLException ex) {
            System.err.println("Batch write error: " + ex.getMessage());
        }
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    API["7,000 writes/s across 6 nodes"] --> RB["Bounded ring buffer / ArrayBlockingQueue"]
    RB --> W["Fixed worker threads: batch 500 per insert"]
    W --> DB[("PostgreSQL")]
    RB -->|"Full"| Shed["Backpressure: 429 / caller-runs, never unbounded OOM"]
```

---

## Question 2: HikariCP Connection Pool Sizing & Starvation Under Spikes
**Interviewer:** *"Under sudden spikes of 10,000 QPS, junior engineers often increase HikariCP `maximumPoolSize` from 10 to 200, which actually degrades throughput and causes CPU thrashing. How do you size a connection pool mathematically, and how do you diagnose connection leak starvation in production?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Picture a two-hundred-lane tollbooth feeding a two-lane bridge—that is what happens when teams crank database connection pools into the hundreds. PostgreSQL and MySQL dedicate an OS backend process or thread to each connection, so 200 active connections on an 8-core server waste CPU on OS context switching and disk spindle or IO queue contention instead of running SQL. Following the HikariCP sizing formula—`(Core Count × 2) + Effective Spindle Count`—an 8-core database on SSDs peaks at 8 × 2 + 1, or roughly 17 to 20 connections per node. When pools look starved, the pool is rarely too small; the culprit is Connection Holding Time, where code holds transactions open across slow external HTTP calls, file I/O, or large JSON parsing. In production, we set `leakDetectionThreshold = 2000` (2 seconds) to log full allocation stack traces without killing the connection, and `connectionTimeout = 1500` (1.5 seconds) to fail fast instead of piling up threads. By watching `hikaricp.connections.pending` against `hikaricp.connections.active` in Dropwizard or Prometheus, thread dumps immediately pinpoint the leaky method."

### Working Java Configuration
```java
package com.bala.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;

public class OptimizedDataSourceConfig {
    public static DataSource createHikariDataSource() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:postgresql://db-primary.internal:5432/crm_db");
        config.setUsername("app_user");
        config.setPassword("vault_secret_token");

        // Optimal pool sizing: coreCount * 2 + 1
        config.setMaximumPoolSize(20);
        config.setMinimumIdle(10);

        // Fast-fail timeouts to prevent thread pile-up
        config.setConnectionTimeout(1500); // 1.5s max wait for connection
        config.setIdleTimeout(300_000);     // 5m idle cleanup
        config.setMaxLifetime(1800_000);   // 30m max lifetime to avoid DB server timeout drops

        // Active connection leak detector (Logs stacktrace if held > 2000ms)
        config.setLeakDetectionThreshold(2000);

        // Performance properties for PostgreSQL
        config.addDataSourceProperty("reWriteBatchedInserts", "true");
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

        return new HikariDataSource(config);
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Pods["App threads (200)"] --> Pool["Hikari pool = (cores x 2) + spindles, about 20"]
    Pool --> DB[("DB 8 cores")]
    Pool -->|"Pool exhausted"| Wait["connectionTimeout fails fast, queue visible"]
    Mon["Metrics: pending threads, usage time"] -.-> Pool
```

---

## Question 3: Java Memory Model (JMM), `volatile` & AtomicReference CAS
**Interviewer:** *"Explain the Java Memory Model's happens-before relationship. Why does `volatile boolean flag = true` prevent thread reordering, and why is `volatile count++` not thread-safe? How does `AtomicReference` or `VarHandle` solve this at the hardware assembly level?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "In modern multi-core architectures, CPU cores have local L1/L2 caches and write buffers. Modern JIT compilers and CPU out-of-order execution pipelines routinely reorder instructions for performance. The **Java Memory Model (JMM)** defines the formal contract for when one thread's memory write is guaranteed to be visible to another thread through **happens-before ordering**.
>
> When a variable is declared `volatile`:
> 1. The compiler emits hardware memory barriers (a `StoreStore` and `StoreLoad` fence on x86, or `dmb` on ARM).
> 2. Any write to a `volatile` variable establishes a happens-before relationship with subsequent reads of that variable. It flushes the CPU store buffer to coherent cache, ensuring that all writes performed *before* the volatile write become visible to any thread reading that volatile variable.
>
> However, `volatile count++` is **not atomic** because `count++` is three distinct bytecode operations: `getfield` (read), `iadd` (increment), and `putfield` (write). If two threads read simultaneously, both increment the same base value, resulting in lost updates.
>
> To achieve lock-free thread safety, we use `AtomicInteger` or `AtomicReference`, which compile directly to hardware Compare-And-Swap instructions, such as `LOCK CMPXCHG` on x86. In Java 9+, we use `VarHandle`, which provides fine-grained control over access modes (`getVolatile`, `compareAndSet`, `getAcquire`, `setRelease`), eliminating object allocation overhead while preserving hardware cache coherence."

### Working Java Code
```java
package com.bala.concurrency;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

public class LockFreeMetricsCounter {
    private volatile long counter = 0L;
    private static final VarHandle COUNTER_HANDLE;

    static {
        try {
            COUNTER_HANDLE = MethodHandles.lookup()
                .findVarHandle(LockFreeMetricsCounter.class, "counter", long.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    public void increment() {
        long current;
        do {
            current = (long) COUNTER_HANDLE.getVolatile(this);
            // Hardware LOCK CMPXCHG loop
        } while (!COUNTER_HANDLE.compareAndSet(this, current, current + 1));
    }

    public long get() {
        return (long) COUNTER_HANDLE.getVolatile(this);
    }
}
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant A as Thread A
    participant M as Main memory
    participant B as Thread B
    A->>M: write data
    A->>M: volatile write ready=true (release)
    B->>M: volatile read ready (acquire)
    M-->>B: true: happens-before
    B->>M: read data: visible
    Note over A,B: AtomicReference.compareAndSet for lock-free updates
```

---

## Question 4: CPU Cache Line Bouncing, False Sharing & `@Contended`
**Interviewer:** *"In a high-concurrency multi-threaded counter where 16 worker threads write to adjacent array indices in RAM, throughput collapses even though threads never write to the same index. What is happening at the hardware L3/L1 cache level, and how do you fix it in Java?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "When sixteen CPU cores suddenly run slower than one, the culprit is rarely your business logic—it is False Sharing inside the CPU cache. CPUs never read or write isolated bytes in main memory; they move 64-byte Cache Lines. If 16 worker threads update adjacent 8-byte `long` fields inside an array or object, those counters share the exact same 64-byte line.
>
> Under MESI coherence (Modified, Exclusive, Shared, Invalid), Core 1 writing `index 0` invalidates the entire line across every core. When Core 2 on another socket writes `index 1`, it hits an L1 cache miss, stalls while fetching the line over Intel UPI or AMD Infinity Fabric, and invalidates Core 1's copy.
>
> That continuous cache line bouncing saturates the memory bus while cores spend 90% of their cycles waiting. In Java, we pad independent variables onto separate 64-byte or 128-byte cache lines—historically with dummy `long p1, p2, p3, p4, p5, p6, p7;` fields, and in Java 8+ using `@jdk.internal.vm.annotation.Contended` with `-XX:-RestrictContended` for automatic 128-byte padding, the exact technique behind `LongAdder` and `ConcurrentHashMap`."

### Working Java Code
```java
package com.bala.concurrency;

import java.util.concurrent.atomic.AtomicLong;

public class FalseSharingBenchmark {
    // Bad layout: counters share the same 64-byte cache line
    public static class UnpaddedCounter {
        public volatile long value = 0L;
    }

    // Good layout: padded to prevent adjacent cache line invalidation
    public static class PaddedCounter {
        public long p1, p2, p3, p4, p5, p6, p7; // 56 bytes padding
        public volatile long value = 0L;        // 8 bytes (occupies unique 64-byte line)
        public long p8, p9, p10, p11, p12, p13, p14; // trailing padding
    }

    // Modern Java: using LongAdder (internally uses cell padding)
    public static class ModernCounter {
        private final java.util.concurrent.atomic.LongAdder adder = new java.util.concurrent.atomic.LongAdder();
        public void increment() { adder.increment(); }
        public long sum() { return adder.sum(); }
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    C1["Core 1 updates counter[0]"] --> L["Same 64-byte cache line"]
    C2["Core 2 updates counter[1]"] --> L
    L --> MESI["MESI invalidations bounce the line"]
    MESI --> Slow["16 cores slower than 1"]
    Fix["@Contended / padding / LongAdder cells"] --> Fast["Each counter owns its line"]
```


---

## Question 5: Diagnosing G1GC Mixed Collection Stalls vs ZGC Low-Latency Tuning
**Interviewer:** *"In a Spring Boot service handling 5,000 QPS with a 32GB heap, P99 latency spikes to 2.5 seconds every 10 minutes under G1GC. How do you analyze GC logs, identify humongous object allocations, and decide whether to tune G1GC or migrate to Generational ZGC?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is how I frame garbage collection stalls for engineering leadership: G1GC does not freeze at random—it chokes when oversized payloads fragment its memory grid. Multi-second P99 spikes in G1GC almost always trace back to Mixed Collection evacuation failures or Humongous Object allocation churn. G1GC splits the heap into 1MB to 32MB regions, and any object larger than 50% of a region is treated as a Humongous Object allocated straight into contiguous Old Generation regions. Bursts of 5MB email attachments or large JSON reports fragment Old Gen, trigger premature concurrent marking, and force Stop-The-World evacuation failures. We confirm this using `-Xlog:gc*,gc+phases=debug:file=/var/log/jvm/gc.log:time,uptime,pid:filecount=5,filesize=100M`, looking for `GC(124) Concurrent Mark (G1 Humongous Allocation)` and `to-space exhausted`. Inside G1GC, raising `-XX:G1HeapRegionSize=16m` or `32m` prevents humongous classification and lowering `-XX:InitiatingHeapOccupancyPercent=40` (from the default 45) starts marking earlier. Better yet, upgrading to Generational ZGC in JDK 21 (`-XX:+UseZGC -XX:+ZGenerational`) uses colored pointers and load barriers to mark, relocate, and process references concurrently—keeping pauses under 1ms even on a 32GB heap."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Sym["P99 spikes in G1"] --> Hum{"Humongous allocations (> 50% region)?"}
    Hum -->|"Yes"| R1["Raise region size or chunk payloads"]
    Sym --> Mix{"Mixed collection evacuation failure?"}
    Mix -->|"Yes"| R2["Lower IHOP, more headroom"]
    Sym --> Z["Or move to Generational ZGC: sub-ms pauses"]
```

---

## Question 6: JVM Profiling: JDK Flight Recorder (JFR) & `async-profiler` Flame Graphs
**Interviewer:** *"A critical Spring Boot pod in production is consuming 100% CPU, but thread dumps show no obvious deadlocks. You cannot attach a heavy GUI profiler like JProfiler or VisualVM in production due to overhead. How do you profile this live pod with under 2% overhead using JFR and `async-profiler`?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Attaching a traditional bytecode-instrumenting profiler in live production is like dismantling an engine mid-flight—it burns CPU, disrupts hot-spot inlining, and degrades the exact service you are diagnosing. Instead, I rely on non-intrusive sampling with JDK Flight Recorder (JFR) and `async-profiler`, keeping overhead under 1%. First, I capture an ad-hoc 60-second recording right inside the HotSpot JVM kernel using `jcmd <PID> JFR.start name=cpu_profile settings=profile.jfc duration=60s filename=/tmp/profile.jfr`, gathering CPU samples, allocations, thread locks, and file or socket I/O with zero interruption. Second, because standard JVM stack sampling suffers from Safepoint Bias, I run `./profiler.sh -e cpu -d 60 -f /tmp/flamegraph.html <PID>`. Using Linux `perf_events` and HotSpot's `AsyncGetCallTrace` API, `async-profiler` samples both Java frames and native kernel or C++ frames like GC and socket polling across safepoints. In the resulting HTML Flame Graph, wide top plateaus expose CPU hogs such as inefficient regex or redundant JSON serialization, while `-e lock` isolates lock contention and `-e alloc` pinpoints runaway transient allocations."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Production JVM"] --> JFR["JFR: jcmd JFR.start 60s (<1% overhead)"]
    Prod --> AP["async-profiler: CPU / alloc / lock"]
    JFR --> Mc["JDK Mission Control"]
    AP --> FG["Flame graph"]
    FG --> Fix["Widest frames = hot path to fix"]
```

---

## Question 7: Direct Memory (`sun.misc.Unsafe` / Off-Heap `ByteBuffer`) vs Heap
**Interviewer:** *"When handling streaming network data or building an off-heap cache, why would an architect choose `ByteBuffer.allocateDirect()` over standard byte arrays, and what are the trade-offs regarding GC pressure, JNI zero-copy, and memory leaks?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Every time your Java service writes an on-heap `byte[]` to a network socket via `SocketChannel.write()`, the JVM silently pays a hidden copy tax. Because Garbage Collection compaction could relocate a heap array mid-write, the JVM cannot hand its address straight to the OS kernel `write()` system call; instead, it allocates a temporary native buffer, copies the bytes off-heap, and then invokes the kernel. Direct Memory—via `ByteBuffer.allocateDirect()` or Netty `ByteBuf`—allocates native OS memory outside the heap using C `malloc`, unlocking two major wins. First, Zero-Copy I/O passes the direct pointer straight to OS kernel descriptors over DMA (Direct Memory Access), eliminating redundant CPU copies and slashing context switches. Second, Zero GC Pressure lets gigabytes of cached network chunks sit in memory without adding GC tracking overhead or pause spikes. The trade-off is lifecycle discipline: because direct allocation is expensive, you must pool buffers using tools like Netty's `PooledByteBufAllocator`, and because off-heap memory ignores `-Xmx` limits, a leak triggers the Linux OOM-Killer without ever throwing a Java `OutOfMemoryError`."

### Working Java Code
```java
package com.bala.io;

import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public class ZeroCopyDirectBuffer {
    public static void streamLargeFileDirect(Path source, Path destination) throws Exception {
        // Direct allocation bypasses JVM heap into native C memory
        ByteBuffer directBuffer = ByteBuffer.allocateDirect(64 * 1024); // 64KB native chunk

        try (FileChannel inChannel = FileChannel.open(source, StandardOpenOption.READ);
             FileChannel outChannel = FileChannel.open(destination, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {

            while (inChannel.read(directBuffer) > 0) {
                directBuffer.flip(); // Prepare buffer for draining
                outChannel.write(directBuffer); // Direct kernel DMA transfer
                directBuffer.clear(); // Reset pointers for next read
            }
        }
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Heap["On-heap byte[]"] -->|"copy to temp native buffer"| Sock["Socket write (kernel)"]
    Dir["Direct ByteBuffer / off-heap"] -->|"zero copy"| Sock
    Dir --> Risk["Manual lifecycle: pooling, MaxDirectMemorySize, leaks"]
```

---

## Question 8: Java 21 Virtual Threads (Project Loom) & Carrier Thread Pinning
**Interviewer:** *"Java 21 introduced Virtual Threads (Project Loom) allowing millions of concurrent tasks. Why can't you simply replace every fixed thread pool with `Executors.newVirtualThreadPerTaskExecutor()`? What is carrier thread pinning, and how do legacy `synchronized` blocks destroy Loom scalability?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Java 21 Virtual Threads from Project Loom promise effortless concurrency, yet one legacy keyword can quietly freeze your entire server. Virtual threads are lightweight, user-mode threads managed by the JVM, starting at a few hundred bytes on the heap instead of a 1MB OS stack. Whenever a virtual thread hits blocking I/O like a JDBC socket read or HTTP fetch, the JVM parks its continuation stack on the heap and unmounts it so the underlying OS Carrier Thread can run other work. The failure mode is Carrier Thread Pinning, which happens in two places: inside a `synchronized` block or method, or during a native JNI or foreign function call. When a pinned virtual thread blocks on I/O, it freezes its OS carrier thread. On a 16-core server with only 16 carrier threads, just 16 virtual threads hitting a slow database query inside `synchronized` will stall the entire JVM scheduler. To migrate safely, we replace `synchronized (lock)` with `ReentrantLock` so continuations can unmount cleanly, and catch pinning in production with `-Djdk.tracePinnedThreads=full`."

### Working Java Code: Eliminating Pinning
```java
package com.bala.concurrency;

import java.util.concurrent.locks.ReentrantLock;

public class LoomSafeService {
    // AVOID: synchronized blocks pin carrier threads during blocking I/O!
    // public synchronized void legacyBlockingCall() { ... }

    // PREFERRED: ReentrantLock yields carrier thread cleanly during blocking I/O
    private final ReentrantLock lock = new ReentrantLock();

    public void loomSafeBlockingCall() {
        lock.lock();
        try {
            // Virtual thread unmounts cleanly here during blocking network I/O
            Thread.sleep(100); // Represents remote DB/HTTP call
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            lock.unlock();
        }
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    VT["Virtual thread"] -->|"Blocking I/O: unmount"| Park["Continuation parked on heap"]
    Park --> Carrier["Carrier thread freed for others"]
    Pin["synchronized + blocking (pre Java 24)"] --> Stuck["Pins carrier"]
    Pin --> Fix["Use ReentrantLock, upgrade JDK"]
```

---

## Question 9: Preventing ThreadLocal Memory Leaks in Pooled Application Servers
**Interviewer:** *"In a Spring Boot microservice running on Tomcat, you use `ThreadLocal<SecurityContext>` to hold user credentials. After running for 3 weeks, the JVM crashes with an OutOfMemoryError in Metaspace / Heap. How does `ThreadLocal` cause memory leaks in thread pools, and how do you guarantee cleanup?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The real trap behind `ThreadLocal` leaks in servers like Tomcat or Netty is not sloppy code—it is a lifecycle collision between short-lived web requests and long-lived worker threads. Inside the JVM, every `Thread` holds a `ThreadLocalMap` whose keys are `WeakReference<ThreadLocal<?>>` instances, while the values remain strong references. Once an HTTP request finishes, your application reference disappears and GC collects the weak key, yet the worker thread does not die—it returns to the pool, holding the strong chain `Thread -> ThreadLocalMap -> Entry -> Value`, such as a `SecurityContext` or `ClassLoader`. Under dynamic class reloading or heavy traffic, those orphaned values pin megabytes of context objects and leak entire `ClassLoader` trees, exhausting heap or Metaspace. Our ironclad rule is calling `ThreadLocal.remove()` inside a `finally` block within a Spring `HandlerInterceptor` or Servlet `Filter`. Better still, in Java 21 we replace `ThreadLocal` with `ScopedValue`, which is immutable, bound to an execution scope, and released automatically on exit."

### Working Java Code: Filter Cleanup & Scoped Values
```java
package com.bala.security;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;

public class SecurityContextFilter implements Filter {
    private static final ThreadLocal<String> TENANT_CONTEXT = new ThreadLocal<>();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        try {
            HttpServletRequest req = (HttpServletRequest) request;
            String tenantId = req.getHeader("X-Tenant-ID");
            TENANT_CONTEXT.set(tenantId);

            chain.doFilter(request, response);
        } finally {
            // MANDATORY: Always remove in finally block to prevent thread pool leak
            TENANT_CONTEXT.remove();
        }
    }

    public static String getCurrentTenant() {
        return TENANT_CONTEXT.get();
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Request thread (pooled)"] --> TL["ThreadLocal.set(context)"]
    TL --> Done["Request ends"]
    Done -->|"No remove()"| Leak["Value stays strongly referenced by long-lived thread"]
    Fix["try / finally remove(), or ScopedValue"] --> OK["No leak"]
```

---

## Question 10: ForkJoinPool Work-Stealing Internals & Recursive Deadlocks
**Interviewer:** *"How does Java's `ForkJoinPool` work-stealing algorithm differ from a standard `ThreadPoolExecutor`, why does running blocking network calls inside Java Parallel Streams collapse application throughput, and how do you prevent recursive task deadlocks?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most developers love Java parallel streams for their one-line simplicity—until one slow API call quietly stalls the entire JVM. Unlike `ThreadPoolExecutor`, where workers contend over a single shared queue, `ForkJoinPool` gives each worker a private double-ended queue: `fork()` pushes subtasks onto the head in LIFO order for L1 cache locality, while idle workers steal from the tail of other deques in FIFO order to minimize contention. The hidden trap is that all Java Parallel Streams share one global `ForkJoinPool.commonPool()`, sized only to your CPU core count. If someone writes `list.parallelStream().map(url -> httpFetch(url))` against a sluggish remote service, every thread in that common pool blocks on network I/O, starving unrelated parallel operations across the JVM—including garbage collection helpers or UI event processing. The rule is straightforward: never run blocking I/O in parallel streams. If parallel blocking work is unavoidable, run it inside a custom isolated `ForkJoinPool` or wrap the call in `ForkJoinPool.managedBlock()` so the runtime spawns temporary compensation threads."

### Working Java Code
```java
package com.bala.concurrency;

import java.util.List;
import java.util.concurrent.ForkJoinPool;

public class IsolatedParallelStreamRunner {
    public static void runIsolatedTasks(List<String> items) {
        // Isolated pool: keeps commonPool free for system tasks
        ForkJoinPool customPool = new ForkJoinPool(8);
        try {
            customPool.submit(() -> 
                items.parallelStream().forEach(item -> {
                    // CPU-intensive computation
                    processComputation(item);
                })
            ).get();
        } catch (Exception e) {
            Thread.currentThread().interrupt();
        } finally {
            customPool.shutdown();
        }
    }

    private static void processComputation(String item) {
        // Pure CPU work
        item.hashCode();
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Fork["fork(): push to own deque head (LIFO)"] --> Idle["Idle worker steals from tail (FIFO)"]
    Blk["Blocking I/O inside common pool"] --> Dead["Starves all parallel streams"]
    Fix["Use dedicated pool / ManagedBlocker / virtual threads"] -.-> Blk
```
