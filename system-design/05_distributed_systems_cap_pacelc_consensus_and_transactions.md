# Distributed Systems: CAP, PACELC, Consensus & Transactions
### Master Architecture Guide for Senior & Principal Interviews

---

## 1. CAP Theorem & PACELC: The Real Architectural Trade-Offs

Executives often ask why a database cannot just be fast, always online, and 100% consistent everywhere. The CAP Theorem—introduced by Eric Brewer and formally proven by Seth Gilbert and Nancy Lynch—explains why: in any asynchronous network subject to network partitions (P), a distributed system can guarantee at most two of three properties, forcing an unavoidable choice between consistency and availability when cables or switches fail. Yet networks stay healthy 99.9% of the time. That is why seasoned architects pair CAP with PACELC: even without a partition, you still trade latency against consistency on every normal request.

```
+---------------------------------------------------------------------------------------------------+
| THE CAP THEOREM TRIANGLE                                                                          |
|                                                                                                   |
|                              Consistency (C)                                                      |
|                             /               \                                                     |
|                            /                 \                                                    |
|                           /                   \                                                   |
|                          /                     \                                                  |
|                  CP Systems                   CA Systems (Non-distributed)                        |
|            (Spanner, HBase, ZooKeeper)         (Single-node Postgres/MySQL)                       |
|                        /                         \                                                |
|                       /                           \                                               |
|                      /                             \                                              |
|      Partition Tolerance (P) ───────────────────── Availability (A)                               |
|                                   AP Systems                                                      |
|                          (DynamoDB, Cassandra, CouchDB)                                           |
+---------------------------------------------------------------------------------------------------+
```

### Why "CA" Does Not Exist in Real Distributed Systems

In real physical networks, fiber cuts, router crashes, and packet drops make network partitions ($P$) **inevitable**. Therefore, the choice in distributed systems is never between $C, A,$ and $P$; the real choice is:

$$\textbf{When a network partition occurs, do you choose Consistency (CP) or Availability (AP)?}$$

- **CP (Consistency / Partition Tolerant)**: If Node 1 cannot talk to Node 2, reject writes or return errors. Preserves strict consistency at the cost of availability (e.g., Banking, Stock Exchanges, etcd).
- **AP (Availability / Partition Tolerant)**: Both nodes accept local reads/writes, returning potentially stale data. Preserves availability at the cost of eventual consistency (e.g., Social Feeds, Shopping Carts, DNS).

---

### PACELC Theorem (Daniel Abadi): Extending CAP for Normal Operation

CAP only describes behavior **during a failure (Partition)**. What happens during the **$99.99\%$ of time when the network is healthy**?

$$\text{If } \mathbf{P} \text{ (Partition): Choose } \mathbf{A} \text{ or } \mathbf{C}; \quad \text{Else } (\mathbf{E}): \text{ Choose } \mathbf{L} \text{ (Latency) or } \mathbf{C} \text{ (Consistency)}$$

```
+---------------------------------------------------------------------------------------------------+
| PACELC CLASSIFICATION OF MODERN SYSTEMS                                                           |
|                                                                                                   |
| Database / System         | Classification | Trade-off Description                                |
| ------------------------- | -------------- | ---------------------------------------------------- |
| Google Cloud Spanner      | PC/EC          | Consistent during partitions; Consistent over Latency|
| MongoDB (Majority Write)  | PC/EC          | High consistency at expense of write latency         |
| Apache Cassandra          | PA/EL          | Available during partitions; Low Latency over Consist |
| DynamoDB (Default)        | PA/EL          | Eventual consistency & sub-10ms latency              |
+---------------------------------------------------------------------------------------------------+
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Part{"Network Partition P?"}
    Part -->|"Yes -> Choose CP"| CP["CP (Ledgers): Reject Without Quorum (R + W > N)"]
    Part -->|"Yes -> Choose AP"| AP["AP (Cart/Feed): Local Writes + CRDT Merge"]
    Part -->|"No (Else)"| EL["Trade Off Latency vs Consistency
Async Replica vs Sync Quorum"]
```

---

## 2. Consistency Models: From Linearizable to Eventual

