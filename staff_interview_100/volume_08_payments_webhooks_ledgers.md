# Volume 8: Financial Payments, Webhook Security & Ledgers (Q71 - Q80)
*Targeting Staff / Principal Full-Stack Interviews (Mercor, micro1, FAANG)*
*Candidate Context: Balasubramanian Shanmugham (Payment Gateway Sagas, Detica AML Platform, Factiva Sanctions Screening)*

---

## Question 71: Webhook Cryptographic Verification & Replay Attack Defense
**Interviewer:** *"When handling Stripe or Razorpay payment webhooks, networks drop and gateways retry webhooks up to 72 hours later. How do you design a payment webhook handler that handles out-of-order retries, defends against replay attacks, and ensures account balances are never credited twice?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The moment a payment webhook arrives over the public internet, you must treat it with zero trust—because network retries, replay attacks, and clock drift are guaranteed. We protect our webhook pipeline with three non-negotiable layers. First, cryptographic verification: we parse the timestamp `t` and signature `v1` from the `Stripe-Signature` header, compute an HMAC-SHA256 hash over the raw request body using our shared secret, and reject any mismatch with 400 Bad Request. Second, replay defense: we compare `t` against server time and drop any packet where the delta exceeds 300 seconds, or 5 minutes, blocking captured payment payloads from being replayed. Third, transactional idempotency: before touching balances, we look up the gateway's `event_id` as an `idempotency_key` in `payment_transactions`. If it is already `PROCESSED`, we return HTTP 200 OK immediately; otherwise we insert `PROCESSING` and update the balance inside a single database transaction so any unexpected error rolls back cleanly for future gateway retries."

### Working Java / Spring Boot Payment Webhook Controller
```java
package com.bala.payment;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

@RestController
@RequestMapping("/api/v1/webhooks")
public class PaymentWebhookController {

    private static final String WEBHOOK_SECRET = "whsec_prod_secret_token";

    @PostMapping("/stripe")
    public ResponseEntity<String> handleStripeWebhook(
            @RequestBody String rawPayload,
            @RequestHeader("Stripe-Signature") String signatureHeader) {

        if (!verifySignature(rawPayload, signatureHeader, WEBHOOK_SECRET)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid Signature");
        }

        // Process idempotently
        return ResponseEntity.ok("PROCESSED");
    }

    private boolean verifySignature(String payload, String sigHeader, String secret) {
        try {
            String[] parts = sigHeader.split(",");
            String timestamp = parts[0].split("=")[1];
            String expectedHash = parts[1].split("=")[1];

            long eventTime = Long.parseLong(timestamp);
            if (Math.abs(System.currentTimeMillis() / 1000 - eventTime) > 300) {
                return false; // Replay window exceeded
            }

            String signedPayload = timestamp + "." + payload;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String computedHash = HexFormat.of().formatHex(mac.doFinal(signedPayload.getBytes(StandardCharsets.UTF_8)));

            return MessageDigest.isEqual(computedHash.getBytes(), expectedHash.getBytes());
        } catch (Exception e) {
            return false;
        }
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Hook["Inbound Webhook
(X-Signature + X-Timestamp + EventId)"] --> TS{"Age < 300s?"}
    TS -->|"No (Stale)"| R401["Reject 401"]
    TS -->|"Yes"| HMAC["Verify HMAC-SHA256 (Constant-Time)"]
    HMAC -->|"Mismatch"| R401
    HMAC -->|"Valid"| Dedup{"SETNX EventId in Redis?"}
    Dedup -->|"Duplicate"| OK["200 OK (No-Op)"]
    Dedup -->|"First Seen"| Enq["Enqueue Kafka / SQS -> 202 Accepted"]
```

---

