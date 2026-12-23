# Section 11: Multithreading, Concurrency & Distributed Systems Mastery

A comprehensive guide for Senior, Staff, and Distributed Systems technical interview rounds. This guide breaks down the **"When to Use What"** decision trees, architectural trade-offs, internal JVM/hardware mechanics, and distributed algorithms.

---

## Part 1: "When to Use What" Synchronization Decision Matrix

### 1. Synchronization Primitives Comparison

| Primitive | Mechanism | Ownership | Fairness Option | Best Use Case | When NOT to Use |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`synchronized`** | JVM monitor lock (biased $\to$ thin $\to$ fat) | Yes (reentrant per thread) | No (JVM managed) | Simple critical sections, idiomatic, auto-releases on exception | High contention with timeouts, try-lock, or multiple condition variables |
| **`ReentrantLock`** | AQS (AbstractQueuedSynchronizer) CAS + wait queue | Yes (reentrant per thread) | Yes (`new ReentrantLock(true)`) | Timed lock attempts (`tryLock`), interruptible locks, multiple `Condition`s | Simple blocks where `synchronized` is cleaner; forgetting `unlock()` in `finally` |
| **`ReentrantReadWriteLock`**| Shared Read Lock + Exclusive Write Lock | Yes (Write lock only) | Yes | Read-heavy workloads ($> 90\%$ reads) with slow write operations | Short read operations (lock acquisition overhead dwarfs critical section) or write-heavy |
| **`StampedLock`** | Optimistic reading (version timestamp) + Read/Write lock | No (not reentrant) | No | Extremely high read throughput where writes rarely overlap with reads | Reentrant calls (will deadlock!), nested loops calling synchronized methods |
| **`Semaphore`** | Counting permit dispenser via AQS | **No ownership** (any thread can release) | Yes | Limiting concurrent access to finite resource pools (e.g., DB connections, rate limiters) | Exclusive mutual exclusion (Mutex) where only lock owner should release |
| **`CountDownLatch`** | One-time countdown barrier ($N \to 0$) | No | N/A | Waiting for $N$ parallel initialization tasks / worker threads to finish | Cyclic tasks that repeat every round (cannot be reset!) |
| **`CyclicBarrier`** | Reusable rendez-vous barrier for $N$ threads | No | N/A | Multi-phase parallel algorithms (e.g., iterative matrix simulations, MapReduce rounds) | One-time countdowns or asymmetric producer/consumer sync |

---

### 2. `volatile` vs `Atomic*` (CAS) vs Locks

| Construct | Guarantees Provided | Does NOT Guarantee | Underlying Hardware Mechanism |
| :--- | :--- | :--- | :--- |
| **`volatile`** | **Visibility** (direct Main Memory reads/writes) + **Ordering** (prevents compiler/CPU reordering via Memory Barriers) | **Atomicity** on compound actions (e.g. `count++` is read-modify-write!) | CPU Cache Coherence (MESI protocol) + StoreLoad memory barriers |
| **`AtomicInteger` / `AtomicReference`** | **Visibility + Atomicity** via Lock-Free CAS | Safe composite state across multiple independent atomic variables | Hardware CPU instructions (`CMPXCHG`), busy-spin loop |
| **`Locks` (`synchronized` / `ReentrantLock`)** | **Visibility + Atomicity + Mutual Exclusion** across arbitrary code blocks | Lock-freedom (can suffer from thread blocking, context switching, priority inversion) | OS Futex / Thread park & unpark via OS scheduler |

---

### 3. `ConcurrentHashMap` Concurrency Model Deep Dive

Interviewers love asking how `ConcurrentHashMap` evolved from Java 7 to Java 8+:

```mermaid
graph TD
    subgraph Java_7_Segment_Locking
        S1["Segment 0 (ReentrantLock)"] --> B1["HashBuckets [0..N]"]
        S2["Segment 1 (ReentrantLock)"] --> B2["HashBuckets [0..N]"]
        S3["Segment 15 (ReentrantLock)"] --> B3["HashBuckets [0..N]"]
    end
    subgraph Java_8_CAS_and_Synchronized_Bins
        N1["Bucket 0: Lock-Free CAS on null Head"]
        N2["Bucket 1: synchronized(firstNode) for Tree/Linked Bin"]
        N3["Bucket K: Red-Black Tree Bin if count > 8 (TREEIFY_THRESHOLD)"]
    end
```

