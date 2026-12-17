# 02: Java: Core, Collections, Concurrency, JVM, Modern Java (Basic → Advanced)

> JD: *"Expert-level Java… production-grade Java code, refactoring complex codebases, resolve deep technical bottlenecks."*
> Basic answers are kept to **30–60 s**, because padding a basic answer sounds unnatural. Medium and Advanced answers are **1–2 min**, linked to your projects.
> Deeper existing material: [java-interview/](../java-interview/README.md).

| Level | Questions |
|---|---|
| Basic | B1–B14 |
| Medium | M1–M14 |
| Advanced | A1–A10 |

---

## Basic

### B1. JDK vs JRE vs JVM?
🎤 "Picture a restaurant: the **JVM** is the kitchen executing bytecode—handling class loading, the JIT compiler, and garbage collection. The **JRE** was that kitchen plus the standard-library pantry needed to run apps, while the **JDK** adds development tools like `javac`, `jlink`, `jcmd`, and `jfr`. Since Java 11, there is no separate JRE download. In production containers, I don't ship the entire warehouse: I use `jlink` to assemble a trimmed runtime containing only the modules my app needs, which shrinks container images considerably."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    JDK["JDK: javac, jar, jcmd, tools"] --> JRE["JRE: libraries + deployment"]
    JRE --> JVM["JVM: classloader, JIT, GC, runtime"]
    Src["Source .java"] -->|"javac"| BC["Bytecode .class"]
    BC --> JVM
```

### B2. `==` vs `equals()`, and the `hashCode` contract?
🎤 "Think of `==` as asking whether two keys are the exact same piece of metal, while `equals()` asks whether they unlock the same door. In Java, `==` compares references for objects and values for primitives, whereas `equals()` checks logical equality. The **hashCode contract** states that equal objects must return the same `hashCode`, though the reverse isn't required. Break it and `HashMap` or `HashSet` silently lose entries by checking the wrong bucket. For value types, I default to Java **records**, which generate a consistent `equals` and `hashCode` from all components."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Eq["== compares references"] --> Id["Same object?"]
    Eq2["equals() compares logical value"] --> Val["Same state?"]
    Con["Contract: equal objects => equal hashCode"] --> Map["HashMap bucket lookup works"]
```

### B3. Why is `String` immutable?
🎤 "Imagine handing out engraved passports instead of erasable whiteboards—once issued, nobody can tamper with them. Java makes `String` **immutable** for four reasons: security, so class names, file paths, and URLs can't mutate after validation; lock-free thread safety; **hash caching**, computing the hash once for ideal map keys; and the **string pool**, where literals are interned and shared. The trade-off is that concatenating in loops creates garbage, so use `StringBuilder`. Java 9+ compact strings also store Latin-1 text in just one byte per character."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Lit["String s1 = 'abc'"] -->|"Interned Once"| Pool["String Pool (Heap)"]
    Concat["Loop Concat '+'"] -->|"Allocates N Objects"| GC["High GC Pressure"]
    SB["StringBuilder.append()"] -->|"Mutable Internal byte[]"| Fast["Zero Intermediate Copies"]
```

### B4. `ArrayList` vs `LinkedList`?
🎤 "Choosing between `ArrayList` and `LinkedList` is like comparing a row of numbered lockers to a citywide scavenger hunt. `ArrayList` is a resizable array delivering O(1) random access, cache-friendliness, and amortised O(1) appends. `LinkedList` only gives O(1) inserts and removals at a known node, while random access drops to O(n) with poor cache locality. In practice, **`ArrayList` wins almost every time** because modern CPUs love contiguous memory. When I actually need a queue, I reach for **`ArrayDeque`**—I can't remember the last time `LinkedList` was the right choice in production."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    AL["ArrayList: array, O(1) get, O(n) middle insert"] --> Use1["Default choice, cache friendly"]
    LL["LinkedList: nodes, O(1) at ends with iterator"] --> Use2["Rarely wins in practice"]
```

### B5. How does `HashMap` work internally?
🎤 "Think of `HashMap` as numbered coat-check cubbies with an emergency filing cabinet. A key's `hashCode` is spread by XORing high bits into low bits and masked to an array index. Collisions form a linked list, which transforms into a **red-black tree once a bucket exceeds 8 entries** at capacity 64 or higher, dropping worst-case lookup from O(n) to O(log n). When size exceeds capacity times the 0.75 load factor, it resizes by doubling. Because it isn't thread-safe—concurrent resizes in old JDKs could even cause infinite loops—use **`ConcurrentHashMap`** instead."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Key["key.hashCode() spread"] --> Idx["bucket index"]
    Idx --> B["Bucket: linked list"]
    B -->|"8+ collisions"| Tree["Red-black tree"]
    Load["load factor 0.75 -> resize x2"] -.-> Idx
