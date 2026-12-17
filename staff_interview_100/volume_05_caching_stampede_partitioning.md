# Volume 5: Caching Architecture, Stampede Defense & Data Partitioning (Q41 - Q50)
*Targeting Staff / Principal Full-Stack Interviews (Mercor, micro1, FAANG)*
*Candidate Context: Balasubramanian Shanmugham (L1/L2 Caching, Redis Cluster, PostgreSQL Partitioning, High-Throughput Ingestion)*

---

## Question 41: Multi-Tier L1 (Caffeine) & L2 (Redis) Cache Coherence via Pub/Sub
**Interviewer:** *"You implemented L1 and L2 caching on your resume. When an entity is updated in node A's local in-memory Caffeine cache, how do you prevent node B from serving stale L1 data without flooding the network with eviction broadcasts?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The fastest network call is the one you never make—which is why local in-memory caching feels magical until two pods disagree on the truth. Even a 1ms to 2ms Redis round-trip adds up at high throughput, so we pair an in-memory L1 Caffeine cache in JVM heap—serving reads in under 500 nanoseconds—with a distributed L2 Redis Cluster. The hard part is cache coherence: if Pod A updates User 101 in PostgreSQL and L2 Redis, Pod B's local Caffeine cache still holds stale data. Our coherence engine solves this with Redis Pub/Sub. When Pod A writes, it updates the database and L2 Redis, then publishes a lightweight event to cache:invalidate:user:101. All subscribed pods invoke caffeineCache.invalidate('user:101'), forcing Pod B's next read to miss L1, pull fresh data from L2 Redis, and repopulate Caffeine. And because Pub/Sub packets can drop during partitions, every Caffeine entry enforces expireAfterWrite(60, TimeUnit.SECONDS), bounding worst-case staleness to 60 seconds."

### Working Java Multi-Tier Cache Engine
```java
package com.bala.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Service
public class MultiTierCacheService {
    private final Cache<String, String> l1Caffeine;
    private final StringRedisTemplate l2Redis;
    private static final String INVALIDATION_TOPIC = "cache:invalidation:channel";

    public MultiTierCacheService(StringRedisTemplate l2Redis) {
        this.l2Redis = l2Redis;
        this.l1Caffeine = Caffeine.newBuilder()
                .maximumSize(50_000)
                .expireAfterWrite(60, TimeUnit.SECONDS) // Hard staleness bound
                .build();
    }

    public String get(String key, Supplier<String> dbFallback) {
        // 1. Check L1 In-Memory RAM (~500ns)
        String val = l1Caffeine.getIfPresent(key);
        if (val != null) return val;

        // 2. Check L2 Distributed Redis (~1.5ms)
        val = l2Redis.opsForValue().get(key);
        if (val != null) {
            l1Caffeine.put(key, val);
            return val;
        }

        // 3. Fallback to Database
        val = dbFallback.get();
        if (val != null) {
            l2Redis.opsForValue().set(key, val, Duration.ofMinutes(10));
            l1Caffeine.put(key, val);
        }
        return val;
    }

    public void putAndInvalidate(String key, String value) {
        // Update L2 Redis
        l2Redis.opsForValue().set(key, value, Duration.ofMinutes(10));
        // Evict local L1
        l1Caffeine.invalidate(key);
        // Broadcast eviction to all other pods
        l2Redis.convertAndSend(INVALIDATION_TOPIC, key);
    }

    public void handleRemoteInvalidation(String key) {
        l1Caffeine.invalidate(key);
    }
}
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant A as Pod A
    participant DB as PostgreSQL
    participant R as Redis L2
    participant B as Pod B (L1 Caffeine)
    A->>DB: update user 101
    A->>R: SET user:101
    A->>R: PUBLISH invalidate user:101
    R-->>B: message
    B->>B: evict L1 user:101
    B->>R: next read refills L1
```

---