- **Java 7**: Used **Segmented Locking** with 16 independent `Segment`s extending `ReentrantLock` (concurrency level 16).
- **Java 8+**: Removed segments. Uses **Lock-Free CAS** (`Compare-And-Swap`) to insert the first node in an empty bucket, and **`synchronized(firstNode)`** locking only the specific bin during collisions. Buckets with $> 8$ collisions transform into **Red-Black Trees** ($O(\log N)$ worst-case lookup).

---

## Part 2: Distributed Systems Core Building Blocks

### 1. Consistent Hashing with Virtual Nodes (VNodes)
- **Problem with Naive Hashing (`hash(key) % N`)**: Adding or removing 1 server causes almost **100% of all keys to rehash and migrate**, cache-stampeding the entire database.
- **Consistent Hashing**: Hashes both servers and keys onto a circular ring $[0 \dots 2^{32}-1]$.
  - Key is assigned to the first server encountered moving clockwise.
  - On adding/removing a server, only **$K / N$** keys move on average.
- **Virtual Nodes (VNodes)**: Maps each physical server to $V$ virtual positions (e.g., `Server1#1`, `Server1#2` $\dots$) on the ring.
  - **Eliminates Hotspots**: Produces a statistically uniform distribution across physical nodes.
  - **Heterogeneous Capacity**: Powerful nodes can be assigned proportionally more VNodes.

---

### 2. Leader Election (Lease & Heartbeat Model)
- **Use Case**: Primary-replica databases, coordinator nodes in Kafka/Zookeeper, distributed schedulers.
- **Mechanisms**:
  - **Bully Algorithm**: Highest ID node takes over when leader fails ($O(N^2)$ messages).
  - **Lease-based Leader Election**: Nodes compete for an ephemeral lock with a Time-To-Live (TTL). The leader must renew heartbeats before TTL expires.

---

### 3. Load Balancing Algorithms
- **Round Robin (RR)**: Selects $(i + 1) \pmod N$. Ignores server capacity.
- **Weighted Round Robin (WRR)**: Assigns weight $w_i$ per server. Can produce bursts of requests to the heaviest server.
- **Smooth Weighted Round Robin (SWRR / Nginx Algorithm)**:
  - Each server has `current_weight` (starts at 0) and `effective_weight`.
  - In each turn: `current_weight += effective_weight`. Pick server with highest `current_weight`, then decrement its `current_weight` by total weight sum.
  - Result: Smooth, evenly interleaved distribution without burstiness.

---

## Problem-by-Problem Deep Dive

### Part A: Concurrency Primitives & Patterns (`ConcurrencyPrimitivesAndPatterns.java`)

#### 1. Custom Bounded Blocking Queue (`BoundedBlockingQueue`)
- **Approach**: Circular array buffer guarded by a single `ReentrantLock` with two separate `Condition` queues (`notFull` for producers, `notEmpty` for consumers) so signals target only the opposite role and `while` loops guard against spurious wakeups.
- **Step-by-Step**:
  1. `put(item)`: Acquire `lock.lockInterruptibly()`, `while (count == items.length) notFull.await()`, write `items[tail]`, advance `tail = (tail + 1) % items.length`, increment `count`, and call `notEmpty.signal()`.
  2. `take()`: Acquire `lock.lockInterruptibly()`, `while (count == 0) notEmpty.await()`, read `items[head]`, null out slot to prevent memory leaks, advance `head`, decrement `count`, and call `notFull.signal()`.
- **Time & Space Complexity**: Time $O(1)$ per operation (excluding blocking wait), Space $O(\text{capacity})$.

```mermaid
sequenceDiagram
    participant Producer
    participant QueueLock as "ReentrantLock + Conditions"
    participant Consumer
    Producer->>QueueLock: "put(item) -> notFull.await() if full"
    QueueLock-->>Consumer: "notEmpty.signal()"
    Consumer->>QueueLock: "take() -> notEmpty.await() if empty"
    QueueLock-->>Producer: "notFull.signal()"
```

