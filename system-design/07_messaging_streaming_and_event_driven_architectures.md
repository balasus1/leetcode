# Messaging, Streaming & Event-Driven Architectures
### Master Architecture Guide for Senior & Principal Interviews

---

## 1. Message Queues (RabbitMQ / SQS) vs Distributed Streaming (Kafka / Kinesis)

Teams frequently treat RabbitMQ and Kafka as interchangeable pipes, until the day they need to replay last Tuesday's production events and realize their queue already deleted them. Choosing between a point-to-point Message Queue like RabbitMQ or SQS and an append-only Distributed Event Stream like Kafka or Kinesis comes down to data lifecycle. Queues shine at asynchronous work distribution where messages vanish once acknowledged by a worker. Event streams persist ordered logs on disk, letting independent consumer groups read at their own pace and rewind history. You trade broker simplicity for multi-subscriber fan-out, replayability, and long-term auditability.

```
+---------------------------------------------------------------------------------------------------+
| MESSAGE QUEUE (RABBITMQ / SQS) vs DISTRIBUTED EVENT STREAM (KAFKA / KINESIS)                      |
|                                                                                                   |
| MESSAGE QUEUE (Smart Broker, Dumb Consumer):                                                      |
| [ Producer ] ──► [ Queue Router ] ──► [ Msg 1 | Msg 2 | Msg 3 ] ──► [ Worker 1 ] [ Worker 2 ]     |
|  * Messages deleted immediately upon Consumer ACK.                                                |
|  * Broker tracks individual consumer acknowledgments and redeliveries.                            |
|  * Best for: Transient asynchronous job processing, individual task routing, delayed tasks.      |
|                                                                                                   |
| DISTRIBUTED STREAM (Dumb Broker, Smart Consumer):                                                 |
| [ Producer ] ──► [ Partition Log: (Offset 0)(1)(2)(3)(4)(5)(6)... (Disk Append-Only) ]             |
|                                     ▲                     ▲                                       |
|                                     │ Offset: 2           │ Offset: 5                             |
|                           [ Analytics Consumer ]    [ Billing Consumer ]                          |
|  * Messages immutable and retained on disk for days/months (Replayable).                          |
|  * Consumers independently track their own read offset pointers.                                  |
|  * Best for: High-throughput event streaming, CDC pipelines, event sourcing, replayability.       |
+---------------------------------------------------------------------------------------------------+
```

### Architectural Comparison Matrix

| Dimension | Message Queue (RabbitMQ / SQS) | Event Stream (Apache Kafka / Kinesis) |
| :--- | :--- | :--- |
| **Ordering Guarantee** | Guaranteed strictly on single queue; lost if multiple competing consumers. | Guaranteed strictly **per partition** (by partition key hash). |
| **Throughput Capacity** | $10\text{k} - 50\text{k}$ msgs/sec per broker. | **$1\text{M}+$ msgs/sec** via zero-copy sequential disk I/O. |
| **Message Retention** | Deleted after successful consumer acknowledgement. | Retained for configurable time (e.g. 7 days) or compacted indefinitely. |
| **Replayability** | **No**. Cannot rewind time to reprocess past messages. | **Yes**. Consumers can rewind offset to `0` or any timestamp. |
| **Backpressure / Fanout**| Push-based flow control; broker can overwhelm consumer. | Pull-based (Consumer polls at its own controlled processing pace). |

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Order Service"] -->|"Domain Event"| SNS["SNS Topic / EventBridge"]
    SNS -->|"Filter: ORDER_PAID"| Q1["SQS: Billing Worker"]
    SNS -->|"Filter: all events"| Q2["SQS: Notification Worker"]
    SNS -->|"Archive Rule"| S3[("S3 Audit Lake")]
    Q1 -->|"Failure > 3x"| DLQ["SQS DLQ + Alarm"]
```

---

## 2. Apache Kafka Internals: Partitions, Offsets & Zero-Copy I/O

Most brokers choke at high throughput because they treat disk I/O like a bottleneck to hide from and copy every byte multiple times between kernel and user space. Apache Kafka flips that script to process millions of records per second on commodity hardware through three pillars: partitions, offsets, and zero-copy I/O. Topics split into append-only partitions for parallel writes, while lightweight consumer offsets avoid per-message broker tracking. Most critically, zero-copy I/O via the OS sendfile system call streams bytes directly from the page cache to the network socket, bypassing application memory entirely to keep CPU overhead near zero.

```
+---------------------------------------------------------------------------------------------------+
| KAFKA ZERO-COPY OS NETWORK TRANSFER ARCHITECTURE                                                  |
|                                                                                                   |
| TRADITIONAL DATA PATH (4 Context Switches + 4 Buffer Copies):                                     |
| Disk File ──► OS PageCache ──► App Heap Buffer ──► Socket Buffer ──► NIC Buffer ──► Network       |
|                                                                                                   |
| KAFKA ZERO-COPY (sendfile Syscall - 2 Context Switches + Zero CPU Data Copying):                  |
| Disk File ──► OS PageCache ───────────────────────────────────────► NIC Buffer ──► Network       |
|  * CPU never touches user-space memory! Bytes transferred via DMA directly from OS PageCache.     |
+---------------------------------------------------------------------------------------------------+
```

### Kafka Partitioning & Consumer Group Rebalancing

```
+---------------------------------------------------------------------------------------------------+
| TOPIC PARTITIONS & CONSUMER GROUP ASSIGNMENT                                                      |
|                                                                                                   |
| Topic: "orders" (4 Partitions)                                                                    |
| ┌───────────────┐ ┌───────────────┐ ┌───────────────┐ ┌───────────────┐                           |
| │  Partition 0  │ │  Partition 1  │ │  Partition 2  │ │  Partition 3  │                           |
| └───────┬───────┘ └───────┬───────┘ └───────┬───────┘ └───────┬───────┘                           |
|         │                 │                 │                 │                                   |
|         ▼                 ▼                 ▼                 ▼                                   |
| ┌───────────────────────────────┐   ┌───────────────────────────────┐                             |
| │  Consumer Group A - Worker 1  │   │  Consumer Group A - Worker 2  │                             |
| │  (Reads Partition 0 & 1)      │   │  (Reads Partition 2 & 3)      │                             |
| └───────────────────────────────┘   └───────────────────────────────┘                             |
|                                                                                                   |
| * Number of active concurrent workers in a group is BOUNDED by total partitions (Max 4 workers).  |
| * Adding a 5th worker leaves it IDLE in standby.                                                  |
+---------------------------------------------------------------------------------------------------+
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