```
+---------------------------------------------------------------------------------------------------+
| CONSISTENCY HIERARCHY (STRONGEST TO WEAKEST)                                                      |
|                                                                                                   |
| [ Linearizable / Strict Serializable ]                                                            |
|   ▲  * Real-time global clock ordering (TrueTime). Operations appear atomic instantaneously.      |
|   │                                                                                               |
| [ Sequential Consistency ]                                                                        |
|   ▲  * Operations order consistent across all observers, but may lag behind real-time clock.      |
|   │                                                                                               |
| [ Causal Consistency ]                                                                            |
|   ▲  * Causally related events (Comment -> Post) ordered correctly; concurrent events unordered.  |
|   │                                                                                               |
| [ Read-Your-Writes Consistency ]                                                                  |
|   ▲  * A user always sees updates made by themselves (Sticky session to write primary).           |
|   │                                                                                               |
| [ Eventual Consistency ]                                                                          |
|      * If no further updates occur, all replicas will eventually converge to the same state.      |
+---------------------------------------------------------------------------------------------------+
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Part{"Network Partition P?"}
    Part -->|"Yes -> Choose CP"| CP["CP (Ledgers): Reject Without Quorum (R + W > N)"]
    Part -->|"Yes -> Choose AP"| AP["AP (Cart/Feed): Local Writes + CRDT Merge"]
    Part -->|"No (Else)"| EL["Trade Off Latency vs Consistency
Async Replica vs Sync Quorum"]
```

---

## 3. Distributed Consensus: Raft vs Paxos

Imagine three executives trying to approve the exact same ledger order while messages go missing and one person abruptly drops off the call. Distributed consensus solves that exact problem: getting a cluster of distributed nodes to agree on a single sequence of state machine transitions—a shared log—in the presence of node failures. Paxos pioneered the formal math, while Raft decomposed consensus into leader election and log replication specifically so engineering teams could understand and maintain it safely. The architect's trade-off is steep: you pay quorum network round-trips on writes to earn absolute split-brain immunity.

```
+---------------------------------------------------------------------------------------------------+
| RAFT CONSENSUS PROTOCOL OVERVIEW                                                                  |
|                                                                                                   |
|              ┌─────────────────────────────────────────────────────────────┐                      |
|              ▼                                                             │                      |
|      ┌───────────────┐   Election Timeout Expired    ┌─────────────────┐   │ Discovers Leader     |
|      │   FOLLOWER    │ ────────────────────────────► │    CANDIDATE    │   │ with higher term     |
|      └───────────────┘                               └─────────────────┘   │                      |
|              ▲                                                │            │                      |
|              │                                                │ Receives   │                      |
|              │                                                ▼ Majority   │                      |
|              │                                       ┌─────────────────┐   │                      |
|              └────────────────────────────────────── │     LEADER      │ ──┘                      |
|                       Steps down if heartbeat fails  └─────────────────┘                          |
+---------------------------------------------------------------------------------------------------+
```

### Raft Protocol Stages

1. **Leader Election**:
   - Nodes start as `Follower`. If a follower receives no heartbeat within a randomized election timeout ($150\text{ms} - 300\text{ms}$), it increments term number and becomes `Candidate`.
   - Candidate requests votes (`RequestVote RPC`). If it collects votes from a **majority (Quorum $= \lfloor \frac{N}{2} \rfloor + 1$)**, it becomes the `Leader`.
2. **Log Replication**:
   - Client sends command to Leader. Leader appends entry to its local log.
   - Leader sends `AppendEntries RPC` to all followers.
   - Once a majority of followers acknowledge writing the log entry to non-volatile disk, the entry is **committed**.
   - Leader executes command on its state machine and returns result to client.