```

### B6. Checked vs unchecked exceptions? How do you design exception handling?
🎤 "Checked exceptions are like forcing every courier in a relay to sign a waiver for a failure they can't fix. Checked exceptions must be declared or caught, while unchecked ones extend `RuntimeException`. In service code, I prefer **unchecked domain exceptions** like `SeatUnavailableException` or `JobNotFoundException`, translated once at the boundary by a Spring `@ControllerAdvice` into RFC 9457 problem-details responses. My rules are simple: never swallow exceptions, preserve the cause, **log once at the boundary** rather than every layer, and never use exceptions for normal control flow."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Ex["Throwable"] --> Err["Error: do not catch"]
    Ex --> E["Exception"]
    E --> Chk["Checked: recoverable, caller must handle"]
    E --> RT["RuntimeException: programming / domain failure"]
    RT --> Adv["@RestControllerAdvice maps to API errors"]
```

### B7. `final` vs `finally` vs `finalize`?
🎤 "These three look like siblings, but they belong to completely different parts of Java. **`final`** locks down design intent—stopping reassignment, overriding, or subclassing. **`finally`** guarantees a block runs after try/catch, though I prefer **try-with-resources** for cleanup so closing never gets missed. **`finalize`** is deprecated for removal because it's unpredictable and slows garbage collection; use `Cleaner` or an explicit `close()` instead."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    F1["final: variable, method, class cannot change"] --> A["Compile-time guard"]
    F2["finally: block always runs"] --> B["Cleanup (prefer try-with-resources)"]
    F3["finalize(): deprecated"] --> C["Use Cleaner / AutoCloseable"]
```

### B8. Interface vs abstract class (modern Java)?
🎤 "An interface is a skill badge—a class can earn many—while an abstract class is a family tree, and you only get one. Interfaces define capabilities and, since Java 8, can include default and static methods. Abstract classes hold **shared state and constructors** under single inheritance. I default to interfaces plus composition, and use Java 17 **sealed interfaces**—like `JobCommand permits Pause, Resume, Stop`—so the compiler checks exhaustive `switch` statements over a closed hierarchy."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    I["Interface: contract, default + static methods, multiple"] --> Cap["Capabilities"]
    Ab["Abstract class: shared state + partial impl, single"] --> Base["Base type"]
    Sealed["sealed + records"] --> Model["Closed domain models"]
```

### B9. `Comparable` vs `Comparator`?
🎤 "Think of `Comparable` as how a library shelves books by default, while `Comparator` is how you stack them by urgency on your desk. **`Comparable`** defines a type's single natural ordering inside the class. **`Comparator`** is an external, composable rule—such as `Comparator.comparing(Job::priority).reversed().thenComparing(Job::createdAt)`—letting you sort one domain type many ways without polluting it. Just keep `compareTo` consistent with `equals`, or sorted sets behave strangely."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Cmp["Comparable: natural order inside class"] --> One["One ordering"]
    Cr["Comparator: external, composable"] --> Many["comparing().thenComparing()"]
```

### B10. When should you use `Optional`?
🎤 "`Optional` is a clear 'may be absent' sign at your API doorstep—not gift-wrapping for every drawer inside your house. Use it strictly as a **return type** for operations like `findById`, and **never for fields, parameters, or collections**—return an empty list instead. In callers, avoid unchecked `get()`, which hides null-like crashes; chain `orElseThrow`, `map`, and `ifPresentOrElse` so absence is handled cleanly."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ret["Return type Optional<T>"] --> Good["Absent value in API results"]
    Bad["Fields, params, collections"] --> No["Avoid: use null-object / overloads"]
    Good --> Chain["map / orElseThrow, never get()"]
```

### B11. Streams: intermediate vs terminal; `map` vs `flatMap`?
🎤 "Think of a Java Stream as an assembly line blueprint waiting for a start switch. **Intermediate operations** like `filter` and `map` are lazy—they wire up the pipeline and return another stream without running anything. Only a **terminal operation** like `collect`, `forEach`, or `reduce` triggers execution, after which the stream cannot be reused. Use `map` for one-to-one transforms, and `flatMap` for one-to-many flattening—for example, `orders.stream().flatMap(o -> o.lines().stream())`."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Src["Source"] --> Inter["Intermediate (lazy): filter, map, flatMap"]
    Inter --> Term["Terminal triggers pipeline: collect, reduce"]
    Map["map: 1 to 1"] -.-> Inter
    Flat["flatMap: 1 to many, flattens"] -.-> Inter
```

### B12. What are records? When would you not use them?
🎤 "A Java **record** is a laminated boarding pass—once printed, its data never changes. The compiler generates the constructor, accessors, `equals`, `hashCode`, and `toString`, making records ideal immutable carriers for DTOs, events, and value objects like `record SeatHeld(String bookingId, String seatId, Instant expiresAt)`. Where I won't use them is **JPA entities**, because ORMs require mutability, a no-arg constructor, and dynamic proxies."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Rec["record Point(int x, int y)"] --> Gen["Final fields, equals, hashCode, toString"]
    Gen --> Use["DTOs, value objects, sealed hierarchies"]
    No["Not for JPA entities or mutable state"] -.-> Rec
```

