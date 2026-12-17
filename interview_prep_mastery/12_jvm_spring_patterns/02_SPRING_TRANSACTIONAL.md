# 🍃 Spring @Transactional: Mechanics, Propagation, Isolation & Production Traps

This master guide covers **Questions 16 through 30** with deep-dive internal mechanics, 1–2 minute verbal interview pitch scripts, Mermaid architecture diagrams, pros & cons, transaction anomalies, and zero-dependency Java simulation code.

---

## 📑 Spring @Transactional Table of Contents

1. [Q16: How @Transactional Works Internally (AOP, Interceptors, ThreadLocal)](#q16-how-does-transactional-work-internally)
2. [Q17: Why @Transactional Sometimes Does Not Work (Common Gotchas)](#q17-why-does-transactional-sometimes-not-work)
3. [Q18: What Exceptions Trigger Transaction Rollback? (Checked vs Unchecked)](#q18-what-exceptions-trigger-transaction-rollback)
4. [Q19: Difference between REQUIRED and REQUIRES_NEW](#q19-what-is-the-difference-between-required-and-requires_new)
5. [Q20: Explain All Transaction Propagation Types](#q20-explain-all-transaction-propagation-types)
6. [Q21: What is Transaction Isolation? (ACID Foundations)](#q21-what-is-transaction-isolation)
7. [Q22: Explain All Isolation Levels (Read Uncommitted, Read Committed, Repeatable Read, Serializable)](#q22-explain-all-isolation-levels)
8. [Q23: What Causes Dirty Reads?](#q23-what-causes-dirty-reads)
9. [Q24: What Causes Phantom Reads?](#q24-what-causes-phantom-reads)
10. [Q25: Why Should API Calls Be Avoided Inside Transactions?](#q25-why-should-api-calls-be-avoided-inside-transactions)
11. [Q26: What Happens During Nested Transactions (Savepoints)?](#q26-what-happens-during-nested-transactions)
12. [Q27: What is Transaction Synchronization (TransactionSynchronizationManager)?](#q27-what-is-transaction-synchronization)
13. [Q28: How to Debug Transaction Issues in Production](#q28-how-do-you-debug-transaction-issues)
14. [Q29: What is the Self-Invocation Problem?](#q29-what-is-the-self-invocation-problem)
15. [Q30: How Spring Uses Proxies for Transaction Management (JDK Dynamic vs CGLIB)](#q30-how-does-spring-use-proxies-for-transaction-management)

---

### Q16. How does @Transactional work internally?

#### 🎯 1-Minute Verbal Pitch for Interviews
> Underneath a single `@Transactional` annotation lies an AOP-driven dynamic proxy engine that keeps database plumbing out of business logic. When Spring bootstraps a `@Transactional` bean, it wraps it in either a CGLIB or JDK Dynamic Proxy. When a caller invokes that method, the proxy intercepts the call and routes it to `TransactionInterceptor`, which delegates to a `PlatformTransactionManager`—such as `DataSourceTransactionManager` or `JpaTransactionManager`—via `TransactionAspectSupport`. The manager borrows a connection from the `DataSource`, sets `autoCommit = false`, and binds it to the active thread inside `TransactionSynchronizationManager` using a `ThreadLocal` map. Your business method then executes on that thread, automatically sharing that bound connection. If it finishes cleanly, Spring calls `connection.commit()`; if an unhandled `RuntimeException` or `Error` escapes, it triggers `connection.rollback()`, then unbinds the connection and restores `autoCommit`.

#### 🏗️ Internal Interception Sequence Diagram
```mermaid
sequenceDiagram
    autonumber
    participant Client
    participant Proxy as Spring AOP Proxy (CGLIB)
    participant Interceptor as TransactionInterceptor
    participant TM as PlatformTransactionManager
    participant TSM as TransactionSynchronizationManager (ThreadLocal)
    participant Target as Target Service Bean
    participant DB as Database Connection

    Client->>Proxy: invoke placeOrder()
    Proxy->>Interceptor: invokeWithinTransaction()
    Interceptor->>TM: getTransaction(status)
    TM->>DB: setAutoCommit(false)
    TM->>TSM: bindResource(dataSource, connection)
    Interceptor->>Target: placeOrder() (Business Logic)
    Target->>DB: execute INSERT / UPDATE queries
    Target-->>Interceptor: return Success / throw Exception
    alt Normal Completion
        Interceptor->>TM: commit(status)
        TM->>DB: connection.commit()
    else RuntimeException Thrown
        Interceptor->>TM: rollback(status)
        TM->>DB: connection.rollback()
    end
    Interceptor->>TSM: unbindResource(dataSource)
    Interceptor->>DB: connection.close() / return to pool
    Interceptor-->>Client: Result
```

---

### Q17. Why does @Transactional sometimes not work?

#### 🎯 1-Minute Verbal Pitch for Interviews
> Every engineering team eventually hits a phantom commit where `@Transactional` looks right in code review yet silently fails in production. There are five classic culprits. First is self-invocation: calling a `@Transactional` method from inside the same class bypasses the Spring proxy completely. Second is visibility: Spring AOP proxies only intercept `public` methods by default, so `private`, `protected`, or package-private methods are ignored. Third is swallowed exceptions: if a `try-catch` block catches a `RuntimeException` without re-throwing it, the proxy assumes normal completion and issues a `commit()`. Fourth is checked exceptions like `IOException` or `SQLException`, which do not roll back unless you explicitly configure `@Transactional(rollbackFor = Exception.class)`. Fifth is calling an unmanaged instance created with `new OrderService()` instead of a Spring-injected bean. Avoiding these five traps prevents silent data corruption.

#### 💻 Anti-Pattern vs Solution
```java
@Service
public class OrderService {

    // ❌ PITFALL 1: Self-invocation bypasses proxy!
    public void processOrder(Order order) {
        // Direct internal call does NOT go through the proxy; NO transaction is started!
        this.saveOrderWithTx(order);
    }

    @Transactional
    public void saveOrderWithTx(Order order) {
        // ... DB writes ...
    }

    // ❌ PITFALL 2: Exception caught and swallowed -> commit will execute!
    @Transactional
    public void executePayment(Payment p) {
        try {
            chargeCard(p);
        } catch (Exception e) {
            log.error("Payment failed", e); // Transaction will COMMIT because exception was not rethrown!
        }
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Caller["Controller"] -->|"Calls Proxy"| Proxy["TransactionInterceptor (Begin/Commit)"]
    Proxy --> Target["Service Target Bean"]
    Target -->|"this.inner() BYPASSES Proxy"| Pitfall["REQUIRES_NEW Ignored"]
    Fix["Extract Helper Bean"] --> Proxy
```

---

### Q18. What exceptions trigger transaction rollback?

#### 🎯 1-Minute Verbal Pitch for Interviews
> One of Spring's sharpest surprises is that not every exception aborts a database transaction. Following an EJB convention, Spring rolls back by default only for unchecked exceptions—subclasses of `java.lang.RuntimeException`—and `java.lang.Error`. Checked exceptions, like `SQLException`, `IOException`, or custom business exceptions extending `java.lang.Exception`, do not trigger a rollback; Spring actually commits the partial work! As an architect, I enforce explicit `@Transactional(rollbackFor = Exception.class)` on critical boundaries so checked failures roll back safely, while using `noRollbackFor` selectively for benign domain exceptions that should still persist state.

#### ⚖️ Rollback Rule Matrix
| Exception Type | Example | Default Rollback Behavior? | How to Override |
| :--- | :--- | :---: | :--- |
| `RuntimeException` (Unchecked) | `NullPointerException`, `IllegalArgumentException` | **YES (Rollback)** | `noRollbackFor = SpecificException.class` |
| `Error` (Unchecked) | `OutOfMemoryError`, `StackOverflowError` | **YES (Rollback)** | Standard JVM behavior |
| `Exception` (Checked) | `IOException`, `SQLException`, `CustomCheckedException` | **NO (Commits!)** | **`rollbackFor = Exception.class`** |

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["Domain Service"] -->|"Throws Unchecked DomainException"| Advice["@RestControllerAdvice Boundary"]
    Advice -->|"Maps Once"| RFC["RFC 9457 ProblemDetail JSON + Log Once"]
    TWR["try (Resource r = ...)"] -->|"Guaranteed close() Order"| Clean["No Leaked Sockets / Streams"]
```

---

### Q19. What is the difference between REQUIRED and REQUIRES_NEW?

#### 🎯 1-Minute Verbal Pitch for Interviews
> The architectural line between `PROPAGATION_REQUIRED` and `PROPAGATION_REQUIRES_NEW` comes down to blast-radius isolation. `REQUIRED`, Spring's default, joins an active transaction or starts one if none exists, so outer and inner methods share one physical database transaction. The hidden catch is that if the inner method throws an exception, the entire transaction is marked `RollbackOnly`, meaning the outer method cannot commit even if it catches the error. `REQUIRES_NEW`, by contrast, suspends the outer transaction and leases a second database connection to run an independent physical transaction. Once it commits or rolls back, the outer transaction resumes. We pick `REQUIRES_NEW` intentionally for scenarios like audit logging or notification dispatch, where the audit trail must commit even if the primary business transaction fails and rolls back.

#### 🏗️ REQUIRED vs REQUIRES_NEW Execution Flow
```mermaid
flowchart TD
    subgraph REQUIRED_Case ["Propagation: REQUIRED (Single Shared Transaction)"]
        OuterA["Outer Method (Tx 1)"] --> InnerA["Inner Method (Joins Tx 1)"]
        InnerA -->|Throws Exception| RollbackA["Tx 1 Marked RollbackOnly -> Entire Tx Rolls Back"]
    end

    subgraph REQUIRES_NEW_Case ["Propagation: REQUIRES_NEW (Independent Suspended Transactions)"]
        OuterB["Outer Method (Tx 1)"] -->|Suspends Tx 1| InnerB["Inner Method (New Connection: Tx 2)"]
        InnerB -->|Commits Tx 2| ResumeB["Resume Outer Tx 1"]
        ResumeB -->|Outer Tx 1 can Commit or Rollback independently| EndB["Done"]
    end
```

---

### Q20. Explain all transaction propagation types.

#### 🎯 1-Minute Verbal Pitch for Interviews
> Spring's `org.springframework.transaction.annotation.Propagation` enum gives architects seven explicit contracts for how a method interacts with an active transaction. `REQUIRED`, the default, joins an existing transaction or creates a new one. `REQUIRES_NEW` suspends any active transaction and starts a completely independent physical transaction. `SUPPORTS` executes within an active transaction if present, or runs non-transactionally otherwise, whereas `NOT_SUPPORTED` actively suspends the current transaction to execute without one. For strict guardrails, `MANDATORY` demands an active transaction and throws `IllegalTransactionStateException` if none exists, while `NEVER` enforces the opposite—throwing `IllegalTransactionStateException` if an active transaction already exists. Finally, `NESTED` uses JDBC Savepoints inside an existing transaction so an inner failure can roll back partially to the savepoint without failing the outer transaction. Choosing the right mode makes transactional boundaries self-documenting.

#### ⚖️ Propagation Decision Table
| Propagation | Existing Tx Present? | No Existing Tx? | Use Case |
| :--- | :--- | :--- | :--- |
| **`REQUIRED`** | Joins existing Tx | Starts new Tx | Standard business CRUD services. |
| **`REQUIRES_NEW`**| Suspends existing; starts new | Starts new Tx | Independent Audit logging, billing charge attempts. |
| **`SUPPORTS`** | Joins existing Tx | Runs non-transactionally | Read-only search queries that can participate if called from write flow. |
| **`NOT_SUPPORTED`**| Suspends existing | Runs non-transactionally | Heavy read reports or long I/O calls to avoid holding locks. |
| **`MANDATORY`** | Joins existing Tx | **Throws Exception** | Helper DAO methods that must never run outside a transactional boundary. |
| **`NEVER`** | **Throws Exception** | Runs non-transactionally | Operations that strictly conflict with DB locks (e.g., long external sync). |
| **`NESTED`** | Creates DB **Savepoint** | Starts new Tx | Complex workflows where sub-steps can fail and retry without rolling back root. |

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Query["SELECT ... WHERE tenant_id=? AND status='OPEN'"] --> Opt["Postgres Query Planner"]
    Opt -->|"No Index"| Seq["Seq Scan (High Disk I/O)"]
    Opt -->|"Partial Covering Index"| Idx["Index Only Scan (Fast)"]
    MVCC["MVCC Tuples (xmin/xmax)"] -->|"Autovacuum Reclaims Dead Tuples"| Opt
```

---

### Q21. What is transaction isolation?

#### 🎯 1-Minute Verbal Pitch for Interviews
> Transaction Isolation—the 'I' in ACID—is really a dial between strict data correctness and concurrent throughput. It defines how visible one transaction's in-flight modifications are to other concurrent database transactions. Without proper isolation, multi-user systems suffer concurrency anomalies: Dirty Reads, Non-Repeatable Reads, and Phantom Reads. Databases prevent these anomalies using stronger row, table, or predicate locks, or Multi-Version Concurrency Control (MVCC). The architectural trade-off is clear: dialing isolation higher protects data integrity, but directly reduces concurrent throughput and increases lock contention and deadlock risk.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Query["SELECT ... WHERE tenant_id=? AND status='OPEN'"] --> Opt["Postgres Query Planner"]
    Opt -->|"No Index"| Seq["Seq Scan (High Disk I/O)"]
    Opt -->|"Partial Covering Index"| Idx["Index Only Scan (Fast)"]
    MVCC["MVCC Tuples (xmin/xmax)"] -->|"Autovacuum Reclaims Dead Tuples"| Opt
```

---

### Q22. Explain all isolation levels.

#### 🎯 1-Minute Verbal Pitch for Interviews
> The SQL standard and Spring define four isolation levels, each trading raw throughput for tighter protection against concurrency anomalies. At the bottom is `READ_UNCOMMITTED`, which allows reading uncommitted writes from other transactions, exposing you to Dirty Reads, Non-Repeatable Reads, and Phantom Reads. Stepping up, `READ_COMMITTED`—the default in PostgreSQL, Oracle, and SQL Server—only reads data committed before each query starts, eliminating Dirty Reads while still allowing Non-Repeatable and Phantom Reads. `REPEATABLE_READ`, the default in MySQL InnoDB, guarantees that re-reading a row within the same transaction always yields identical values; MySQL InnoDB also prevents Phantom Reads here using Next-Key locking. At the top sits `SERIALIZABLE`, which uses range and predicate locking so transactions execute as if serialized sequentially—eliminating every anomaly at the cost of severely degraded throughput.

#### ⚖️ Isolation Level Anomaly Matrix
| Isolation Level | Dirty Read | Non-Repeatable Read | Phantom Read | Performance |
| :--- | :---: | :---: | :---: | :---: |
| **`READ_UNCOMMITTED`** | ❌ Allowed | ❌ Allowed | ❌ Allowed | Highest |
| **`READ_COMMITTED`** | ✅ **Prevented** | ❌ Allowed | ❌ Allowed | High |
| **`REPEATABLE_READ`** | ✅ **Prevented** | ✅ **Prevented** | ❌ Allowed* | Moderate |
| **`SERIALIZABLE`** | ✅ **Prevented** | ✅ **Prevented** | ✅ **Prevented** | Lowest |

*\*Note: MySQL InnoDB prevents Phantom Reads in REPEATABLE_READ via MVCC snapshot reads and Next-Key Gap Locks.*

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Query["SELECT ... WHERE tenant_id=? AND status='OPEN'"] --> Opt["Postgres Query Planner"]
    Opt -->|"No Index"| Seq["Seq Scan (High Disk I/O)"]
    Opt -->|"Partial Covering Index"| Idx["Index Only Scan (Fast)"]
    MVCC["MVCC Tuples (xmin/xmax)"] -->|"Autovacuum Reclaims Dead Tuples"| Opt
```

---

### Q23. What causes dirty reads?

#### 🎯 1-Minute Verbal Pitch for Interviews
> A Dirty Read happens when one transaction acts on another transaction's uncommitted gossip before it is confirmed. Imagine a user starts with a 100-dollar balance. Transaction 1 updates it to 500 dollars without committing yet. Transaction 2 reads that 500-dollar balance and approves a 400-dollar withdrawal. Seconds later, Transaction 1 hits an error and rolls back to 100 dollars—leaving the system with an overdraft and financial inconsistency based on money that never truly existed. The remedy is straightforward: never run below `READ_COMMITTED` isolation, ensuring transactions only ever see committed state.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Query["SELECT ... WHERE tenant_id=? AND status='OPEN'"] --> Opt["Postgres Query Planner"]
    Opt -->|"No Index"| Seq["Seq Scan (High Disk I/O)"]
    Opt -->|"Partial Covering Index"| Idx["Index Only Scan (Fast)"]
    MVCC["MVCC Tuples (xmin/xmax)"] -->|"Autovacuum Reclaims Dead Tuples"| Opt
```

---

### Q24. What causes phantom reads?

#### 🎯 1-Minute Verbal Pitch for Interviews
> Engineers often confuse Phantom Reads with Non-Repeatable Reads, yet they represent distinct concurrency anomalies. A Non-Repeatable Read happens when an existing single row's data is modified or deleted between two reads. A Phantom Read happens in range queries: Transaction A runs `SELECT * FROM orders WHERE total > 100` and gets five rows. Meanwhile, Transaction B inserts and commits a new row with `total = 150`. When Transaction A executes the identical query again, six rows appear—that newly inserted row is the phantom. To eliminate phantoms, you step up to `SERIALIZABLE` isolation or leverage database-specific Next-Key Gap Locking.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Python Object / Expression"] --> DS{"Data Model?"}
    DS -->|"Tuple / List"| Seq["Tuple Immutable Compact vs List Dynamic Over-Allocated Array"]
    DS -->|"Dict / Set"| HT["Open-Addressing Hash Table O(1) Lookup"]
    DS -->|"Generator (yield)"| Gen["Lazy State Machine O(1) Memory"]
```

---

### Q25. Why should API calls be avoided inside transactions?

#### 🎯 1-Minute Verbal Pitch for Interviews
> Nothing takes down a microservice faster than mixing slow external network calls with precious database connections. Putting synchronous HTTP, REST, or gRPC calls inside `@Transactional` is one of backend engineering's most destructive anti-patterns. The moment a `@Transactional` method starts, it leases a physical connection from your HikariCP pool—typically only 10 to 30 connections—and holds row or table locks open. If that external API stalls for 2 to 5 seconds, or hits a 30-second timeout under network jitter, the database connection sits completely idle blocked on network I/O. Just 50 concurrent requests will exhaust the pool 100%, starving every incoming request until everything fails with `HikariPool-1 - Connection is not available, request timed out after 30000ms`. The architectural fix is the Split-Transaction or Outbox Pattern: keep external I/O strictly outside transaction boundaries, or publish asynchronous events to Kafka.

#### 🏗️ Connection Pool Starvation Architecture
```mermaid
sequenceDiagram
    autonumber
    participant App as Spring Boot Thread
    participant Pool as HikariCP (Max: 10)
    participant DB as Postgres DB
    participant API as External 3rd-Party Gateway

    App->>Pool: 1. Lease Connection (1/10 in use)
    Pool->>DB: BEGIN TRANSACTION (Locks acquired)
    Note over App,API: Anti-Pattern: External Network Call
    App->>API: 2. POST /v1/charge (Slow: 3000ms)
    Note over Pool: Connection held IDLE for 3000ms!<br>Other threads starve!
    API-->>App: 3. 200 OK
    App->>DB: 4. UPDATE order SET status='PAID'
    App->>DB: 5. COMMIT
    App->>Pool: 6. Return Connection to pool
```

---

### Q26. What happens during nested transactions?

#### 🎯 1-Minute Verbal Pitch for Interviews
> Picture a video game checkpoint: if you fail a side quest, you reload that checkpoint without losing the main campaign. That is how Spring's `Propagation.NESTED` works using JDBC Savepoints. Unlike `REQUIRES_NEW`, which leases a second database connection, `NESTED` runs inside the exact same physical database connection and outer transaction. Before entering the inner method, Spring marks a checkpoint via `connection.setSavepoint("savepoint_name")`. If the nested method throws an exception, Spring calls `connection.rollback(savepoint)`, rolling back only the inner changes so the outer transaction remains healthy and can still commit. However, if the outer transaction rolls back, all nested transactions roll back with it.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["Domain Service"] -->|"Throws Unchecked DomainException"| Advice["@RestControllerAdvice Boundary"]
    Advice -->|"Maps Once"| RFC["RFC 9457 ProblemDetail JSON + Log Once"]
    TWR["try (Resource r = ...)"] -->|"Guaranteed close() Order"| Clean["No Leaked Sockets / Streams"]
```

---

### Q27. What is transaction synchronization?

#### 🎯 1-Minute Verbal Pitch for Interviews
> The most subtle race condition in distributed systems happens when you publish a Kafka message or evict a Redis cache before your database transaction actually commits—leaving consumers reading uncommitted state. Spring prevents this through Transaction Synchronization, managed by `TransactionSynchronizationManager`, which lets components register lifecycle hooks like `beforeCommit`, `afterCommit`, and `afterCompletion` (reporting `STATUS_COMMITTED` or `STATUS_ROLLED_BACK`). Rather than firing downstream side effects inline, we register callbacks via `TransactionSynchronizationManager.registerSynchronization()` or annotate listeners with `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`. That guarantees external notifications only fire once the database commit has definitively succeeded.

#### 💻 Code Example: After-Commit Kafka Dispatch
```java
@Transactional
public void createOrder(Order order) {
    orderRepository.save(order);

    // Register callback: runs ONLY after DB physical commit completes
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
        @Override
        public void afterCommit() {
            kafkaTemplate.send("order-created-topic", order.getId());
        }
    });
}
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

### Q28. How do you debug transaction issues?

#### 🎯 1-Minute Verbal Pitch for Interviews
> When transaction bugs hit production, guessing from source code is too slow—I trace the lifecycle across Spring, the connection pool, and the database engine. First, I enable `logging.level.org.springframework.transaction.interceptor=TRACE` and `logging.level.org.springframework.jdbc.datasource=DEBUG` to observe exact transaction creation, propagation joins, suspensions, and commit or rollback events. Second, I inspect `HikariPool-1` active, idle, and waiting threads via Micrometer and Prometheus for pool exhaustion. Third, I check `ThreadLocal` state programmatically with `TransactionSynchronizationManager.isActualTransactionActive()` and `TransactionSynchronizationManager.getCurrentTransactionName()`. Fourth, I query the database itself—checking `pg_stat_activity` in PostgreSQL, or `SHOW PROCESSLIST` and `sys.innodb_lock_waits` in MySQL—to catch idle-in-transaction connections holding table locks.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Python Object / Expression"] --> DS{"Data Model?"}
    DS -->|"Tuple / List"| Seq["Tuple Immutable Compact vs List Dynamic Over-Allocated Array"]
    DS -->|"Dict / Set"| HT["Open-Addressing Hash Table O(1) Lookup"]
    DS -->|"Generator (yield)"| Gen["Lazy State Machine O(1) Memory"]
```

---

### Q29. What is the self-invocation problem?

#### 🎯 1-Minute Verbal Pitch for Interviews
> Here is a trap that catches even senior Java developers: calling `this` completely bypasses Spring AOP proxies. Spring can only enforce `@Transactional`, `@Async`, or `@Cacheable` when an external caller enters through the generated proxy wrapper. When a method inside a bean calls `this.helperMethod()` or `this.methodB()` directly on the raw target instance, interception never fires and those annotations are completely ignored. You have three solutions. The cleanest architectural fix is refactoring `methodB()` into a separate service bean so calls naturally cross the proxy boundary. Alternatively, you can self-inject `OrderService` using `@Lazy`, or enable `exposeProxy = true` on `@EnableAspectJAutoProxy` and invoke `((OrderService) AopContext.currentProxy()).methodB()`.

#### 🏗️ Self-Invocation Bypass Diagram
```mermaid
flowchart TD
    subgraph ExternalCall ["External Call: Proxy Interception Works"]
        ClientA[Controller] -->|1. Calls placeOrder()| ProxyA[Spring CGLIB Proxy]
        ProxyA -->|2. Starts Transaction| InterceptorA[TransactionInterceptor]
        InterceptorA -->|3. Delegates| TargetA[OrderService Instance]
    end

    subgraph InternalCall ["Self-Invocation: Proxy Bypassed!"]
        TargetA -->|4. Calls this.saveAuditLog()| TargetA
        noteA["Bypasses Proxy!<br>@Transactional on saveAuditLog() is IGNORED!"]
    end
```

---

### Q30. How does Spring use proxies for transaction management?

#### 🎯 1-Minute Verbal Pitch for Interviews
> Spring relies on two runtime proxy mechanisms to wrap transactional boundaries, and knowing how they differ explains their limits. When a target class implements interfaces, Spring can use JDK Dynamic Proxies via `java.lang.reflect.Proxy`, generating an in-memory interface implementation that routes calls through an `InvocationHandler`. Otherwise—and by default across Spring Boot 2.x and 3.x via `spring.aop.proxy-target-class=true`—Spring uses CGLIB via ByteBuddy to dynamically subclass the target class at runtime and override methods via interceptors. That inheritance mechanism explains the hard rules: CGLIB cannot proxy `final` classes or override `final` methods, and neither proxy mechanism can ever intercept `private` methods.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Caller["Controller"] -->|"Calls Proxy"| Proxy["TransactionInterceptor (Begin/Commit)"]
    Proxy --> Target["Service Target Bean"]
    Target -->|"this.inner() BYPASSES Proxy"| Pitfall["REQUIRES_NEW Ignored"]
    Fix["Extract Helper Bean"] --> Proxy
```

---