## Question 72: Double-Entry Bookkeeping Ledger Database Schema
**Interviewer:** *"Why is storing user money as a single mutable column (`balance INT`) in a `users` table a catastrophic anti-pattern in financial engineering? How do you design an immutable double-entry bookkeeping ledger in PostgreSQL?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most developers start a wallet system with one mutable column—`UPDATE users SET balance = balance + 50 WHERE id = 101`—and in reality, that single number cannot survive a financial audit. If a process crashes mid-flight or a race condition hits, you lose all history of where money came from, who authorized it, and why it moved. That is why financial engineering relies on Double-Entry Bookkeeping, where money is never created or destroyed: every event writes an equal Debit and Credit so the net balance change is always zero. Our schema separates `accounts` (Cash, Accounts Receivable, User Wallets), `transactions` (business events like Order #9021), and append-only `journal_entries`. Records are never updated or deleted; mistakes get a compensating reversal transaction. A user's balance is simply `SUM(amount)` across their `journal_entries` for that `account_id`, accelerated by snapshot checkpoints while immutable entries remain our sole source of truth."

### Working PostgreSQL Double-Entry Schema
```sql
CREATE TABLE accounts (
    account_id UUID PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    account_type VARCHAR(32) NOT NULL, -- ASSET, LIABILITY, EQUITY, REVENUE, EXPENSE
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE TABLE transactions (
    transaction_id UUID PRIMARY KEY,
    idempotency_key VARCHAR(128) UNIQUE NOT NULL,
    description TEXT NOT NULL,
    posted_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE TABLE journal_entries (
    entry_id UUID PRIMARY KEY,
    transaction_id UUID NOT NULL REFERENCES transactions(transaction_id),
    account_id UUID NOT NULL REFERENCES accounts(account_id),
    amount NUMERIC(18, 4) NOT NULL, -- Positive for Credit, Negative for Debit
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

-- Constraint: Verify transaction debits equal credits before commit
CREATE OR REPLACE FUNCTION verify_transaction_balance() RETURNS TRIGGER AS $$
BEGIN
    IF (SELECT SUM(amount) FROM journal_entries WHERE transaction_id = NEW.transaction_id) != 0 THEN
        RAISE EXCEPTION 'Transaction unbalanced: sum of debits and credits must equal zero!';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Tx["Payment Capture $100"] --> Entry["Single ACID TX (SUM Debits == SUM Credits)"]
    Entry --> D1["Account_Buyer: DEBIT $100"]
    Entry --> C1["Account_Escrow: CREDIT $97"]
    Entry --> C2["Account_Fee: CREDIT $3"]
    D1 --> Bal["Materialized Balance"]
    C1 --> Bal
    C2 --> Bal
```

---

## Question 73: Idempotency Key Architecture: Preventing Double Charges
**Interviewer:** *"A customer clicks 'Pay $100'. Their browser establishes an HTTP connection, the payment gateway charges their credit card, but the return network packet drops. The customer's browser shows a timeout, and they click 'Pay $100' again. How does an Idempotency Key architecture prevent them from being billed twice?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Picture a customer tapping Pay twice on flaky mobile Wi-Fi: the client knows it sent the request, but cannot know whether the server charged the card or crashed before replying. To solve this Network Uncertainty Problem, we pair client-generated idempotency keys with Redis and PostgreSQL. When the checkout modal opens, the frontend generates a UUIDv4 `Idempotency-Key` in the HTTP POST header. At the API Gateway, Redis executes an atomic lock: `SET lock:idempotency:{key} 'PROCESSING' NX EX 120`. If another retry arrives while `PROCESSING` is active, the gateway immediately returns HTTP 409 Conflict ("Payment in progress"). Next, we check PostgreSQL: if that key already committed, we return the cached historical HTTP 200 receipt without touching the bank. If it is new, we charge the gateway, persist the transaction in PostgreSQL, and mark the Redis key `COMPLETED` with the serialized response—guaranteeing zero duplicate charges on any retry."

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