### B13. What's new and useful from Java 11 → 21 for an architect?
🎤 "Moving from Java 11 to Java 21 isn't a coat of paint—it transforms how we design services. For clean, expressive modeling, we gain **records, sealed types, pattern matching** for `instanceof` and `switch`, text blocks, `var`, sequenced collections, and the standard HTTP client. For runtime speed and visibility, we get **virtual threads** in Java 21, ZGC and generational ZGC, and always-on JFR profiling. Virtual threads and pattern matching fundamentally reshape how cleanly we write I/O-heavy services and domain logic."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    J11["Java 11: HttpClient, var in lambdas"] --> J17["17: records, sealed, text blocks"]
    J17 --> J21["21: virtual threads, pattern switch, sequenced collections"]
    J21 --> Arch["Architect impact: simpler code, cheaper concurrency, faster startup"]
```

### B14. Stack vs heap memory?
🎤 "Picture each thread carrying a personal notepad while sharing one warehouse. That notepad is the **stack**—private frames holding local primitives and references; unbounded recursion overflows it with `StackOverflowError`. The warehouse is the **heap**—shared and garbage-collected; too many live objects or a leak causes `OutOfMemoryError: Java heap space`. Meanwhile, **Metaspace** holds class metadata, where leaks typically come from classloader leaks during redeploys."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Stack["Stack: per thread, frames, primitives + refs"] --> Fast["Fast, auto freed"]
    Heap["Heap: shared, objects, GC managed"] --> GC["Young / Old generations"]
    Meta["Metaspace: class metadata (native)"] -.-> Heap
```

---

## Medium

### M1. How does `ConcurrentHashMap` achieve thread safety?
🎤 (~1 min) "Locking an entire library just to shelve one book destroys concurrency—Java 8+ `ConcurrentHashMap` locks only the single cubby in conflict. Instead of coarse segment locks, reads are **lock-free** via volatile reads of the bucket array. Writes use CAS to insert into an empty bucket, and only **synchronize on the first node of that bucket** on a collision, keeping contention strictly per bucket. Resizing is even cooperative, with threads helping transfer bins. As an architect, the real trap is check-then-act: `if (!map.containsKey(k)) map.put(k, v)` is still a race on a concurrent map. Always use **atomic compound operations** like `computeIfAbsent`, `merge`, and `compute`—and keep the `computeIfAbsent` function short and non-recursive, because it runs while holding the bin lock."

```java
// per-tenant counters without races
ConcurrentHashMap<String, LongAdder> perTenant = new ConcurrentHashMap<>();
perTenant.computeIfAbsent(tenantId, t -> new LongAdder()).increment();
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Put["put: CAS on empty bin"] --> Lock["Contended bin: synchronized on bin head"]
    Get["get: lock-free volatile read"] --> Fast["Scales with cores"]
    Tree["Treeify long chains"] -.-> Lock
```

### M2. Explain `volatile`, happens-before and the Java Memory Model.
🎤 (~1 min) "Imagine two engineers working off private scratchpads until one updates the shared wallboard. The **Java Memory Model's happens-before** rules define when one thread's writes become visible to another; without them, CPUs and the JIT freely reorder or cache values. Marking a field **`volatile`** guarantees **visibility and ordering**—a volatile write happens-before every subsequent read—but gives **no atomicity**, so `count++` remains a race. Other happens-before edges come from `synchronized` unlock-to-lock, `Thread.start` and `join`, and `java.util.concurrent` utilities. Classic uses are a volatile `running` shutdown flag and safe publication in double-checked locking, though for singletons I prefer the holder idiom, an enum, or simply letting Spring manage them."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant W as Writer thread
    participant M as Memory
    participant R as Reader thread
    W->>M: write data
    W->>M: volatile write flag=true
    R->>M: volatile read flag
    M-->>R: true (happens-before)
    R->>M: read data: guaranteed visible
```

### M3. `synchronized` vs `ReentrantLock` vs `ReadWriteLock` vs `StampedLock`?
🎤 (~1 min) "Choosing a lock is like picking traffic control—from a deadbolt to a timed turnstile—while knowing a one-way bridge needs no signal at all. **`synchronized`** is simple and JIT-optimised, though before Java 24 blocking inside it pinned virtual threads. **`ReentrantLock`** adds `tryLock` with timeouts, interruptible locking, fairness, and multiple conditions, helping break deadlocks via timeouts. `ReentrantReadWriteLock` lets many readers proceed, though writers can starve. `StampedLock` adds fast **optimistic reads** for read-heavy data, but it's non-reentrant and easy to misuse. In our CRM engine, the bigger architectural win was **removing shared locks entirely** via single-writer threads and ring buffers."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Need{"Need"} -->|"Simple mutual exclusion"| S["synchronized"]
    Need -->|"tryLock, timeout, fairness, conditions"| RL["ReentrantLock"]
    Need -->|"Read heavy"| RW["ReadWriteLock"]
    Need -->|"Optimistic reads, very hot"| SL["StampedLock"]
```

### M4. How do you size thread pools?
🎤 (~1.5 min) "An undersized thread pool stalls work; an unbounded one is a waiting room with no fire exit that eventually collapses the building. Sizing starts with the workload: cores plus one for CPU-bound tasks, and cores × (1 + wait time / compute time) for I/O-bound work—then validate under load watching latency, CPU, and queue depth. I enforce three production rules. First, **always use bounded queues** with an explicit rejection policy; `Executors.newFixedThreadPool` hides overload in an unbounded queue until OOM. Second, **isolate pools per dependency** as bulkheads so one slow downstream never causes the cascading failure we hit in our scheduler. Third, **name your threads** for readable dumps. In Java 21, I often swap blocking I/O pools for **virtual threads** and cap downstream concurrency with a semaphore."

