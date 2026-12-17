# 06: Databases, DB Choices, Kafka, RabbitMQ & Messaging (Basic → Advanced)

> JD: *"Event-driven architectures (Kafka, RabbitMQ); CAP in distributed data stores; transaction management."* Resume: PostgreSQL, Redis, Kafka, RabbitMQ, Spark/Hadoop (HBase, Hive), DB partitioning, pessimistic locking.
> Existing deep dives: [java-interview/20_kafka_advanced_production_interview_mastery](../java-interview/20_kafka_advanced_production_interview_mastery), [system-design/07_messaging_streaming_and_event_driven_architectures.md](../system-design/07_messaging_streaming_and_event_driven_architectures.md).

| Section | Questions |
|---|---|
| Databases: basic | DB-B1–B7 |
| Databases: medium/advanced | DB-M1–M10 |
| DB choices per project | DB-C1 |
| Kafka | K-B1–B6, K-M1–M10, K-A1–A4 |
| RabbitMQ & broker choice | R-B1–B4, R-M1–M5 |

---

## Databases: Basic

### DB-B1. SQL vs NoSQL: how do you decide?
🎤 "Picking a database isn't about fashion—it's like picking tools for the exact job on the workbench. I start from **access patterns and consistency needs**. Relational databases like Postgres are my default for **systems of record**—such as bookings and scheduler state—where transactional integrity, complex queries, joins, and evolving query needs matter. I choose NoSQL by workload shape: key-value stores like Redis or DynamoDB for simple lookups at massive scale; document databases like MongoDB for flexible aggregates; wide-column stores like Cassandra or HBase for huge write-heavy, time-series-like data; OpenSearch for full-text and faceting; and Neo4j or Neptune for relationship traversal. In practice, many systems end up **polyglot**."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Need{"Access Pattern?"}
    Need -->|"Complex Joins + ACID Money"| SQL["PostgreSQL / Aurora"]
    Need -->|"Predictable Key-Value / Single-Digit ms Scale"| NoSQL["DynamoDB / Cassandra"]
    Need -->|"Global Multi-Region ACID"| NewSQL["CockroachDB / Spanner"]
```

### DB-B2. ACID vs BASE?
🎤 "Think of **ACID** like a bank teller balancing one vault behind a locked door, and **BASE** like a retail chain reconciling registers across cities overnight. ACID—atomicity, consistency, isolation, durability—powers classic RDBMS transactions with strict correctness. BASE—basically available, soft state, eventually consistent—lets distributed NoSQL systems choose availability over immediate consistency. In microservices, you don't pick one globally: we rely on **ACID within a service's database** and coordinate **BASE across services** using Sagas."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Need{"Access Pattern?"}
    Need -->|"Complex Joins + ACID Money"| SQL["PostgreSQL / Aurora"]
    Need -->|"Predictable Key-Value / Single-Digit ms Scale"| NoSQL["DynamoDB / Cassandra"]
    Need -->|"Global Multi-Region ACID"| NewSQL["CockroachDB / Spanner"]
```

### DB-B3. What index types do you use?
🎤 "**B-tree** is the default, for equality and range. **Composite** indexes, where order matters: equality columns first, then range. **Partial** indexes (`WHERE status='SCHEDULED'`), great for queue-like tables. **Covering** indexes with `INCLUDE`. **GIN** for JSONB, arrays and full-text. **BRIN** for huge append-only, time-ordered tables. **Hash** for equality-only. Every index slows writes, so index for real query patterns verified with EXPLAIN."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Input Stream / Array"] -->|"Choose Optimal Strategy"| Algo["Track Invariant / Window / Heap / Visited Set"]
    Algo -->|"Maintain Optimal Bounds"| Res["Target Answer in O(n) or O(n log n)"]
```

### DB-B4. Transaction isolation levels and anomalies?
🎤 "Isolation levels act like a dial between strict correctness and concurrency. **Read uncommitted** permits dirty reads, though Postgres treats it as **read committed**, its default, which blocks dirty reads while still allowing non-repeatable reads and phantoms. **Repeatable read** gives snapshot isolation in Postgres yet can still allow write skew. **Serializable** via SSI prevents every anomaly, at the cost of aborted transactions that require retries. Because global serialization slows contended paths, I usually stay on **read committed** and protect specific invariants explicitly with row locks, constraints, or optimistic versions."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Query["SELECT ... WHERE tenant_id=? AND status='OPEN'"] --> Opt["Postgres Query Planner"]
    Opt -->|"No Index"| Seq["Seq Scan (High Disk I/O)"]
    Opt -->|"Partial Covering Index"| Idx["Index Only Scan (Fast)"]
    MVCC["MVCC Tuples (xmin/xmax)"] -->|"Autovacuum Reclaims Dead Tuples"| Opt
```

### DB-B5. Normalization vs denormalization?
🎤 "Think of **normalization** as one master ledger and **denormalization** as a pre-assembled dashboard built for instant reading. I normalize the write model so updates never create contradictory copies or anomalies. Then I denormalize **read models**—like search projections or reporting tables—for query speed, trading storage and sync overhead by keeping duplicates updated through events or materialized views. That clean separation is **CQRS in practice**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctx["Problem Context & NFRs"] --> Pattern["Architecture Pattern (ADR Trade-Offs)"]
    Pattern --> Impl["Production Guardrails (Resilience, Security, OTel)"]
```


### DB-B6. What is connection pooling and how do you size the pool?
🎤 "Opening a new database connection for every request is like building a new highway lane for every single car. **Connection pooling** with HikariCP reuses warm connections—yet bigger pools actually hurt performance, because limited database cores choke on context switching and lock contention. A solid starting formula is `cores × 2 + effective spindles` per database, divided across all app instances. Twenty pods each holding fifty connections will overwhelm Postgres, so I put **PgBouncer or RDS Proxy** in front and watch **active and pending pool metrics** closely."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["40 EKS Pods (HikariCP Max=10)"] -->|"400 App Conns"| Proxy["AWS RDS Proxy / PgBouncer
(Transaction Multiplexing)"]
    Proxy -->|"40-80 Persistent DB Conns
(2*Cores + Spindles)"| RDS[("Aurora PostgreSQL Primary")]
    App -->|"Hold TX ONLY During SQL"| Note["Never Wrap HTTP Calls Inside @Transactional"]
```

