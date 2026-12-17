# Volume 2: High-Volume Distributed Ticketing, Sagas & Race Conditions (Q11 - Q20)
*Targeting Staff / Principal Full-Stack Interviews (Mercor, micro1, FAANG)*
*Candidate Context: Balasubramanian Shanmugham (Bahwan CyberTek 1M Users/Day Train Ticketing Architecture, Kafka Event-Driven Sagas, Redis)*

---

## Question 11: Provisional Seat Reservation Under 50,000-User Burst
**Interviewer:** *"When a high-demand train schedule opens, 50,000 users click 'Book Seat 42A' within the same second. If you use standard relational transactions with `SELECT ... WHERE status = 'AVAILABLE'`, the database locks up and double bookings happen. How did you architect the seat reservation system to guarantee zero double bookings and sub-10ms response times?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Picture fifty thousand fans clicking the exact same seat at nine in the morning—if that burst hits PostgreSQL first, your database dies in seconds. Optimistic locking with a `version` column creates massive retry storms where 49,999 transactions abort under deadlocks and rollback overhead. For our 1M daily user platform, I decoupled the Provisional Seat Hold from the Final Financial Booking by placing an atomic Redis reservation layer in front of PostgreSQL.
>
> Every seat request executes `SET seat:{train_id}:{seat_no} {user_id} NX EX 600`. Because Redis runs on a single-threaded event loop, exactly one user claims the 10-minute `EX 600` hold via `NX`, while the other 49,999 fail cleanly in under 2 milliseconds with zero database load.
>
> That lock emits a Kafka event to start Saga checkout orchestration: if payment succeeds, an async consumer writes the final ticket to PostgreSQL and clears the hold; if payment fails or times out, a `SeatHoldReleasedEvent` deletes the Redis key. To guard against split-second Redis failover before replication syncs, PostgreSQL enforces a final uniqueness constraint on `(train_id, seat_no, travel_date)`."

### Working Java Code
```java
package com.bala.ticketing.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.Collections;
import java.util.UUID;

@Service
public class SeatReservationService {
    private final StringRedisTemplate redisTemplate;

    public SeatReservationService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public String holdSeat(String trainId, String seatId, String userId) {
        String lockKey = String.format("seat:%s:%s", trainId, seatId);
        String reservationToken = UUID.randomUUID() + ":" + userId;

        // Atomic SET if Not Exists with 10-minute TTL
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(lockKey, reservationToken, Duration.ofMinutes(10));

        return Boolean.TRUE.equals(acquired) ? reservationToken : null;
    }

    public boolean releaseSeat(String trainId, String seatId, String reservationToken) {
        String lockKey = String.format("seat:%s:%s", trainId, seatId);
        String luaScript = 
            "if redis.call('get', KEYS[1]) == ARGV[1] then " +
            "    return redis.call('del', KEYS[1]) " +
            "else " +
            "    return 0 " +
            "end";

        DefaultRedisScript<Long> script = new DefaultRedisScript<>(luaScript, Long.class);
        Long result = redisTemplate.execute(script, Collections.singletonList(lockKey), reservationToken);
        return result != null && result > 0;
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

---

## Question 12: Event-Driven Kafka Saga Choreography on Payment Failure
**Interviewer:** *"In your ticketing system, after a seat is held, the payment service times out or the bank declines the transaction. Walk me through your Kafka event-driven Saga choreography: what events are emitted, how do you handle out-of-order Kafka messages, and how do you prevent ghost tickets?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "In distributed payments, Two-Phase Commit is a non-starter—you cannot hold database locks hostage while waiting on external gateways like Stripe or Visa. Instead, we run an Event-Driven Choreography Saga protected by idempotency gates. When a user pays, the Booking Service emits `PaymentInitiatedEvent`. If the Payment Service hits insufficient funds, a decline, or a gateway timeout, it immediately publishes `PaymentFailedEvent` with `bookingId`, `seatId`, and a correlation ID to Kafka. The Inventory Service consumes it, evicts the provisional Redis hold, and marks the booking `CANCELLED_PAYMENT_FAILED`. Because Kafka guarantees at-least-once delivery, services must survive duplicate events and out-of-order arrivals—such as `PaymentFailedEvent` landing before `BookingCreatedEvent` during consumer group rebalancing. We enforce two safeguards. First, idempotent consumers record every `event_id` in an `idempotent_events_processed` table inside a local database transaction, skipping duplicates cleanly. Second, strict State Machine Ordering Guards (`PENDING -> RESERVED -> PAID` or `CANCELLED`) reject invalid forward transitions or persist a compensation marker so a delayed payment success can never mint a ghost ticket."

### Working TypeScript / Node.js Code
```typescript
import { EachMessagePayload } from 'kafkajs';
import { Pool } from 'pg';