```java
ThreadPoolExecutor ingest = new ThreadPoolExecutor(
        16, 32, 30, TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(10_000),                      // bounded: backpressure
        Thread.ofPlatform().name("ingest-", 0).factory(),
        new ThreadPoolExecutor.CallerRunsPolicy());            // slow the producer instead of dropping
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    CPU["CPU-bound: N cores + 1"] --> Size["Pool size"]
    IO["I/O-bound: cores x (1 + wait/compute)"] --> Size
    Size --> Q["Bounded queue + rejection policy"]
    Q --> Mon["Monitor queue depth, saturation"]
    VT["Or virtual threads for blocking I/O"] -.-> IO
```

### M5. `CompletableFuture`: composition, error handling, pitfalls?
🎤 (~1 min) "`CompletableFuture` lets you orchestrate async calls like a kitchen brigade—until one missing timer stalls the entire pass. You transform results with `thenApply`, chain dependent async calls with `thenCompose`, run work in parallel with `thenCombine` or `allOf`, and recover with `exceptionally` or `handle`. Three pitfalls show up repeatedly. First, async methods without an executor run on the **common ForkJoinPool**, which starves on blocking I/O—always pass an explicit executor. Second, add `orTimeout` or `completeOnTimeout` so a hung downstream never hangs forever. Third, exceptions arrive wrapped in **`CompletionException`**, so unwrap them before handling domain errors."

```java
var seats = CompletableFuture.supplyAsync(() -> inventory.available(trainId), io)
        .orTimeout(300, MILLISECONDS);
var fares = CompletableFuture.supplyAsync(() -> pricing.fares(trainId), io)
        .completeOnTimeout(Fares.cached(trainId), 200, MILLISECONDS);   // degrade, don't fail
SearchResult r = seats.thenCombine(fares, SearchResult::new).join();
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    A["supplyAsync(fetchUser)"] --> B["thenCompose(fetchOrders)"]
    A --> C["thenCombine(fetchPrefs)"]
    B --> D["allOf(...)"]
    C --> D
    D --> E["exceptionally / handle"]
    Pit["Pitfall: default pool + blocking calls"] -.-> A
```

### M6. Virtual threads: when to use them, and when not to?
🎤 (~1.5 min) "Traditional platform threads are like hiring a waiter who stands frozen at the kitchen window waiting for soup; **virtual threads** in Java 21 let that waiter serve thousands of tables while the soup simmers. Scheduled cheaply by the JVM, they release the carrier thread while blocking on I/O—ideal for REST, JDBC, and thread-per-request services, enabled in Spring Boot 3.2+ via `spring.threads.virtual.enabled=true`. Still, respect four boundaries. CPU-bound work gets zero benefit. Watch **pinning**: before Java 24, blocking inside `synchronized` or native code pins the carrier, so prefer `ReentrantLock` on hot paths. **Never pool virtual threads**—create one per task—and replace heavy `ThreadLocal` code with `ScopedValue`. Finally, a million virtual threads will exhaust a 50-connection DB pool, so bound concurrency with semaphores or bulkheads: **virtual threads make blocking cheap, they don't make your database bigger**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Request"] --> VT["Virtual thread (cheap, millions)"]
    VT -->|"Blocking I/O parks"| Carrier["Few carrier threads"]
    Good["Great: blocking I/O services"] -.-> VT
    Bad["Avoid: CPU-bound, synchronized pinning, ThreadLocal heavy"] -.-> VT
```

### M7. G1 vs ZGC vs Shenandoah vs Parallel: how do you choose?
🎤 (~1 min) "Garbage collectors trade highway speed for ride smoothness—some close lanes briefly to sweep, while others resurface the road beneath rolling traffic. **Parallel GC** delivers top throughput for batch jobs where pauses don't matter. **G1** is the balanced, region-based default with a typical 200 ms pause target, fitting most services. For latency-sensitive APIs with big heaps, **ZGC** (generational since Java 21) and Shenandoah perform concurrent compaction with **sub-millisecond pauses** regardless of heap size, at a small CPU and throughput cost. I choose by measuring GC logs or JFR under realistic load, comparing P99 latency against CPU. For our scheduler and booking APIs, P99 targets justified trying ZGC, while Spark-style batch runs belong on Parallel or G1."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Q{"Priority"} -->|"Balanced default"| G1["G1"]
    Q -->|"Ultra-low pause, big heaps"| Z["Generational ZGC"]
    Q -->|"Low pause, Red Hat stacks"| Sh["Shenandoah"]
    Q -->|"Batch throughput"| P["Parallel"]
```