## Question 74: Asynchronous Webhooks Arriving Before Frontend Redirects
**Interviewer:** *"After completing 3D-Secure credit card verification, the customer's browser redirects back to `/checkout/success`. Concurrently, the payment gateway emits an asynchronous server-to-server webhook. Because mobile redirects are slow, the webhook arrives first; or conversely, the redirect arrives first. How do you reconcile these two asynchronous notification paths?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is how I frame checkout race conditions for leadership: the browser redirect is just a navigation hint, never the source of truth. In Stripe Checkout or 3D-Secure, the customer's redirect to `/checkout/success?session_id=cs_123` and the server-to-server `checkout.session.completed` webhook travel separate network paths, so either can win the race. We handle this with a State Machine and Optimistic Polling. Only the cryptographic webhook is authoritative: it transitions the order from `PENDING` to `PAID` and provisions tickets or entitlements. Because an attacker can easily type the success URL directly, the frontend never trusts query parameters. Instead, it calls `GET /api/orders/{sessionId}`. If the webhook already landed, the receipt renders immediately; if the order is still `PENDING` during that 1 to 2 second gateway lag, TanStack Query renders a "Confirming your payment..." skeleton and polls every 1 second for up to 5 attempts until the webhook commits."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Hook["Inbound Webhook
(X-Signature + X-Timestamp + EventId)"] --> TS{"Age < 300s?"}
    TS -->|"No (Stale)"| R401["Reject 401"]
    TS -->|"Yes"| HMAC["Verify HMAC-SHA256 (Constant-Time)"]
    HMAC -->|"Mismatch"| R401
    HMAC -->|"Valid"| Dedup{"SETNX EventId in Redis?"}
    Dedup -->|"Duplicate"| OK["200 OK (No-Op)"]
    Dedup -->|"First Seen"| Enq["Enqueue Kafka / SQS -> 202 Accepted"]
```

---

## Question 75: Real-Time Anti-Money Laundering (AML) Rules Engines (Detica Heritage)
**Interviewer:** *"On your resume at Digital Harbor / Detica, you built Watchlist and Scenario Manager modules for an anti-money laundering platform integrating Factiva screening. How do you detect transaction velocity spikes (e.g. 5 transactions under $9,999 within 30 minutes to avoid the $10,000 CTR reporting threshold) in real time?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "In anti-money laundering, criminals rarely deposit huge sums at once—instead, they practice Structuring, or Smurfing, splitting cash into transfers like four $9,500 deposits in 30 minutes to stay just below the $10,000 Currency Transaction Report threshold. At Detica, I built real-time scenario rules engines to catch that behavior using stream processing with sliding time windows. Rather than running slow SQL aggregations over millions of historical rows, every transaction appends its timestamp and `txId:amount` into a Redis Sorted Set keyed at `aml:velocity:{customerId}` via `ZADD`. In under 1 millisecond, `ZREMRANGEBYSCORE` trims entries older than 30 minutes—1,800,000 milliseconds—and `ZRANGE` fetches the active window. If our rule sees at least 3 transactions, all between $9,000 and $10,000, totaling over $25,000, the Scenario Manager automatically opens an AML Suspicious Activity Report case, flags the customer account for manual review, and holds the transaction."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Pay["Inbound Payment / Entity"] --> Norm["Normalize + Transliterate"]
    Norm --> Match["Fuzzy + Exact Match vs OFAC / Factiva"]
    Match -->|"Score > Threshold"| Hold["Hold Payment + Open Compliance Case"]
    Match -->|"Clear"| Settle["Release Settlement < 50ms"]
```

---

## Question 76: Handling Partial Refunds & Automated Dispute State Machines
**Interviewer:** *"A customer places a $300 order consisting of 3 items ($100 each). They return item 1 (partial refund), item 2 is charged back by the credit card issuer as fraud, and item 3 is kept. How do you design an order and payment state machine that models partial refunds and chargeback disputes without balance corruption?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The real bottleneck in order modeling is treating a multi-item purchase as a single binary status like `PAID` or `REFUNDED`—the moment partial refunds and chargebacks collide, that model breaks. We decouple the order into an Item-Level State Machine backed by a Multi-Entry Ledger, tracking each line item independently as `RETURNED_REFUNDED`, `DISPUTED_CHARGEBACK`, or `DELIVERED_SETTLED`. When a $100 partial refund arrives via `charge.refunded` for Item 1, our ledger credits the User Account $100, debits the Merchant Settlement Account $100, and updates `refunded_amount = 100.00`. When Item 2 triggers a `charge.dispute.created` webhook, the network claws back $100 plus a $15 dispute fee: Item 2 moves to `DISPUTED`, the ledger debits $100 from Merchant Escrow to the Network and $15 Dispute Expense to the Merchant, and opens an automated dispute case with an evidence deadline. Winning credits $100 back; losing marks `CHARGEBACK_LOST`, while the parent order dynamically derives `PARTIALLY_REFUNDED_UNDER_DISPUTE`."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Tx["Payment Capture $100"] --> Entry["Single ACID TX (SUM Debits == SUM Credits)"]
    Entry --> D1["Account_Buyer: DEBIT $100"]
    Entry --> C1["Account_Escrow: CREDIT $97"]
    Entry --> C2["Account_Fee: CREDIT $3"]
    D1 --> Bal["Materialized Balance"]
    C1 --> Bal
    C2 --> Bal
```

---

## Question 77: Two-Phase Commit (2PC) vs Saga: The Distributed Locking Trap
**Interviewer:** *"Why does using Two-Phase Commit (2PC / XA Transactions) across microservices in a banking application create catastrophic latency and thread exhaustion during network partitions, and how does the Saga pattern solve this?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Two-Phase Commit sounds reassuring in a textbook—in modern microservices, it is a distributed locking trap. 2PC relies on a central Coordinator running a Prepare Phase and a Commit Phase across database cohorts, which makes it a blocking protocol. During Prepare, every participating database runs local SQL and acquires exclusive row locks on those accounts, holding them hostage until the Coordinator broadcasts Commit. If a network partition hits or the Coordinator crashes in between, cohorts sit in limbo: they cannot commit or abort, and those row locks stay locked. Every other customer trying to transfer funds or check balances on those accounts immediately blocks, saturating connection pools and cascading into a platform-wide outage. The Saga Pattern eliminates distributed locks altogether. Each service commits its local transaction and releases locks in under 5 milliseconds; if a downstream step fails, compensating events reverse the action—for example, issuing a refund—trading immediate consistency for eventual consistency and 100x higher availability."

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

## Question 78: Database Deadlock Detection in Concurrent Balance Transfers
**Interviewer:** *"Thread 1 transfers $50 from Account A to Account B. Thread 2 transfers $30 from Account B to Account A simultaneously. Both execute `SELECT ... FOR UPDATE`. The database detects a deadlock and aborts one transaction. How do you prevent deadlocks in financial transfers?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Two concurrent transfers moving money in opposite directions between the same two accounts will deadlock your database in one second. Thread 1 runs `SELECT balance FROM accounts WHERE id = 'A' FOR UPDATE` to lock Account A, while Thread 2 locks Account B. Next, Thread 1 waits on Account B and Thread 2 waits on Account A until PostgreSQL's deadlock detector wakes after `deadlock_timeout`—typically 1 second—and kills one transaction with `deadlock detected`. Rather than retrying failures, we eliminate circular wait entirely with one invariant: Global Lock Ordering by Primary Key. Regardless of who is sender or receiver, application code compares `accountA.compareTo(accountB)` and always locks the ascending alphanumeric Account ID first, then the second. Because both threads request Account A before Account B, Thread 2 blocks cleanly on its very first statement before holding any lock, making deadlocks mathematically impossible."

```java
String firstLock = accountA.compareTo(accountB) < 0 ? accountA : accountB;
String secondLock = accountA.compareTo(accountB) < 0 ? accountB : accountA;

lockAccount(firstLock);
lockAccount(secondLock);
```


### Working Java Lock-Ordering Transfer Service
```java
package com.bala.payment;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;

@Service
public class DeadlockFreeTransferService {
    private final JdbcTemplate jdbcTemplate;

    public DeadlockFreeTransferService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void transferFunds(String fromAcc, String toAcc, BigDecimal amount) {
        // Enforce deterministic global lock order
        String first = fromAcc.compareTo(toAcc) < 0 ? fromAcc : toAcc;
        String second = fromAcc.compareTo(toAcc) < 0 ? toAcc : fromAcc;

        // 1. Lock in sorted order (prevents circular wait deadlocks)
        jdbcTemplate.queryForObject("SELECT account_id FROM accounts WHERE account_id = ? FOR UPDATE", String.class, first);
        jdbcTemplate.queryForObject("SELECT account_id FROM accounts WHERE account_id = ? FOR UPDATE", String.class, second);

        // 2. Execute atomic balance transfer
        jdbcTemplate.update("UPDATE accounts SET balance = balance - ? WHERE account_id = ?", amount, fromAcc);
        jdbcTemplate.update("UPDATE accounts SET balance = balance + ? WHERE account_id = ?", amount, toAcc);
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Query["SELECT ... WHERE tenant_id=? AND status='OPEN'"] --> Opt["Postgres Query Planner"]
    Opt -->|"No Index"| Seq["Seq Scan (High Disk I/O)"]
    Opt -->|"Partial Covering Index"| Idx["Index Only Scan (Fast)"]
    MVCC["MVCC Tuples (xmin/xmax)"] -->|"Autovacuum Reclaims Dead Tuples"| Opt
```

---

## Question 79: Automated Daily Financial Reconciliation Cron Jobs
**Interviewer:** *"Every night at 02:00 UTC, your financial platform runs an automated reconciliation job comparing internal database transaction ledgers against Stripe/bank settlement CSV reports. How do you design an audit reconciliation job that isolates discrepancies down to the cent across millions of transactions?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "When you process millions of transactions, discrepancies are inevitable—a dropped bank callback leaves a charge settled on Stripe while your database shows pending, or currency rounding introduces 1-cent drift. We catch every gap automatically with a three-way Daily Financial Reconciliation Engine. At 02:00 UTC, a scheduler pulls the prior day's settlement report—either a Stripe Balance Transaction CSV or an MT940 bank statement—via SFTP or API into `external_settlement_staging`. Next, a SQL batch job executes a Full Outer Join between internal `journal_entries` and `external_settlement_staging` on `payment_gateway_ref` to surface missing records or non-zero `variance`. Missing internal entries trigger an automatic gateway re-query to update the ledger; entries missing at the bank raise an immediate fraud or failure alert; and fee or rounding variances route to the Finance Reconciliation Dashboard. Finally, a cryptographically signed audit summary is archived for compliance."

   ```sql
   SELECT
     COALESCE(i.tx_id, e.external_id) AS tx_ref,
     i.amount AS internal_amt,
     e.amount AS external_amt,
     (COALESCE(i.amount, 0) - COALESCE(e.amount, 0)) AS variance
   FROM internal_entries i
   FULL OUTER JOIN external_settlement_staging e
     ON i.gateway_ref = e.external_id
   WHERE i.amount != e.amount OR i.tx_id IS NULL OR e.external_id IS NULL;
   ```


#### Visual Architecture / Flow

```mermaid
flowchart LR
    State["setState / Input"] --> Sched["Scheduler (Sync vs Transition Lane)"]
    Sched --> Render["Render Phase (Interruptible)
Build workInProgress Tree"]
    Render --> Commit["Commit Phase (Sync)
Swap current <-> workInProgress + DOM"]
```

---

## Question 80: High-Concurrency Wallet Updates: OCC vs Pessimistic Locks
**Interviewer:** *"A viral flash-sale wallet service processes 10,000 balance deductions per second. Compare Optimistic Concurrency Control (OCC via `@Version`) against Pessimistic Locking (`SELECT FOR UPDATE`). At what contention threshold does OCC degrade, and how do you achieve peak throughput?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Choosing between Optimistic Concurrency Control and Pessimistic Locking comes down to one variable: write contention density. OCC reads without locking and updates with a version check, `WHERE id = :id AND version = :oldVersion`. Across 10,000 different user wallets, OCC has zero lock overhead and maximum throughput. Yet on a hot shared merchant wallet hit by 5,000 concurrent deductions, 1 transaction succeeds while 4,999 abort with `OptimisticLockException`, sparking exponential retry storms that melt CPU. Pessimistic locking via `SELECT FOR UPDATE` avoids wasted CPU aborts by queuing deterministically, but under heavy traffic those queues exhaust connection pools and starve threads. So to handle 10,000 updates per second on ultra-high-contention wallets, we bypass raw database locking altogether: we execute atomic `decrby` Lua scripts inside an in-memory Redis queue and stream net balance changes asynchronously to PostgreSQL in batched background intervals."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Opt["Optimistic Locking
(version column + Retry on Conflict)"] -->|"Low Contention / High Read"| Commit["Commit If version Unchanged"]
    Pess["Pessimistic Locking
(SELECT FOR UPDATE / SKIP LOCKED)"] -->|"High Contention / Seat or Inventory"| Serial["Serialize Row Access in DB"]
```