interface PaymentFailedEvent {
  eventId: string;
  bookingId: string;
  trainId: string;
  seatId: string;
  reason: string;
}

export class BookingSagaCompensationConsumer {
  constructor(private pgPool: Pool) {}

  async handlePaymentFailure(payload: EachMessagePayload) {
    const raw = payload.message.value?.toString();
    if (!raw) return;
    const event: PaymentFailedEvent = JSON.parse(raw);
    const client = await this.pgPool.connect();

    try {
      await client.query('BEGIN');

      // Idempotency verification
      const check = await client.query('SELECT 1 FROM processed_events WHERE event_id = $1', [event.eventId]);
      if (check.rowCount && check.rowCount > 0) {
        await client.query('ROLLBACK');
        return; // Already processed
      }

      // Safe state machine update
      await client.query(
        `UPDATE bookings 
         SET status = 'CANCELLED', cancellation_reason = $1, updated_at = NOW() 
         WHERE booking_id = $2 AND status != 'CONFIRMED'`,
        [event.reason, event.bookingId]
      );

      await client.query(
        'INSERT INTO processed_events (event_id, event_type, processed_at) VALUES ($1, $2, NOW())',
        [event.eventId, 'PAYMENT_FAILED']
      );

      await client.query('COMMIT');
    } catch (err) {
      await client.query('ROLLBACK');
      throw err; // Trigger Kafka redelivery
    } finally {
      client.release();
    }
  }
}
```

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

## Question 13: Out-of-Order Event Arrival in Distributed Booking
**Interviewer:** *"In a distributed Kafka event-driven system with multiple partitions, network retries cause an `InventoryReleasedEvent` to arrive BEFORE the `BookingCreatedEvent`. How do you design state machines to handle reverse out-of-order arrival without corrupting business state?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "One of the nastiest bugs in event-driven systems happens when a cancellation arrives three seconds before the creation. Across multi-partition Kafka topics, network retries and consumer restarts guarantee that events will occasionally land out of order. We solve this using Causal State Versioning with Tombstone Pre-commit markers. Every event carries a monotonically increasing entity version, such as `version: 2`. When a consumer receives `InventoryReleasedEvent` at version 2 before `BookingCreatedEvent` at version 1 has arrived, it does not fail or create an orphan record—it writes a Pending Pre-Cancellation Tombstone in PostgreSQL: `INSERT INTO bookings (booking_id, status, highest_seen_version) VALUES (:id, 'CANCELLED_PRE_RELEASE', 2)`. Three seconds later, when the delayed `BookingCreatedEvent` arrives at version 1, the consumer sees `incoming_version (1) < current_state_version (2)`, stores the metadata, and keeps the status locked at `CANCELLED`. That monotonic lattice guarantees a late creation event can never resurrect a canceled booking."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

---

## Question 14: High-Concurrency Ticket Issuance via `SKIP LOCKED`
**Interviewer:** *"When a background worker fleet processes thousands of confirmed bookings to generate official PDF tickets and QR codes, multiple worker pods poll the database table. Using simple `SELECT ... FOR UPDATE` causes workers to block each other. How does `FOR UPDATE SKIP LOCKED` eliminate worker lock contention?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most engineers assume a relational table cannot act as a high-throughput parallel job queue—in reality, two SQL keywords change everything. With standard pessimistic locking (`SELECT * FROM bookings WHERE status = 'PENDING_TICKET' LIMIT 10 FOR UPDATE`), scaling to 20 background worker threads backfires: worker 1 locks the first 10 rows, and workers 2 through 20 immediately block waiting for worker 1 to commit those exact same 10 rows, serializing your entire pipeline. By switching to PostgreSQL `SELECT booking_id FROM bookings WHERE status = 'PENDING_TICKET' ORDER BY created_at ASC LIMIT 10 FOR UPDATE SKIP LOCKED`, the query engine locks the first 10 unreserved rows for worker 1 and instructs every concurrent worker to skip past locked rows and immediately claim the next 10 available rows. With zero lock contention, a single relational table scales linearly as an atomic work queue across dozens of worker pods."

```sql
SELECT booking_id
FROM bookings
WHERE status = 'PENDING_TICKET'
ORDER BY created_at ASC
LIMIT 10
FOR UPDATE SKIP LOCKED;
```


### Working SQL & Spring Data Batch Worker
```java
package com.bala.ticketing.worker;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Component
public class TicketGenerationWorker {
    private final JdbcTemplate jdbcTemplate;