### M8. How do you diagnose a memory leak in production?
🎤 (~1.5 min) "A production memory leak is like a hotel losing checkout records—old-gen climbs after every full GC until `OutOfMemoryError` or GC thrashing hits. I diagnose it in four steps. First, confirm the rising post-GC baseline via GC logs or JFR. Second, always run with `-XX:+HeapDumpOnOutOfMemoryError` writing to a volume, or take a live dump carefully with `jcmd <pid> GC.heap_dump` knowing it pauses the JVM. Third, analyse in Eclipse MAT using the dominator tree, leak suspects, and paths to GC roots for the biggest retainers. Common culprits are **unbounded caches** like a `static Map` without eviction—fixed with Caffeine max size and TTL—uncleared **`ThreadLocal`** values in pooled threads, deregistered-never listeners, and huge result sets loaded whole. Fourth, fix it and add a **regression guard** with a cache-size metric and alert."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Sym["Heap grows after GC"] --> Dump["jcmd GC.heap_dump / -XX:+HeapDumpOnOutOfMemoryError"]
    Dump --> MAT["Eclipse MAT: dominator tree"]
    MAT --> Path["Path to GC roots"]
    Path --> Fix["Fix static cache / listener / ThreadLocal leak"]
```

### M9. Immutability and defensive copying: why does an architect care?
🎤 (~45 s) "Think of an immutable object like a notarized receipt—once printed, nobody can quietly scribble a different number on it while it passes from desk to desk. Because state never changes, immutable objects are **thread-safe by construction**, effortless to cache and share, and far simpler to reason about. In Java, I enforce this with `final` fields, no setters, `List.copyOf` for defensive collection copies, and records. Nowhere does this matter more than event-driven systems: **events must be immutable facts**. Mutating an event after publishing is one of the nastiest bugs you will ever chase."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Mut["Mutable shared object"] --> Risk["Races + hidden coupling"]
    Imm["Immutable + defensive copies"] --> Safe["Thread-safe, cache-safe, easy to reason"]
    Imm --> Tools["records, List.copyOf, unmodifiable"]
```

### M10. `equals`/`hashCode` for JPA entities?
🎤 (~1 min) "Imagine checking your coat at a theater, getting a blank ticket, and having the number stamped only after you sit down—good luck finding your coat later. Using a database-generated ID alone does that to a `HashSet`: it starts null before persist, then its hash changes after save, breaking membership. Using all fields is worse, breaking on lazy proxies and collections. Pick one of three safe options: an immutable, unique **business key** like `bookingReference`; an application-assigned UUID at construction; or the Vlad Mihalcea pattern—equality on non-null ID paired with a **constant `hashCode`** from the class."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ent["JPA Entity"] --> ID["Use business key or id with null-safe equals"]
    ID --> HC["hashCode stable across persist (constant or business key)"]
    Proxy["Hibernate proxies: use instanceof / getClass carefully"] -.-> ID
```

### M11. `ThreadLocal` pitfalls, especially with thread pools and tenant context?
🎤 (~1 min) "Think of a thread pool like a fleet of rental cars: if the last driver leaves a briefcase in the trunk, the next customer drives off with someone else's secrets. Because pool threads are reused, an uncleared `ThreadLocal` **leaks data to the next request**—in a multi-tenant system, that is a cross-tenant data leak, not just a memory leak. Always clear it in a `finally` block inside a servlet filter or AOP aspect. Also, `ThreadLocal` won't propagate to async executors automatically, so use a `TaskDecorator` or Micrometer context-propagation. With virtual threads and Java 25, prefer **`ScopedValue`**—immutable and bounded to a scope."

```java
try { TenantContext.set(tenantId); chain.doFilter(req, res); }
finally { TenantContext.clear(); }     // never skip this
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Request sets TenantContext in ThreadLocal"] --> Pool["Thread returns to pool"]
    Pool -->|"No remove()"| Leak["Next request sees old tenant (data leak)"]
    Fix["try/finally remove(), or ScopedValue"] --> Safe["Context cleared"]
```

### M12. Parallel streams: when are they a bad idea?
🎤 (~45 s) "Parallel streams in server code are like letting one shopper commandeer every checkout lane in the supermarket. Under the hood, they use the **shared common ForkJoinPool**, so one request's parallel stream competes directly with every other request on the box. They also backfire for blocking I/O inside the stream, small datasets where coordination overhead exceeds the gain, and order-dependent or stateful lambdas. Reserve them strictly for large, CPU-bound batch computations with a custom pool—or better yet, use explicit executors where concurrency is visible and bounded."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    PS["parallelStream"] --> FJ["Common ForkJoinPool shared by all"]
    FJ --> Bad["Blocking I/O, small data, ordering, shared state"]
    Good["Large CPU-bound, stateless"] --> OK["Safe to use + measure"]
```

### M13. Generics: type erasure, wildcards (PECS)?
🎤 (~45 s) "Think of Java generics like shipping labels checked at the warehouse door and peeled off before the truck departs. Generics are **compile-time only** and erased at runtime, which is why `new T[]` or `instanceof List<String>` will not work. When designing APIs, follow PECS: **Producer Extends, Consumer Super**—as in `copy(List<? super T> dst, List<? extends T> src)`. Whenever framework code genuinely needs the runtime type, pass a `Class<T>` or a `TypeReference`, just as Jackson does."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Erase["Type erasure at runtime"] --> Lim["No new T(), no List<int>"]
    PECS["PECS: Producer extends, Consumer super"] --> Wild["? extends T read, ? super T write"]
    Wild --> API["Flexible, safe APIs"]