3. **Safety Invariants**:
   - **Election Restriction**: A follower will reject a candidate's vote request if the candidate's log is less up-to-date than its own (`Candidate.LastLogTerm < Follower.LastLogTerm` or shorter log). This guarantees a new leader already contains **all committed entries** from previous terms.

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Part{"Network Partition P?"}
    Part -->|"Yes -> Choose CP"| CP["CP (Ledgers): Reject Without Quorum (R + W > N)"]
    Part -->|"Yes -> Choose AP"| AP["AP (Cart/Feed): Local Writes + CRDT Merge"]
    Part -->|"No (Else)"| EL["Trade Off Latency vs Consistency
Async Replica vs Sync Quorum"]
```

---

## 4. Distributed Transactions: 2PC vs Saga Pattern

The moment you split a monolith into microservices with separate databases per service, classical ACID transactions across network boundaries become impractical. Two-Phase Commit, or 2PC, tries to preserve strict atomicity by locking resources across participants while a coordinator decides to commit or abort—but if that coordinator stalls, everyone stays blocked, hurting availability and throughput. That is why cloud-native architects favor the Saga pattern: breaking a business flow into local ACID transactions paired with compensating rollback actions on failure. You trade temporary eventual consistency and extra compensation logic for non-blocking scale and resilient decoupling.

```
+---------------------------------------------------------------------------------------------------+
| SAGA PATTERN: ORCHESTRATION vs CHOREOGRAPHY                                                       |
|                                                                                                   |
| 1. CHOREOGRAPHY (Event-Driven / Pub-Sub):                                                          |
|    [ Order Service ] ──(OrderCreated Event)──► [ Payment Service ] ──(PaymentSuccess)──► [Inventory]|
|    * Problem: Complex cyclic dependencies; difficult to visualize and trace distributed rollbacks.|
|                                                                                                   |
| 2. ORCHESTRATION (Central State Machine Engine via Temporal / Cadence / Step Functions):          |
|                                                                                                   |
|                                 ┌─────────────────────────┐                                       |
|                                 │     SAGA ORCHESTRATOR   │                                       |
|                                 │ (Tracks State & Retries)│                                       |
|                                 └─┬─────────┬─────────┬───┘                                       |
|                                   │         │         │                                           |
|                  1. Create Order  │         │         │ 3. Reserve Stock                          |
|                                   ▼         ▼         ▼                                           |
|                           [Order Svc]  [Payment Svc]  [Inventory Svc]                             |
|                                             ▲                                                     |
|                                             │ 2. Authorize Card (If FAILS: Trigger               |
|                                             └─ Compensating Transaction "Cancel Order")          |
+---------------------------------------------------------------------------------------------------+
```

### Two-Phase Commit (2PC) vs Saga Comparison

| Attribute | Two-Phase Commit (2PC) | Saga Pattern (Orchestration) |
| :--- | :--- | :--- |
| **Consistency Model** | Strict ACID (Immediate Consistency). | Eventual Consistency (Compensating actions). |
| **Resource Locking** | Locks database rows across all nodes during phase 1 & 2. | Zero distributed locking. Each local service commits locally. |
| **Failure Mode** | **Blocking**. If coordinator crashes during phase 2, participants hold locks indefinitely. | **Non-blocking**. Failures trigger backward compensating transactions. |
| **Throughput** | Low throughput; high latency ($P99 > 1000\text{ms}$). | Extreme throughput ($100\text{k}+$ QPS). |
| **Production Fit** | Legacy single-datacenter relational clusters. | Modern distributed microservices & cloud architectures. |

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant Orch as Saga Orchestrator
    participant Inv as Inventory / Seat Service
    participant Pay as Payment Service
    Orch->>Inv: 1. Hold Seat Provisional
    Inv-->>Orch: SeatHeld
    Orch->>Pay: 2. Authorize Charge with Idempotency-Key
    alt Payment Succeeds
        Pay-->>Orch: PaymentCaptured
        Orch->>Inv: 3. Confirm Seat Booking
    else Payment Fails or Timeout
        Pay-->>Orch: PaymentFailed
        Orch->>Inv: Compensate Release Seat Hold
    end
```

---

## 5. Transactional Outbox Pattern & Change Data Capture (CDC)

One of the costliest bugs in event-driven platforms happens when a service updates its database, crashes milliseconds later, and never emits the Kafka event—or publishes the event and rolls back the commit. You cannot wrap a database and Kafka inside one atomic commit, so naive dual writes inevitably introduce dual-write inconsistency. The Transactional Outbox pattern fixes this cleanly: you write business state and the outbound event into an outbox table within the same local ACID transaction. Then a Change Data Capture (CDC) pipeline streams those committed rows straight into Kafka, guaranteeing reliable, zero-loss event delivery.

```
+---------------------------------------------------------------------------------------------------+
| TRANSACTIONAL OUTBOX PATTERN WITH DEBEZIUM CDC                                                    |
|                                                                                                   |
|  [ Order Service ]                                                                                |
|         │                                                                                         |
|         │ 1. Atomic Local ACID Transaction                                                        |
|         ▼                                                                                         |
|  ┌──────────────────────────────────────────────────┐                                             |
|  │ PostgreSQL Database                              │                                             |
|  │  - INSERT INTO orders (id, amount, status);      │                                             |
|  │  - INSERT INTO outbox_events (event_id, payload);│                                             |
|  └──────────────────────┬───────────────────────────┘                                             |
|                         │                                                                         |
|                         │ 2. Reads WAL (Write-Ahead Log) Stream                                   |
|                         ▼                                                                         |
|            [ Debezium CDC Engine ]                                                                |
|                         │                                                                         |
|                         │ 3. Guaranteed Exactly-Once Publishing                                   |
|                         ▼                                                                         |
|             [ Apache Kafka Cluster ]                                                              |
|                         │                                                                         |
|            ┌────────────┴────────────┐                                                            |
|            ▼                         ▼                                                            |
|     [ Payment Consumer ]     [ Notification Consumer ]                                            |
+---------------------------------------------------------------------------------------------------+
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["Microservice"] -->|"Single ACID TX:
INSERT entity + INSERT outbox"| PG[("PostgreSQL WAL")]
    PG -->|"Replication Slot"| Deb["Debezium CDC Connector"]
    Deb -->|"At-Least-Once Publish"| Kafka["Apache Kafka Topic"]
    Kafka --> Cons["Idempotent Consumer (processed_events PK)"]
```

---

## 6. Distributed Unique ID Generators: Snowflake vs UUIDv7

Random UUIDs look harmless on a whiteboard, yet at scale they quietly shred database index caches because every insert jumps to a random disk page. Distributed systems require globally unique 64-bit or 128-bit identifiers that are k-sortable—ordered roughly by generation timestamp for high B+Tree index write performance. Snowflake packs timestamp, worker ID, and sequence bits into a compact 64-bit integer, though it requires coordinating node IDs and handling clock skew. UUIDv7 embeds a millisecond timestamp into standard 128-bit UUIDs without central coordination, trading double the storage footprint for effortless, cross-service adoption.

```
+---------------------------------------------------------------------------------------------------+
| TWITTER SNOWFLAKE ID BIT LAYOUT (64 BITS TOTAL)                                                   |
|                                                                                                   |
|  1 Bit      41 Bits (Timestamp in Milliseconds)         10 Bits (Worker Node ID)    12 Bits (Seq) |
| [ 0 ] [ 10100101101010010101010100101010101010101 ]   [ 0101010101 ]              [ 000000000001 ]|
|                                                                                                   |
|  - Bit 0: Sign bit (always 0 for positive integer).                                               |
|  - 41 Bits Timestamp: 2^41 ms ≈ 69.7 Years from custom epoch.                                     |
|  - 10 Bits Worker ID: Supports 1,024 unique generator servers (5-bit Datacenter + 5-bit Worker).  |
|  - 12 Bits Sequence: Supports 4,096 unique IDs per millisecond per node (4.096M IDs/sec/node).     |
+---------------------------------------------------------------------------------------------------+
```

```typescript
// Production Snowflake ID Generator in TypeScript
export class SnowflakeIdGenerator {
  private readonly epoch: bigint = 1704067200000n; // Custom Epoch: 2024-01-01T00:00:00.000Z
  private readonly workerIdBits = 10n;
  private readonly sequenceBits = 12n;
  private readonly maxWorkerId = (1n << this.workerIdBits) - 1n; // 1023
  private readonly maxSequence = (1n << this.sequenceBits) - 1n; // 4095

  private readonly workerIdShift = this.sequenceBits; // 12
  private readonly timestampLeftShift = this.sequenceBits + this.workerIdBits; // 22

  private sequence = 0n;
  private lastTimestamp = -1n;
  private readonly workerId: bigint;

  constructor(workerId: number) {
    if (workerId < 0 || BigInt(workerId) > this.maxWorkerId) {
      throw new Error(`Worker ID must be between 0 and ${this.maxWorkerId}`);
    }
    this.workerId = BigInt(workerId);
  }

  public nextId(): string {
    let timestamp = BigInt(Date.now());

    if (timestamp < this.lastTimestamp) {
      throw new Error(`Clock moved backwards! Refusing to generate ID for ${this.lastTimestamp - timestamp}ms`);
    }

    if (timestamp === this.lastTimestamp) {
      this.sequence = (this.sequence + 1n) & this.maxSequence;
      if (this.sequence === 0n) {
        // Sequence exhausted in current millisecond; spin-wait for next millisecond
        while (timestamp <= this.lastTimestamp) {
          timestamp = BigInt(Date.now());
        }
      }
    } else {
      this.sequence = 0n;
    }

    this.lastTimestamp = timestamp;

    const id = ((timestamp - this.epoch) << this.timestampLeftShift) |
               (this.workerId << this.workerIdShift) |
               this.sequence;

    return id.toString();
  }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Python Object / Expression"] --> DS{"Data Model?"}
    DS -->|"Tuple / List"| Seq["Tuple Immutable Compact vs List Dynamic Over-Allocated Array"]
    DS -->|"Dict / Set"| HT["Open-Addressing Hash Table O(1) Lookup"]
    DS -->|"Generator (yield)"| Gen["Lazy State Machine O(1) Memory"]
```