---

## 3. Message Delivery Semantics: Exactly-Once Processing (EOS)

```
+---------------------------------------------------------------------------------------------------+
| DELIVERY SEMANTIC GUARANTEES                                                                      |
|                                                                                                   |
| 1. At-Most-Once:                                                                                  |
|    - Producer sends without ACK (acks=0), or Consumer commits offset BEFORE processing.           |
|    - Message loss possible during crash. Zero duplicates.                                         |
|                                                                                                   |
| 2. At-Least-Once (Default Production Standard):                                                   |
|    - Producer requires all ISR ACKs (acks=all). Consumer commits offset AFTER processing.         |
|    - Zero message loss. Network retries can cause duplicate deliveries.                           |
|                                                                                                   |
| 3. Exactly-Once Processing (Idempotency + Deduplication):                                         |
|    - Producer: Idempotent Producer (`enable.idempotence=true`, Sequence IDs per batch).          |
|    - Consumer: Atomic storage deduplication key (INSERT ... ON CONFLICT DO NOTHING) or Redis set.|
+---------------------------------------------------------------------------------------------------+
```

### Production Idempotent Consumer Pattern (TypeScript)

```typescript
export async function processOrderEvent(
  db: any, 
  redis: any, 
  event: { eventId: string; orderId: string; amount: number }
): Promise<void> {
  const dedupKey = `event_processed:${event.eventId}`;

  // 1. Atomic Redis check-and-set with 24-hour TTL
  const isNew = await redis.set(dedupKey, 'PROCESSED', 'NX', 'EX', 86400);
  if (!isNew) {
    console.log(`[DUPLICATE EVENT DETECTED] Event ${event.eventId} already processed. Skipping.`);
    return;
  }

  // 2. Execute business logic inside idempotent DB transaction
  await db.transaction(async (trx: any) => {
    await trx('processed_events').insert({ event_id: event.eventId });
    await trx('account_balances')
      .where({ order_id: event.orderId })
      .increment('balance', event.amount);
  });
}
```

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

---

## 4. Event Sourcing & CQRS (Command Query Responsibility Segregation)

```
+---------------------------------------------------------------------------------------------------+
| CQRS + EVENT SOURCING ARCHITECTURE                                                                |
|                                                                                                   |
| [ Write Command: CreateOrder ] ──► [ Command Handler ] ──► [ Event Store: Append-Only Immutable ] |
|                                                                 │ (OrderCreated, Paid, Shipped)   |
|                                                                 ▼                                 |
|                                                    [ Kafka / Event Stream ]                       |
|                                                                 │                                 |
|                                                                 ▼ Asynchronous Projection Worker  |
| [ Read Query: GetOrderDetails ] ◄── [ Elastic / Postgres View ] ◄─────────────────────────────────┘
|  (Optimized denormalized Read Model)                                                              |
+---------------------------------------------------------------------------------------------------+
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["App Services"] -->|"Cache Miss"| Redis["ElastiCache Redis / Valkey"]
    App -->|"Writes"| Primary[("Aurora Primary (Multi-AZ)")]
    App -->|"Heavy Reads"| Replica[("Aurora Read Replicas")]
    Primary -->|"Async Storage Log Shipping"| Replica
```

---

## 5. Real-Time Communication Protocols: Comparison

```
+---------------------------------------------------------------------------------------------------+
| REAL-TIME PROTOCOL SPECTRUM                                                                       |
|                                                                                                   |
| Protocol       | Transport | Directionality    | Connection Overhead | Best Use Case              |
| -------------- | --------- | ----------------- | ------------------- | -------------------------- |
| Polling        | HTTP/1.1  | Half-Duplex       | High (New TCP/TLS)  | Low-frequency batch checks  |
| Long Polling   | HTTP/1.1  | Half-Duplex (Hold)| Medium              | Legacy fallback             |
| Server-Sent    | HTTP/2    | Unidirectional    | Low (Multiplexed)   | Stock Tickers, AI Streaming|
| Events (SSE)   | (TCP)     | (Server -> Client)|                     | LLM Token responses (ChatGPT|
| WebSockets     | TCP       | Full-Duplex Bi-dir| Low (Persistent)    | Chat, Multiplayer gaming   |
| WebTransport   | HTTP/3    | Bi-dir Multiplexed| Ultra-Low (Zero-RTT)| Live video streaming,       |
|                | (QUIC/UDP)| (Unreliable + Rel)|                     | Cloud gaming, VR / AR      |
+---------------------------------------------------------------------------------------------------+
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    U1["User A"] -->|"WSS"| GW1["WS Gateway 1"]
    GW1 -->|"WSS"| U1
    U2["User B"] -->|"WSS"| GW2["WS Gateway 2"]
    GW2 -->|"WSS"| U2
    GW1 -->|"Publish"| Pub["Redis Pub/Sub / Kafka"]
    Pub -->|"Deliver"| GW2
    GW1 --> MsgDB[("Cassandra Message History")]
```