```

### M14. How do you make code testable and refactorable in a legacy Java codebase?
🎤 (~1.5 min) "You don't renovate a bridge during rush hour by tearing down the main pillars—you build scaffolding underneath first. In a legacy codebase, I start with **characterization tests** that lock down current behavior, bugs and all, before changing a line. Next, I carve out **seams**: extracting interfaces around static calls, database access, and time (`Clock`) so dependencies can be injected. Then I refactor in **small, behavior-preserving steps**—extracting methods or classes, introducing parameter objects, replacing conditionals with polymorphism—with tests green on every step. I add **ArchUnit** rules to stop new violations, like blocking controllers from calling repositories directly, and prioritize hotspots by change frequency times complexity. Strangler fig is how we modernize architecture; characterization tests and seams are how we modernize code."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Legacy["Legacy code"] --> Char["Characterization tests"]
    Char --> Seam["Introduce seams: interfaces, DI"]
    Seam --> Ref["Small safe refactors"]
    Ref --> CI["Mutation + coverage gates in CI"]
```

---

## Advanced

### A1. Design a lock-free, high-throughput ingestion pipeline in Java (CRM case) ✅
🎤 (~2 min) "Picture an assembly line where every station has its own slot on a moving conveyor belt—nobody ever stops to fight over a shared toolbox. That is how we ingested bursty email, SMS, call, and chat events at up to 7,000 per second across six servers with zero loss and audit-ready records. We used **single-writer stages connected by bounded ring buffers**. Producer connectors claimed pre-allocated slots via a CAS sequence counter—zero locks and zero per-event garbage. Dedicated **consumer stages** handled parse-and-validate, enrich, and a **batch writer** that flushed every **500 records or 50 milliseconds**, whichever came first, using JDBC `addBatch` and `executeBatch` with **idempotent upserts** keyed by interaction ID into partitioned tables. When the buffer filled, **backpressure** made producers wait or slowed polling so we never hit OOM. Removing lock contention, random memory access, and per-record round trips yielded a 4× throughput gain. Today, I'd add Kafka upfront for crash safety and virtual threads for connector I/O."

```java
/** Size-or-time micro-batcher: flush on 500 records or 50 ms, whichever first. */
public final class MicroBatchWriter implements Runnable {
    private final BlockingQueue<Interaction> queue = new ArrayBlockingQueue<>(50_000); // bounded = backpressure
    private final DataSource ds;
    private volatile boolean running = true;

    public MicroBatchWriter(DataSource ds) { this.ds = ds; }

    public void submit(Interaction i) throws InterruptedException { queue.put(i); }   // blocks when full

    @Override public void run() {
        List<Interaction> batch = new ArrayList<>(500);
        while (running || !queue.isEmpty()) {
            try {
                long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(50);
                while (batch.size() < 500) {
                    long left = deadline - System.nanoTime();
                    if (left <= 0) break;
                    Interaction i = queue.poll(left, TimeUnit.NANOSECONDS);
                    if (i == null) break;
                    batch.add(i);
                    queue.drainTo(batch, 500 - batch.size());           // grab whatever is ready
                }
                if (!batch.isEmpty()) { flush(batch); batch.clear(); }
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); running = false; }
        }
    }

    private void flush(List<Interaction> batch) {
        String sql = """
            INSERT INTO interactions (interaction_id, client_id, channel, occurred_at, payload)
            VALUES (?, ?, ?, ?, ?::jsonb)
            ON CONFLICT (interaction_id) DO NOTHING""";                  // idempotent on retry
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            c.setAutoCommit(false);
            for (Interaction i : batch) {
                ps.setString(1, i.id()); ps.setString(2, i.clientId()); ps.setString(3, i.channel());
                ps.setTimestamp(4, Timestamp.from(i.occurredAt())); ps.setString(5, i.payloadJson());
                ps.addBatch();
            }
            ps.executeBatch();
            c.commit();
        } catch (SQLException e) {
            throw new IllegalStateException("batch flush failed; batch will be retried", e);
        }
    }
    public void stop() { running = false; }
}
// JDBC URL for PostgreSQL batch rewriting:  jdbc:postgresql://db/crm?reWriteBatchedInserts=true
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producers"] --> Ring["Ring buffer (LMAX Disruptor / MPSC queue)"]
    Ring --> Cons["Single-writer batch consumers"]
    Cons --> Sink[("Store / CRM")]
    Back["Bounded + backpressure"] -.-> Ring
```

### A2. How do you detect and prevent deadlocks?
🎤 (~1.5 min) "A deadlock is two polite drivers meeting on a one-lane bridge—neither backs up, so traffic freezes forever. To **detect** one, grab a thread dump with `jstack` or `jcmd Thread.print`; the JVM reports "Found one Java-level deadlock" with the cycle. Programmatically, `ThreadMXBean.findDeadlockedThreads()` can feed a health check, while PostgreSQL logs database deadlocks and aborts one transaction. To **prevent** them, enforce **consistent lock ordering**: in our scheduler, bulk operations locked job rows in ascending ID order (`ORDER BY id FOR UPDATE`) so two bulk pauses could never deadlock each other. Combine that with `tryLock` timeouts, **holding locks briefly** with zero I/O or remote calls inside—our key scheduler fix that narrowed the pessimistic lock to state acquisition only—and favor **lock-free designs** or `SKIP LOCKED` work queues."

