# 🏗️ Part 14: 10 Production Engineering Systems — HLD, LLD, 1M-Base Sizing, Trade-Offs, Open-Source & AWS Blueprints

> **Purpose:** Staff/Principal-grade end-to-end architecture blueprints for the 10 highest-signal hands-on systems interviews ask you to design and build—each normalized to a **1M baseline (1M users, 1M events/day or 1M reqs/min, 100M migration rows)** with **HLD**, **LLD**, **Decisions & Trade-Offs**, **Edge Cases**, **Open-Source Implementation Steps**, and **AWS Production Architecture**.

## 📑 Master Index
1. [1. Distributed Rate Limiter (Redis + Lua Token Bucket @ 10K Concurrent)](#1-distributed-rate-limiter-redis--lua-token-bucket--10k-concurrent)
2. [2. LSM-Tree Key-Value Store (WAL, Memtable, SSTables & Compaction)](#2-lsm-tree-key-value-store-wal-memtable-sstables--compaction)
3. [3. Raft Consensus Engine (Leader Election & Log Replication)](#3-raft-consensus-engine-leader-election--log-replication)
4. [4. Transactional Outbox (PostgreSQL → Kafka Zero-Loss CDC)](#4-transactional-outbox-postgresql--kafka-zero-loss-cdc)
5. [5. PostgreSQL `SKIP LOCKED` Job Queue (Retries, Backoff & DLQ)](#5-postgresql-skip-locked-job-queue-retries-backoff--dlq)
6. [6. Zero-Downtime 100M-Row Schema Migration (Expand / Contract)](#6-zero-downtime-100m-row-schema-migration-expand--contract)
7. [7. Distributed Tracing with OpenTelemetry (Spotting N+1 Across 3 Services)](#7-distributed-tracing-with-opentelemetry-spotting-n1-across-3-services)
8. [8. Load Testing & Capacity Plan (`k6` Knee Discovery + Flamegraph Fix @ 3K RPS)](#8-load-testing--capacity-plan-k6-knee-discovery--flamegraph-fix--3k-rps)
9. [9. Multi-Tenant Auth (OAuth2 + Refresh Rotation Reuse Detection + Postgres RLS)](#9-multi-tenant-auth-oauth2--refresh-rotation-reuse-detection--postgres-rls)
10. [10. Chaos Testing Harness (Toxiproxy Fault Injection + Timeouts/Retries/CB)](#10-chaos-testing-harness-toxiproxy-fault-injection--timeoutsretriescb)

---

## 1. Distributed Rate Limiter (Redis + Lua Token Bucket @ 10K Concurrent)

### 1.1 High-Level Design (HLD)
A stateless API fleet cannot enforce per-tenant quotas using local JVM memory (`ConcurrentHashMap`) because 10 pods would allow `10 × limit` and skew unevenly under round-robin L7 load balancing. We centralize quota state inside **Redis / Valkey** using an **atomic single-round-trip Lua script** executed at the API Gateway / Filter layer before business logic runs.

```mermaid
flowchart LR
    Client["10K Concurrent Clients"] --> GW["Stateless API Gateways / Spring Filters"]
    GW -->|"Single Atomic EVALSHA\n(key, rate, cap, now)"| Redis["Redis / Valkey Cluster\n(Single-Threaded Lua Execution)"]
    Redis -->|"1 (Allowed, remaining)"| Upstream["Backend Microservices"]
    Redis -->|"0 (Denied, retryAfterMs)"| R429["HTTP 429 + Retry-After + X-RateLimit-*"]
    GW -.->|"Fail-Open Circuit Breaker\nIf Redis Down > 50ms"| L1["Local Caffeine Fallback Cap"]
```

### 1.2 Back-of-the-Envelope Math (Base = 1M Active Users / Keys)
* **Assumptions:**
  * `1,000,000` active API keys / users; each sends ~`50` requests/day = `50M` req/day.
  * **Average QPS:** $50\text{M} / 86{,}400 \approx 578\text{ req/s}$.
  * **Peak Burst (Test Target):** `10,000` concurrent requests/sec (`10k RPS`).
  * **Memory per Bucket:** Redis key `rl:{tenant}:{endpoint}` (~40B) + Hash `{tokens, last_ts}` + Redis hash overhead (~120B total/key) → `1M × 160B ≈ 160 MB` RAM (fits effortlessly in a single `r6g.large` 13GB node; sharded across 3 shards for HA/CPU headroom).
  * **Latency Budget:** Redis Lua execution takes **~0.05 ms**; single-AZ VPC RTT **~0.4 ms** → `< 1 ms` added to API P99.
  * **Network:** `10k RPS × 200B` Redis frame ≈ `2 MB/s` (`16 Mbps`) — negligible.

### 1.3 Low-Level Design (LLD): Atomic Redis Lua Token Bucket
Why **Lua** instead of `GET` → compute in Java → `SET`? Under 10k concurrent requests, two pods reading `tokens=1` simultaneously would both pass (`TOCTOU` race condition). Redis executes a Lua script **atomically single-threaded** with zero interleaving.

```lua
-- KEYS[1] = "rl:{tenant_id}:{route}"
-- ARGV[1] = capacity (e.g., 100), ARGV[2] = refill_per_sec (e.g., 20), ARGV[3] = now_ms, ARGV[4] = requested (1)
local key = KEYS[1]
local cap = tonumber(ARGV[1])
local rate = tonumber(ARGV[2])
local now = tonumber(ARGV[3])
local req = tonumber(ARGV[4])

local data = redis.call("HMGET", key, "tokens", "ts")
local tokens = tonumber(data[1])
local last_ts = tonumber(data[2])

if tokens == nil then
    tokens = cap
    last_ts = now
else
    local delta = math.max(0, now - last_ts) / 1000.0
    tokens = math.min(cap, tokens + (delta * rate))
    last_ts = now
end

local allowed = 0
local retry_after_ms = 0
if tokens >= req then
    tokens = tokens - req
    allowed = 1
else
    retry_after_ms = math.ceil(((req - tokens) / rate) * 1000)
end

redis.call("HMSET", key, "tokens", tokens, "ts", last_ts)
redis.call("PEXPIRE", key, math.ceil((cap / rate) * 1000) + 1000)
return { allowed, math.floor(tokens), retry_after_ms }
```

### 1.4 Decisions, Trade-Offs & Edge Cases
* **Token Bucket vs Sliding Window Log:** Token Bucket stores only **2 numbers (`tokens`, `ts`)** ($O(1)$ memory per user) and naturally supports controlled bursts (`capacity`), whereas Sliding Window Log stores every request timestamp in a `ZSET` ($O(N)$ memory).
* **Edge Cases:**
  1. **Clock Skew Across App Pods:** Never pass app server `System.currentTimeMillis()` in multi-AZ clusters without NTP or better yet use Redis `TIME` inside Lua (`redis.call('TIME')`) so all pods share one monotonic clock!
  2. **Redis Cluster Multi-Key Hash Tag:** Always wrap key with `{tenant_id}` so keys hash to the same slot cleanly.
  3. **Redis Outage:** Use a **fail-open** circuit breaker (50ms Redis timeout) falling back to a local Caffeine per-pod cap (`limit / pod_count`) rather than taking down your entire API.
  4. **10K Concurrency Hot Key:** If a single tenant blasts 100k RPS onto one Redis shard, batch/amortize tokens locally in-memory (`batch=10 tokens` fetched every 10 requests) or shard the bucket key.

### 1.5 Granular Implementation Steps
* **Open-Source Stack:**
  1. Run Redis 7+ (or Valkey 8) in Docker; preload Lua script with `SCRIPT LOAD` and invoke via `EVALSHA` (saves bandwidth).
  2. In Java/Spring Boot, use **Bucket4j (`bucket4j-redis` Lettuce)** or a `StringRedisTemplate` `DefaultRedisScript<List>` in a `OncePerRequestFilter` returning `429` + `X-RateLimit-Remaining` + `Retry-After`.
  3. Stress-test with **10,000 concurrent threads/goroutines** (`k6` or `CompletableFuture` + `CountDownLatch`) asserting `allowed <= capacity + duration*rate` with zero race leaks.
* **AWS Stack:**
  1. **Edge Coarse Shield:** **AWS WAF Rate-Based Rule** (blocks volumetric IP floods > 2,000 req/5min before hitting ALB/EKS).
  2. **Gateway Tier:** **Amazon API Gateway** usage plans (per-API-key token bucket) for coarse public throttling.
  3. **Fine-Grained Tenant Bucket:** **Amazon ElastiCache for Valkey (Cluster Mode Enabled)** in private subnets + **Spring Boot/Envoy RateLimit (`rls`)** calling `EVALSHA` over TLS with IAM/Auth token.

---

## 2. LSM-Tree Key-Value Store (WAL, Memtable, SSTables & Compaction)

### 2.1 High-Level Design (HLD)
Random disk writes kill B+Tree page throughput under heavy ingest. An **LSM-Tree (Log-Structured Merge-Tree)** converts every write into fast **sequential appends**: first to an on-disk **Write-Ahead Log (WAL)** for crash durability, then into an in-memory sorted **Memtable** (`SkipList` / `TreeMap`), flushing immutable Memtables sequentially to sorted disk **SSTables** with **Bloom Filters** and **Sparse Indexes**, and merging them asynchronously via **Compaction**.

```mermaid
flowchart LR
    Write["PUT(k, v) / DEL(k)"] -->|"1. Sequential Append + fsync"| WAL["On-Disk WAL (.log)"]
    WAL -->|"2. Insert Sorted"| Mem["Active Memtable (SkipList RAM)"]
    Mem -->|"Exceeds 64MB -> Freeze"| Imm["Immutable Memtable"]
    Imm -->|"Background Flush"| L0["L0 SSTable + Sparse Index + Bloom Filter"]
    L0 -->|"Leveled Compaction\n(Drop Tombstones + Overwrites)"| L1["L1 / L2 Sorted Non-Overlapping SSTables"]
    Read["GET(k)"] -->|"Check Mem -> Imm -> L0 (Bloom) -> L1+"| ReadOut["Latest Value / Null"]
```

### 2.2 Back-of-the-Envelope Math (Base = 1M Writes/Day & 1M Keys)
* **Assumptions:**
  * `1,000,000` key-value pairs stored; avg key `32B`, value `1 KB` → raw dataset = `1.03 GB`.
  * Write rate: `1,000,000` writes/day (`~12 avg`, burst `10,000 writes/sec` during batch ingest).
  * **Memtable Size:** `64 MB` → holds `~62,000` entries before flushing cleanly as one sequential `64 MB` SSTable.
  * **Bloom Filter RAM:** `10 bits/key` (~1% false positive rate) → `1M × 10 bits = 1.25 MB` RAM!
  * **Sparse Index RAM:** 1 entry every `4 KB` data block (`250,000` blocks × `40B`) = `10 MB` RAM.
  * **Write Amplification (Leveled Compaction):** `~10×` across levels; total disk with 10% overhead + WAL ≈ `1.3 GB`.

### 2.3 Low-Level Design (LLD): Crash-Safe File Format & Read Path
1. **WAL Record Format:** `[CRC32 (4B) | KeyLen (4B) | ValLen (4B, -1=Tombstone) | KeyBytes | ValBytes]` → on startup crash recovery, replay WAL sequentially, stopping cleanly at any partial/corrupt CRC tail!
2. **SSTable + Sparse Index + Bloom Filter:** Sorted `[k, offset]` entries in blocks; footer stores `[indexOffset (8B) | bloomOffset (8B) | magicNumber]`.
3. **Tombstone Deletes:** `DELETE(k)` appends a special **Tombstone** marker (`ValLen = -1`); reads stop immediately on the newest Tombstone instead of scanning older SSTables; compaction purges Tombstones only at the deepest level (`Ln`).

### 2.4 Decisions, Trade-Offs & Edge Cases
* **Size-Tiered vs Leveled Compaction:** Size-Tiered (Cassandra write-heavy) has lower write amplification but 2× disk space spikes; **Leveled Compaction (RocksDB)** keeps L1+ non-overlapping per level, bounding space amplification (~1.1×) and speeding up point reads!
* **Edge Cases:**
  1. **Crash Mid-Write / Partial Record:** `CRC32` checksum per WAL frame detects torn writes on restart and truncates the corrupt partial tail cleanly without losing committed prior keys.
  2. **Crash During Memtable Flush:** Do NOT delete old WAL until the new L0 SSTable is fully written, `fsync()`'d, and atomically renamed into the `MANIFEST`!
  3. **Read Amplification on Missing Keys:** Without Bloom Filters, `GET("missing")` reads every L0 SSTable on disk; Bloom Filters reject 99% of negative SSTable checks in `~20ns` in RAM.

### 2.5 Granular Implementation Steps
* **Open-Source Stack:**
  1. Build in **Java 21 (`ConcurrentSkipListMap` Memtable + `FileChannel.force(true)` WAL + `CRC32` + `BitSet` Bloom Filter)** or embed **RocksDB (`rocksdbjni`)** directly for production C++ engine performance.
  2. Crash-test by spawning a writer thread at 5k ops/sec, sending `SIGKILL` (`kill -9`) mid-flight, restarting, and asserting 100% of ACKed keys recover cleanly from WAL!
* **AWS Stack:**
  1. Deploy stateful storage nodes on **EKS StatefulSets** backed by **AWS EBS `gp3` (provisioned 3,000+ IOPS / NVMe instance store `i3en`)** with WAL & SSTables on dedicated EBS volumes.
  2. Stream incremental SSTable snapshots asynchronously to **Amazon S3** for cross-AZ disaster recovery (or use **Amazon DynamoDB** when managed LSM-backed KV at infinite scale is preferred over self-hosting).

---

## 3. Raft Consensus Engine (Leader Election & Log Replication)

### 3.1 High-Level Design (HLD)
Raft guarantees **strong linearizable consistency** across a replicated state machine (e.g., distributed lock service or metadata store like etcd/Consul) by decomposing consensus into **Leader Election**, **Log Replication**, and **Safety**. A cluster of $2f+1$ nodes (typically 3 or 5) tolerates $f$ crashes while keeping every committed entry durable on a strict **quorum ($N/2 + 1$)**.

```mermaid
stateDiagram-v2
    [*] --> Follower
    Follower --> Candidate: "Election Timeout (150-300ms randomized)"
    Candidate --> Candidate: "Split Vote -> New Term + Reset Timeout"
    Candidate --> Leader: "Receives Majority RequestVote (N/2 + 1)"
    Leader --> Follower: "Sees Higher Term in RPC Response"
    Candidate --> Follower: "Discovers Valid Leader / Higher Term"
```

### 3.2 Back-of-the-Envelope Math (Base = 1M Consensus Commands/Day on 5-Node Cluster)
* **Assumptions:** `5`-node Raft cluster ($f=2$ fault tolerance, quorum = `3`).
  * `1,000,000` state transitions/day (`~12 avg`, burst `2,000 writes/sec`).
  * Avg log entry = `256B` → `256 MB/day` log growth before log compaction snapshots.
  * **Heartbeat Bandwidth:** Leader sends `AppendEntries` every `50 ms` (`20/sec`) to 4 peers = `80 RPC/s` (negligible < 50 KB/s).
  * **Disk IOPS:** Leader + followers `fsync()` batched log entries (`group commit` 50 entries/batch) = `~40 fsync/s` at 2k writes/sec → easily handled by NVMe/EBS `gp3` (`< 1ms` fsync).

### 3.3 Low-Level Design (LLD): Persistent State & Quorum Safety
* **Must Persist to Disk BEFORE Replying to Any RPC:** `currentTerm`, `votedFor`, `log[]` (`{term, index, command}`).
* **Leader Election Rules:** Candidate increments `currentTerm`, votes for self, sends `RequestVote(term, candidateId, lastLogIndex, lastLogTerm)`. Voters grant vote ONLY if candidate's log is **at least as up-to-date** (`lastLogTerm > mine`, or equal term & `lastLogIndex >= mine`).
* **Log Replication & Commit Rule:** Leader sends `AppendEntries(prevLogIndex, prevLogTerm, entries[], leaderCommit)`. Follower rejects if `prevLog` mismatches (`Log Matching Property`), causing leader to decrement `nextIndex[peer]` and overwrite conflicting uncommitted tails. Leader advances `commitIndex` only once an entry from **its own current term** is replicated on a majority!

### 3.4 Decisions, Trade-Offs & Edge Cases
* **Why 3 or 5 Nodes (Odd) Instead of 4?** 4 nodes require majority `3` (tolerating only `1` failure—same as 3 nodes, while paying 4× write replication cost).
* **Edge Cases:**
  1. **Split Brain / Network Partition:** Partitioned minority (`2` of `5`) cannot elect a leader or commit writes; partitioned old leader fails to renew lease / gets stepped down when higher-term RPC arrives.
  2. **Stale Reads From Deposed Leader:** Never serve `GET` purely from local leader memory! Use **ReadIndex** (heartbeat quorum check before replying) or **Leader Leases** with bounded clock skew so a partitioned old leader cannot return stale state!
  3. **Figure 8 Commit Bug:** A new leader must NEVER mark entries from *previous* terms committed purely by counting replicas—only commit prior entries indirectly when an entry from `currentTerm` reaches majority!
  4. **Unbounded Log Growth:** Trigger **InstallSnapshot** compaction once log reaches e.g. `100 MB`.

### 3.5 Granular Implementation Steps
* **Open-Source Stack:**
  1. Implement in Go/Java using gRPC or raw TCP JSON-RPC with persisted JSON/WAL state + randomized `150–300ms` election timers and `50ms` heartbeats; test by dropping network links (`iptables`/in-memory channel partition) and killing leader mid-replication.
  2. Production libraries: **Apache Ratis (Java)**, **HashiCorp Raft (Go)**, or **etcd**.
* **AWS Stack:**
  1. Spread **3 or 5 nodes across 3 Availability Zones** (`us-east-1a, 1b, 1c`) on EKS with anti-affinity rules and dedicated `gp3` EBS volumes (`fsync` optimized).
  2. For managed consensus locks/metadata without running Raft yourself, use **AWS DynamoDB Conditional Writes (`attribute_not_exists`)** or **Amazon EKS's managed etcd**.

---

## 4. Transactional Outbox (PostgreSQL → Kafka Zero-Loss CDC)

### 4.1 High-Level Design (HLD)
Calling `db.save(order)` AND `kafka.send(event)` directly in one method creates the **Dual-Write Bug**: if Postgres commits and the pod crashes before `kafka.send()`, the event is lost forever; if Kafka succeeds and Postgres rolls back, downstream consumers act on a phantom payment. The **Transactional Outbox** writes both the business entity AND an `outbox_events` row inside **one single PostgreSQL ACID transaction**, then a relay (**Debezium CDC** reading the Postgres WAL) publishes reliably to Kafka, where **idempotent consumers** deduplicate at-least-once deliveries.

```mermaid
flowchart LR
    Svc["Order / Payment Service"] -->|"Single ACID TX:\nINSERT orders + INSERT outbox_events"| PG[("PostgreSQL Primary\n+ Write-Ahead Log (WAL)")]
    PG -->|"Logical Replication Slot\n(Zero Polling Overhead)"| Deb["Kafka Connect + Debezium CDC"]
    Deb -->|"Publish (Key=aggregate_id)"| Kafka["Kafka Topic (acks=all, min.isr=2)"]
    Kafka --> Cons["Idempotent Consumer\n(INSERT processed_events PK ON CONFLICT DO NOTHING)"]
```

### 4.2 Back-of-the-Envelope Math (Base = 1M Business Events/Day)
* **Assumptions:** `1,000,000` orders/payments per day (`~12/sec` avg, **Peak = `500/sec`**).
  * Outbox row size = `~600B` (`UUID id`, `aggregate_id`, `event_type`, `JSONB payload`, `created_at`).
  * **Daily WAL / Outbox Volume:** `1M × 600B = 600 MB/day` (`~18 GB/month` if retained 30 days, or `~0 MB` steady-state if CDC deletes/partitions daily).
  * **Kafka Throughput:** `500 events/s × 600B = 300 KB/s` peak — easily handled by `6–12` partitions (`partition_key = aggregate_id` preserves per-account/per-order strict ordering!).

### 4.3 Low-Level Design (LLD): Schema & Consumer Deduplication
```sql
CREATE TABLE outbox_events (
    id             UUID PRIMARY KEY,
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id   VARCHAR(64) NOT NULL,
    event_type     VARCHAR(64) NOT NULL,
    payload        JSONB       NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- Consumer Deduplication Table (Same DB as Consumer Business State!)
CREATE TABLE processed_events (
    event_id     UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
```
**Debezium EventRouter SMT** extracts `aggregate_id` as the Kafka record key and `event_type` as header/topic name, guaranteeing **0% polling load** on Postgres (unless using a lightweight `SKIP LOCKED` poller when Debezium isn't deployed).

### 4.4 Decisions, Trade-Offs & Edge Cases
* **Debezium WAL CDC vs Polling Outbox:** Polling (`SELECT ... LIMIT 100`) adds DB query churn and 100–500ms latency; **Debezium CDC** tails the Postgres WAL stream in ~5–20ms with zero table scan load. Trade-off: requires running Kafka Connect + managing Postgres replication slots.
* **Edge Cases:**
  1. **Replication Slot Disk Bloat:** If Debezium crashes for days, an inactive Postgres replication slot prevents WAL cleanup and fills the DB disk! Set **`max_slot_wal_keep_size`** in Postgres + monitor slot lag alerts!
  2. **Outbox Table Unbounded Growth:** Either partition `outbox_events` daily (`DROP TABLE` old partitions) OR have the service delete/ignore after Debezium captures (Debezium reads from WAL—even immediate `DELETE` inside a follow-up cleanup or daily partition drop works cleanly!).
  3. **At-Least-Once Duplicate Delivery:** If Debezium crashes after publishing to Kafka before committing its offset, it replays the event on restart → consumers MUST execute `INSERT INTO processed_events(event_id) ON CONFLICT DO NOTHING` inside their local transaction!

### 4.5 Granular Implementation Steps
* **Open-Source Stack:**
  1. Postgres `wal_level=logical` + `outbox_events` Flyway migration.
  2. Spring Boot `@Transactional`: persist `Order` + `OutboxEvent` via JPA/JDBC in the same TX.
  3. Run **Debezium PostgreSQL Connector** on **Kafka Connect** with `io.debezium.transforms.outbox.EventRouter` SMT targeting Kafka (`acks=all`, `enable.idempotence=true`).
  4. Crash-test: kill Kafka Connect mid-stream, insert 1,000 orders, restart Connect, and assert 1,000/1,000 deduplicated events arrive downstream!
* **AWS Stack:**
  1. **Amazon RDS / Aurora PostgreSQL** (`rds.logical_replication=1` parameter group).
  2. **Amazon MSK (Managed Streaming for Apache Kafka)** + **Amazon MSK Connect** running the Debezium Postgres connector (or **AWS DMS** CDC → Kinesis/MSK).
  3. IAM authentication (`aws-msk-iam-auth`) across private VPC subnets.

---

## 5. PostgreSQL `SKIP LOCKED` Job Queue (Retries, Backoff & DLQ)

### 5.1 High-Level Design (HLD)
Not every async background job needs Kafka's operational overhead! When volume is moderate (`< 5,000 jobs/sec`), you already run PostgreSQL, and you want **transactional job creation + delayed retries + dead-letter inspection** with zero extra infrastructure, PostgreSQL **`SELECT ... FOR UPDATE SKIP LOCKED`** turns a relational table into a rock-solid, lock-contention-free distributed work queue.

```mermaid
flowchart LR
    API["App Service"] -->|"TX: Business Write + INSERT jobs(PENDING, run_at)"| PG[("PostgreSQL jobs Table\nPartial Index (status, run_at)")]
    W1["Worker Pod 1"] -->|"UPDATE ... WHERE id IN (SELECT FOR UPDATE SKIP LOCKED LIMIT 10)"| PG
    W2["Worker Pod 2"] -->|"Skips Locked Rows Zero Wait!"| PG
    W1 -->|"Success"| Done["status = COMPLETED"]
    W1 -->|"Transient Fail < max_attempts"| Retry["attempts++\nrun_at = now() + 2^attempts * 5s + jitter"]
    W1 -->|"Exhausted"| DLQ["status = DEAD_LETTER + Alert"]
```

### 5.2 Back-of-the-Envelope Math (Base = 1M Jobs/Day)
* **Assumptions:** `1,000,000` background jobs/day (`~12 jobs/sec` avg, **Peak = `200 jobs/sec`**).
  * Row size = `~500B` → active daily table = `~500 MB`.
  * **Worker Polling Load:** 10 worker pods polling every `500 ms` (or woken immediately via Postgres `LISTEN/NOTIFY`!) grabbing batches of `10` jobs = only `20 queries/sec` total (takes `< 1 ms` per index scan on partial index!).
  * **Concurrency Ceiling:** Well-indexed `SKIP LOCKED` comfortably sustains **2,000–5,000 jobs/sec** before MVCC tuple churn and autovacuum overhead signal it's time to move to Kafka/SQS.

### 5.3 Low-Level Design (LLD): Atomic Claim Query & Dead-Worker Recovery
```sql
CREATE TABLE job_queue (
    id           BIGSERIAL PRIMARY KEY,
    job_type     VARCHAR(64) NOT NULL,
    payload      JSONB       NOT NULL,
    status       VARCHAR(16) NOT NULL DEFAULT 'PENDING', -- PENDING, RUNNING, COMPLETED, DEAD_LETTER
    attempts     INT         NOT NULL DEFAULT 0,
    max_attempts INT         NOT NULL DEFAULT 5,
    run_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    locked_until TIMESTAMPTZ,
    last_error   TEXT
);
-- Partial Index keeps index tiny (ignores COMPLETED rows!)
CREATE INDEX idx_job_queue_claim ON job_queue (run_at, id) WHERE status = 'PENDING';
```

**Atomic Claim Statement (Single Round-Trip):**
```sql
WITH next_jobs AS (
    SELECT id FROM job_queue
    WHERE status = 'PENDING' AND run_at <= now()
    ORDER BY run_at, id
    LIMIT 10
    FOR UPDATE SKIP LOCKED
)
UPDATE job_queue j
SET status = 'RUNNING', locked_until = now() + interval '5 minutes'
FROM next_jobs
WHERE j.id = next_jobs.id
RETURNING j.*;
```

### 5.4 Decisions, Trade-Offs & Edge Cases
* **When to Pick `SKIP LOCKED` vs Kafka / SQS:** Pick `SKIP LOCKED` up to ~2k–5k jobs/sec when you need ACID job enqueueing with DB state, ad-hoc SQL DLQ inspection, and zero new infra. Move to **SQS/Kafka** at >5k/sec, fan-out to many independent consumer teams, or log replay needs.
* **Edge Cases:**
  1. **Worker Crash Mid-Job (`RUNNING` Forever):** A background sweeper runs every 30s resetting rows where `status = 'RUNNING' AND locked_until < now()` back to `PENDING` (incrementing `attempts`, or moving to `DEAD_LETTER` if exhausted).
  2. **Table Bloat & Autovacuum:** Frequent `UPDATE`s create dead MVCC tuples. Use an aggressive **partial index** (`WHERE status = 'PENDING'`), tune table `autovacuum_vacuum_scale_factor = 0.02`, and purge/partition `COMPLETED` rows nightly!
  3. **Empty Queue Polling Waste:** Pair `LISTEN/NOTIFY` after `INSERT` to wake idle workers immediately instead of tight 50ms DB polling!

### 5.5 Granular Implementation Steps
* **Open-Source Stack:**
  1. **PostgreSQL 16+** with partial index + **JobRunr** / **Spring `JdbcTemplate`**.
  2. Implement `ScheduledExecutorService` worker loops executing the CTE `FOR UPDATE SKIP LOCKED` claim, external work **outside** the DB transaction, then a quick TX marking `COMPLETED` or `PENDING` with `Math.pow(2, attempts) * 5s + ThreadLocalRandom` jitter, plus a 30s stale-lease reaper.
* **AWS Stack:**
  1. **Amazon RDS / Aurora PostgreSQL** for relational jobs, OR replace the queue cleanly with **Amazon SQS Standard/FIFO** (built-in `VisibilityTimeout` lease, `ApproximateReceiveCount` backoff, and native **SQS Dead-Letter Queue** + CloudWatch Alarms) triggered by **ECS Fargate / AWS Lambda**.

---

## 6. Zero-Downtime 100M-Row Schema Migration (Expand / Contract)

### 6.1 High-Level Design (HLD)
Running `ALTER TABLE orders RENAME COLUMN user_ref TO customer_id` or `ADD COLUMN ... NOT NULL DEFAULT ...` on older engines acquires an **`ACCESS EXCLUSIVE` lock**, stalling every `SELECT`/`INSERT`/`UPDATE` behind it until queries time out (`504 Gateway Timeout`). The **Expand-and-Contract Pattern** decouples schema evolution from app cutover across **4 zero-lock phases** so old and new pods run side-by-side safely.

```mermaid
flowchart LR
    P1["Phase 1: EXPAND\nAdd nullable customer_id + Trigger Sync"] --> P2["Phase 2: DUAL-WRITE + THROTTLED BACKFILL\nApp writes both cols; batch backfill 10k/TX"]
    P2 --> P3["Phase 3: VERIFY & SWITCH READS\nIndex CONCURRENTLY + NOT VALID Constraint -> VALIDATE"]
    P3 --> P4["Phase 4: CONTRACT\nRemove old col reads -> Drop Trigger -> Drop user_ref"]
```

### 6.2 Back-of-the-Envelope Math (Base = 100M Rows Under 1M+ Daily Traffic)
* **Assumptions:** `100,000,000` rows (~`200B`/row = `20 GB` table + `12 GB` indexes); live traffic = `1,000,000` writes/day (`~12/s` avg, `500/s` peak).
* **Backfill Sizing:** If we `UPDATE` all 100M rows in 1 transaction, it locks the table for **30+ minutes**, bloats dead tuples by `20 GB`, and overwhelms replica lag (`WAL` spike).
  * Instead, chunk by `WHERE id BETWEEN ? AND ? AND customer_id IS NULL` in batches of **`10,000 rows`** with a **`100 ms` sleep + replica-lag check (`< 1s`)**.
  * `10,000` batches total: each batch takes `~40 ms` + `100 ms` pause = `140 ms/batch` → `10,000 × 0.14s ≈ 23 minutes` total with **zero query stalls** and smooth `AUTOVACUUM` reclamation!

### 6.3 Low-Level Design (LLD): Lock-Free Postgres SQL Steps
```sql
-- PHASE 1: EXPAND (instant metadata-only change; set lock_timeout!)
SET lock_timeout = '2s';
ALTER TABLE orders ADD COLUMN customer_id VARCHAR(64);

-- Sync trigger keeps old-pod writes consistent while rolling deploy happens
CREATE OR REPLACE FUNCTION sync_orders_customer_id() RETURNS TRIGGER AS $$
BEGIN
    IF NEW.customer_id IS NULL AND NEW.user_ref IS NOT NULL THEN
        NEW.customer_id := NEW.user_ref;
    ELSIF NEW.user_ref IS NULL AND NEW.customer_id IS NOT NULL THEN
        NEW.user_ref := NEW.customer_id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_orders_sync BEFORE INSERT OR UPDATE ON orders
FOR EACH ROW EXECUTE FUNCTION sync_orders_customer_id();

-- PHASE 3: Non-blocking Index + Two-Step NOT NULL (Avoids Full Table Scan Under Exclusive Lock!)
CREATE INDEX CONCURRENTLY idx_orders_customer_id ON orders (customer_id);
ALTER TABLE orders ADD CONSTRAINT chk_cust_not_null CHECK (customer_id IS NOT NULL) NOT VALID;
ALTER TABLE orders VALIDATE CONSTRAINT chk_cust_not_null; -- Takes ShareUpdateExclusiveLock (reads/writes proceed!)
```

### 6.4 Decisions, Trade-Offs & Edge Cases
* **Why `NOT VALID` + `VALIDATE CONSTRAINT`?** Adding `NOT NULL` directly scans 100M rows while holding an `ACCESS EXCLUSIVE` lock! Adding a `CHECK ... NOT VALID` takes milliseconds, and `VALIDATE CONSTRAINT` scans rows under a weaker `SHARE UPDATE EXCLUSIVE` lock allowing concurrent reads/writes! (In Postgres 12+, `SET NOT NULL` can then leverage that validated check constraint instantly!)
* **Edge Cases:**
  1. **`lock_timeout` Guard:** Even a metadata-only `ALTER TABLE` queues behind a long-running analytical `SELECT`, blocking *subsequent* `SELECT`s! Always wrap DDL with `SET lock_timeout = '2s'` and retry with exponential backoff.
  2. **`CREATE INDEX CONCURRENTLY` Failure:** If it fails mid-run, it leaves an `INVALID` index that slows writes without serving reads—check `pg_index.indisvalid` and `DROP INDEX CONCURRENTLY` before retrying.
  3. **MySQL Equivalent:** Use **`gh-ost`** or **`pt-online-schema-change`** (shadow table + binlog tailing + atomic rename).

### 6.5 Granular Implementation Steps
* **Open-Source Stack:** **Flyway / Liquibase** (separate migrations per phase V1..V4) + throttled Go/Java backfill worker checking `pg_stat_replication` replay lag + **pgroll** (for automated expand/contract Postgres views).
* **AWS Stack:** **Amazon RDS / Aurora PostgreSQL** with Blue/Green Deployments (if doing major version/schema overhauls) or **Aurora Fast Cloning** to dry-run the 100M-row migration timing on a production-sized clone in minutes before touching prod!

---

## 7. Distributed Tracing with OpenTelemetry (Spotting N+1 Across 3 Services)

### 7.1 High-Level Design (HLD)
When `POST /checkout` takes `2.4s` across **API Gateway → Order Service → Inventory Service → PostgreSQL**, `console.log` cannot prove *which* hop or *which* SQL loop stalled. **OpenTelemetry (OTel)** injects a W3C **`traceparent`** header across HTTP/Kafka boundaries, automatically recording nested parent-child **Spans** (`OrderController` → `InventoryClient` → `Hibernate SQL`) so a single **Waterfall Trace** exposes a planted **N+1 query** instantly.

```mermaid
sequenceDiagram
    participant GW as Service A: Gateway
    participant Ord as Service B: Order Svc
    participant Inv as Service C: Inventory Svc
    participant DB as PostgreSQL
    GW->>Ord: HTTP + traceparent (00-traceId-spanA-01)
    Ord->>DB: Span 1: SELECT * FROM orders WHERE user_id=?
    loop Planted N+1 Bug (50 Repeated Child Spans!)
        Ord->>Inv: GET /items/{id} OR SELECT * FROM order_items WHERE order_id=?
    end
    Note over Ord,DB: Waterfall shows 50 sequential 18ms spans = 900ms wasted!
```

### 7.2 Back-of-the-Envelope Math (Base = 1M Requests/Day Across 3 Services)
* **Assumptions:** `1,000,000` user requests/day (`~12/s` avg, `500/s` peak); **8 spans/trace** (GW + Order + Inv + 5 DB spans).
  * `8M` spans/day; avg compressed OTLP span = `400B` → `3.2 GB/day` raw trace telemetry.
  * **Cost Control (Tail-Based Sampling):** Keep **100% of errors & slow traces (`> 500 ms`)**, sample **5%** of healthy fast traces → storage drops by **~92%** (`~250 MB/day` = `~7.5 GB/month`) while keeping every single N+1 anomaly!

### 7.3 Low-Level Design (LLD): Propagation, SQL Instrumentation & N+1 Signature
* **W3C Header:** `traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01`.
* **Spotting the Planted N+1 in Trace Waterfall:**
  1. Parent span `GET /orders` = `950 ms`.
  2. Child spans show **1 parent query (`SELECT * FROM orders` = `3 ms`)** followed by **a staircase of 50 identical sequential child spans (`SELECT * FROM order_items WHERE order_id = ?` or 50 HTTP calls to Service C, `18 ms` each)**!
  3. **Fix:** Replace lazy loop with Hibernate `@EntityGraph` / `JOIN FETCH` (or batch `IN (:ids)` / single Service C `POST /items/batch` call) → 50 child spans collapse into **1 span (`6 ms`)**!

### 7.4 Decisions, Trade-Offs & Edge Cases
* **Head Sampling vs Tail Sampling:** Head sampling (at Gateway) drops 95% of errors blindly before knowing a downstream N+1 failed! **Tail-based sampling** in the **OTel Collector** buffers traces for 15–30s in RAM and keeps 100% of slow/error traces. Trade-off: requires `loadbalancingexporter` keyed by `traceID` so all spans of one trace land on the same Collector!
* **Edge Cases:**
  1. **Broken Trace Across `CompletableFuture` / Kafka:** Executor threads lose `ThreadLocal` OTel context unless wrapped with `Context.taskWrapping(executor)` or Micrometer `ContextSnapshot`, and Kafka producers inject `traceparent` into `ProducerRecord.headers()`.
  2. **PII Leak in `db.statement`:** Enable parameterized span attributes (`SELECT ... WHERE id = ?`)—never log raw SQL literal values containing card/user PII!

### 7.5 Granular Implementation Steps
* **Open-Source Stack:**
  1. Attach **`opentelemetry-javaagent.jar`** (or Spring Boot `micrometer-tracing-bridge-otel` + `opentelemetry-exporter-otlp`) across 3 services + `datasource-micrometer` for SQL spans.
  2. Route via **OTel Collector** (`batch`, `tail_sampling`, `memory_limiter` processors) → **Grafana Tempo** (or **Jaeger**) + **Grafana** trace-to-logs (`trace_id` correlation).
  3. Inspect trace waterfall → confirm staircase N+1 spans → deploy `JOIN FETCH` / batch endpoint → verify span count drops from `51` to `2`!
* **AWS Stack:** **AWS Distro for OpenTelemetry (ADOT)** Collector sidecar/DaemonSet on EKS → **AWS X-Ray** (or **Amazon Managed Service for Prometheus + Managed Grafana + X-Ray**), propagating `traceparent` across **ALB / API Gateway / SQS / MSK**.

---

## 8. Load Testing & Capacity Plan (`k6` Knee Discovery + Flamegraph Fix @ 3K RPS)

### 8.1 High-Level Design (HLD)
Saying "this service handles 3k RPS" without proof is guessing. We run a **staged `k6` stress ramp** (`500 → 1k → 2k → 3k → 5k RPS`) while capturing **Prometheus RED metrics** and **Async-Profiler / JFR CPU + Lock Flamegraphs** to locate the exact **latency knee**, prove the bottleneck (e.g., `synchronized` lock / HikariCP exhaustion / regex CPU spin), fix it, and re-verify under `3,000 RPS` with `< 50 ms` P99!

```mermaid
flowchart LR
    K6["k6 Load Generators\n(Ramping Arrival Rate 500 -> 5k RPS)"] --> App["Spring Boot / Node SUT"]
    App -->|"RED Metrics"| Prom["Prometheus + Grafana\n(Plot RPS vs P99 Knee)"]
    App -->|"60s Live Capture at Knee"| Prof["Async-Profiler / JFR Flamegraph\n(Wide Plateau = CPU/Lock Bottleneck)"]
    Prof --> Fix["Targeted Fix -> Re-Test 3k RPS Soak"]
```

### 8.2 Back-of-the-Envelope Math (Base = 3,000 RPS Target / ~260M Req/Day Peak)
* **Little's Law ($L = \lambda \times W$):**
  * Target arrival rate $\lambda = 3{,}000\text{ req/s}$.
  * If avg service latency $W = 20\text{ ms}$ (`0.02 s`): average concurrent active requests $L = 3{,}000 \times 0.02 = 60$ across the fleet (e.g., `6 pods × 10 concurrent`!).
  * **Where the Knee Happens:** If a DB lock stalls $W$ to `500 ms`, concurrency jumps to $3{,}000 \times 0.5 = 1{,}500$ queued requests → saturates `200`-thread Tomcat pools & `10`-conn HikariCP pools instantly → **P99 skyrockets exponentially!**
* **Sizing 3,000 RPS Fleet:** With `6` pods (`4 vCPU / 4 GB RAM` each, `500 RPS/pod`), `10` HikariCP conns/pod (`60` total via RDS Proxy), CPU runs at `~55%` headroom (`30–40%` safety margin for 1 AZ failure!).

### 8.3 Low-Level Design (LLD): `k6` Open-Model Stress Script & Flamegraph Reading
Use `k6` **`ramping-arrival-rate`** (Open Model — keeps firing at `3,000 RPS` even if the server slows down, exposing **Coordinated Omission** hidden by closed-loop VUs!).

```javascript
import http from 'k6/http';
import { check } from 'k6';

export const options = {
  scenarios: {
    find_knee: {
      executor: 'ramping-arrival-rate',
      startRate: 500, timeUnit: '1s', preAllocatedVUs: 500, maxVUs: 3000,
      stages: [
        { target: 1000, duration: '2m' },
        { target: 2000, duration: '2m' },
        { target: 3000, duration: '3m' },
        { target: 4500, duration: '2m' }, // Deliberately push past knee
      ],
    },
  },
  thresholds: { http_req_duration: ['p(99)<100'], http_req_failed: ['rate<0.005'] },
};

export default function () {
  const res = http.get('http://api:8080/v1/accounts/balance?id=101');
  check(res, { 'status 200': (r) => r.status === 200 });
}
```
**Reading the Flamegraph:** X-axis = % of samples (NOT time!). A **wide flat plateau** on `Pattern.compile()` (compile regex once as `static final`!), `ObjectMapper` instantiation (reuse singleton!), or `java.util.concurrent.locks` pinpoints the exact bottleneck!

### 8.4 Decisions, Trade-Offs & Edge Cases
* **Open-Model (`arrival-rate`) vs Closed-Model (`VUs`):** Closed-model VUs wait for slow responses before sending the next request, hiding queuing collapse; open-model simulates real external users who keep clicking!
* **Edge Cases:**
  1. **Load Generator Bottleneck:** A single `k6` pod hitting ephemeral port exhaustion (`TIME_WAIT`) fakes server errors—distribute `k6` workers or enable TCP socket reuse.
  2. **Cold JIT / Cold Cache Skew:** Always run a `2-minute` warmup stage before measuring P99 so C2 JIT compilation & HikariCP pools settle.

### 8.5 Granular Implementation Steps
* **Open-Source Stack:** **Grafana k6** + **Async-Profiler (`./asprof -d 30 -e cpu,lock -f flame.html <PID>`)** + **Prometheus + Grafana**; run ramp → capture flamegraph at knee (say `1,800 RPS`) → eliminate lock/regex/unindexed scan → re-run `3,000 RPS` 30-min soak test proving P99 `< 50 ms`.
* **AWS Stack:** **Distributed Load Testing on AWS (ECS Fargate `k6`/JMeter tasks across AZs)** targeting **ALB → EKS (Karpenter + HPA)** with **Amazon Managed Prometheus + CodeGuru Profiler / CloudWatch Container Insights**.

---

## 9. Multi-Tenant Auth (OAuth2 + Refresh Rotation Reuse Detection + Postgres RLS)

### 9.1 High-Level Design (HLD)
In multi-tenant SaaS, security fails in two places: (1) **stolen long-lived refresh tokens** in browsers, and (2) **forgotten `WHERE tenant_id = ?`** clauses in an engineer's SQL query leaking Tenant A's data to Tenant B. We solve both via **BFF OAuth2 + PKCE + Refresh Token Rotation with Reuse Detection**, backed by **PostgreSQL Row-Level Security (RLS)** enforced at the database engine itself!

```mermaid
sequenceDiagram
    participant SPA as Browser SPA
    participant BFF as API Gateway / BFF
    participant Auth as Auth Server (Okta / Keycloak)
    participant DB as PostgreSQL (RLS Enabled)
    SPA->>BFF: Request + HttpOnly Cookie (Session)
    BFF->>Auth: Rotate Refresh Token RT_1 -> Returns AT_2 + RT_2 (Marks RT_1 USED)
    Note over Auth: Attacker Replays Stolen RT_1!
    Auth->>Auth: Reuse Detected! Revoke Entire Token Family Immediately
    BFF->>DB: SET LOCAL app.tenant_id = 'tenant_A' -> SELECT * FROM invoices
    DB-->>BFF: Engine Enforces RLS Policy (Zero Cross-Tenant Rows Possible!)
```

### 9.2 Back-of-the-Envelope Math (Base = 1M Users Across 10,000 Tenants)
* **Assumptions:** `1,000,000` users (`10k` tenants, avg `100` users/tenant); `2` logins/rotations per user/day = `2M` token operations/day (`~23/s` avg, `500/s` morning login spike).
* **Refresh Token Family Table:** `1M` active families × `250B` = `250 MB` (tiny; Redis/Postgres easily caches hot sessions!).
* **Access Token Lifetime:** `5–15 minutes` (stateless JWT verified locally at Gateway via cached JWKS in `< 0.1 ms`!).
* **RLS Overhead:** Indexing `(tenant_id, ...)` as the leading B-Tree key makes Postgres RLS filtering zero extra disk overhead (`Index Cond: tenant_id = ...`).

### 9.3 Low-Level Design (LLD): Refresh Reuse Detection + Postgres RLS
1. **Refresh Token Family State:** Table `refresh_tokens(id, family_id, user_id, tenant_id, token_hash, used_at, revoked_at)`.
   - On `POST /oauth/token (grant_type=refresh_token)`: hash incoming token → look up row.
   - If `used_at IS NOT NULL` (**REUSE DETECTED!**): immediately `UPDATE refresh_tokens SET revoked_at = now() WHERE family_id = :fid`, log security incident, and return `401 invalid_grant`!
   - Otherwise, atomically mark `used_at = now()` and mint new `RT_next` inside the same `family_id`.
2. **PostgreSQL Row-Level Security (Defense-in-Depth):**
```sql
ALTER TABLE invoices ENABLE ROW LEVEL SECURITY;
ALTER TABLE invoices FORCE ROW LEVEL SECURITY; -- Applies even to table owner role (use non-superuser app role!)

CREATE POLICY tenant_isolation_policy ON invoices
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
```
In Java/Spring `DataSource` / AOP interceptor around every transaction: execute `SET LOCAL app.tenant_id = '<jwt_tenant_claim>'` (`SET LOCAL` auto-clears at `COMMIT`/`ROLLBACK`, preventing HikariCP pool leaks across requests!).

### 9.4 Decisions, Trade-Offs & Edge Cases
* **Why `SET LOCAL` Instead of `SET`?** Pooled HikariCP connections are reused across tenants! Plain `SET` leaks Tenant A's ID onto Tenant B's next request if a thread crashes; **`SET LOCAL`** is transaction-scoped and resets automatically on commit/rollback!
* **Edge Cases:**
  1. **Concurrent Tab Refresh Race:** Two browser tabs firing refresh simultaneously with `RT_1` can falsely trigger reuse detection! Fix: allow a **5–10 second grace window** on `used_at` returning the already-minted `RT_2`, OR serialize refresh calls in the BFF via a per-session Redis mutex!
  2. **Superuser Bypass Trap:** Postgres `SUPERUSER` or table owner (without `FORCE ROW LEVEL SECURITY`) bypasses RLS silently! Always run app services as a **restricted non-superuser role**.

### 9.5 Granular Implementation Steps
* **Open-Source Stack:** **Keycloak** (or Spring Authorization Server) for OIDC + PKCE + Refresh Token Rotation + **BFF (`HttpOnly`, `Secure`, `SameSite=Lax` cookies)** + **PostgreSQL 16 RLS** verified by automated negative tests (`JWT(Tenant A)` requesting `Tenant B` UUID returns 0 rows even on raw `SELECT * FROM invoices`).
* **AWS Stack:** **Amazon Cognito** (or Okta via OIDC) + **API Gateway / Lambda Authorizer** (or **Amazon Verified Permissions / Cedar**) + **Amazon Aurora PostgreSQL** with `FORCE ROW LEVEL SECURITY` and **AWS Secrets Manager** for DB credentials.

---

## 10. Chaos Testing Harness (Toxiproxy Fault Injection + Timeouts/Retries/CB)

### 10.1 High-Level Design (HLD)
Timeouts, retries, and circuit breakers untested under real network faults are broken guesses (`0ms` default timeouts, infinite retries multiplying outages by `3×`, thread pool exhaustion). We inject deterministic TCP faults (**latency spikes, packet jitter, blackhole drops, bandwidth caps, TCP resets**) between services using **Shopify Toxiproxy**, proving our **Resilience4j** timeouts, exponential backoff + full jitter, bulkheads, and circuit breakers degrade gracefully without cascading failures.

```mermaid
flowchart LR
    SvcA["Order Service\n(Timeout + Retry w/ Jitter + Resilience4j CB)"] -->|"TCP :28080"| Toxi["Toxiproxy Chaos Proxy\n(Inject +3s Latency / Reset / Cut)"]
    Toxi -->|"TCP :8080"| SvcB["Payment / Fraud Service"]
    SvcA -->|"CB OPEN (> 50% Fail)"| Fallback["Fast Fail / Cached Fallback (< 5ms)"]
```

### 10.2 Back-of-the-Envelope Math (Base = 1M Requests/Day Under Downstream Outage)
* **Assumptions:** `1,000,000` req/day (`~12/s` avg, `500/s` peak); downstream SLA `50 ms`, now degrades to `5,000 ms` hang!
* **Without Timeouts & Circuit Breaker:** At `500 RPS × 5s` hang = `2,500` stuck threads (Little's Law) → exhausts `200`-thread Tomcat pool in **`0.4 seconds`** → entire platform goes 100% down!
* **With `300 ms` Timeout + CB (50% threshold over 20 calls) + Bulkhead (`maxConcurrentCalls=30`):**
  * At most `30` threads wait (`300 ms`), CB trips **OPEN in `< 100 ms`**, remaining `470 RPS` fail fast or serve fallback in **`< 2 ms`** → healthy endpoints stay **100% alive**!
* **Retry Storm Math:** Never retry unconditionally on non-idempotent POSTs or already-overloaded upstreams (`500 RPS × 3 retries = 1,500 RPS` death spiral!). Cap retries (`maxAttempts=2` on idempotent GETs only) with **Full Jitter** (`random(0, min(cap, base * 2^attempt))`) + global **Retry Budget** (`<= 10%` of normal RPS).

### 10.3 Low-Level Design (LLD): Fault Injection & Resilience Ordering
**Correct Resilience4j Decorator Ordering (Outer → Inner):**
`Retry ( -> CircuitBreaker ( -> RateLimiter / Bulkhead ( -> TimeLimiter ( -> Network Call ))))`
*(Why? If `TimeLimiter` is outside `Retry`, a slow attempt blows the whole retry budget; if `CircuitBreaker` is outside `Retry`, 3 retries count as 1 logical failure—putting `CB` inside `Retry` trips the breaker faster when downstream dies, OR put `CB` outside if you want retries to heal transient 1-off blips before tripping.)*

```yaml
resilience4j:
  timelimiter:
    instances:
      paymentApi: { timeoutDuration: 300ms, cancelRunningFuture: true }
  circuitbreaker:
    instances:
      paymentApi:
        slidingWindowType: COUNT_BASED
        slidingWindowSize: 20
        failureRateThreshold: 50
        waitDurationInOpenState: 10s
        permittedNumberOfCallsInHalfOpenState: 5
  retry:
    instances:
      paymentApi:
        maxAttempts: 2
        waitDuration: 100ms
        enableExponentialBackoff: true
        enableRandomizedWait: true # Jitter prevents synchronized retry thundering herd!
```

### 10.4 Decisions, Trade-Offs & Edge Cases
* **Connect Timeout vs Read/Socket Timeout:** Always set **both** (`connectTimeout=200ms`, `readTimeout=500ms`) at the HTTP client (`WebClient`/`HttpClient`) AND `HikariCP connectionTimeout=1000ms`! Relying solely on app `@TimeLimiter` leaks hung OS sockets underneath if `cancelRunningFuture` doesn't close the underlying socket.
* **Edge Cases:**
  1. **Retrying Non-Idempotent `POST /payments`:** Causes double charges! Either require an `Idempotency-Key` header OR only retry `CONNECT_TIMEOUT` (request never left socket) / `GET` reads.
  2. **Half-Open Probe Stampede:** Limit `permittedNumberOfCallsInHalfOpenState` (`3–5`) so recovering downstream servers aren't slammed with 500 RPS immediately.

### 10.5 Granular Implementation Steps
* **Open-Source Stack:**
  1. Run **Shopify Toxiproxy** container in `docker-compose` / **Testcontainers (`ToxiproxyContainer`)** sitting between Service A and Postgres/Service B.
  2. Write an automated JUnit 5 chaos suite injecting: `latency(3000ms, jitter=500ms)`, `reset_peer`, and `bandwidth(1KB/s)`.
  3. Assert: (a) Circuit Breaker flips `CLOSED -> OPEN`, (b) unrelated `/health` and `/catalog` endpoints stay `< 20 ms` P99 under full payment outage, and (c) removing toxic heals CB `OPEN -> HALF_OPEN -> CLOSED` automatically!
* **AWS Stack:** **AWS Fault Injection Service (FIS)** running automated GameDay experiments (EC2/EKS pod termination, AZ blackhole network ACLs, RDS failover, SSM CPU stress, API latency) gated by **CloudWatch Composite Alarms** that auto-halt chaos if customer-facing error budgets breach!