## Question 42: Cache Stampede (Thundering Herd) & The XFetch Algorithm
**Interviewer:** *"When a heavily cached entity expires under 20,000 requests per second, thousands of requests experience a simultaneous cache miss and crush the database. Explain the mathematics of the XFetch probabilistic early refresh algorithm, and how it eliminates cache stampedes."*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most engineers assume cache expiration is harmless—in reality, on a viral key, hard expiration is a synchronized trigger for a database stampede. When thousands of threads hit an expired key simultaneously, they all storm the database at once, pinning CPU at 100% and exhausting the connection pool. Traditional mutex locks prevent duplicate queries, but serialize callers right at expiry. A cleaner answer is the XFetch probabilistic early expiration algorithm by Vattani and colleagues, which lets a single reader refresh the cache in the background before hard TTL arrives. Each read evaluates whether delta minus beta times the natural log of a random number exceeds remaining_ttl, where delta is fetch latency in milliseconds, beta is a tuning constant typically set to 1.0, and the log term creates an exponential curve. Early on, the check never fires; as expiry approaches, probability rises until one thread silently refreshes the key and resets its TTL while 19,999 other threads keep reading warm data with zero wait."

### Working Java Implementation
```java
package com.bala.cache;

import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class XFetchCacheProtector<T> {
    private static final Random RANDOM = new Random();
    private final ConcurrentHashMap<String, CacheItem<T>> store = new ConcurrentHashMap<>();

    public record CacheItem<T>(T data, long expiresAtMs, double computeDurationMs) {}

    public T get(String key, double beta, Supplier<T> loader) {
        CacheItem<T> item = store.get(key);
        long now = System.currentTimeMillis();

        if (item != null) {
            long remainingTtl = item.expiresAtMs() - now;
            // XFetch formula: -beta * delta * ln(random())
            double threshold = -beta * item.computeDurationMs() * Math.log(RANDOM.nextDouble());

            if (remainingTtl > threshold) {
                return item.data(); // Cache hit
            }
        }

        // Probabilistic early refresh triggered
        long start = System.currentTimeMillis();
        T freshData = loader.get();
        double duration = System.currentTimeMillis() - start;

        store.put(key, new CacheItem<>(freshData, System.currentTimeMillis() + 300_000, duration));
        return freshData;
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Hit["Read hot key"] --> Rand{"delta x beta x -ln(rand) >= TTL left?"}
    Rand -->|"No"| Serve["Serve cached"]
    Rand -->|"Yes (rare)"| Early["One thread refreshes early"]
    Early --> New["New value, new TTL"]
    Hard["Hard expiry: thousands hit DB together"] -.->|"Avoided"| Early
```

---

## Question 43: Request Coalescing (Singleflight) for Cache Misses
**Interviewer:** *"If a cache key is completely missing on startup (cold cache), XFetch cannot work because there is no existing key to evaluate. How does the Singleflight (request coalescing) pattern ensure that only one thread queries the database while hundreds of other concurrent callers share the result?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Probabilistic cache refresh protects warm keys, but what saves your database when a brand-new viral item gets five thousand requests in its first fifty milliseconds? On a cold cache boot or a first-ever lookup, no cached value exists yet, so 5,000 requests all miss simultaneously. We eliminate that stampede using Request Coalescing, known in Go as Singleflight. Our engine maintains a concurrent in-flight map, Map<Key, CompletableFuture<Value>>. When requests arrive for Key A, thread one calls map.computeIfAbsent atomically to launch an async queryDatabase task via CompletableFuture.supplyAsync. Threads 2 through 5,000 call computeIfAbsent, find that same in-flight CompletableFuture already registered, and simply attach via future.join(). Forty milliseconds later, the single database response broadcasts to all 5,000 waiting callers and clears the key from the map. Instead of 5,000 identical queries, the database executes exactly 1, cutting database load by 99.98% with identical point-in-time results."

### Working Java Singleflight Engine
```java
package com.bala.cache;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class SingleflightCoalescer<T> {
    private final ConcurrentHashMap<String, CompletableFuture<T>> inFlight = new ConcurrentHashMap<>();

    public T execute(String key, Supplier<T> dbLoader) {
        CompletableFuture<T> future = inFlight.computeIfAbsent(key, k -> {
            CompletableFuture<T> call = new CompletableFuture<>();
            try {
                T result = dbLoader.get();
                call.complete(result);
            } catch (Throwable t) {
                call.completeExceptionally(t);
            } finally {
                // Ensure inFlight cleanup upon completion
                inFlight.remove(k);
            }
            return call;
        });

        return future.join();
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    R1["Request 1 (miss)"] --> M["In-flight map: key -> CompletableFuture"]
    R2["Requests 2..5000"] --> M
    M --> One["Single DB load"]
    One --> Fut["Complete future"]
    Fut --> All["All callers receive same result"]
```