```sql
-- Workers claim jobs without blocking each other (no deadlock, no duplicate claim)
WITH next AS (
  SELECT id FROM job_execution
  WHERE status = 'SCHEDULED' AND fire_at <= now()
  ORDER BY fire_at
  FOR UPDATE SKIP LOCKED
  LIMIT 50)
UPDATE job_execution j SET status = 'RUNNING', owner = :podId, started_at = now()
FROM next WHERE j.id = next.id
RETURNING j.id;
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    T1["Thread 1 holds A wants B"] --- Cycle["Cycle = deadlock"]
    T2["Thread 2 holds B wants A"] --- Cycle
    Fix["Global lock order, tryLock timeout, fewer locks"] --> Safe["Prevented"]
    Det["Detect: jstack / ThreadMXBean"] -.-> Cycle
```

### A3. Production: high CPU or latency spikes in a Java service. Walk me through your diagnosis ✅
🎤 (~2 min) "When production spikes, I separate **working too hard** from **waiting too long**. For high CPU, I use `top -H` to find hot thread IDs, convert them to hex to match a thread dump—or capture an **async-profiler** or **JFR** flame graph. Typical culprits are regex backtracking, serializing huge JSON payloads, tight retry loops, or GC thrashing visible in GC logs. For high latency with moderate CPU, threads are waiting: I take **several thread dumps a few seconds apart** to spot threads stuck `BLOCKED` on a monitor, waiting on `HikariPool.getConnection`, or hanging on socket reads without timeouts. I correlate connection-pool active and pending counts, executor queue depth, and downstream latency, then run **EXPLAIN (ANALYZE, BUFFERS)** on slow queries. That resume methodology exposed our scheduler bottleneck: threads waiting on row locks held too long, not slow code. Narrowing lock scope plus caching dropped P99 from 680 to 210 milliseconds under the same JMeter profile."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Sym["High CPU / latency"] --> Top["top -H -> hot thread id"]
    Top --> JS["jstack: map hex id to stack"]
    JS --> Prof["JFR / async-profiler flame graph"]
    Prof --> Cause{"Cause"}
    Cause -->|"GC"| GC["GC logs"]
    Cause -->|"Lock"| Lk["Contention fix"]
    Cause -->|"Hot loop"| Hot["Optimize / cache"]
```

### A4. What is false sharing and how do you avoid it?
🎤 (~1 min) "Imagine two writers jotting unrelated notes on opposite corners of the same sheet of paper—even without sharing ideas, they keep snatching the page from each other. CPU caches move in 64-byte lines; when two threads write to **different variables on the same cache line**, that line ping-pongs between cores and performance collapses. That is why the Disruptor pads its sequence counters. In Java, avoid it with `@jdk.internal.vm.annotation.Contended` (requiring a JVM flag), manual padding, or **`LongAdder`**, which stripes counters across cells instead of hammering one `AtomicLong`. It only matters in very hot paths, so profile first."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    C1["Core 1 writes var A"] --> Line["Same 64-byte cache line"]
    C2["Core 2 writes var B"] --> Line
    Line --> Bounce["Cache line ping-pong"]
    Fix["@Contended / padding / separate lines"] --> Fast["Scales"]
```

### A5. Structured concurrency and scoped values: why should an architect care?
🎤 (~1 min) "Traditional async code is like dispatching three couriers and forgetting to call them back when the first one crashes—threads keep running, leaking work and context. **Structured concurrency**, finalized in recent JDKs, treats a group of subtasks as one unit: fan out to fetch seats, fares, and offers in parallel, fail fast if one fails, and cancel siblings automatically without leaking threads. Paired with **`ScopedValue`**—an immutable, cheap, auto-bounded replacement for `ThreadLocal` built for virtual threads—request context like tenant or trace stays scoped cleanly. Together, they make cancellation and context propagation **correct by construction**, right where enterprise async code usually breaks."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Scope["StructuredTaskScope"] --> F1["fork task A"]
    Scope --> F2["fork task B"]
    F1 --> Join["join + shutdownOnFailure"]
    F2 --> Join
    SV["ScopedValue: immutable per-scope context"] -.-> Scope
```

### A6. Running the JVM in containers on OpenShift/Kubernetes: what do you tune?
🎤 (~1.5 min) "Running the JVM inside a container is like packing a race car into a tight shipping crate—if you ignore the walls, it throttles or gets evicted. Even on modern container-aware JVMs, I set **`-XX:MaxRAMPercentage=70–75`** so metaspace, thread stacks, direct buffers, and code cache have headroom, since a container OOM-kill is invisible to Java's heap-dump hooks. Tight **CPU limits throttle** too: the JVM sizes GC and ForkJoin threads from visible cores, causing long pauses, so I set requests without strict CPU limits for latency-sensitive services or pin `-XX:ActiveProcessorCount`. For **fast startup**, use CDS archives, Spring AOT, or a native image. Pair `server.shutdown=graceful` with a `preStop` hook for in-flight requests, tie readiness—never liveness—to real dependencies to avoid DB-blip restart loops, and configure GC logging to stdout, JFR enabled, and a mounted volume for heap dumps."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Lim["Container limit"] --> Pct["MaxRAMPercentage 70-75%"]
    Pct --> GCc["Pick GC by cores: Serial < 2 cores, else G1/ZGC"]
    GCc --> CPU["-XX:ActiveProcessorCount awareness"]
    CPU --> Probe["Readiness + graceful shutdown"]
```