#### 2. Thread-Safe LRU Cache (`ThreadSafeLRUCache`)
- **Approach**: Combines a `ConcurrentHashMap` for $O(1)$ key-to-node lookup with a sentinel-bounded (`head`/`tail`) Doubly Linked List protected by `listLock` for recency promotion and LRU tail eviction.
- **Step-by-Step**:
  1. `get(key)`: Lookup `node` in `map`; if present, acquire `listLock`, unlink `node`, re-insert at `head`, and return `node.value`.
  2. `put(key, value)`: If `key` exists, update `value` and `moveToHead`. Otherwise acquire `listLock`, evict `tail.prev` from list and `map` if `map.size() >= capacity`, then insert `newNode` at `head` and `map.put`.
- **Time & Space Complexity**: Time $O(1)$ for `get`, `put`, and `size`; Space $O(\text{capacity})$.

```mermaid
flowchart LR
    Map["ConcurrentHashMap (Key -> Node)"] -->|"O(1) Lookup"| Node["DLL Node"]
    Head["MRU Head"] <--> Node
    Node <--> Tail["LRU Tail (Evict under listLock)"]
```

#### 3. Token Bucket Rate Limiter (`TokenBucketRateLimiter`)
- **Approach**: Lazily replenishes tokens on each `tryAcquire(tokens)` call using the elapsed time delta (`now - lastRefillTimestamp`) under a `ReentrantLock`, avoiding background timer threads.
- **Step-by-Step**:
  1. Acquire `lock`.
  2. Compute `tokensToAdd = (elapsedTime / 1000.0) * refillRatePerSecond` and cap `currentTokens = Math.min(maxTokens, currentTokens + tokensToAdd)`.
  3. If `currentTokens >= tokens`, subtract `tokens` and return `true`; else return `false`.
- **Time & Space Complexity**: Time $O(1)$ per `tryAcquire`, Space $O(1)$.

```mermaid
flowchart LR
    Req["tryAcquire(k)"] -->|"Lock"| Refill["Lazy Refill: min(max, curr + dt * rate)"]
    Refill -->|"curr >= k"| Allow["Deduct k -> true"]
    Refill -->|"curr < k"| Reject["Reject -> false"]
```

#### 4. Custom Thread Pool Executor (`CustomThreadPool`)
- **Approach**: Fixed pool of `WorkerThread`s consuming `Runnable` tasks from a shared `BoundedBlockingQueue`, draining remaining queued tasks on `shutdown()`.
- **Step-by-Step**:
  1. Constructor allocates `taskQueue` and starts `poolSize` worker threads.
  2. `execute(task)` rejects if `isShutdown` is true; otherwise calls `taskQueue.put(task)`.
  3. `shutdown()` sets `volatile isShutdown = true` and interrupts all workers so idle threads wake up and exit once `taskQueue.size() == 0`.
- **Time & Space Complexity**: Time $O(1)$ submission (excluding queue wait), $O(\text{poolSize})$ shutdown; Space $O(\text{poolSize} + \text{queueCapacity})$.

```mermaid
flowchart LR
    Sub["execute(task)"] --> Q["BoundedBlockingQueue"]
    Q --> W0["Worker-0"]
    Q --> W1["Worker-1"]
    Q --> W2["Worker-2"]
```

#### 5. Alternating Threads Coordination (`FooBar`)
- **Approach**: Ping-pong hand-off using two binary `Semaphore`s: `fooSem` initialized with `1` permit and `barSem` initialized with `0` permits.
- **Step-by-Step**:
  1. `foo()` loops `n` times: `fooSem.acquire()`, runs `printFoo`, then `barSem.release()`.
  2. `bar()` loops `n` times: `barSem.acquire()`, runs `printBar`, then `fooSem.release()`.
- **Time & Space Complexity**: Time $O(n)$ total hand-offs, Space $O(1)$.

```mermaid
sequenceDiagram
    participant FooThread as "Thread 1 (foo)"
    participant BarThread as "Thread 2 (bar)"
    FooThread->>FooThread: "fooSem.acquire() (permits=1) -> print Foo"
    FooThread->>BarThread: "barSem.release() (permits=1)"
    BarThread->>BarThread: "barSem.acquire() -> print Bar"
    BarThread->>FooThread: "fooSem.release()"
```

---

### Part B: Distributed Systems Core Building Blocks (`DistributedSystemsCore.java`)