---

## Question 44: Cache Penetration Defense using Bloom Filters
**Interviewer:** *"A malicious attacker sends 50,000 requests per second querying non-existent product IDs (e.g. `/api/products/-9999` or `/api/products/random_uuid`). Because the IDs don't exist, the cache always misses, forcing linear database scans that exhaust database connections. How do you defend against Cache Penetration?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The sneakiest way to bring down a database isn't querying your hottest record—it's flooding the system with IDs that don't exist at all. Because missing records never get cached, Cache Penetration sends every bogus lookup straight through Redis to hammer PostgreSQL disk I/O and connection pools. We block this with a two-step defense. First, we load every valid product ID into an in-memory Bloom Filter sized for a 1% false positive rate at roughly 10 bits per item. When a request arrives, calling bloomFilter.mightContain(X) returning false gives a 100% mathematical guarantee the ID does not exist, returning HTTP 404 in under 50 nanoseconds without touching Redis or PostgreSQL. Second, to catch the 1% false positives that slip past the Bloom Filter and miss in the database, we cache an explicit empty placeholder via SET product:null:{id} '__EMPTY__' EX 60, ensuring repeated probes over the next 60 seconds resolve straight from cache as 404."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["GET /product/id"] --> BF{"Bloom filter: id exists? (1% FPR)"}
    BF -->|"No"| Rej["Return 404, skip Redis + DB"]
    BF -->|"Maybe"| Cache["Redis"]
    Cache -->|"miss"| DB[("Postgres")]
    DB -->|"not found"| Neg["Negative cache with short TTL"]
```

---

## Question 45: Redis Cluster Failover: Split-Brain & Asynchronous Replication Loss
**Interviewer:** *"Redis replication to replicas is asynchronous. During a network partition, a Redis master becomes isolated, Sentinel/Cluster promotes a replica to new master, and the old master reconnects. How does Redis handle split-brain, and how much committed write data can be silently lost?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most engineers assume a green acknowledgment from Redis means their data is safely persisted—in reality, Redis Sentinel and Redis Cluster use asynchronous replication by default to maximize write throughput. The Master appends a write to memory, replies immediately to the client, and streams updates to replicas afterward.
>
> During a network partition, that speed creates Split-Brain data loss. Imagine Master A gets isolated on the minority side with Client 1, while the majority declares Master A dead after cluster-node-timeout and promotes Replica B as New Master. Client 1 keeps writing to Old Master A, believing every write succeeded. Once the network heals, Old Master A is demoted to a replica, flushes its local dataset, and performs a full sync from Master B—permanently wiping out every write Client 1 made during the split.
>
> As an architect, you bound that blast radius with two safety guards: min-replicas-to-write 1 and min-replicas-max-lag 10. If Master A cannot reach at least one healthy replica within ten seconds of lag, it refuses writes outright—trading write availability to guarantee bounded data loss."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Master A (isolated)
    participant R as Replica B
    C->>A: SET order OK
    A-->>C: ACK (async replication)
    Note over A,R: Network partition
    R->>R: Promoted to master
    A--xR: Writes on A lost when it rejoins
    Note over A: Mitigate: min-replicas-to-write, WAIT, node-timeout tuning
```

---

## Question 46: Consistent Hashing with Virtual Nodes: Mathematical Distribution
**Interviewer:** *"Walk me through the exact mathematics of Consistent Hashing. Why does standard consistent hashing suffer from load variance ($O(\ln N)$), and how do Virtual Nodes (vnodes) reduce variance to within 5% of ideal uniform distribution?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is the mathematical trap hidden inside consistent hashing: while traditional hash(key) % N forces nearly 100% key migration whenever N changes, even a textbook 32-bit or 64-bit integer ring from 0 to 2^64-1 creates severe traffic jams.
>
> With N physical nodes placed randomly on that ring, the arc lengths between neighbors follow a Poisson distribution. In practice, the busiest server receives O(ln N) times more traffic than average—pushing one node to 100% CPU while its neighbor coasts at 10%.
>
> We fix that variance with Virtual Nodes. Instead of placing Server A at one coordinate, we map Server_A#VN0 through Server_A#VN199 across the ring using distinct hash seeds. By the Central Limit Theorem, as virtual nodes V reach 150 to 256 per machine, allocation standard deviation drops proportionally to 1 divided by the square root of V. At V = 200, cluster load variance stays within 5% of ideal uniform balance—giving you elastic scaling without hotspots."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Mod["hash(key) % N: change N moves almost all keys"] -.->|"Replace"| Ring["Hash ring 0..2^64"]
    Ring --> V["Each node = 100-200 virtual nodes"]
    V --> Even["Smooths Poisson arc imbalance (O(ln N) hotspot -> near even)"]
    Add["Add node: moves about 1/N of keys"] -.-> Ring