### A7. How do you implement backpressure in Java services?
🎤 (~1 min) "Backpressure is a metered ramp onto a busy highway—when traffic backs up ahead, you slow new entries instead of causing a crash. The consumer controls the rate so overload becomes slowdown, not failure. In-process, use **bounded queues** with blocking or caller-runs policies, semaphores around downstream calls, or Reactive Streams `Flow` `request(n)` signaling as in Project Reactor. Across services, **Kafka consumer pull** lets lag absorb bursts safely, paired with **HTTP 429 with `Retry-After`**, rate limiters, and gateway load shedding. In our CRM engine, a full ring buffer slowed connectors; in the scheduler, Kafka absorbed spikes whenever downstream services slowed."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Fast producer"] --> Q["Bounded queue"]
    Q --> Cons["Slow consumer"]
    Cons -->|"signals demand"| Prod
    Q -->|"Full"| Pol["Block, drop, or shed with 429"]
    RS["Reactive Streams request(n)"] -.-> Cons
```

### A8. Refactor a legacy 5,000-line God class. What's your hands-on approach?
🎤 (~1.5 min) "Facing a 5,000-line God class is like rewiring a live power substation—pull the wrong cable in a rewrite and the grid goes dark. First, **don't rewrite it**. Build a **safety net** of characterization tests around its public behavior, recorded from real inputs and outputs. Second, map responsibilities by grouping methods by the fields they touch and reasons they change—usually exposing four to six hidden classes. Third, extract methods and move them into new classes behind the **same façade** so callers stay untouched. Fourth, introduce seams for I/O and time so those classes are unit-testable. Fifth, flip callers gradually, delete dead code with IDE safe refactorings, and keep tests green on every commit. Sixth, lock boundaries with **ArchUnit**. Timebox it and tie it to feature work—pure refactoring rarely survives prioritization."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    God["5,000-line God class"] --> Test["Characterization tests"]
    Test --> Extract["Extract method / class by responsibility"]
    Extract --> Strangle["Delegate old methods to new classes"]
    Strangle --> Clean["Delete dead code, add unit tests"]
```

### A9. Design an in-memory rate limiter / token bucket in Java (thread-safe).
🎤 (~1 min) "Think of a token bucket like a subway turnstile with a bowl that holds up to N tokens and refills at R tokens per second. Every request claims a token or gets rejected cleanly. Inside a single JVM, an atomic or CAS-based counter is all you need. Across a cluster, coordinate state in Redis using an atomic Lua script or Bucket4j—exactly how I enforced per-user rate limits in my RAG agent."

```java
public final class TokenBucket {
    private final long capacity; private final double refillPerNano;
    private double tokens; private long last;
    public TokenBucket(long capacity, double perSecond) {
        this.capacity = capacity; this.refillPerNano = perSecond / 1e9;
        this.tokens = capacity; this.last = System.nanoTime();
    }
    public synchronized boolean tryAcquire() {        // short critical section; fine for per-key buckets
        long now = System.nanoTime();
        tokens = Math.min(capacity, tokens + (now - last) * refillPerNano);
        last = now;
        if (tokens >= 1) { tokens -= 1; return true; }
        return false;
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["tryAcquire()"] --> Refill["Refill tokens from elapsed time"]
    Refill --> Chk{"tokens >= 1?"}
    Chk -->|"Yes"| Take["Decrement atomically (CAS / lock)"]
    Chk -->|"No"| Rej["Reject / wait"]
```

### A10. Java decisions you made that could have been better?
🎤 (~1.5 min) "Good engineering isn't about batting a thousand—it's about spotting when yesterday's pragmatic trade-off has outlived its constraints. Three honest calls I'd improve: first, the **in-memory buffer in the CRM engine** was fast, but crashing before flush meant re-reading sources; a durable log would have been cleaner. Second, in the **scheduler**, narrowing pessimistic locks cut P99 from 680 to 210 ms, yet starting with `FOR UPDATE SKIP LOCKED` work claiming plus optimistic versioning for admin edits would have avoided most contention upfront. Third, **raw Java sockets for live train data** scaled behind caching and a CDN, but forced us to own heartbeats and reconnection logic that managed WebSocket gateways or SSE give for free. Every decision fit its constraints and had an ADR—now, I add a **"revisit when…"** trigger to every ADR."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Past["Past decision"] --> Reflect["What changed? Which signal was ignored?"]
    Reflect --> Lesson["Lesson: measure earlier, simpler design"]
    Lesson --> Now["Applied to next design: ADRs + fitness checks"]
```