#### 6. Consistent Hashing Ring with Virtual Nodes (`ConsistentHashRing`)
- **Approach**: Maps each physical server to `V` virtual positions (`node#VN#i`) on a `TreeMap`-backed 64-bit MD5 ring. Key lookup finds the first virtual node clockwise via `tailMap(hash)`, wrapping around to `firstKey()`.
- **Step-by-Step**:
  1. `addNode(node)` / `removeNode(node)`: Compute `V` MD5-derived 64-bit hashes and insert/delete them in `ring`.
  2. `getNode(key)`: Hash `key`, query `ring.tailMap(hash)`, pick `tailMap.firstKey()` (or `ring.firstKey()` on wrap-around), and return the owning physical node.
- **Time & Space Complexity**: Time $O(V \log(N \cdot V))$ for `addNode`/`removeNode`, $O(\log(N \cdot V))$ for `getNode`; Space $O(N \cdot V)$.

```mermaid
flowchart LR
    K["hash(key)"] -->|"tailMap(hash)"| TM{"tailMap empty?"}
    TM -->|"No"| Next["ring.get(tailMap.firstKey())"]
    TM -->|"Yes (Wrap)"| First["ring.get(ring.firstKey())"]
```

#### 7. Smooth Weighted Round Robin (`SmoothWeightedRoundRobin`)
- **Approach**: Nginx SWRR algorithm. Each turn adds every server's static `weight` to its `currentWeight`, picks the server with maximum `currentWeight`, and subtracts `totalWeight` from the winner.
- **Step-by-Step**:
  1. Return `null` if `servers` is empty.
  2. For each server `s`, increment `s.currentWeight += s.weight` and track `best` with maximum `currentWeight`.
  3. Decrement `best.currentWeight -= totalWeight` and return `best.name`.
- **Time & Space Complexity**: Time $O(N)$ per selection where $N$ is server count, Space $O(N)$.

```mermaid
flowchart LR
    Add["All servers: curr += weight"] --> Pick["Pick max(curr)"]
    Pick --> Sub["Winner: curr -= totalWeight"]
    Sub --> Seq["Sequence {A:5,B:1,C:1} -> A,A,B,A,C,A,A"]
```

#### 8. Lease-Based Leader Election (`LeaderElectionCluster`)
- **Approach**: Checks if the current leader is alive and its lease TTL (`LEASE_DURATION_MS = 300`) has not expired; otherwise deterministically elects the alive node with the lowest lexicographical ID and grants a new lease.
- **Step-by-Step**:
  1. Check if `currentLeader` is in `nodes` with `isAlive == true` and `now < leaseExpiryTime`.
  2. If invalid, scan `nodes` for the alive node with minimum `id`.
  3. Update `isLeader` flags, set `currentLeader`, and refresh `leaseExpiryTime = now + 300`.
- **Time & Space Complexity**: Time $O(N)$ per `electLeader` call, Space $O(N)$.

```mermaid
stateDiagram-v2
    [*] --> ActiveLeader: "Node-1 elected (lease = now + 300ms)"
    ActiveLeader --> Failover: "Node-1 dead OR lease expired"
    Failover --> ActiveLeader: "Elect lowest alive ID (Node-2)"
```

#### 9. Vector Clocks for Causality Tracking (`VectorClock`)
- **Approach**: Tracks per-node logical counters in a `Map<String, Integer>`. Local events increment the node's entry, message receives merge element-wise maxima, and `compare(vc1, vc2)` detects happens-before, happens-after, equality, or concurrent conflicts.
- **Step-by-Step**:
  1. `increment(nodeId)`: Increment `clock[nodeId]` by `1`.
  2. `merge(other)`: For each entry in `other`, set `clock[k] = max(clock[k], other[k])`.
  3. `compare(vc1, vc2)`: Scan union of keys; return `1` if `vc1 > vc2`, `-1` if `vc1 < vc2`, `0` if equal, or `2` if both `vc1Greater` and `vc2Greater` (concurrent conflict).
- **Time & Space Complexity**: Time $O(1)$ for `increment`, $O(N)$ for `merge` and `compare`; Space $O(N)$ where $N$ is distinct nodes.

```mermaid
flowchart LR
    A["vcA: {NodeA: 1}"] -->|"merge + inc(NodeB)"| B["vcB: {NodeA: 1, NodeB: 1} (vcA -> vcB)"]
    A -->|"Forked edit C1"| C1["{NodeA: 2}"]
    A -->|"Forked edit C2"| C2["{NodeA: 1, NodeB: 1}"]
    C1 -->|"compare == 2"| Conflict["Concurrent Conflict"]
    C2 -->|"compare == 2"| Conflict
```