    public TicketGenerationWorker(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Scheduled(fixedDelay = 200)
    @Transactional
    public void processPendingTickets() {
        // Atomic acquisition skipping locked rows
        String selectSql = 
            "SELECT booking_id FROM bookings " +
            "WHERE status = 'PAID' AND ticket_generated = false " +
            "ORDER BY created_at ASC " +
            "LIMIT 50 " +
            "FOR UPDATE SKIP LOCKED";

        List<String> bookingIds = jdbcTemplate.queryForList(selectSql, String.class);
        if (bookingIds.isEmpty()) return;

        for (String id : bookingIds) {
            generatePdfAndQr(id);
            jdbcTemplate.update("UPDATE bookings SET ticket_generated = true WHERE booking_id = ?", id);
        }
    }

    private void generatePdfAndQr(String bookingId) {
        // Fast QR code generation and PDF upload
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Opt["Optimistic Locking
(version column + Retry on Conflict)"] -->|"Low Contention / High Read"| Commit["Commit If version Unchanged"]
    Pess["Pessimistic Locking
(SELECT FOR UPDATE / SKIP LOCKED)"] -->|"High Contention / Seat or Inventory"| Serial["Serialize Row Access in DB"]
```

---

## Question 15: Mitigating Read-Replica Lag on Booking Confirmation
**Interviewer:** *"After a passenger completes payment, the application immediately redirects them to `/booking/confirmation/{id}`. Due to asynchronous PostgreSQL replication lag (e.g. 200ms lag), the read replica returns HTTP 404 'Booking Not Found', causing user panic. How do you eliminate read-replica lag issues in full-stack architectures?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Imagine paying for a ticket and immediately landing on a confirmation screen that says 'Booking Not Found'—that is asynchronous read-replica lag breaking customer trust. When writes hit the primary database and reads hit replicas over PostgreSQL streaming replication, a 50ms to 500ms lag leaves replicas returning 404 or stale 'Pending' states. We solve this Read-Your-Own-Writes problem with a three-tier routing strategy. First, Session-Level Replication Sticky Routing sets a secure cookie or `X-Write-Timestamp` header after any primary mutation; for the next 5 seconds, the API gateway pins that session's read queries straight to the Primary Database. Second, Client-Side Cache Hydration in Next.js uses TanStack Query `setQueryData` to populate the confirmation screen directly from the mutation response with zero extra round-trip. Third, for critical services, the gateway checks the transaction's PostgreSQL Log Sequence Number (LSN) and waits up to 100ms for a lagging replica to catch up or falls back to primary."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["App Services"] -->|"Cache Miss"| Redis["ElastiCache Redis / Valkey"]
    App -->|"Writes"| Primary[("Aurora Primary (Multi-AZ)")]
    App -->|"Heavy Reads"| Replica[("Aurora Read Replicas")]
    Primary -->|"Async Storage Log Shipping"| Replica
```

---

## Question 16: Distributed Clock Drift in Provisional Seat Expiries
**Interviewer:** *"Your system uses a 10-minute provisional seat hold. Server A's clock drifts forward by 2 minutes, while Server B's clock drifts backward by 1 minute. Server A prematurely releases the seat while Server B believes the user still has 3 minutes to pay. How do you defend distributed workflows against NTP clock drift?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is a hard-earned rule for distributed systems: never trust two servers to agree on the exact wall-clock time. Relying on `System.currentTimeMillis()` across nodes for seat expirations breaks under NTP clock skew, leap seconds, and virtualized hypervisor pauses. We eliminate distributed wall-clock assumptions with two controls. First, instead of calculating `now + 600000ms` in application code, we pass a relative TTL directly to Redis with `SET key val EX 600`. Redis tracks expiration using its own single-node internal monotonic clock, so even if Node A and Node B drift by 5 minutes, the hold expires at exactly 600 monotonic seconds. Second, before charging a card, the Payment Service runs an authoritative Lua check (`redis.call('get', KEYS[1])`) on the Redis cluster and aborts if the hold has expired. Underlying hosts on AWS and OpenShift also sync with Amazon Time Sync Service—backed by atomic clocks, satellite links, and Chrony—bounding physical drift below 1 millisecond across zones."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant A as Server A (clock +2 min)
    participant R as Redis (single time source)
    participant B as Server B (clock -1 min)
    A->>R: SET seat:12A hold NX PX 600000
    R-->>A: OK (expiry owned by Redis TTL)
    B->>R: GET seat:12A
    R-->>B: Held (TTL 540s remaining)
    Note over A,B: Local clocks never decide expiry
    R-->>R: TTL reaches 0, key evicted
    B->>R: SET seat:12A hold NX PX 600000
    R-->>B: OK (seat re-offered exactly once)
```

---

## Question 17: Resilience4j Circuit Breakers for External Rail APIs
**Interviewer:** *"Your passenger booking flow integrates with an external government railway verification API. During peak hours, their API latency degrades from 200ms to 12 seconds, causing your Spring Boot connection threads to back up and crash your entire ticketing portal. How do you configure Resilience4j circuit breakers, timeouts, and fallback queues?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Picture one sluggish government partner API quietly dragging down your entire checkout platform—that is a textbook cascading failure when unisolated downstream calls exhaust upstream threads and sockets. We contain the blast radius using Resilience4j TimeLimiter, Bulkhead, and Circuit Breaker patterns together. First, TimeLimiter enforces a strict 1.5-second budget per external call, aborting hangs immediately with a `TimeoutException`. Second, a `ThreadPoolBulkhead` walls off those calls inside a dedicated 20-thread pool, so even a total partner outage leaves core ticketing threads untouched. Third, a Circuit Breaker monitors a 100-request sliding window: if 50% fail or time out, it trips from `CLOSED` to `OPEN`, fast-failing calls in under 1 millisecond without touching the network. After a `waitDurationInOpenState` of 10 seconds, `HALF_OPEN` lets 10 trial requests through to decide whether to close or re-open. While open, Graceful Fallback routes passengers to an async queue or cached verification data so tentative holds proceed while workers verify later."

### Working Java / Spring Boot Configuration
```java
package com.bala.ticketing.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.Duration;

@Configuration
public class ResilienceConfig {

    @Bean
    public CircuitBreaker externalRailCircuitBreaker() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .failureRateThreshold(50.0f) // Trip if 50% fail
                .slowCallRateThreshold(50.0f) // Trip if 50% are slow
                .slowCallDurationThreshold(Duration.ofMillis(1500)) // > 1.5s is slow
                .slidingWindowSize(100)
                .minimumNumberOfCalls(20)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(10)
                .build();

        return CircuitBreaker.of("railGovApi", config);
    }

    @Bean
    public TimeLimiter externalRailTimeLimiter() {
        return TimeLimiter.of("railGovApi", TimeLimiterConfig.custom()
                .timeoutDuration(Duration.ofMillis(1500))
                .build());
    }
}
```

#### Visual Architecture / Flow

```mermaid
stateDiagram-v2
    [*] --> CLOSED
    CLOSED --> OPEN: Failure rate exceeds 50 percent
    OPEN --> HALF_OPEN: Wait duration elapsed
    HALF_OPEN --> CLOSED: Permitted probes pass
    HALF_OPEN --> OPEN: Probes fail
```

---

## Question 18: WebSocket Real-Time Train Tracking & Backpressure
**Interviewer:** *"You designed Java socket-based real-time communication for live train movement on your resume. When 100,000 active mobile apps connect to receive GPS coordinate updates every second, slow 3G mobile clients cause server buffer bloating and OOM. How do you handle reactive WebSocket backpressure and cluster broadcast scaling?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The real bottleneck in live GPS broadcasting is not sending updates fast—it is surviving the slowest 3G phone on the network. Streaming coordinates at 1 update per second to 100,000 concurrent mobile WebSocket clients creates two traps: outbound TCP and WebSocket buffers exploding JVM heap when slow clients fall behind, and cross-node broadcast storms. Because passengers only care about where a train is right now—not 10 seconds ago—we apply Reactive Backpressure with Conflation in our Netty and Spring WebSocket pipeline using `onBackpressureBuffer(1, BufferOverflowStrategy.DROP_OLDEST)`. Slow clients automatically drop stale updates in memory, capping every outbound queue at strictly 1 message. To scale across 20 Spring Boot pods without flooding every node, GPS updates flow through a partitioned Kafka topic, clients subscribe to specific `/topic/train/{id}` channels, and pods register active listeners in Redis Pub/Sub so coordinates route only to pods actually serving that train."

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

---

## Question 19: Distributed Tracing with OpenTelemetry & W3C TraceContext
**Interviewer:** *"A passenger's booking request spans 5 microservices (Gateway -> Passenger -> Seat Inventory -> Payment -> Notification) and fails with an intermittent timeout. How do you implement end-to-end distributed tracing using OpenTelemetry and propagate trace context across HTTP and Kafka?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Without distributed tracing, debugging a microservice latency spike is like reading shredded pages from ten separate diaries. We unify observability using OpenTelemetry (OTel) and the W3C TraceContext standard, built around `traceparent` (`00-<32-hex-trace-id>-<16-hex-parent-span-id>-01`) and `tracestate` for vendor routing and filtering tags. When a request hits the API Gateway, it either preserves the inbound trace header or mints a root `trace-id` that stays constant end-to-end. For synchronous REST calls, OTel HTTP client interceptors automatically inject `traceparent` into outgoing headers. Across asynchronous Kafka boundaries where HTTP headers do not exist, our Kafka Producer interceptor writes the trace context into Kafka Record Headers (`record.headers().add('traceparent', ...)`), and OTel Consumer interceptors in the Payment and Notification services extract it to link a child span. All spans stream asynchronously to an OpenTelemetry Collector into Jaeger or Datadog, giving engineers one end-to-end waterfall pinpointing the exact slow query or hop."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["App Services (traceparent)"] -->|"OTLP"| Col["OTel Collector (Tail Sample + PII Scrub)"]
    Col --> Metrics["Prometheus (RED + Burn-Rate Alerts)"]
    Col --> Traces["Tempo / Jaeger Span Waterfall"]
    Logs["Fluent Bit"] --> Loki["Loki / OpenSearch Logs"]
```

---

## Question 20: Handling Abrupt Client Disconnections Mid-Checkout
**Interviewer:** *"A passenger selects seat 24B (holding it via Redis for 10 minutes), enters their credit card, and suddenly closes their browser tab or loses cellular connectivity. How does your system release provisional holds gracefully without forcing other passengers to wait the full 10-minute timeout?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most ticketing platforms lose huge inventory to ghost carts—seats locked for ten full minutes after a shopper has already closed their browser. To reclaim orphaned inventory fast, we use a hybrid Client Heartbeat and Ephemeral Sub-lease Architecture. Instead of granting 10 minutes upfront, Redis opens a 60-second lease: `SET seat:{train}:{seat} {userId} NX EX 60`. While the checkout tab stays open, a lightweight JavaScript worker pings `/api/v1/booking/keep-alive` every 20 seconds, renewing the 60-second TTL up to a hard 10-minute cap. When a user closes the tab cleanly, `navigator.sendBeacon('/api/v1/booking/release', payload)` guarantees the browser delivers a final unload POST to delete the key immediately. And if a phone battery dies or connectivity drops, heartbeats cease; after 60 seconds of silence, Redis evicts the key, a Keyspace Notification (`__keyevent@0__:expired`) fires, and a background worker emits `SeatHoldExpiredEvent` to Kafka—returning the seat to public inventory in 1 minute instead of 10."

### Working JavaScript Frontend Beacon & Heartbeat
```typescript
// React / Next.js Checkout Lifecycle Hook
import { useEffect } from 'react';

export function useSeatHoldKeepAlive(trainId: string, seatId: string, token: string) {
  useEffect(() => {
    // 1. Periodic heartbeat every 20 seconds
    const interval = setInterval(async () => {
      try {
        await fetch('/api/v1/booking/heartbeat', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ trainId, seatId, token })
        });
      } catch (err) {
        console.warn('Heartbeat failed, network down');
      }
    }, 20_000);

    // 2. Unload beacon for immediate tab closure release
    const handleUnload = () => {
      const payload = JSON.stringify({ trainId, seatId, token });
      navigator.sendBeacon('/api/v1/booking/release', payload);
    };

    window.addEventListener('beforeunload', handleUnload);

    return () => {
      clearInterval(interval);
      window.removeEventListener('beforeunload', handleUnload);
    };
  }, [trainId, seatId, token]);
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
