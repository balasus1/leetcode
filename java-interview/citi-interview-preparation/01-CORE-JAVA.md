# ☕ 01-CORE-JAVA: Module A — Language & JVM Fundamentals (Java 21 LTS + 8/17 Evolution)

> **Bootcamp Priority:** **CRITICAL** (Session 1: `12:00 PM – 01:00 PM IST`) · **Karat Timing Rule:** Speak every answer cleanly in **60–90 seconds** (`Definition -> How it works -> Production trade-off -> Concrete banking/enterprise example`).

## 📑 Index (21 Core Java & JVM Questions)
1. [Q1. JDK vs JRE vs JVM](#q1-jdk-vs-jre-vs-jvm) · 2. [Q2. JVM Architecture](#q2-jvm-architecture) · 3. [Q3. Class Loading Mechanism](#q3-class-loading-mechanism) · 4. [Q4. Heap vs Stack Memory](#q4-heap-vs-stack-memory) · 5. [Q5. Young Gen, Old Gen & Metaspace](#q5-young-gen-old-gen--metaspace) · 6. [Q6. Garbage Collection](#q6-garbage-collection) · 7. [Q7. G1 GC vs Generational ZGC](#q7-g1-gc-vs-generational-zgc) · 8. [Q8. Object Lifecycle (Java 21+ Model)](#q8-object-lifecycle-java-21-model) · 9. [Q9. Strong, Weak, Soft & Phantom References](#q9-strong-weak-soft--phantom-references) · 10. [Q10. String Immutability](#q10-string-immutability) · 11. [Q11. String Pool (`intern()` & Compact Strings)](#q11-string-pool-intern--compact-strings) · 12. [Q12. `StringBuilder` vs `StringBuffer`](#q12-stringbuilder-vs-stringbuffer) · 13. [Q13. `equals()` & `hashCode()` Contract](#q13-equals-and-hashcode-contract) · 14. [Q14. `Comparable` vs `Comparator`](#q14-comparable-vs-comparator) · 15. [Q15. `final`, `finally` & Deprecated `finalize()`](#q15-final-finally-and-deprecated-finalize) · 16. [Q16. Checked vs Unchecked Exceptions](#q16-checked-vs-unchecked-exceptions) · 17. [Q17. Designing Custom Banking Exceptions](#q17-designing-custom-banking-exceptions) · 18. [Q18. Immutable Classes in Java](#q18-immutable-classes-in-java) · 19. [Q19. Java Records (`record`)](#q19-java-records-record) · 20. [Q20. Sealed Classes & Interfaces (`sealed`)](#q20-sealed-classes--interfaces-sealed) · 21. [Q21. Java 8 → 11 → 17 → 21 Evolution](#q21-java-8--11--17--21-evolution)

---

## Q1. JDK vs JRE vs JVM

### Priority
**Medium**

### Interview-ready answer (1–2 minutes)
The **JVM** (Java Virtual Machine) is the runtime execution engine that loads bytecode, runs the JIT compiler, and manages memory and garbage collection. The **JRE** (Java Runtime Environment) historically bundled the JVM together with core standard libraries (`java.base`, `java.sql`) required solely to run compiled apps. The **JDK** (Java Development Kit) wraps the JRE/JVM with developer and diagnostic tooling—including `javac`, `jar`, `jcmd`, `jfr`, and `jlink`.

Starting with Java 11, Oracle and OpenJDK discontinued separate public JRE installers because modular builds replaced monolithic runtimes. In production containers at banking scale, instead of shipping a full 350MB JDK, I use **`jlink`** against compiled JAR module dependencies to assemble a stripped custom runtime image (~45MB), cutting container attack surface, CVE scan noise, and EKS/OpenShift cold-start image pulls.

### Follow-up questions
1. **Why is Java platform-independent while the JVM is platform-dependent?**  
   *Answer:* `javac` emits standardized OS-neutral `.class` bytecode; platform-specific JVMs translate that bytecode to native x86/ARM machine instructions at runtime via the interpreter and C1/C2 JIT.
2. **How do you create a minimal runtime image with `jlink`?**  
   *Code:* `jdeps --print-module-deps app.jar` followed by `jlink --add-modules java.base,java.sql --strip-debug --no-man-pages --output /opt/jre-min`.  
   *Trade-off:* Smaller image and faster CVE audits, but dynamic reflection on omitted modules fails at runtime if `jdeps` misses them.
3. **Why is `jcmd` preferred over shipping external debuggers in prod containers?**  
   *Answer:* `jcmd` ships with the JDK, communicates over local UNIX sockets inside the container, and captures JFR/heap/thread dumps without opening JMX TCP ports (`8080`/`9010`).

### Working code
```java
public class RuntimeInfoDemo {
    public static void main(String[] args) {
        System.out.println("Java Version : " + Runtime.version());
        System.out.println("JVM Name     : " + System.getProperty("java.vm.name"));
        System.out.println("OS Arch      : " + System.getProperty("os.arch"));
    }
}
```
- **Expected output:** `Java Version : 21...` / `OpenJDK 64-Bit Server VM` / `aarch64` or `amd64`.
- **Edge cases:** Shipping JRE without diagnostic tools leaves ops blind during live OOM/CPU triage—keep minimal `jdk` or JFR sidecar tooling in non-root distroless strategies where policy permits.
- **Complexity:** $O(1)$ runtime property lookup.

### Senior engineer perspective
Verify `FROM eclipse-temurin:21-jre-alpine` or distroless base images alongside `docker history` and Trivy CVE scans in CI so neither compilers (`javac`) nor vulnerable shells ship to payments production.

### Common mistakes
Saying "JDK 21 still ships a standalone JRE download" or confusing `.class` bytecode with native machine binaries.

### Mermaid diagram
```mermaid
flowchart LR
    Src[".java Source"] -->|"JDK Tool: javac"| Byte[".class Bytecode"]
    Byte -->|"jlink Custom JRE Modules"| JVM["Platform JVM (Loader + Interpreter + JIT + GC)"]
    JVM --> OS["Linux / macOS / Container OS"]
```

---

## Q2. JVM Architecture

### Priority
**High**

### Interview-ready answer (1–2 minutes)
The JVM architecture comprises three subsystems: the **ClassLoader Subsystem**, **Runtime Data Areas**, and the **Execution Engine**. Bytecode enters via ClassLoaders (`Bootstrap -> Platform -> Application`), settles into Runtime Data Areas split into thread-shared memory (**Heap**, **Metaspace**, and JIT **Code Cache**) and thread-private memory (**JVM Stacks**, **PC Registers**, and **Native Method Stacks**). In Java 21+, **Virtual Thread** continuation stack frames are dynamically stored as heap chunks and mounted onto carrier OS threads only when executing CPU instructions.

The Execution Engine runs bytecode initially via the interpreter, tracks method hotness, compiles hot paths to native assembly via **Tiered C1/C2 JIT** (applying inlining and Escape Analysis), and reclaims dead objects via Garbage Collection. In high-throughput banking gateways, tuning Metaspace limits, Heap `-XX:MaxRAMPercentage`, and JIT CodeCache avoids unexpected container kills.

### Follow-up questions
1. **What lives in the Execution Engine's JIT Tiered Compilation?**  
   *Answer:* Tier 0 interprets; Tiers 1–3 (`C1`) compile fast with profiling counters; Tier 4 (`C2`) applies aggressive optimization (inlining, loop unrolling, Escape Analysis) using C1 profile data.
2. **Where do `static` variables and interned Strings live?**  
   *Answer:* Both moved out of legacy PermGen into the **main Heap** (with `java.lang.Class` objects), while class structure metadata lives in native **Metaspace**.
3. **Why can a CodeCache full warning degrade throughput suddenly?**  
   *Answer:* When `ReservedCodeCacheSize` fills up, the JVM disables JIT compilation and silently falls back to slow bytecode interpretation (`10–50×` latency spike).

### Working code
```java
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;

public class JvmRegionsDemo {
    public static void main(String[] args) {
        MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
        System.out.println("Heap Used MB    : " + (mem.getHeapMemoryUsage().getUsed() / (1024 * 1024)));
        System.out.println("NonHeap Used MB : " + (mem.getNonHeapMemoryUsage().getUsed() / (1024 * 1024)));
    }
}
```
- **Expected output:** Current Heap and NonHeap (Metaspace + CodeCache) MB usage.
- **Edge cases:** `getNonHeapMemoryUsage()` tracks JVM Metaspace/CodeCache, not Netty off-heap DirectBuffers—use `BufferPoolMXBean` or NMT (`jcmd <pid> VM.native_memory summary`).
- **Complexity:** $O(1)$ MBean telemetry read.

### Senior engineer perspective
Monitor Heap, Metaspace, CodeCache, DirectBuffer, and Thread count separately in Prometheus/Micrometer—container `OOMKilled` (`Exit Code 137`) frequently stems from NonHeap + Direct growth rather than Heap exhaustion.

### Common mistakes
Claiming Metaspace sits inside the JVM Heap or forgetting JIT Code Cache is part of native JVM memory.

### Mermaid diagram
```mermaid
flowchart TD
    CL["ClassLoader Subsystem\n(Load -> Link -> Init)"] --> Shared["Thread-Shared: Heap (Young/Old + VT Chunks) + Metaspace + CodeCache"]
    CL --> Priv["Thread-Private: Platform Stacks + PC Register + Native Stacks"]
    Shared --> Exec["Execution Engine: Interpreter + C1/C2 JIT + GC + JNI"]
    Priv --> Exec
```

---

## Q3. Class Loading Mechanism

### Priority
**High**

### Interview-ready answer (1–2 minutes)
JVM class loading follows three sequential stages—**Loading**, **Linking**, and **Initialization**—using a **Parent Delegation Model** across `Bootstrap`, `Platform`, and `Application` ClassLoaders. In **Loading**, the ClassLoader reads `.class` bytes and creates a `java.lang.Class` handle. **Linking** runs three checks: *Verification* validates structural bytecode integrity, *Preparation* allocates static fields with zero/default values (`0`, `null`, `false`), and *Resolution* replaces symbolic constant-pool links with concrete pointers. **Initialization** finally executes `<clinit>`—user-defined static field assignments and `static {}` blocks—under a strict initialization lock.

Parent delegation prevents core tampering (`java.lang.String` cannot be spoofed by application JARs). In Java 21+, **AppCDS** pre-maps verified metadata for fast startup, and **Hidden Classes (JEP 371)** let frameworks generate lambda/proxy bytecode that garbage-collects cleanly without leaking Metaspace.

### Follow-up questions
1. **Contrast `ClassNotFoundException` vs `NoClassDefFoundError`.**  
   *Answer:* `ClassNotFoundException` is a checked exception thrown when dynamic loading (`Class.forName`) fails to locate the `.class` file; `NoClassDefFoundError` is a fatal linkage `Error` thrown when a class compiled cleanly, exists at build time, and fails during `<clinit>` or is missing at runtime.
2. **When is Parent Delegation intentionally broken?**  
   *Answer:* SPI/JDBC (`DriverManager` uses Thread Context ClassLoader) and OSGi/Tomcat web containers load app libraries child-first before checking parent loaders.  
   *Trade-off:* Enables version isolation per plugin/app, but risks `ClassCastException` when two loaders load the same class independently (`ClassA` from CL1 != `ClassA` from CL2).
3. **Why does a `static` singleton enum initialize safely without `synchronized`?**  
   *Answer:* The JVM guarantees `<clinit>` runs atomically under an internal initialization lock on first active reference.

### Working code
```java
public class ClassLoadingPhasesDemo {
    static class LedgerConfig {
        static int MAX_TXN = 500; // Prepared as 0 -> Initialized to 500 in <clinit>
        static {
            System.out.println("3. <clinit> executed lazily on first active use! MAX_TXN=" + MAX_TXN);
        }
    }

    public static void main(String[] args) throws ClassNotFoundException {
        System.out.println("1. String ClassLoader (Bootstrap=null): " + String.class.getClassLoader());
        System.out.println("2. App ClassLoader: " + ClassLoadingPhasesDemo.class.getClassLoader());
        Class.forName(LedgerConfig.class.getName(), false, ClassLoadingPhasesDemo.class.getClassLoader());
        System.out.println("After initialize=false, accessing static triggers <clinit>:");
        System.out.println(LedgerConfig.MAX_TXN);
    }
}
```
- **Expected output:** `Bootstrap=null`, AppClassLoader name, then lazy `<clinit>` trigger only on `MAX_TXN` access.
- **Edge cases:** Throwing an unchecked exception inside a `static {}` block throws `ExceptionInInitializerError`, marking that class permanently unusable in that ClassLoader (`NoClassDefFoundError` on subsequent attempts).
- **Complexity:** $O(1)$ once loaded/cached in ClassLoader dictionary.

### Senior engineer perspective
In hot-redeploy servers or dynamic scripting plugins, verify static caches or `ThreadLocal`s do not hold references to classes from child ClassLoaders—otherwise the entire ClassLoader cannot unload, causing `OutOfMemoryError: Metaspace`.

### Common mistakes
Saying Preparation assigns developer initial values (it assigns default zero values; `<clinit>` assigns developer values in Initialization).

### Mermaid diagram
```mermaid
sequenceDiagram
    participant App as Application ClassLoader
    participant Plat as Platform ClassLoader
    participant Boot as Bootstrap ClassLoader
    App->>Plat: Delegate loadClass(name)
    Plat->>Boot: Delegate loadClass(name)
    alt Core JDK Class (java.*)
        Boot-->>App: Found and return Class
    else App / Library Class
        Boot-->>Plat: Not found -> findClass
        Plat-->>App: Not found -> App findClass -> Link -> Init
    end
```

---

## Q4. Heap vs Stack Memory

### Priority
**Critical**

### Interview-ready answer (1–2 minutes)
**Stack memory** is thread-private, LIFO-managed frame storage for local primitives, object reference pointers, and method return addresses. Allocation and cleanup cost a single CPU stack-pointer bump and immediately reclaim when a method returns; deep recursion throws `StackOverflowError`. **Heap memory** is shared across all threads, holding instantiated objects, arrays, static fields, and string pools managed asynchronously by Garbage Collection; exhausting it throws `OutOfMemoryError: Java heap space`.

Two modern JVM nuances matter in Java 21+: first, JIT **Escape Analysis** scalar-replaces short-lived non-escaping objects directly onto CPU registers or the Stack so they never hit the Heap at all. Second, **Java 21 Virtual Threads** store their continuation stack frames dynamically on the **Heap**, eliminating the ~1MB native OS stack tax per idle I/O thread.

### Follow-up questions
1. **Why do 5,000 platform threads crash a Kubernetes pod even at 30% heap usage?**  
   *Answer:* With `-Xss1m`, 5,000 OS threads allocate **5 GB of off-heap native stack memory**, pushing pod RSS over cgroups limits (`OOMKilled Exit 137`). Fix: Java 21 Virtual Threads or bounded executor pools.
2. **If a local variable is a `record` inside a hot loop, does it always create heap garbage?**  
   *Answer:* Not if JIT C2 proves it doesn't escape the method—Scalar Replacement explodes its fields into stack registers.
3. **Where does an object's primitive `int` field live?**  
   *Answer:* Inside the enclosing object on the **Heap**—only local primitive variables inside methods live directly on the Stack.

### Working code
```java
public class StackVsHeapDemo {
    record Point(int x, int y) {} // Candidate for JIT Scalar Replacement if non-escaping

    static int addOnStack(int a, int b) {
        int sum = a + b; // Stack primitive
        Point local = new Point(a, b); // Escapes? No -> likely scalar-replaced!
        return sum + local.x();
    }

    public static void main(String[] args) {
        System.out.println("Result: " + addOnStack(10, 20));
    }
}
```
- **Expected output:** `Result: 40`.
- **Edge cases:** Recursive algorithms (unbounded tree traversal or Jackson bidirectional entity cycles) overflow the Stack (`StackOverflowError`)—convert deep trees to explicit `ArrayDeque` iteration or add `@JsonManagedReference`/`DTO` mapping.
- **Complexity:** Stack push/pop $O(1)$; Heap TLAB allocation amortized $O(1)$.

### Senior engineer perspective
Size K8s pod memory with `-XX:MaxRAMPercentage=75.0` so Heap never crowds out platform `-Xss` stacks, Metaspace, CodeCache, and DirectBuffers inside Linux cgroups.

### Common mistakes
Saying "all objects ALWAYS go on the Heap" (ignoring Escape Analysis) or confusing Stack capacity (`-Xss`) with Heap (`-Xmx`).

---

## Q5. Young Gen, Old Gen & Metaspace

### Priority
**High**

### Interview-ready answer (1–2 minutes)
The JVM partitions heap memory around the **Weak Generational Hypothesis**—most objects die very quickly (HTTP DTOs, streams, temporary collections). **Young Generation** holds **Eden** (where threads allocate lock-free in Thread-Local Allocation Buffers, TLABs) plus **Survivor S0 and S1** spaces. Minor GC copies live objects between Eden/S0 and S1, incrementing their age counter (`-XX:MaxTenuringThreshold`, default 15 in G1/Parallel). Objects surviving multiple minor cycles promote to **Old (Tenured) Generation**—or bypass straight there if huge ("humongous" allocations >= 50% of a G1 region).

**Metaspace** sits outside the Heap in OS native memory, storing class metadata, methods, annotations, and Hidden Classes. In production trading/banking systems, setting `-XX:MaxMetaspaceSize=512m` caps native proxy leaks cleanly, while keeping Young Gen spacious prevents premature promotion that causes expensive Old-Gen sweeps.

### Follow-up questions
1. **What is "Premature Promotion" and why does it hurt P99 latency?**  
   *Answer:* When Young Gen is too small or allocation rate spikes, temporary request objects survive into Old Gen before finishing their request, forcing costly Major/Mixed/Full GCs.
2. **What is a Humongous Allocation in G1GC?**  
   *Answer:* Any array/object larger than **50% of a G1 region size** (`-XX:G1HeapRegionSize`) allocates directly into contiguous Old regions, fragmenting heap. Fix: chunk huge buffers or increase region size (`16m`/`32m`).
3. **Why did Java 8 replace PermGen with Metaspace?**  
   *Answer:* Fixed `-XX:MaxPermSize` caused frequent crashes on dynamic proxy frameworks, and merging metadata into contiguous heap hindered GC compaction.

### Working code
```java
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;

public class GenerationalPoolsDemo {
    public static void main(String[] args) {
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            System.out.printf("%-30s type=%-10s used=%d KB%n",
                pool.getName(), pool.getType(), pool.getUsage().getUsed() / 1024);
        }
    }
}
```
- **Expected output:** Lists `G1 Eden Space`, `G1 Survivor Space`, `G1 Old Gen`, `Metaspace`, `CodeHeap`.
- **Edge cases:** Under **Generational ZGC**, memory pools report `ZGC Young Generation` and `ZGC Old Generation` instead of fixed S0/S1 spaces.
- **Complexity:** $O(P)$ across ~6–8 JVM memory pools.

### Senior engineer perspective
Watch `jvm.gc.live.data.size` vs `jvm.gc.max.data.size` in Grafana: if Old Gen baseline climbs steadily after every Major GC, you have a true GC-Root leak (unbounded `Map` or unclosed `ThreadLocal`), not a sizing problem.

### Common mistakes
Setting `-Xmn` manually alongside `-XX:+UseG1GC`—fixing Young Gen size disables G1's adaptive pause-time ergonomics!

---

## Q6. Garbage Collection

### Priority
**Critical**

### Interview-ready answer (1–2 minutes)
Garbage Collection automatically reclaims heap objects no longer reachable from **GC Roots** (active thread stacks, static fields, JNI handles, loaded classes). Rather than brittle reference counting (which fails on cyclic references like `A -> B -> A`), the JVM uses **tracing collectors** that walk live graphs from GC Roots (`Mark`), evacuate or sweep dead spaces (`Sweep / Copy`), and defragment memory (`Compact`).

Modern JVMs execute marking and much of relocation **concurrently** with application threads using tri-color marking and read/write barriers so Stop-The-World (STW) pauses stay tiny. As a Lead Engineer, I disable manual `System.gc()` in production (`-XX:+DisableExplicitGC`), measure allocation rate (`MB/sec`) via JFR/GCEasy, and eliminate needless hot-path object churn rather than just throwing larger heaps at leaks.

### Follow-up questions
1. **Why can cyclic object graphs still be garbage-collected?**  
   *Answer:* Reachability tracing starts exclusively from GC Roots; isolated `A <-> B` islands are never visited during Mark, so both are swept regardless of mutual references.
2. **What causes `java.lang.OutOfMemoryError: GC overhead limit exceeded`?**  
   *Answer:* GC consumes >98% of CPU time while recovering <2% of heap space across consecutive collections—signaling an almost-full Old Gen thrashing under load.
3. **Why shouldn't application code call `System.gc()`?**  
   *Answer:* It triggers a synchronous Full STW GC across the JVM, stalling live payments/trading APIs unless `-XX:+ExplicitGCInvokesConcurrent` or `-XX:+DisableExplicitGC` is set.

### Working code
```java
public class GcRootReachabilityDemo {
    static class Node { Node partner; }

    public static void main(String[] args) {
        Node a = new Node();
        Node b = new Node();
        a.partner = b;
        b.partner = a; // Cyclic island once a & b drop references

        a = null;
        b = null; // Both eligible for tracing GC despite mutual strong pointers!
        System.out.println("Cyclic island detached cleanly from GC roots.");
    }
}
```
- **Expected output:** `Cyclic island detached cleanly from GC roots.`
- **Edge cases:** Direct `ByteBuffer` exhaustion (Netty/NIO) can implicitly invoke `System.gc()` (`Bits.reserveMemory`)—so if using Netty off-heap heavily alongside `-XX:+DisableExplicitGC`, bound `-XX:MaxDirectMemorySize` and monitor `DirectByteBuffer` pools (or migrate to Java 22+ FFM `Arena`).
- **Complexity:** Tracing work scales with **live** object count $O(L)$, not dead garbage count!

### Senior engineer perspective
Garbage collection work is proportional to *live set size*—reducing long-lived caches from 8GB to 1GB speeds up GC far more effectively than doubling `-Xmx`.

### Common mistakes
Believing Java uses reference counting or thinking GC slows down proportionally to how many dead objects were allocated (in Young Gen, 99% dead costs almost zero!).

---

## Q7. G1 GC vs Generational ZGC

### Priority
**Critical**

### Interview-ready answer (1–2 minutes)
**G1GC (Garbage-First)** is the default collector in Java 17 and 21 for general enterprise microservices. It splits the heap into ~2,048 equal regions, marks live objects concurrently, and prioritizes evacuating garbage-dense regions during brief Stop-The-World pauses tuned around a goal like `-XX:MaxGCPauseMillis=200` (typically hitting 10–50ms pauses on 4–32GB heaps).

**Generational ZGC** (enabled in Java 21 via `-XX:+UseZGC -XX:+ZGenerational`, and the default ZGC mode in Java 23+) targets **sub-millisecond P99/P99.9 latency (`< 1ms` pauses)** regardless of whether the heap is 4GB or 1TB. Using **colored pointers and load barriers**, ZGC performs marking, reference remapping, and object relocation **concurrently with running threads**, while separating Young and Old generations so short-lived request objects clear cheaply without full-heap scans. I pick G1GC for CPU-tight standard pods and Generational ZGC for latency-sensitive trading/payment gateways.

### Follow-up questions
1. **What is the CPU/Memory trade-off of ZGC over G1GC?**  
   *Answer:* ZGC load barriers add minor pointer-dereference overhead (~2–5% CPU) and prefer ~20–30% heap headroom so concurrent threads don't outrun GC (`Allocation Stall`). If a small container runs at 85% heap density with 1 vCPU, G1GC or ParallelGC gives higher raw throughput.
2. **When would you use Parallel GC (`-XX:+UseParallelGC`)?**  
   *Answer:* Offline batch ETL/Spark jobs that care about total throughput over a 2-hour window rather than interactive request pauses.
3. **What happens in ZGC during an "Allocation Stall"?**  
   *Answer:* Application allocation bursts faster than ZGC frees memory, blocking threads briefly until concurrent collection catches up—solved by adding heap headroom or GC threads (`-XX:ConcGCThreads`).

### Working code
```java
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;

public class GcSelectorCheck {
    public static void main(String[] args) {
        // Run with default (G1GC) or: java -XX:+UseZGC -XX:+ZGenerational (Java 21)
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            System.out.println("Active Collector: " + bean.getName()
                + " | collections=" + bean.getCollectionCount()
                + " | pauseMs=" + bean.getCollectionTime());
        }
    }
}
```
- **Expected output:** Under G1: `G1 Young Generation`, `G1 Old Generation`. Under ZGC: `ZGC Minor Cycles/Pauses`, `ZGC Major Cycles/Pauses`.
- **Edge cases:** Passing `-XX:+ZGenerational` works in Java 21 LTS, is deprecated in Java 23, and emits/ignores depending on newer JDKs—verify exact target JDK version in `Dockerfile` entrypoints!
- **Complexity:** G1 pause scales with live objects evacuated; ZGC pauses are $O(\text{root scanning})$ under 1ms.

### Senior engineer perspective
Check `Allocation Stall` and `G1 Evacuation Failure / To-Space Exhausted` logs before changing collectors—no GC can save an application leaking 50MB/min into a static `HashMap`.

### Common mistakes
Saying ZGC has "zero pauses" (it still has sub-millisecond STW root-scanning pauses!) or running Non-Generational ZGC when Java 21 supports `-XX:+ZGenerational`.

### Mermaid diagram
```mermaid
flowchart LR
    Workload{"Service Latency & Memory SLA?"}
    Workload -->|"Standard Microservice\n(4-16GB Heap, CPU-Optimal)"| G1["G1GC (Default)\nRegional Evacuation\n10-50ms STW Pauses"]
    Workload -->|"Strict P99 < 5ms Trading / Payments\n(Ample Heap Headroom)"| ZGC["Generational ZGC\nColored Pointers + Load Barriers\nSub-1ms Pauses"]
    Workload -->|"Offline Batch ETL"| Par["ParallelGC (Max Throughput)"]
```

---

## Q8. Object Lifecycle (Java 21+ Model)

### Priority
**High**

### Interview-ready answer (1–2 minutes)
A modern Java 21+ object follows six stages linking creational semantics, JMM safety, and deterministic cleanup: First, the `ClassLoader` loads, links, and initializes the blueprint into Metaspace (with AppCDS or Hidden Classes for dynamic lambdas). Second, JIT **Escape Analysis** attempts **Scalar Replacement** onto Stack registers; if the object escapes, the JVM zeroes lock-free memory inside the thread's **TLAB** in Young Gen (with **64-bit Compact Object Headers** in JDK 24+). Third, construction completes via constructors, `record` canonical constructors, static factories, or `Constructor.newInstance()` (`Class.newInstance()` is deprecated/removed), applying JMM **`final`-field freeze** visibility so readers observe complete state safely.

During active use via GC Roots, Virtual Thread code shares immutable request state via **`ScopedValue`** (avoiding leaky `ThreadLocal`) and swaps unsafe raw buffers for deterministic **`Arena` / `MemorySegment` (FFM)**. Finally, unreachable objects promote or sweep under Generational ZGC/G1GC—and because `finalize()` is deprecated for removal, native resources close deterministically via **`AutoCloseable`** (`try-with-resources`) backed by **`Cleaner`**.

### Follow-up questions
1. **Why is `Class.newInstance()` deprecated and replaced by `getDeclaredConstructor().newInstance()`?**  
   *Answer:* `Class.newInstance()` bypassed checked exception wrapping (sneakily throwing checked exceptions without declaring them).
2. **How does `record` serialization differ safely from regular Java `Serializable` classes?**  
   *Answer:* Standard deserialization constructs objects via unsafe reflection bypassing constructors; **`record`s always deserialize by invoking their canonical constructor**, guaranteeing invariant checks + pairing cleanly with `ObjectInputFilter` (JEP 415).
3. **Why is `ScopedValue` (preview in 21, finalized in 25) preferred over `ThreadLocal` with Virtual Threads?**  
   *Answer:* `ScopedValue` is immutable and strictly scope-bounded (`try`-block ends -> auto-unbounds), avoiding leaks and costly per-thread map copies across millions of Virtual Threads.

### Working code
```java
import java.lang.ref.Cleaner;
import java.lang.ref.WeakReference;

public class Java21ObjectLifecycleDemo {
    record TradeOrder(String orderId, int qty) {
        TradeOrder { // Canonical constructor validates invariants on creation AND deserialization
            if (qty <= 0) throw new IllegalArgumentException("qty must be > 0");
        }
    }

    static class NativeResource implements AutoCloseable {
        private static final Cleaner CLEANER = Cleaner.create();
        private final Cleaner.Cleanable cleanable;

        NativeResource(String id) {
            this.cleanable = CLEANER.register(this, () -> System.out.println("Fallback Cleaner ran for " + id));
        }

        @Override public void close() { cleanable.clean(); }
    }

    public static void main(String[] args) {
        var order = new TradeOrder("TX-21", 100);
        try (var res = new NativeResource(order.orderId())) {
            System.out.println("Active order: " + order);
        }
        WeakReference<byte[]> weak = new WeakReference<>(new byte[1024]);
        System.out.println("Weak reachable: " + (weak.get() != null));
    }
}
```
- **Expected output:** `Active order: TradeOrder[orderId=TX-21, qty=100]`, cleanup output, `Weak reachable: true`.
- **Edge cases:** A `Cleaner` lambda **must NEVER capture `this`**—capturing `this` keeps the object alive forever and prevents cleanup!
- **Complexity:** TLAB bump allocation $O(1)$.

### Senior engineer perspective
Prefer immutable `record`s and `AutoCloseable` boundaries so invariants hold from construction across threads and native resources never await GC timing.

### Common mistakes
Recommending `finalize()` for resource release or allowing a `Cleaner` action lambda to reference the outer object (`this`).

### Mermaid diagram
```mermaid
flowchart LR
    CL["1. ClassLoader / AppCDS\n(Metaspace)"] --> EA{"2. JIT Escape Analysis?"}
    EA -->|"No Escape"| SR["Scalar Replacement (Stack/Regs)"]
    EA -->|"Escapes"| TLAB["TLAB in Young Gen + Zeroed"]
    TLAB --> Init["3. Record / Constructor + JMM final Freeze"]
    Init --> Use["4. Active via GC Roots -> Minor/Major GC"]
    Use -->|"Unreachable"| Clean["5. AutoCloseable / Cleaner (No finalize)"]
```

---

## Q9. Strong, Weak, Soft & Phantom References

### Priority
**High**

### Interview-ready answer (1–2 minutes)
Java provides four reachability strengths controlling how aggressively GC reclaims an object. A **Strong reference** (`Order o = new Order()`) prevents collection as long as it is reachable from a GC Root. A **SoftReference** stays alive across normal GCs and is reclaimed **only when the JVM nears `OutOfMemoryError`**—historically used for memory-sensitive caches, though bounded **Caffeine** caches are safer in production. A **WeakReference** is reclaimed immediately on the **very next GC cycle** once no strong reference remains—used in `WeakHashMap` canonical lookups and JDK `ThreadLocalMap` keys.

A **PhantomReference** always returns `null` from `.get()`; once registered with a `ReferenceQueue`, it notifies you strictly *after* an object is finalized/reclaimable so off-heap/native resources can be freed safely—which is how `java.lang.ref.Cleaner` works under the hood.

### Follow-up questions
1. **How does `ThreadLocalMap` using `WeakReference` still leak memory?**  
   *Answer:* `ThreadLocalMap` holds a **WeakReference to the `ThreadLocal` key**, NOT to the **value**! If the `ThreadLocal` reference clears, the value entry becomes `null -> BigPayload` ("stale entry") and remains trapped inside pooled Tomcat/worker threads until overwritten or explicitly removed via `threadLocal.remove()`.
2. **Why choose Caffeine (`maximumWeight`) over `SoftReference` caches in microservices?**  
   *Answer:* `SoftReference` eviction ignores access recency and only fires near OOM, causing catastrophic full-heap GC thrashing beforehand; Caffeine uses predictable W-TinyLFU bounds.
3. **Why does `PhantomReference.get()` always return `null`?**  
   *Answer:* To prevent resurrection bugs—you are only meant to free external/off-heap resources associated with the dead object cleanly via the `ReferenceQueue`.

### Working code
```java
import java.lang.ref.*;
import java.util.WeakHashMap;

public class ReferenceTypesDemo {
    public static void main(String[] args) throws InterruptedException {
        Object strongKey = new Object();
        WeakHashMap<Object, String> metadata = new WeakHashMap<>();
        metadata.put(strongKey, "cached-session");

        ReferenceQueue<Object> queue = new ReferenceQueue<>();
        PhantomReference<Object> phantom = new PhantomReference<>(new byte[1024], queue);

        System.out.println("Phantom.get() is ALWAYS null: " + phantom.get());
        System.out.println("WeakHashMap size before clear: " + metadata.size());
        strongKey = null; // Key eligible for immediate Weak collection
        System.out.println("Weak key detached; next GC clears WeakHashMap entry.");
    }
}
```
- **Expected output:** `Phantom.get() is ALWAYS null: null` and `WeakHashMap size before clear: 1`.
- **Edge cases:** In `WeakHashMap`, if the **value** strongly references the **key**, the key can never be GC'd!
- **Complexity:** $O(1)$ reference lookup.

### Senior engineer perspective
Whenever reviewing custom thread pools or authentication filters, check every `ThreadLocal.set()` has a guaranteed `finally { tl.remove(); }` block (or migrate to Java 21–25 `ScopedValue`).

### Common mistakes
Thinking `WeakReference` keeps objects until low memory (that's `SoftReference`) or assuming `ThreadLocal` prevents value leaks automatically.

---

## Q10. String Immutability

### Priority
**High**

### Interview-ready answer (1–2 minutes)
In Java, `java.lang.String` is `final` with a `private final byte[] value` (Compact Strings since Java 9) that cannot be mutated after construction. Any "modification" like `.toUpperCase()` or `+` allocates a new `String` instance. Immutability provides four concrete engineering benefits: **Security** (database URLs, file paths, and JWT claims cannot be silently altered after validation checks), **Thread Safety** without locking across threads, **String Pool interning** so identical literals safely share one heap object, and **Cached `hashCode`** computed lazily once, making `String` blazingly fast as `HashMap` keys.

In production, note two subtleties: first, loop concatenation creates $O(n^2)$ temporary arrays, so always use `StringBuilder`; second, sensitive credentials like passwords should be stored in mutable **`char[]` / `byte[]`** and zeroed out explicitly after use rather than lingering immutably in heap dumps until GC.

### Follow-up questions
1. **Why do JDBC and `char[]` APIs avoid `String` for passwords/secrets?**  
   *Answer:* Immutable `String` secrets linger in memory until GC and can appear in heap dumps (`oom.hprof`); `Arrays.fill(secretBytes, (byte) 0)` wipes them deterministically.
2. **Can reflection bypass `String` immutability in Java 21?**  
   *Answer:* Java 17+ strong encapsulation (`JEP 403`) blocks `setAccessible(true)` on `java.base` internals by default without explicit `--add-opens`.
3. **Why is `String` `final` instead of just having `private final` fields?**  
   *Answer:* If subclassable, a malicious caller could override `equals()`/`hashCode()`/`substring()` to break `HashMap`/security invariants after passing `instanceof String`.

### Working code
```java
import java.util.Arrays;

public class StringSecurityDemo {
    public static void main(String[] args) {
        String s1 = "CITI-TXN";
        String s2 = s1.concat("-001"); // Returns brand-new String; s1 unchanged
        System.out.println("s1=" + s1 + ", s2=" + s2 + ", sameRef=" + (s1 == s2));

        // Financial security best practice: zero sensitive tokens cleanly
        char[] apiSecret = "SECRET-KEY".toCharArray();
        // ... authenticate ...
        Arrays.fill(apiSecret, '\0');
        System.out.println("Secret wiped length: " + apiSecret.length + " firstChar=" + (int) apiSecret[0]);
    }
}
```
- **Expected output:** `s1=CITI-TXN, s2=CITI-TXN-001, sameRef=false` / `firstChar=0`.
- **Edge cases:** Using `"prefix" + var` inline compiles efficiently via `invokedynamic` `StringConcatFactory`, whereas accumulating inside a `for`/`while` loop without `StringBuilder` degrades to quadratic copies!
- **Complexity:** `String.hashCode()` is $O(n)$ first call, $O(1)$ cached thereafter.

### Senior engineer perspective
Watch out for PII/PCI payloads (`PAN`, tokens) built as concatenated log Strings—mask sensitive fields before creating Strings so they don't persist in heap dumps or Loki/Splunk logs.

### Common mistakes
Saying `final` on `String` reference variable `final String s` makes the variable immutable vs the `String` object's content being immutable (`final` stops reassigning `s`, immutability stops changing `"abc"`).

---

## Q11. String Pool (`intern()` & Compact Strings)

### Priority
**Medium**

### Interview-ready answer (1–2 minutes)
The **String Pool** (String Intern Pool) is a fixed-size hash table living in the **JVM Heap** (since Java 7/8, outside legacy PermGen) that stores unique canonical instances of compile-time String literals and explicitly interned Strings (`str.intern()`). When `"USD"` appears across 50 classes, only **one** `"USD"` object is allocated in the pool and shared, cutting heap footprint dramatically.

Modern JVMs layer two critical optimizations here: **Compact Strings (Java 9+)** encode ASCII/Latin-1 text in **1 byte per char (`LATIN1`)** instead of 2 bytes (`UTF16`), cutting heap usage nearly in half for financial/REST payloads; and **G1 String Deduplication (`-XX:+UseStringDeduplication`)** allows G1GC to deduplicate identical underlying `byte[]` backing arrays across surviving non-interned Strings automatically without filling the fixed String Pool!

### Follow-up questions
1. **What happens with `new String("USD")`?**  
   *Answer:* `"USD"` literal sits in the String Pool, AND `new String(...)` forces a **second distinct wrapper object on the regular Heap**, so `s1 == s2` is `false`. Avoid `new String("literal")`.
2. **Why is overusing `.intern()` on random user IDs dangerous?**  
   *Answer:* The String Pool has a fixed bucket table (`-XX:StringTableSize`); flooding it with millions of unique UUIDs causes hash collisions, slow `.intern()` CPU stalls, and retained Old-Gen pressure.
3. **What is the difference between `.intern()` and `-XX:+UseStringDeduplication`?**  
   *Answer:* `.intern()` eagerly shares the outer `String` object reference (`==`); G1 deduplication lazily shares only the internal `byte[]` array across surviving objects during GC with zero code changes!

### Working code
```java
public class StringPoolDemo {
    public static void main(String[] args) {
        String literal = "USD";
        String heapCopy = new String("USD");
        String interned = heapCopy.intern();

        System.out.println("literal == heapCopy : " + (literal == heapCopy));   // false
        System.out.println("literal == interned : " + (literal == interned));   // true
        System.out.println("equals check        : " + literal.equals(heapCopy)); // true
    }
}
```
- **Expected output:** `false`, `true`, `true`.
- **Edge cases:** Never compare currency codes or IDs using `==` unless guaranteed enum/interned; always use `.equals()` or Java `enum` (`Currency.USD`).
- **Complexity:** Literal constant load $O(1)$; `.intern()` amortized $O(\text{table collision depth})$.

### Senior engineer perspective
For low-cardinality repetitive Strings parsed from JSON/CSV feeds (currency codes, country codes, instrument types), turn on **`-XX:+UseStringDeduplication`** with G1GC or normalize them to **`enum` / `Caffeine` flyweight constants** instead of calling `.intern()` blindly.

### Common mistakes
Believing the String Pool still resides in PermGen/Metaspace (it lives on the main Heap and is garbage-collected!).

---

## Q12. `StringBuilder` vs `StringBuffer`

### Priority
**Medium**

### Interview-ready answer (1–2 minutes)
Both `StringBuilder` and `StringBuffer` extend `AbstractStringBuilder` and mutate an internal resizable `byte[]` array cleanly without generating intermediate `String` garbage in loops. The crucial difference is synchronization: **`StringBuffer`** synchronizes nearly every public method (`synchronized`), making single-thread builds needlessly pay monitor lock acquisition overhead. **`StringBuilder`** is unsynchronized and substantially faster for local method-scoped String assembly, which covers 99.9% of backend serialization, SQL query building, or CSV exports.

In real multi-threaded logging or shared message assembly, you rarely share a `StringBuffer` anyway—even synchronized calls don't make multi-step compound edits (`check` then `append`) atomic at the business level. We use thread-confined `StringBuilder` inside each task or pass immutable `String`s across threads via queues.

### Follow-up questions
1. **Why didn't removing locks in `StringBuffer` happen via JIT?**  
   *Answer:* Actually, JIT Escape Analysis's **Lock Coarsening / Lock Elision** often eliminates locks on a *method-local* `StringBuffer` once hot, *except* during cold/interpreted execution or if the reference escapes—so `StringBuilder` remains strictly cleaner and faster.
2. **Pre-sizing optimization tip?**  
   *Answer:* Initialize `new StringBuilder(estimatedCapacity)` (e.g., `4096`) to avoid repeated `Arrays.copyOf` doubling allocations during large report generation.
3. **Why use `StringJoiner` or `String.join()` instead of raw `StringBuilder` loops?**  
   *Answer:* Eliminates trailing-delimiter off-by-one bugs (`a,b,c`) cleanly.

### Working code
```java
public class StringBuilderDemo {
    public static void main(String[] args) {
        StringBuilder sb = new StringBuilder(64);
        for (int i = 1; i <= 3; i++) {
            sb.append("TXN-").append(i).append('|');
        }
        sb.setLength(sb.length() - 1); // Trim trailing delimiter cleanly
        System.out.println("CSV Row: " + sb);
    }
}
```
- **Expected output:** `CSV Row: TXN-1|TXN-2|TXN-3`.
- **Edge cases:** Calling `sb.setLength(sb.length() - 1)` when `sb.isEmpty()` throws `StringIndexOutOfBoundsException`—guard with `if (!sb.isEmpty())` or use `StringJoiner`.
- **Complexity:** Amortized $O(n)$ total characters appended, $O(n)$ space.

### Senior engineer perspective
Watch heap profiles in batch financial generators: unbounded single `StringBuilder` holding 100MB report payloads triggers G1 Humongous Allocations—stream chunks to a `BufferedWriter` / `OutputStream` instead.

### Common mistakes
Using `+` concatenation inside nested loops or putting `StringBuffer` in a class expecting multi-step `if/append` atomicity without external locking.

---

## Q13. `equals()` & `hashCode()` Contract

### Priority
**Critical** *(Directly tested in Karat bugs & banking collections!)*

### Interview-ready answer (1–2 minutes)
The `equals()` and `hashCode()` contract states three rules: first, **if `a.equals(b)` is `true`, `a.hashCode()` MUST equal `b.hashCode()`**; second, two unequal objects *may* produce the same hash code (collision, though distinct hashes improve performance); third, `equals()` must be reflexive, symmetric, transitive, consistent, and return `false` for `null`.

Violating this—for example overriding `equals()` on `Account` without `hashCode()`—breaks `HashMap` and `HashSet` silently: two logically identical `Account("CITI-001")` objects land in **different buckets** and behave like duplicates in a `Set` or return `null` on `map.get()`. In Java 21, using **`record`** eliminates boilerplate bugs by generating consistent `equals` and `hashCode` across all components, while for mutable JPA entities I base equality on a stable business key (e.g., UUID) rather than database-generated `@Id` that starts as `null`.

### Follow-up questions
1. **What happens in JPA/Hibernate if `hashCode()` uses an auto-generated `@Id`?**  
   *Answer:* Before `persist()`/`flush()`, `id == null` (`hashCode = 0`); after persist, `id = 42` (`hashCode` changes!). Putting that entity in a `HashSet` before commit causes it to disappear in the `Set`! Use a pre-assigned UUID or constant `getClass().hashCode()` for JPA entities.
2. **How do you implement `equals()` safely against subclasses (Liskov trap)?**  
   *Answer:* `getClass() != o.getClass()` guarantees symmetry across subclasses; `instanceof` works if subclasses add no new value fields (e.g., Hibernate lazy proxies!).
3. **Should mutable fields be included in `hashCode()`?**  
   *Answer:* Never mutate a field used in `hashCode()` while the object sits as a key in a `HashMap`/`HashSet`.

### Working code
```java
import java.util.*;

public class EqualsHashCodeContractDemo {
    static final class AccountKey {
        private final String accountId;

        AccountKey(String accountId) { this.accountId = Objects.requireNonNull(accountId); }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof AccountKey that)) return false;
            return accountId.equals(that.accountId);
        }

        @Override
        public int hashCode() { return Objects.hash(accountId); }
    }

    public static void main(String[] args) {
        Set<AccountKey> set = new HashSet<>();
        set.add(new AccountKey("CITI-001"));
        set.add(new AccountKey("CITI-001"));
        System.out.println("Set size (expected 1): " + set.size());
    }
}
```
- **Expected output:** `Set size (expected 1): 1`.
- **Edge cases:** `AccountKey` containing nullable fields must use `Objects.equals(a, b)` to prevent NPE.
- **Complexity:** $O(1)$ average `HashSet` lookup when `hashCode()` distributes uniformly.

### Senior engineer perspective
Pair `equals`/`hashCode` unit tests (e.g., `EqualsVerifier` or asserting two equal keys collapse in `HashSet` and match in `HashMap.get`) on every composite domain key in settlement engines.

### Common mistakes
Returning a hardcoded constant (`return 1;`) in `hashCode()`—technically valid by contract, but collapses `HashMap` into an $O(n)$ linked list/tree bottleneck!

### Mermaid diagram
```mermaid
flowchart LR
    Key["map.get(key)"] --> Hash["1. Compute hashCode() -> Bucket Index"]
    Hash --> Coll{"Bucket Empty?"}
    Coll -->|"Yes"| Miss["Return null"]
    Coll -->|"No (Traverse Chain/Tree)"| Eq["2. Compare key.equals(nodeKey)"]
    Eq -->|"Broken hashCode()"| Lost["Wrong Bucket Looked Up -> Entry Lost!"]
```

---

## Q14. `Comparable` vs `Comparator`

### Priority
**Medium**

### Interview-ready answer (1–2 minutes)
`Comparable<T>` defines a class's **single natural ordering** via `compareTo(T other)` inside the class itself—like sorting `Money` or `LocalDate` chronologically. `Comparator<T>` defines **external, pluggable sort strategies** via `compare(T a, T b)`, allowing multiple sort criteria without modifying the target class—for instance sorting `Transaction` by `amount` descending then `timestamp` ascending using `Comparator.comparing(Txn::amount).reversed().thenComparing(Txn::timestamp)`.

In banking systems, two production traps appear often: first, never write `(a, b) -> a.cents() - b.cents()` because subtracting `Integer.MIN_VALUE` or `long` overflows silently—always use `Integer.compare` / `Long.compare` / `BigDecimal::compareTo`. Second, keep `compareTo()` consistent with `equals()` if objects go into a `TreeSet` or `TreeMap` (recall `new BigDecimal("10.0").compareTo(new BigDecimal("10.00")) == 0` while `.equals()` is `false`!).

### Follow-up questions
1. **Explain the `BigDecimal` `TreeSet` vs `HashSet` trap.**  
   *Answer:* `TreeSet` compares equality via `compareTo()`, treating `10.0` and `10.00` as identical (`size = 1`), whereas `HashSet` uses `equals()`/`hashCode()`, treating them as different (`size = 2`)! Normalize scale with `.stripTrailingZeros()` or store integer minor units (`long` cents).
2. **How do you sort collections containing `null` elements cleanly?**  
   *Answer:* Wrap fields with `Comparator.nullsLast(Comparator.naturalOrder())` instead of risking NPE mid-sort.
3. **Why prefer `Comparator.comparingInt(...)` over `Comparator.comparing(...)` for primitive fields?**  
   *Answer:* Avoids boxing `Integer`/`Long` per comparison during $O(n \log n)$ sorts.

### Working code
```java
import java.math.BigDecimal;
import java.util.*;

public class ComparatorOrderingDemo {
    record Trade(String symbol, BigDecimal amount, long epochMs) {}

    public static void main(String[] args) {
        List<Trade> trades = new ArrayList<>(List.of(
            new Trade("AAPL", new BigDecimal("500.00"), 200L),
            new Trade("MSFT", new BigDecimal("500.0"), 100L),
            new Trade("NVDA", new BigDecimal("1200.00"), 150L)
        ));

        trades.sort(Comparator
            .comparing(Trade::amount, Comparator.reverseOrder())
            .thenComparingLong(Trade::epochMs));
        trades.forEach(System.out::println);
    }
}
```
- **Expected output:** `NVDA ($1200)`, then `MSFT (epoch 100)`, then `AAPL (epoch 200)`.
- **Edge cases:** `List.of(...)` creates an unmodifiable list—always wrap in `new ArrayList<>(...)` before `.sort(...)` or use `.stream().sorted(...)`.
- **Complexity:** TimSort $O(n \log n)$ time, $O(n)$ worst-case auxiliary space.

### Senior engineer perspective
Verify comparator anti-symmetry and transitivity (`a < b` and `b < c` implies `a < c`), otherwise Java 7+ TimSort throws `IllegalArgumentException: Comparison method violates its general contract` in production.

### Common mistakes
Using subtraction `(a, b) -> a.id - b.id` (integer overflow bug!) or forgetting `Arrays.sort(primitives)` isn't guaranteed stable whereas `List.sort` TimSort is.

---

## Q15. `final`, `finally` & Deprecated `finalize()`

### Priority
**High**

### Interview-ready answer (1–2 minutes)
`final`, `finally`, and `finalize()` share only spelling. **`final`** is a modifier enforcing immutability and design boundaries: a `final` variable prevents reference reassignment (not mutating internal collection elements!), a `final` method forbids overriding, and a `final` class forbids inheritance (`String`). **`finally`** is a try/catch control-flow block that guarantees cleanup execution regardless of exceptions—skipped only on `System.exit()`, fatal JVM crash, or infinite loop—though modern Java favors **try-with-resources (`AutoCloseable`)** for deterministic resource closing without boilerplate.

**`finalize()`** was `Object`'s legacy pre-GC callback. It is **deprecated in Java 9 and marked for removal (`JEP 421`)** because GC timing is non-deterministic, slow finalizers choke the Finalizer thread causing OOM, and it allows object resurrection. Modern Java replaces it completely with `AutoCloseable` + **`java.lang.ref.Cleaner`**.

### Follow-up questions
1. **What happens if both `try` and `finally` contain a `return` or throw an exception?**  
   *Answer:* Returning or throwing inside `finally` **silently overrides/swallows** exceptions or return values from `try`/`catch`! Never `return` from `finally`.
2. **How does `try-with-resources` handle exceptions thrown in both `try` AND `.close()`?**  
   *Answer:* The `try` exception remains primary and `.close()`'s exception attaches as a **suppressed exception** (`ex.getSuppressed()`), whereas classic `finally { close(); }` loses the original error!
3. **Does `final List<String> list = new ArrayList<>()` prevent `list.add("x")`?**  
   *Answer:* No—it prevents `list = new ArrayList<>()`, not mutating elements inside the heap list. Use `List.of()` or `List.copyOf()` for unmodifiable content.

### Working code
```java
import java.lang.ref.Cleaner;

public class FinalFinallyCleanerDemo {
    static class AuditStream implements AutoCloseable {
        private static final Cleaner CLEANER = Cleaner.create();
        private final Cleaner.Cleanable cleanable;

        AuditStream(String id) {
            this.cleanable = CLEANER.register(this, () -> System.out.println("Cleaner released " + id));
        }

        @Override public void close() { cleanable.clean(); }
    }

    static int testFinallyOrder() {
        try { return 10; }
        finally { System.out.println("finally runs BEFORE caller receives 10"); }
    }

    public static void main(String[] args) {
        System.out.println("Returned: " + testFinallyOrder());
        try (var stream = new AuditStream("AUDIT-9")) {
            System.out.println("Writing audit record...");
        }
    }
}
```
- **Expected output:** `finally runs BEFORE caller receives 10`, `Returned: 10`, `Writing audit record...`, `Cleaner released AUDIT-9`.
- **Edge cases:** With try-with-resources managing multiple resources `try (A a = ...; B b = ...)`, `close()` executes in **reverse declaration order** (`b.close()`, then `a.close()`).
- **Complexity:** $O(1)$.

### Senior engineer perspective
Configure SonarQube / compiler `-Xlint:removal` flags to reject any overriding of `finalize()` across legacy banking modules.

### Common mistakes
Saying "`finally` runs after `System.exit(0)`" (it does NOT) or claiming `final` makes a mutable object deeply immutable.

### Mermaid diagram
```mermaid
flowchart LR
    F1["final (Reference / Method / Class)\nCompile-Time Contract"] --> Immut["Safe Constants + JMM final Freeze"]
    F2["AutoCloseable + try-with-resources\n(Replaces noisy finally + finalize)"] --> Clean["Deterministic close() + Suppressed Exception Preservation"]
    F3["Cleaner API (Fallback)"] --> Clean
```

---

## Q16. Checked vs Unchecked Exceptions

### Priority
**High**

### Interview-ready answer (1–2 minutes)
**Checked exceptions** inherit directly from `Exception` (excluding `RuntimeException`), represent recoverable environmental conditions (`IOException`, `SQLException`), and are enforced at compile time via `throws` or `try-catch`. **Unchecked exceptions** extend `RuntimeException` (`NullPointerException`, `IllegalArgumentException`, `InsufficientFundsException`), represent programming errors or unrecoverable business violations, and propagate cleanly without polluting method signatures. **`Error`** (`OutOfMemoryError`, `StackOverflowError`) represents fatal JVM conditions callers should not catch.

In modern **Spring Boot & Java Stream architectures**, checked exceptions break functional lambdas (`Function<T, R>`) and bloat layer contracts—plus Spring `@Transactional` rolls back **ONLY on unchecked exceptions (`RuntimeException`) and `Error` by default**, NOT checked exceptions unless `rollbackFor = Exception.class` is configured! Therefore I translate infrastructure checked exceptions at the boundary into expressive **unchecked domain exceptions** handled globally by `@RestControllerAdvice` into RFC 9457 `ProblemDetail`.

### Follow-up questions
1. **Why does `@Transactional` NOT rollback on `IOException` by default?**  
   *Answer:* Spring followed legacy EJB conventions assuming checked exceptions are recoverable; always specify `@Transactional(rollbackFor = Exception.class)` on financial/service boundaries.
2. **How do you handle a checked exception inside a Java Stream `.map(...)`?**  
   *Answer:* Wrap the call in a small helper method converting checked -> unchecked domain exception, rather than putting ugly 5-line `try/catch` blocks inside every lambda.
3. **Never swallow exceptions silently—what's the rule?**  
   *Answer:* Never catch and log-and-rethrow at every layer (creates duplicate stack traces); wrap with cause (`throw new PaymentException("msg", e)`) and log once at the boundary!

### Working code
```java
public class CheckedVsUncheckedDemo {
    static class TransferValidationException extends RuntimeException {
        TransferValidationException(String msg, Throwable cause) { super(msg, cause); }
    }

    static double parseRate(String raw) {
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException ex) {
            throw new TransferValidationException("Invalid FX rate input: " + raw, ex);
        }
    }

    public static void main(String[] args) {
        try {
            parseRate("bad-fx");
        } catch (TransferValidationException ex) {
            System.out.println("Caught unchecked domain wrapper: " + ex.getMessage()
                + " | rootCause=" + ex.getCause().getClass().getSimpleName());
        }
    }
}
```
- **Expected output:** `Caught unchecked domain wrapper: Invalid FX rate input: bad-fx | rootCause=NumberFormatException`.
- **Edge cases:** Always pass the root `Throwable cause` when wrapping, otherwise production logs lose the exact line number where it failed.
- **Complexity:** Creating an exception fills stack traces (`fillInStackTrace()`), which is expensive ($O(\text{stack depth})$)—never use exceptions for normal business branching in hot loops!

### Senior engineer perspective
Return `Optional<T>` or `Result` sealed types for expected domain absences (`account not found`) instead of throwing exceptions on 10,000 TPS normal branches.

### Common mistakes
Using `catch (Exception e) { return null; }` (hides DB outages as null responses) or forgetting Spring `@Transactional` rollback behavior on checked exceptions.

---

## Q17. Designing Custom Banking Exceptions

### Priority
**Medium**

### Interview-ready answer (1–2 minutes)
When designing custom exceptions for enterprise financial APIs, I create a clean **sealed or base unchecked hierarchy**—such as `abstract class BankingDomainException extends RuntimeException`—carrying structured metadata like a machine-readable `errorCode` (`"INSUFFICIENT_FUNDS"`), `httpStatus`, and correlation `traceId`, while stripping PII (`accountNumber`, card PANs) from messages.

At the Spring boundary, a single **`@RestControllerAdvice`** maps each subclass consistently into an **RFC 9457 `ProblemDetail`** JSON payload without leaking stack traces or SQL table names to external callers. In hot validation paths where control-flow checks happen frequently, we keep exceptions strictly for exceptional failures.

### Follow-up questions
1. **Why include an `errorCode` enum alongside `message`?**  
   *Answer:* Localized UI messages change; frontend/downstream API consumers switch deterministically on stable codes like `ERR_IDEMPOTENCY_CONFLICT`.
2. **When would you override `fillInStackTrace()` on a high-frequency exception?**  
   *Answer:* If high-volume gateway validation rejects thousands of malformed tokens/sec via an exception path, returning `this` skips expensive stack-walk overhead (though returning a `ValidationResult` sealed type is cleaner).
3. **What security data must NEVER appear in exception messages?**  
   *Answer:* Card PANs, SSNs, JWT secrets, full DB SQL statements, or internal stack traces in HTTP 500 bodies.

### Working code
```java
public class CustomBankingExceptionDemo {
    static class InsufficientFundsException extends RuntimeException {
        private final String errorCode = "FUNDS_INSUFFICIENT";
        private final String accountRef;

        InsufficientFundsException(String maskedAccount, String msg) {
            super(msg);
            this.accountRef = maskedAccount;
        }
        public String getErrorCode() { return errorCode; }
        public String getAccountRef() { return accountRef; }
    }

    public static void main(String[] args) {
        try {
            throw new InsufficientFundsException("****4321", "Debit exceeds available balance");
        } catch (InsufficientFundsException ex) {
            System.out.println(ex.getErrorCode() + " [" + ex.getAccountRef() + "]: " + ex.getMessage());
        }
    }
}
```
- **Expected output:** `FUNDS_INSUFFICIENT [****4321]: Debit exceeds available balance`.
- **Edge cases:** Always provide constructors accepting `(String message, Throwable cause)` so wrapped infrastructure faults retain diagnostics.
- **Complexity:** $O(1)$ field access; stack capture $O(\text{depth})$.

### Senior engineer perspective
Standardize exception-to-HTTP mapping cleanly across microservices (`400` schema invalid, `409` idempotency/optimistic lock conflict, `422` insufficient funds, `503` circuit breaker open) so retry clients know which status codes are retryable (`503`) vs non-retryable (`400`/`422`).

### Common mistakes
Creating dozens of empty `MyException extends Exception` classes without structured error codes or accidentally returning stack traces in JSON responses.

---

## Q18. Immutable Classes in Java

### Priority
**High**

### Interview-ready answer (1–2 minutes)
An immutable class guarantees its observable state never changes after construction. Building one properly pre-Records requires five strict rules: mark the class **`final`** (so subclasses can't override getters to simulate mutation), make all fields **`private final`**, omit all setters, expose **no leaked mutable references** by creating **defensive copies** (`List.copyOf(items)`, `new Date(...)` if legacy) inside both constructors AND getters, and validate invariants up front in the constructor.

Immutability eliminates whole classes of concurrency bugs: safely published immutable objects obey JMM `final`-field freeze semantics and can be shared freely across Kafka consumers, Caffeine caches, and Virtual Threads with zero synchronization. In Java 16–21+, use `record` with defensive `List.copyOf(...)` in the compact constructor for zero boilerplate.

### Follow-up questions
1. **If a class holds `private final List<String> tags` assigned directly from a constructor parameter, is it immutable?**  
   *Answer:* **No!** The caller still holds a reference to that original `ArrayList` and can call `callerList.add("hack")` after construction! Always do `this.tags = List.copyOf(tags)` (which also rejects nulls and skips extra copy if already unmodifiable).
2. **What happens if a mutable field like `BigDecimal` is stored?**  
   *Answer:* `BigDecimal` itself is immutable (unlike `Date`), *except* remember a malicious subclass of non-final `BigDecimal` could exist if untrusted—or store `record Money(BigDecimal amount, Currency currency)`.
3. **Why does JMM `final` freeze matter during concurrent object publication?**  
   *Answer:* Without `final` fields, another thread reading a shared non-volatile field could theoretically see a partially constructed object (`amount == null`) due to CPU reordering; `final` inserts a freeze barrier at constructor exit.

### Working code
```java
import java.util.*;

public final class ImmutableLedgerEntry {
    private final String entryId;
    private final List<String> tags; // Immutable snapshot

    public ImmutableLedgerEntry(String entryId, List<String> tags) {
        this.entryId = Objects.requireNonNull(entryId);
        this.tags = List.copyOf(tags); // Defensive unmodifiable copy
    }

    public String getEntryId() { return entryId; }
    public List<String> getTags() { return tags; } // Safe: List.copyOf cannot be mutated!

    public static void main(String[] args) {
        List<String> input = new ArrayList<>(List.of("FX", "SETTLED"));
        var entry = new ImmutableLedgerEntry("E-10", input);
        input.add("TAMPERED"); // Caller mutation does NOT affect entry!
        System.out.println("Entry tags intact: " + entry.getTags());
    }
}
```
- **Expected output:** `Entry tags intact: [FX, SETTLED]`.
- **Edge cases:** Watch out for `Arrays.asList(...)`: mutating index `0` mutates the list, whereas `List.of(...)` / `List.copyOf(...)` throws `UnsupportedOperationException` on modification and forbids `null` elements.
- **Complexity:** `List.copyOf` is $O(n)$ when copying a mutable list, $O(1)$ if input is already an unmodifiable collection!

### Senior engineer perspective
Represent every Kafka domain event, REST DTO, and monetary `Value Object` as immutable so multiple downstream consumers/threads never corrupt shared event payloads.

### Common mistakes
Forgetting defensive copies for mutable collections or `java.util.Date` fields inside constructors and getters.

---

## Q19. Java Records (`record`)

### Priority
**High** *(Very common Java 17/21 rapid-fire question!)*

### Interview-ready answer (1–2 minutes)
Introduced permanently in Java 16 and widely adopted in Java 21, a **`record`** is a transparent, shallowly immutable data carrier that replaces verbose DTO/VO boilerplate. From a single declaration line like `record PaymentDto(String id, BigDecimal amount) {}`, the compiler automatically generates a **`final` class extending `java.lang.Record`**, `private final` fields, a canonical constructor, accessor methods (`id()`, `amount()`—no `get` prefix), and consistent **`equals()`, `hashCode()`, and `toString()`**.

You can enforce invariants cleanly inside a **compact constructor** (`PaymentDto { ... }`) without repeating parameter assignments. However, records are **NOT** a fit for **JPA `@Entity` classes**, because Hibernate requires non-final classes/fields, no-arg constructors for lazy bytecode proxies, and dirty-checking mutation; instead, use `record`s for **Spring Data JPA DTO projections**, API payloads, and Kafka events.

### Follow-up questions
1. **Can a `record` extend a class or have mutable instance fields?**  
   *Answer:* No—every record implicitly extends `java.lang.Record` and is implicitly `final`, though it CAN implement interfaces (great for `sealed interface` hierarchies!) and define `static` fields/methods.
2. **Wait: is a `record` containing a `List<String>` deeply immutable?**  
   *Answer:* Records are only **shallowly immutable**! Add `items = List.copyOf(items);` inside the compact constructor to enforce deep collection immutability.
3. **Why are `record`s safer for serialization than classic classes?**  
   *Answer:* Binary deserialization of a `record` invokes its **canonical constructor** (enforcing validation checks) instead of bypassing constructors via reflection.

### Working code
```java
import java.math.BigDecimal;
import java.util.*;

public class JavaRecordDemo {
    public record TransferRequest(String fromAcct, String toAcct, BigDecimal amount, List<String> tags) {
        // Compact constructor: validation + defensive copy BEFORE field assignment
        public TransferRequest {
            Objects.requireNonNull(fromAcct);
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Transfer amount must be positive");
            }
            tags = List.copyOf(tags);
        }
    }

    public static void main(String[] args) {
        var req1 = new TransferRequest("A1", "A2", new BigDecimal("250.00"), List.of("WIRE"));
        var req2 = new TransferRequest("A1", "A2", new BigDecimal("250.00"), List.of("WIRE"));
        System.out.println("Equal records? " + req1.equals(req2) + " | " + req1);
    }
}
```
- **Expected output:** `Equal records? true | TransferRequest[fromAcct=A1, toAcct=A2, amount=250.00, tags=[WIRE]]`.
- **Edge cases:** Jackson 2.12+ (shipped by default in Spring Boot 3.x) natively serializes/deserializes Java `record`s seamlessly via canonical constructors.
- **Complexity:** $O(1)$ accessor methods; $O(\text{components})$ generated `equals`/`hashCode`.

### Senior engineer perspective
Use `record`s for **Spring Data JPA interface/constructor projections** (`SELECT new com.citi...BalanceView(a.id, a.balance)`), eliminating Hibernate dirty-checking memory overhead on read-only account statement queries!

### Common mistakes
Trying to put `@Entity` directly on a Java `record` (breaks Hibernate proxies) or passing mutable collections into records without `List.copyOf` in the compact constructor.

---

## Q20. Sealed Classes & Interfaces (`sealed`)

### Priority
**High**

### Interview-ready answer (1–2 minutes)
Finalized in Java 17 and paired with **Java 21 Switch Pattern Matching**, **`sealed` classes and interfaces** let an architect explicitly restrict **which classes are allowed to extend or implement a domain type** using the `permits` clause. Every permitted subtype must explicitly declare itself **`final`**, **`sealed`**, or **`non-sealed`**.

This unlocks **Algebraic Data Types (ADTs)** and **compile-time exhaustiveness** in Java: for example, modeling `sealed interface PaymentResult permits Approved, Declined, PendingRetry`. When your service switches over `PaymentResult`, **no `default` branch is needed**, so the Java compiler **forces a build error** if a developer adds a new `FraudReview` subtype later and forgets to update every handler across the codebase!

### Follow-up questions
1. **Why is `non-sealed` allowed on a permitted subclass?**  
   *Answer:* It deliberately re-opens a specific branch of a closed hierarchy for downstream extension while keeping sibling branches strictly locked down.
2. **When do you prefer `sealed interface` over a classic `enum`?**  
   *Answer:* `enum` constants share one fixed set of fields; `sealed interface` + `record`s lets **each variant carry completely different typed data** (`Approved(String authCode)` vs `Declined(String reasonCode, boolean retryable)`).
3. **Do all permitted classes have to live in the same `.java` file?**  
   *Answer:* No—if they live in the same package/module they can be in separate `.java` files listing `permits` explicitly; if nested/in the same file, `permits` can even be omitted.

### Working code
```java
public class SealedPatternDemo {
    sealed interface SettlementOutcome permits Settled, Rejected, PendingAck {}
    record Settled(String settlementRef) implements SettlementOutcome {}
    record Rejected(String reasonCode) implements SettlementOutcome {}
    record PendingAck(int retrySec) implements SettlementOutcome {}

    static String handleOutcome(SettlementOutcome outcome) {
        // Java 21 exhaustive switch: NO default needed! Adding a 4th permit triggers compile error until handled!
        return switch (outcome) {
            case Settled(var ref) -> "POSTED ref=" + ref;
            case Rejected(var code) -> "FAILED code=" + code;
            case PendingAck(int sec) when sec > 30 -> "ESCALATE long wait=" + sec + "s";
            case PendingAck(int sec) -> "RETRY after " + sec + "s";
        };
    }

    public static void main(String[] args) {
        System.out.println(handleOutcome(new Settled("SET-901")));
        System.out.println(handleOutcome(new PendingAck(45)));
    }
}
```
- **Expected output:** `POSTED ref=SET-901`, `ESCALATE long wait=45s`.
- **Edge cases:** Adding a guarded `when` clause does NOT satisfy exhaustiveness alone—you still must cover the unguarded `PendingAck` fallback case cleanly (order matters: specific guarded `case` before unguarded `case`!).
- **Complexity:** Switch dispatch $O(1)$ bytecode `invokedynamic` `typeSwitch`.

### Senior engineer perspective
Model banking payment state machines, Kafka event envelopes, and API `Result<Success, ValidationError, SystemFault>` returns with `sealed` interfaces so unhandled error paths fail loudly at compile time instead of becoming silent `null` bugs in production.

### Common mistakes
Using a catch-all `default:` branch in `switch` over a `sealed` interface—which defeats compiler exhaustiveness checking when a new subtype is added!

---

## Q21. Java 8 → 11 → 17 → 21 Evolution

### Priority
**Critical** *(Classic rapid-fire warm-up in Senior VP interviews!)*

### Interview-ready answer (1–2 minutes)
I frame the four Java LTS releases around what materially changed architecture and team productivity:
- **Java 8 (2014):** Functional shift—Lambdas, Streams, `Optional`, `CompletableFuture`, `java.time` (`Instant`/`ZonedDateTime`), and **Metaspace** replacing PermGen.
- **Java 11 (2018):** Cloud & HTTP shift—Standard `java.net.http.HttpClient`, `var` in lambdas, String ergonomics (`isBlank`, `lines`, `strip`), AppCDS improvements, and standalone JRE dropped.
- **Java 17 (2021):** Data-Oriented & Encapsulation shift—**Records** (`final` data carriers), **Sealed Classes**, **Text Blocks**, Switch Expressions, **Strong JDK Encapsulation (`JEP 403`)**, and ZGC production-ready.
- **Java 21 (2023 — Our Target Baseline):** Concurrency & Ergonomics leap—**Virtual Threads (Project Loom)** scaling high-concurrency blocking I/O trivially on Spring Boot 3.2+, **Record Patterns + Pattern Matching for `switch`**, **Sequenced Collections** (`getFirst()` / `getLast()`), and **Generational ZGC** (`-XX:+UseZGC -XX:+ZGenerational`) slashing tail latencies under 1ms.

### Follow-up questions
1. **What breaks most often when migrating a legacy banking app from Java 8/11 to Java 21?**  
   *Answer:* (1) Reflection hacking `java.base` internals blocked by **JEP 403** (requiring upgrading old Jackson/Lombok/ASM/Spring libraries), (2) removed EE modules (`javax.xml.bind` JAXB, removed back in Java 11), and (3) `synchronized` carrier-thread pinning if enabling Virtual Threads blindly on legacy JDBC drivers.
2. **In Spring Boot 3.4 with Java 21, how do you enable Virtual Threads globally?**  
   *Answer:* `spring.threads.virtual.enabled=true` switches Tomcat/Jetty handlers and `@Async` executors onto Virtual Threads cleanly.
3. **Why stay on an LTS (`17` or `21`) in banking?**  
   *Answer:* Regulated enterprises require multi-year vendor security patch backports, stable APM/agent support (Dynatrace/OTel), and validated Spring Boot baselines.

### Working code
```java
import java.util.*;

public class Java8To21EvolutionDemo {
    sealed interface TxnType permits Card, Wire {}
    record Card(String maskedPan) implements TxnType {}
    record Wire(String swiftBic) implements TxnType {}

    public static void main(String[] args) {
        // Java 21 SequencedCollection + Text Block + Record Pattern Switch
        SequencedCollection<TxnType> batch = new ArrayList<>();
        batch.addLast(new Card("****1111"));
        batch.addLast(new Wire("CITIUS33"));

        String summary = switch (batch.getLast()) {
            case Card(var pan) -> "Card " + pan;
            case Wire(var bic) -> """
                SWIFT Wire Routing:
                  BIC=%s
                """.formatted(bic).strip();
        };
        System.out.println(summary);
    }
}
```
- **Expected output:** `SWIFT Wire Routing:\n  BIC=CITIUS33`.
- **Edge cases:** `SequencedCollection.getFirst()` / `getLast()` throw `NoSuchElementException` on empty collections cleanly instead of obscure `IndexOutOfBoundsException`.
- **Complexity:** `ArrayList.getLast()` $O(1)$.

### Senior engineer perspective
Pair Java 21 LTS upgrades with Spring Boot 3.4+/3.5+, updated PostgreSQL/Oracle JDBC drivers (to avoid `synchronized` carrier pinning on Socket I/O), and `-XX:+ExitOnOutOfMemoryError` or heap-dump flags in Kubernetes pods.

### Common mistakes
Listing Java 8 Streams/Optionals when asked "What's new in Java 21?", or ignoring the JDK 17 reflection encapsulation (`--add-opens`) migration hurdle.

### Mermaid diagram
```mermaid
flowchart LR
    J8["Java 8\nLambdas + Streams + CompletableFuture + Metaspace"] --> J11["Java 11\nHttpClient + var + String APIs + No JRE"]
    J11 --> J17["Java 17\nRecords + Sealed + Text Blocks + JEP 403"]
    J17 --> J21["Java 21 LTS\nVirtual Threads + Pattern Switch + Sequenced + Gen ZGC"]
```