### DB-B7. Optimistic vs pessimistic locking (concept)?
🎤 "Locking prevents two writers from colliding on the same record. **Optimistic locking** assumes conflicts are rare: it checks a version column at write time and retries on collision—ideal for low contention. **Pessimistic locking** locks the row up front with `SELECT … FOR UPDATE` so competitors wait. The trade-off is thread blocking, so I reserve pessimistic locking for **high-contention, must-not-conflict transitions**—such as our scheduler's job state changes—held as briefly as possible."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Opt["Optimistic Locking
(version column + Retry on Conflict)"] -->|"Low Contention / High Read"| Commit["Commit If version Unchanged"]
    Pess["Pessimistic Locking
(SELECT FOR UPDATE / SKIP LOCKED)"] -->|"High Contention / Seat or Inventory"| Serial["Serialize Row Access in DB"]
```

---

## Databases: Medium / Advanced

### DB-M1. How did you use pessimistic locking in the scheduler, and what would you change? ✅
🎤 (~1.5 min) "When two operators or pods pause, resume, stop, or delete the same job at once, one could resurrect a deleted job or double-trigger it. To serialize those **state-machine transitions**, our scheduler uses `SELECT … FOR UPDATE` on the job row, validates against the state machine, updates, and commits. Originally, that lock stayed held across trigger evaluation and validation, queuing up connections. Narrowing the lock to just the **atomic transition** and caching metadata in Redis cut P99 from **680 to 210 ms** and dropped lock waits around **75%**. What I'd change: use `FOR UPDATE SKIP LOCKED` for worker claiming so pods never wait on each other, **optimistic `@Version`** for admin definition edits, and lock timeouts everywhere—keeping pessimistic locks only for genuine conflict hotspots."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Opt["Optimistic Locking
(version column + Retry on Conflict)"] -->|"Low Contention / High Read"| Commit["Commit If version Unchanged"]
    Pess["Pessimistic Locking
(SELECT FOR UPDATE / SKIP LOCKED)"] -->|"High Contention / Seat or Inventory"| Serial["Serialize Row Access in DB"]
```

### DB-M2. How do you read an EXPLAIN ANALYZE plan? ✅
🎤 (~1.5 min) "Reading `EXPLAIN (ANALYZE, BUFFERS)` is like checking an X-ray before operating—you run it on real queries with production-like data, never guesswork. First, I check **estimated versus actual rows**: wide gaps indicate stale statistics needing `ANALYZE`, or correlated columns needing extended statistics. Then I look for **Seq Scans** on large tables with selective filters—often a missing index, a function on the column, or a type mismatch—Nested Loops over huge outer row counts that should be hash joins, Sort or Hash spills exceeding `work_mem`, `Buffers: shared read` versus hit, and high rows removed by filter. In ticketing, a sequential scan on bookings filtered by status and date range plus an ORM N+1 slowed the dashboard. Adding a `(status, travel_date)` composite index and removing the N+1—verified **under load, not one cold run**—fixed it."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Query["SELECT ... WHERE tenant_id=? AND status='OPEN'"] --> Opt["Postgres Query Planner"]
    Opt -->|"No Index"| Seq["Seq Scan (High Disk I/O)"]
    Opt -->|"Partial Covering Index"| Idx["Index Only Scan (Fast)"]
    MVCC["MVCC Tuples (xmin/xmax)"] -->|"Autovacuum Reclaims Dead Tuples"| Opt
```

### DB-M3. Table partitioning in PostgreSQL: when and how? ✅
🎤 (~1.5 min) "Looking up recent records inside one massive table is like searching a decade of paper inside one giant drawer. **PostgreSQL partitioning** splits that table into child tables by **range** for time, **list** for tenant or region, or **hash**. You gain **partition pruning** so queries touch only relevant partitions, smaller indexes that fit in memory, parallel maintenance, and instant retention by running `DROP` or `DETACH` on old partitions instead of massive `DELETE` sweeps. In the CRM engine, partitioning interaction tables sustained high write rates and kept indexes small, driving part of our **4× improvement**. The trade-off is strict modeling rules: queries must include the partition key to prune, unique constraints must include it, and too many partitions slow planning time—so automate creation with `pg_partman` or a scheduled job."

```sql
CREATE TABLE interactions (
  interaction_id text NOT NULL, client_id text NOT NULL, channel text NOT NULL,
  occurred_at timestamptz NOT NULL, payload jsonb,
  PRIMARY KEY (interaction_id, occurred_at)
) PARTITION BY RANGE (occurred_at);
CREATE TABLE interactions_2026_11 PARTITION OF interactions
  FOR VALUES FROM ('2026-11-01') TO ('2026-12-01');
CREATE INDEX ON interactions_2026_11 (client_id, occurred_at DESC);
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["App Services"] -->|"Cache Miss"| Redis["ElastiCache Redis / Valkey"]
    App -->|"Writes"| Primary[("Aurora Primary (Multi-AZ)")]
    App -->|"Heavy Reads"| Replica[("Aurora Read Replicas")]
    Primary -->|"Async Storage Log Shipping"| Replica
```

### DB-M4. Sharding: strategies and pitfalls?
🎤 (~1 min) "When one database node hits its ceiling, **sharding** splits data across independent instances by a **shard key**. Hash-based sharding distributes writes evenly but makes range queries hard; range-based helps time queries while risking hot spots; and a lookup directory buys flexibility at the cost of an extra component. The trade-offs are steep: **cross-shard joins and transactions**, painful rebalancing, hot keys, and heavy operational complexity. Align the shard key with your primary access pattern—such as tenant ID for SaaS—and exhaust **partitioning, read replicas, or managed distributed SQL** before ever hand-rolling sharding."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    K1["Key Hash 140"] --> Ring["Hash Ring (0 to 2^32 - 1)"]
    Ring --> V1["vNode A1 -> Shard A"]
    Ring --> V2["vNode B1 -> Shard B"]
    Ring --> V3["vNode C1 -> Shard C"]
    Add["Add Shard D: Only K/N Keys Move"] --> Ring
```

### DB-M5. Redis: what do you use it for, and what are the risks? ✅
🎤 (~1.5 min) "Redis is the **scratchpad beside your cash register**—incredibly fast, never your system of record. I use it for caching scheduler job metadata and L2 state, provisional **seat holds with TTL** via `SET NX PX` in ticketing, Lua or Bucket4j token-bucket **rate limiting** as in my RAG agent's per-user limits, pub/sub cache invalidation, fenced distributed locks, sessions, and leaderboards or streams. The risks stem from finite memory and async durability: you must configure `maxmemory` and eviction policies (`volatile-ttl` vs `allkeys-lru`), and since RDB snapshots, AOF, and replication are **asynchronous**, failover can lose recent writes. That is why ticketing seat holds were accelerators backed by the booking DB as truth and re-validated at confirmation. Run Redis Cluster or ElastiCache for HA, and avoid big keys, hot keys, and `KEYS *` in production."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    CA["Cache-Aside: Read Cache -> Miss -> DB -> Populate Cache"]
    WT["Write-Through: Write Cache -> Sync Write DB -> Ack"]
    WB["Write-Behind: Write Cache -> Ack Fast -> Async Flush DB"]
    RA["Refresh-Ahead: Async Reload Hot Keys Before TTL Expiry"]
```

### DB-M6. Zero-downtime schema migrations?
🎤 (~1 min) "Changing a live schema without downtime is like widening a bridge while traffic keeps rolling across. I use the **expand–contract pattern** with Flyway or Liquibase: add nullable columns, dual-write, backfill in batches, switch reads, and drop old columns later. In Postgres, the real craft is avoiding lock queues: create indexes `CONCURRENTLY`, skip `ALTER TABLE` locks on hot tables by adding columns with no default rewrite, add constraints `NOT VALID` before validating separately, and set a strict **`lock_timeout`**. The trade-off is multi-step deployments, which ensures migrations fail fast instead of blocking production traffic."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    P1["1. EXPAND
Add nullable new_col"] --> P2["2. DUAL-WRITE
Write old + new, Backfill"]
    P2 --> P3["3. SWITCH READS
Verify parity"]
    P3 --> P4["4. CONTRACT
Drop old_col, Add NOT NULL"]
```

### DB-M7. Read replicas: what problems do they introduce?
🎤 (~45 s) "Read replicas scale read volume easily, until an operator pauses a job, refreshes the screen, and still sees it running—classic **replication lag**. To protect **read-your-writes**, I route that user's reads to the primary for a short window, apply session-based stickiness, or read critical data straight from the primary. Replicas also introduce failover promotion complexity and can pit long queries against primary vacuuming via `hot_standby_feedback`."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### DB-M8. OpenSearch/Elasticsearch: when, and how do you keep it in sync?
🎤 (~1 min) "Forcing Postgres to do fuzzy full-text search with facets is like asking an accountant's ledger to act as a search engine. I adopt **OpenSearch or Elasticsearch** for full-text search, fuzzy matching, faceting, geo queries, or log analytics—never as a system of record. To manage eventual consistency cleanly, I sync through **CDC or events** using Debezium, Kafka, and an indexer, run idempotent upserts by ID with versioning to drop stale updates, monitor indexing lag, and keep a full reindex path ready via **alias swaps**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Search Query"] -->|"Prefix < 50ms"| Trie["Redis / In-Memory Trie Top-K"]
    Q -->|"Full-Text"| Coord["OpenSearch Coordinator"]
    Coord -->|"Scatter-Gather"| Shards["Inverted Index + Vector Shards"]
```

### DB-M9. Hadoop lakehouse (HBase/Hive) on your resume: what would you do today? ✅
🎤 (~1.5 min) "Think of a classic Hadoop cluster like owning a massive printing press where storage and engines are bolted to the same floor. On our platform, we built **Spark ELT pipelines** streaming Kafka data into a Hadoop lakehouse: HBase served low-latency key lookups, Hive ran SQL analytics over partitioned data, and we later moved to AWS. We partitioned RDDs and DataFrames on high-cardinality keys to avoid skew, tuned shuffle partitions and broadcast joins, and monitored with Ambari, Grafana, and CloudWatch. **Today**, I'd choose an **open table format**—Apache Iceberg, or Delta or Hudi—on S3, using Spark or Flink, a Glue or REST catalog, and Athena, Trino, or Redshift Spectrum for queries. That delivers ACID tables, schema evolution, time travel, and **separate storage and compute** without operating HDFS or HBase. For low-latency serving, I'd feed DynamoDB or a purpose-built store from the same stream."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Raw["Kafka / S3 Bronze"] --> Spark["Spark Streaming
(Salted Keys + Broadcast Small Tables)"]
    Spark --> Silver["Silver Iceberg / Delta (Z-Order Parquet)"]
    Silver --> Gold["Gold Aggregated Marts"]
    Gold --> Query["Athena / Databricks SQL (Partition Pruning)"]
```

### DB-M10. How would you store time-series or audit data at scale?
🎤 (~1 min) "Imagine a bank vault paired with a daily newspaper archive: today's paper sits on your desk for instant lookup, while last year's editions move into sealed storage. At scale, I treat time-series and audit data as **append-only**, partitioned by time, with strict **lifecycle tiering**. Hot data lives in Postgres partitions or TimescaleDB—or OpenSearch when search matters—while cold history rolls off to S3 Parquet or Iceberg queried via Athena so you never pay database prices for dormant logs. For WORM compliance, I lock buckets with **S3 Object Lock**, and hash-chain records per tenant to prove tamper evidence. And when GDPR demands erasure inside an immutable store? Instead of rewriting history, we use **crypto-shredding**—destroying the per-tenant encryption key renders their records permanently unreadable."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    E1["Event N-1"] -->|"Hash H(N-1)"| E2["Event N Payload + Timestamp + Actor"]
    HSM["KMS / HMAC Key"] --> E2
    E2 -->|"H(N) = HMAC(H(N-1) || Payload)"| WORM[("Append-Only WORM Ledger / S3 Object Lock")]
    WORM --> Ver["Nightly Verifier Walks Chain"]
```

---

## DB-C1. "Which databases did you choose, and why?" (per-project decision table) ✅

| Project | Store | Why chosen | Alternatives rejected & why | Would revisit |
|---|---|---|---|---|
| Job scheduler | **PostgreSQL** (Quartz JDBC store + job/audit tables) | ACID state transitions, row locks for clustering, team skills | MongoDB (weak multi-doc transactions at the time), Redis-only (durability) | `SKIP LOCKED` claiming; partition run history |
| Job scheduler | **Redis** | Metadata cache (~10-min TTL), pub/sub invalidation | Caffeine-only (no cross-pod invalidation) | Fine as is |
| Train ticketing | **PostgreSQL** per service | Bookings and payments need ACID | Cassandra (no transactions, harder invariants) | Distributed SQL for multi-region |
| Train ticketing | **Redis** | Seat holds with TTL, `SET NX` atomic claim, caches | DB row locks (contention at 3,500 req/s) | Keep, with DB re-validation |
| Train ticketing | Read-model cache + CDN | Search and schedules (read-heavy, stale-tolerant) | Querying booking DB directly | Formal CQRS projections |
| Morgan Stanley CRM | **Relational DB with partitioning** | Audit-ready records, batch writes, partition pruning | NoSQL (compliance tooling and joins needed) | Kafka in front for durability |
| Analytics | **HBase + Hive** on Hadoop → AWS | Low-latency lookups + SQL analytics | — | Iceberg on S3 + Athena/Trino |
| getConsenso | **PostgreSQL + Redis** | Multi-tenant relational data, tenant-aware audit; Redis for caching and rate limits | Firestore/Mongo (relational queries across specs, reviews, orgs) | Postgres RLS for tenant isolation |
| ZeroMem | **User's own Postgres** (pgvector) | Data stays with the user; only hashes retained for audit | Hosted vector DB (data leaves the customer) | — |
| RAG agent / GenAI | **pgvector or OpenSearch** + S3 | Hybrid search, metadata filters, tenant scoping | Dedicated SaaS vector DB (data residency) | — |

🎤 (~1 min summary) "My pattern is Postgres as the system of record, Redis for speed and short-lived coordination, and purpose-built stores for search and analytics, fed by events. Each choice is in an ADR with the access patterns that justified it and the trigger to revisit."

---

## Kafka

### K-B1. Explain Kafka's core concepts.
🎤 "Think of Kafka as a **distributed, append-only log**—like a multi-lane highway of numbered notebooks. **Topics** split into **partitions**, which are the unit of parallelism and ordering, and every record gets a sequential **offset**. Producers write to partitions chosen by key hash. **Consumer groups** divide those partitions so each partition is consumed by one member of a group, making max parallelism equal to the partition count. Brokers replicate each partition across a leader and followers—the ISR. Because data is retained by time, size, or **key compaction**, consumers can always replay."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### K-B2. How does Kafka guarantee ordering?
🎤 "Kafka is like grocery store checkout lanes: each line stays strictly in order, while separate lanes never coordinate. Kafka guarantees ordering **only within a partition**, with no global order across partitions. So you key events by the entity whose sequence matters—like a booking ID or job ID. To preserve order during retries, enable the **idempotent producer** (`enable.idempotence=true`), allowing up to 5 in-flight requests with ordering intact, and design your consumers to tolerate cross-partition out-of-order arrival."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### K-B3. Delivery semantics?
🎤 "Imagine delivering packages with three different rules for signing the clipboard. **At-most-once** commits the offset before processing—fast, but a crash may lose messages. **At-least-once** processes first and commits afterward, risking duplicates on failure; this is our usual default, paired with idempotent consumers. **Exactly-once** combines an idempotent producer with Kafka transactions for atomic **consume-transform-produce** pipelines inside Kafka. Just remember: external side effects like database writes or API calls still need their own idempotency."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### K-B4. Durability settings you always set?
🎤 "If you never want an acknowledged event to vanish, treat durability like backing up a flight recorder across three separate runways. On the producer, set `acks=all`, `enable.idempotence=true`, and a sensible `delivery.timeout.ms`. On the topic, require `replication.factor=3`, `min.insync.replicas=2`, and `unclean.leader.election.enable=false`, with brokers spread across **Availability Zones** using rack awareness. That **quorum design** ensures losing one broker drops zero acknowledged data while keeping the topic writable."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Python Object / Expression"] --> DS{"Data Model?"}
    DS -->|"Tuple / List"| Seq["Tuple Immutable Compact vs List Dynamic Over-Allocated Array"]
    DS -->|"Dict / Set"| HT["Open-Addressing Hash Table O(1) Lookup"]
    DS -->|"Generator (yield)"| Gen["Lazy State Machine O(1) Memory"]
```

### K-B5. What is a consumer group rebalance?
🎤 "A consumer group rebalance is like reshuffling delivery routes whenever a member joins, leaves, or partitions change. Eager rebalancing halts everyone until all routes are reassigned. Instead, I use **cooperative sticky assignment**, which incrementally moves only the affected partitions. Pair that with **static membership** (`group.instance.id`) so rolling restarts don't trigger rebalances at all, and keep processing within `max.poll.interval.ms`—otherwise the consumer is kicked out and **rebalance storms** follow."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Lag["Slow Processing > max.poll.interval.ms"] --> Kick["Broker Ejects Consumer"]
    Kick --> Eager["Eager Rebalance:
Stop-the-World Revoke ALL Partitions"]
    Kick --> Coop["CooperativeStickyAssignor:
Revoke ONLY Moved Partitions"]
    Coop --> Fix["Lower max.poll.records + Worker Pool"]
```

### K-B6. Log compaction: what is it for?
🎤 "Think of **log compaction** like keeping only the latest signed contract instead of archiving every rough draft. Kafka retains at least the **latest value per key** and deletes older updates, while a null value—a **tombstone**—deletes that key altogether. It's ideal for changelog or state topics, like the latest job definition or document version, letting any new consumer rebuild current state cleanly by replay."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    W1["WAL Append (B+Tree)"] --> Page["Update 8KB Page In-Place
(Fast Point/Range Reads)"]
    W2["Commit Log (LSM-Tree)"] --> Mem["MemTable (RAM SkipList)"]
    Mem -->|"Flush Immutable"| SST["SSTables + Bloom Filters + Compaction"]
```

### K-M1. How do you handle errors, retries and dead-letter topics? ✅
🎤 (~1.5 min) "Imagine an airport baggage belt: if one suitcase has an unreadable tag, you don't stop the whole terminal—you route it to a side inspection bay. That is how I separate **transient errors** from **poison pills**. For transient downstream timeouts, we retry with backoff. For deterministic failures like bad schemas or validation errors, retrying forever wastes capacity, so we route them to a **DLT** carrying headers for the exception, original topic, partition, and offset. In Spring Kafka, `DefaultErrorHandler` with `ExponentialBackOffWithMaxRetries` and `DeadLetterPublishingRecoverer` handles blocking retries. When throughput matters more than strict per-key ordering, **non-blocking retry topics** via `@RetryableTopic`—retry-1s, retry-10s, retry-1m, then DLT—keep partitions flowing. Finally, pair alerts on DLT growth with a runbook, replay tool, and idempotent consumers."

```java
@RetryableTopic(attempts = "4", backoff = @Backoff(delay = 1000, multiplier = 10),
                exclude = {ValidationException.class},              // poison → straight to DLT
                dltStrategy = DltStrategy.FAIL_ON_ERROR)
@KafkaListener(topics = "payment.events", groupId = "booking")
public void onPayment(PaymentEvent e) { bookingService.apply(e); }   // idempotent

@DltHandler
public void dlt(PaymentEvent e, @Header(KafkaHeaders.EXCEPTION_MESSAGE) String err) {
    alerting.dlt("payment.events", e.bookingId(), err);
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Main["orders.v1 Partition"] --> Cons["Consumer"]
    Cons -->|"Transient 503"| R1["orders.retry-5s"]
    R1 -->|"Still Failing"| R2["orders.retry-1m"]
    Cons -->|"Deserialization Error"| DLQ["orders.dlq"]
    R2 -->|"Max Retries Exhausted"| DLQ
    DLQ --> Ops["Alert + Replay Tooling"]
```

### K-M2. How do you design idempotent consumers? ✅
🎤 (~1 min) "Think of an idempotent consumer like cashing a numbered check: the bank logs the check number at the exact moment it pays out, so presenting a photocopy later gets safely ignored. Every event carries a unique `eventId` and entity ID. Inside the **same DB transaction** as the side effect, we insert `eventId` into a `processed_events` table with a unique constraint using `ON CONFLICT DO NOTHING`—if it was already there, we skip. Alternatively, make operations **naturally idempotent**, like an upsert with a version check or setting status to CONFIRMED only where status equals PENDING. Commit Kafka offsets after the DB commit, and duplicates become harmless."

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

### K-M3. How many partitions should a topic have?
🎤 (~1 min) "Choosing partition counts is like sizing highway tollbooths before opening day: too few cause gridlock, and adding lanes mid-rush-hour forces traffic to re-sort. I size partitions for **peak consumer parallelism** with headroom. If one consumer instance handles 1,000 msgs/s and peak hits 14,000/s, I need at least 14 consumers—so 24–48 partitions. You also must watch producer throughput per partition and key distribution, because skewed keys create hot partitions. Why plan ahead? Because increasing partitions later **breaks key-to-partition mapping**, which disrupts ordering. Yet don't go extreme either: thousands of partitions per broker add metadata overhead and lengthen recovery time."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### K-M4. Schema evolution with a schema registry?
🎤 (~1 min) "A schema registry is like an air-traffic rulebook ensuring new planes and old control towers still speak the same language. I pair Avro or Protobuf with a schema registry—Confluent or AWS Glue—and enforce a compatibility mode: **BACKWARD** (new consumers read old data, our default), **FORWARD**, or **FULL**. The rules are strict: add fields with defaults, never change a field's type or meaning, never reuse Protobuf tag numbers, and deprecate rather than delete. Wire **CI compatibility checks** before any producer deploys. On our ticketing platform, we added the registry only after a breaking-change incident—lesson learned: enforce it from **day one**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### K-M5. Kafka transactions and exactly-once: how do they work?
🎤 (~1 min) "Think of a Kafka transaction like an escrow closing: either both the deed transfer and the payment clear together, or neither becomes visible. A producer configured with a `transactional.id` begins a transaction, sends output records, calls `sendOffsetsToTransaction` with the consumer's offsets, and commits. Consumers running with `isolation.level=read_committed` see only committed records, making **consume-transform-produce** atomic within Kafka. The trade-off is extra coordination and latency overhead. Crucially, Kafka transactions stop at Kafka's borders—they don't cover external DB writes or HTTP calls, which still require the **outbox pattern** or idempotency."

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

### K-M6. CDC with Debezium: why and how?
🎤 (~1 min) "Instead of asking an application to update a database and notify Kafka in two fragile steps, Debezium quietly reads the database's own flight recorder. By tailing the Postgres **WAL** via logical replication, Debezium emits change events straight to Kafka. We use it as an **outbox event router**, to sync search indexes or caches, and in strangler migrations where legacy DB writes feed new services. You eliminate dual writes, preserve per-row ordering, and achieve low latency. The operational trade-off is watching **replication-slot lag**—since a stopped connector lets WAL files grow—and governing schema changes carefully."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["Microservice"] -->|"Single ACID TX:
INSERT entity + INSERT outbox"| PG[("PostgreSQL WAL")]
    PG -->|"Replication Slot"| Deb["Debezium CDC Connector"]
    Deb -->|"At-Least-Once Publish"| Kafka["Apache Kafka Topic"]
    Kafka --> Cons["Idempotent Consumer (processed_events PK)"]
```

### K-M7. Kafka Streams vs Flink vs Spark Structured Streaming? ✅
🎤 (~1 min) "Choosing a stream processor is like picking the right vehicle for the job: a nimble motorcycle, a Formula One car, or a heavy cargo train. **Kafka Streams** is a library embedded inside your Java service with no separate cluster—ideal for per-key stateful enrichment and topic-to-topic joins. **Flink** is a dedicated engine offering true event-time processing, huge state, complex windowing, and low latency for demanding real-time analytics. **Spark Structured Streaming** runs micro-batch and continuous workloads and shines when you share a platform with batch and ML, which is why we chose Spark for our Kafka-to-lakehouse ELT. Right engine, right workload."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Raw["Kafka / S3 Bronze"] --> Spark["Spark Streaming
(Salted Keys + Broadcast Small Tables)"]
    Spark --> Silver["Silver Iceberg / Delta (Z-Order Parquet)"]
    Silver --> Gold["Gold Aggregated Marts"]
    Gold --> Query["Athena / Databricks SQL (Partition Pruning)"]
```

### K-M8. How do you monitor Kafka?
🎤 (~45 s) "Monitoring Kafka isn't about staring at raw CPU—it's about watching whether the factory conveyor belt is falling behind. Our single most important SLI is **consumer lag** per group and partition, tracked via Burrow or exporter metrics on Prometheus. The key architect rule? Alert on **lag growth rate**, not just absolute lag, because a short traffic burst drains quickly while an upward slope signals a stalled consumer. Around that, monitor under-replicated partitions, ISR shrinks, controller status, request latency, and disk usage, alongside producer error and retry rates plus **rebalance frequency** before minor friction becomes an outage."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### K-M9. Kafka security?
🎤 (~45 s) "Securing an event backbone is like running an armored courier network: lock the truck, verify every badge, and seal the envelopes inside. Start with **TLS encryption** in transit and strong authentication via **mTLS** or **SASL**—SCRAM, OAUTHBEARER, or IAM on MSK. Enforce **least-privilege ACLs** per topic and consumer group so services only touch what they own, and enable encryption at rest via disk or KMS on MSK. Don't overlook schema-registry authentication, keep PII completely out of partition keys, and apply field-level encryption for sensitive payloads."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### K-M10. Kafka consumer processing slower than production: what do you do?
🎤 (~1 min) "When a checkout line backs up, opening more registers only helps if the card reader isn't frozen—and the same rule applies when Kafka consumers fall behind producers. First, diagnose whether the bottleneck is per-record processing time or slow downstream calls. Scale consumers up to the partition count, or add partitions carefully knowing it shifts key mapping. Better yet, trade chatty writes for **batch listeners** and bulk DB writes—like our CRM micro-batching—or use **key-ordered async processing** via the Confluent Parallel Consumer. Optimize downstream with bulk APIs and caching, offload slow work to another topic, and lower `max.poll.records` so batches finish inside `max.poll.interval.ms` without triggering **rebalance storms**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### K-A1. Design the Kafka topology for the scheduler's dual channel ✅
🎤 (~1.5 min) "For our scheduler's dual channel, imagine a dispatch tower with a fast phone line and a guaranteed radio backup when the line drops. I split Kafka into three clean topics. First, `scheduler.job-commands.{service}`—keyed by `jobId` with 12–24 partitions, 7-day retention, and per-topic DLTs—buffers commands whenever a downstream circuit breaker opens. Second, `scheduler.job-events` records `JobStarted`, `JobCompleted`, and `JobFailed` for audit, observability, and a future AI copilot. Third, a compacted `scheduler.job-definitions` changelog powers cache rebuilds. Commands publish through the **transactional outbox** so job state and command emission are atomic, carrying an **idempotency key** of `jobId` plus `fireTime`. Because downstream services expose the same handler for REST and Kafka, timed-out REST calls that actually succeeded are safely ignored, `job-events` updates final state, and we monitor lag and outbox age."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### K-A2. 7,000 msgs/s with per-client ordering: design it on Kafka today ✅
🎤 (~1.5 min) "Think of 7,000 messages per second with per-client ordering like four busy service desks feeding one central ledger, where each customer's history must stay strictly chronological. On Kafka today, I'd create `crm.interactions` keyed by `clientId` with **48 partitions**—about 150 msgs/s per partition at peak, leaving healthy headroom. Our email, SMS, voice, and chat producers run with `acks=all`, idempotence, `linger.ms=5–10`, and `compression.type=lz4` for tight batching. Writer consumers use **batch listeners** for 500-record micro-batch bulk upserts into partitioned tables, idempotent on `interactionId`, committing Kafka offsets after the DB commit and sending poison messages to a DLT. Compared to an in-memory buffer, Kafka delivers **durability and replay** while keeping the **4× batching gain**, with consumer lag driving KEDA autoscaling."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### K-A3. Kafka vs a database outbox poller vs CDC for event publishing: trade-offs?
🎤 (~45 s) "Updating a database and publishing an event reliably is like trying to sign a receipt and drop a letter in a mailbox in one atomic motion—trip halfway, and the two fall out of sync. **Direct send** is simplest—write to the DB, then Kafka—but any crash creates a **dual-write risk**. **Outbox plus a poller** fixes consistency by storing the event in the same DB transaction and sweeping it periodically, trading simplicity for polling latency and extra DB load. **Outbox plus CDC** via Debezium tails the transaction log for low latency and zero polling, at the cost of more infrastructure. I use a poller for small services and CDC at scale."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["Microservice"] -->|"Single ACID TX:
INSERT entity + INSERT outbox"| PG[("PostgreSQL WAL")]
    PG -->|"Replication Slot"| Deb["Debezium CDC Connector"]
    Deb -->|"At-Least-Once Publish"| Kafka["Apache Kafka Topic"]
    Kafka --> Cons["Idempotent Consumer (processed_events PK)"]
```

### K-A4. Kafka decisions that could be better ✅
🎤 (~45 s) "Every architect carries battle scars from shortcuts that looked harmless at launch. Three Kafka decisions I'd make differently stand out. First, on our ticketing system we skipped a **schema registry** on day one, which led directly to a breaking-change incident. Second, we sized partition counts strictly for launch; increasing them later reshuffled key ordering during a live migration—today I size for **3× headroom** and plan the migration path upfront. Third, early blocking retries let a single poison message stall an entire partition; now I standardize on **non-blocking retry topics** plus a DLT."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

---

## RabbitMQ & broker choice

### R-B1. RabbitMQ core concepts?
🎤 "Think of RabbitMQ like a smart post-office sorting room. Producers hand messages to **exchanges**, which route them to **queues** through **bindings**—either **direct** for exact routing keys, **topic** for patterns like `booking.*.confirmed`, **fanout** for broadcasts, or **headers**. Consumers receive pushed messages and acknowledge them; un-acked work is redelivered. Once acked, a message is removed, making RabbitMQ a **task queue**, not a replayable log."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Order Service"] -->|"Domain Event"| SNS["SNS Topic / EventBridge"]
    SNS -->|"Filter: ORDER_PAID"| Q1["SQS: Billing Worker"]
    SNS -->|"Filter: all events"| Q2["SQS: Notification Worker"]
    SNS -->|"Archive Rule"| S3[("S3 Audit Lake")]
    Q1 -->|"Failure > 3x"| DLQ["SQS DLQ + Alarm"]
```

### R-B2. Acks, prefetch and reliability in RabbitMQ?
🎤 "To make RabbitMQ reliable end-to-end, treat every handoff like registered mail with signed receipts. Producers use **publisher confirms** so they know the broker persisted deliveries to **durable queues** as persistent messages. Consumers use **manual acks** after processing—calling `basic.nack` to requeue or dead-letter failures—while **prefetch (QoS)** caps un-acked messages per consumer for fair dispatch and backpressure. For high availability, run Raft-replicated **quorum queues** instead of classic mirrored queues."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Order Service"] -->|"Domain Event"| SNS["SNS Topic / EventBridge"]
    SNS -->|"Filter: ORDER_PAID"| Q1["SQS: Billing Worker"]
    SNS -->|"Filter: all events"| Q2["SQS: Notification Worker"]
    SNS -->|"Archive Rule"| S3[("S3 Audit Lake")]
    Q1 -->|"Failure > 3x"| DLQ["SQS DLQ + Alarm"]
```

### R-B3. Dead-lettering and delayed retry in RabbitMQ?
🎤 "Think of dead-lettering like a post office’s undeliverable mail desk: when a parcel bounces, you don’t toss it onto the street, you route it aside cleanly. In RabbitMQ, setting `x-dead-letter-exchange` automatically sends rejected or expired messages to a DLX. For delayed retries, I chain **per-queue TTL retry queues**—1 s, then 10 s, then 60 s—that dead-letter back into the work queue, or use the delayed-message plugin. Tracking attempts via the `x-death` header lets you **park poison messages** after N attempts so healthy workers never spin endlessly."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Main["orders.v1 Partition"] --> Cons["Consumer"]
    Cons -->|"Transient 503"| R1["orders.retry-5s"]
    R1 -->|"Still Failing"| R2["orders.retry-1m"]
    Cons -->|"Deserialization Error"| DLQ["orders.dlq"]
    R2 -->|"Max Retries Exhausted"| DLQ
    DLQ --> Ops["Alert + Replay Tooling"]
```

### R-B4. Where does RabbitMQ fit better than Kafka?
🎤 "RabbitMQ works like a **smart post-office dispatcher**, whereas Kafka is an immutable ledger. Pick RabbitMQ for **task and work queues** where messages are consumed and gone—like notification dispatch to email, SMS, and push workers, image or PDF processing jobs, or worker commands. It natively gives you per-message acknowledgement, competing consumers, **priority queues**, per-message TTL, complex routing, and request/reply RPC. The trade-off is history: once acknowledged, the message vanishes. Whenever you need event streams, **replay**, high throughput, event sourcing, or stream processing, Kafka is the better fit."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### R-M1. Kafka vs RabbitMQ vs SQS/SNS vs EventBridge vs ActiveMQ: decision matrix

| Need | Kafka / MSK | RabbitMQ / Amazon MQ | SQS (+SNS) | EventBridge | ActiveMQ/JMS |
|---|---|---|---|---|---|
| Replay / retention | ✅ log | ❌ (streams plugin partially) | ❌ | Archive & replay | ❌ |
| Ordering | Per partition | Per queue (single consumer) | FIFO queues (per group) | ❌ | Per queue |
| Throughput | Very high | High | Very high (managed) | Moderate | Moderate |
| Routing flexibility | Topic/key | ✅ exchanges | SNS filters | ✅ rules/patterns | Selectors |
| Per-message ack / priority | ❌ (offsets) | ✅ | ✅ (visibility timeout) | n/a | ✅ |
| Stream processing | ✅ Streams/Flink | ❌ | ❌ | ❌ | ❌ |
| Ops burden | High (MSK reduces) | Medium | None | None | Medium |
| Best for | Event backbone, CDC, Sagas, analytics | Work queues, RPC, routing | Serverless decoupling, buffering | SaaS/AWS event integration | Legacy JMS/XA |

🎤 (~1 min) "Choosing a broker is choosing the right transport: you don’t hire a freight train to deliver one pizza. In the systems I built, **Kafka** was our **event backbone**—powering Sagas, the scheduler's async channel, and streaming into the lakehouse—because we needed replay, ordering per key, and high throughput. **RabbitMQ** fits work-queue jobs like notification dispatch with priorities and per-message retries, while ActiveMQ mainly shows up in legacy JMS estates. On AWS, I pick SQS for simple zero-ops decoupling, SNS for fan-out, and EventBridge for integrating SaaS and AWS events using rule-based routing. Often the cleanest architecture uses both: **Kafka between domains**, and a queue in front of a pool of workers."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Order Service"] -->|"Domain Event"| SNS["SNS Topic / EventBridge"]
    SNS -->|"Filter: ORDER_PAID"| Q1["SQS: Billing Worker"]
    SNS -->|"Filter: all events"| Q2["SQS: Notification Worker"]
    SNS -->|"Archive Rule"| S3[("S3 Audit Lake")]
    Q1 -->|"Failure > 3x"| DLQ["SQS DLQ + Alarm"]
```

### R-M2. How do you guarantee ordering in RabbitMQ?
🎤 (~45 s) "Imagine a single checkout lane versus a busy supermarket: the moment you open multiple cashiers, items from the same shopper can finish out of order. In RabbitMQ, order holds strictly per queue with a single consumer, and breaks under competing consumers or requeues. To scale while keeping sequence, I use the **consistent-hash exchange** to shard messages by key across multiple queues, each with one consumer. Enabling `x-single-active-consumer` adds standby failover without scrambling order. Still, the real architectural trade-off is coupling versus resilience: whenever possible, pair sharding with **idempotent, version-checked processing** so out-of-order deliveries never corrupt state."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Order Service"] -->|"Domain Event"| SNS["SNS Topic / EventBridge"]
    SNS -->|"Filter: ORDER_PAID"| Q1["SQS: Billing Worker"]
    SNS -->|"Filter: all events"| Q2["SQS: Notification Worker"]
    SNS -->|"Archive Rule"| S3[("S3 Audit Lake")]
    Q1 -->|"Failure > 3x"| DLQ["SQS DLQ + Alarm"]
```

### R-M3. Spring AMQP essentials?
🎤 (~45 s) "Running Spring AMQP without guardrails is like shipping freight with no tracking numbers or return addresses. On the producer side, I wire `RabbitTemplate` with **publisher confirms and returns** so dropped or unroutable messages never fail silently, and serialize JSON cleanly with `Jackson2JsonMessageConverter`. I declare topology explicitly via `Queue`, `Exchange`, and `Binding` beans so environments stay predictable. On the consumer side, `@RabbitListener` runs in **manual ack mode** with tuned prefetch and a bounded concurrency range to protect memory. Finally, `RetryInterceptorBuilder` paired with `RejectAndDontRequeueRecoverer` retries transient glitches briefly before dead-lettering failures after N attempts."

```java
@Bean Queue notifications() {
    return QueueBuilder.durable("notifications").quorum()
            .deadLetterExchange("notifications.dlx").build();
}
@RabbitListener(queues = "notifications", concurrency = "4-16")
public void send(NotificationCommand cmd) { dispatcher.send(cmd); }   // idempotent by cmd.id()
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Input Stream / Array"] -->|"Choose Optimal Strategy"| Algo["Track Invariant / Window / Heap / Visited Set"]
    Algo -->|"Maintain Optimal Bounds"| Res["Target Answer in O(n) or O(n log n)"]
```

### R-M4. Messaging anti-patterns you've seen?
🎤 (~1 min) "Most messaging outages aren’t broker bugs—they’re architectural shortcuts coming due. The classic anti-pattern is treating a broker like a database by pushing huge messages over the wire instead of using the **claim-check pattern**, where you store the payload in S3 and send only a reference. Close behind are **unbounded retries** that mask poison messages, unmonitored DLQs quietly piling up, and shared topics mixing unrelated event types with no schema. I’ve also seen teams force **synchronous request-reply over Kafka** for user-facing calls, ruining tail latency. Worst of all are non-idempotent consumers built on the myth that the broker guarantees exactly-once delivery."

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

### R-M5. When would you pick SQS over Kafka on AWS?
🎤 (~45 s) "Picking SQS over Kafka on AWS is choosing a **managed utility pipe** instead of building a **central nervous system**. I choose SQS when I need simple point-to-point buffering between services or Lambdas with zero operational burden—think background jobs, absorbing traffic spikes, or fan-out via SNS→SQS. Whenever you don’t need replay or ordering beyond FIFO groups, SQS slashes complexity and ops cost. By contrast, I pick Kafka via MSK when multiple independent consumers need a shared **durable event log** they can read at different speeds, or when the workload requires **replay**, stream processing, or CDC."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Order Service"] -->|"Domain Event"| SNS["SNS Topic / EventBridge"]
    SNS -->|"Filter: ORDER_PAID"| Q1["SQS: Billing Worker"]
    SNS -->|"Filter: all events"| Q2["SQS: Notification Worker"]
    SNS -->|"Archive Rule"| S3[("S3 Audit Lake")]
    Q1 -->|"Failure > 3x"| DLQ["SQS DLQ + Alarm"]
```