```

---

## Question 47: PostgreSQL Table Partitioning (Range vs Hash) for 100M+ Records
**Interviewer:** *"At Morgan Stanley CRM, you stored millions of interaction records. When a PostgreSQL table exceeds 100 million rows, B-tree indexes exceed RAM capacity, causing disk thrashing on every insert and query. How did you design table partitioning (Range vs Hash), and how does Partition Pruning speed up queries?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The real bottleneck in a hundred-million-row table is rarely the rows themselves—it is an index that outgrows memory. Past 100 million rows, a B-tree index alone can exceed 40GB, forcing the database buffer pool to page index blocks off disk on every insert and read.
>
> In our CRM system, we solved this with PostgreSQL Declarative Range Partitioning by created_at on customer_interactions. Each monthly partition—such as customer_interactions_2025_01 covering 2025-01-01 to 2025-02-01—maintains its own isolated B-tree index on (customer_id, created_at).
>
> That single design shift delivers three wins. First, active traffic hits the current month, whose 1.5GB index fits completely in RAM. Second, with enable_partition_pruning = on, a query filtering WHERE created_at >= '2025-01-15' lets the planner skip the other 23 monthly partitions entirely. Third, archival becomes instant: instead of a heavy DELETE causing WAL bloat, ALTER TABLE customer_interactions DETACH PARTITION drops 10 million rows in 5 milliseconds with zero transaction overhead."

### Working PostgreSQL DDL
```sql
-- Master Partitioned Table
CREATE TABLE customer_interactions (
    interaction_id UUID NOT NULL,
    customer_id VARCHAR(64) NOT NULL,
    channel VARCHAR(32) NOT NULL,
    payload TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (interaction_id, created_at)
) PARTITION BY RANGE (created_at);

-- Monthly Physical Partitions
CREATE TABLE interactions_y2025m01 PARTITION OF customer_interactions
    FOR VALUES FROM ('2025-01-01 00:00:00+00') TO ('2025-02-01 00:00:00+00');

CREATE TABLE interactions_y2025m02 PARTITION OF customer_interactions
    FOR VALUES FROM ('2025-02-01 00:00:00+00') TO ('2025-03-01 00:00:00+00');

-- Partition-Specific Index (Fits cleanly in RAM)
CREATE INDEX idx_interactions_cust_time_2025m01 
    ON interactions_y2025m01 (customer_id, created_at DESC);
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Parent["customer_interactions PARTITION BY RANGE (created_at)"] --> M1["2026_01 (small index in RAM)"]
    Parent --> M2["2026_02"]
    Parent --> M3["2026_03"]
    Q["Query with created_at filter"] -->|"Partition pruning"| M3
    Old["Detach / drop old month = instant retention"] -.-> M1
    Hash["Hash partition when no natural range key"] -.-> Parent
```

---

## Question 48: Cache Eviction Mechanics: LRU vs LFU vs W-TinyLFU
**Interviewer:** *"Why does classical Least Recently Used (LRU) fail under database batch table scans (polluting the cache with one-time records), and how does Caffeine's Window TinyLFU (W-TinyLFU) achieve near-optimal hit ratios?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most cache performance collapses not from lack of RAM, but from choosing the wrong gatekeeper. Classical LRU evicts the stalest entry, which looks fair until a batch export scans 100,000 cold records and flushes out your hottest data. Classical LFU swings the opposite way: last week's viral item builds an enormous frequency count and squats in memory long after demand dies.
>
> Caffeine solves both failure modes with Window TinyLFU, or W-TinyLFU. New entries land in a tiny 1% Window Cache governed by LRU, giving short bursts time to prove themselves. Meanwhile, a TinyLFU Frequency Sketch tracks access history using a Count-Min Sketch with a 4-bit counter in just 8 bits per key, periodically halving counters so stale spikes decay naturally.
>
> When an item exits the Window, TinyLFU compares its recent frequency against the Main Segmented LRU victim and admits it only if it wins. Across enterprise workloads, W-TinyLFU outperforms classical LRU by 15% to 30% in hit ratio."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    LRU["LRU: scan flushes hot data"] --> Bad1["Scan pollution"]
    LFU["LFU: stale viral key squats"] --> Bad2["Frequency never decays"]
    W["W-TinyLFU (Caffeine): small window LRU + frequency sketch admission"] --> Good["Best hit rate: new items get a chance, hot items stay"]
```

---

## Question 49: Cache-Aside vs Write-Through vs Write-Behind (Write-Back)
**Interviewer:** *"Compare the three foundational cache update patterns: Cache-Aside, Write-Through, and Write-Behind. Why would an architect choose Write-Behind for high-frequency user telemetry, and how do you protect against data loss during sudden pod crashes?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is how I frame caching topologies for leadership: you are not picking a library, you are deciding whether to pay your latency tax on reads, on writes, or in durability risk.
>
> Cache-Aside puts the application in charge—check cache on reads, load from the database on misses, and write to the database then invalidate on updates. It survives cache outages best, though you must guard against stampedes. Write-Through flips that trade-off: the app writes to the cache, which synchronously updates the database before returning. Cache and database stay aligned, at the cost of combined cache-plus-database write latency.
>
> Write-Behind acknowledges writes in under 1 millisecond and flushes batched updates asynchronously, say every 5 seconds. We choose Write-Behind for write-heavy, non-financial workloads like passenger viewing telemetry or CRM chat interaction drafts because it coalesces repeated edits into one database write. To survive pod crashes, we back the buffer with an append-only log or persistent Redis Streams using AOF appendfsync everysec."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    CA["Cache-aside: app loads on miss, invalidates on write"] --> P1["Best outage tolerance, stampede risk"]
    WT["Write-through: write cache + DB synchronously"] --> P2["Consistent, higher write latency"]
    WB["Write-behind: write cache, flush async"] --> P3["Fastest writes, data-loss risk"]
```

---

## Question 50: Hotspot Key Sharding: Salted Keys for Viral Entities
**Interviewer:** *"In a multi-master cache cluster, a single viral entity (e.g. live World Cup score or train schedule for 500,000 concurrent viewers) maps to a single Redis node on the hash ring. That single node's network NIC saturates at 100%, causing cluster degradation. How do you shard hot keys using salting?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Even a hundred-node cache cluster breaks on a single viral key. On a consistent hash ring, every read for train:schedule:101 hashes to the exact same slot and physical server. At 100,000 reads per second, that one Redis node saturates its CPU core and network interface while 99 peers sit idle.
>
> We break that bottleneck with Hotspot Key Sharding using Random Salting. On the write path, instead of writing one record, the producer fans out the schedule across N salted keys—train:schedule:101:shard_0 through train:schedule:101:shard_9. Because each suffix changes the key, MurmurHash distributes those ten replicas across distinct physical nodes.
>
> On the read path, each client picks a random shard via ThreadLocalRandom.current().nextInt(10) and fetches train:schedule:101:shard_ plus that salt. Those 100,000 reads disperse evenly across ten servers, slashing per-node CPU and network load by 10x—trading minor write fan-out for linear read relief."

### Working Java Salted Hotspot Cache
```java
package com.bala.cache;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class SaltedHotspotCacheService {
    private final StringRedisTemplate redis;
    private static final int SHARD_COUNT = 10;

    public SaltedHotspotCacheService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void putHotKey(String baseKey, String value, Duration ttl) {
        // Broadcast write to all salted shards
        for (int i = 0; i < SHARD_COUNT; i++) {
            redis.opsForValue().set(baseKey + "#shard_" + i, value, ttl);
        }
    }

    public String getHotKey(String baseKey) {
        // Read from randomly selected shard to balance cluster load
        int randomShard = ThreadLocalRandom.current().nextInt(SHARD_COUNT);
        return redis.opsForValue().get(baseKey + "#shard_" + randomShard);
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Key["train:schedule:101 (100k reads/s)"] --> Salt["Write: store as key#0..key#9"]
    Salt --> Nodes["Spread across 10 nodes"]
    Read["Read: key#rand(0..9)"] --> Nodes
    Inv["Invalidate: delete all 10 salts"] -.-> Salt
```
