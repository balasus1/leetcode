# 🏛️ Enterprise Mastery: All 23 Java Design Patterns, Microservices Patterns, Interview SQL & Spring Boot / Batch / Auth / JPA

> **Interview Focus:** Concise "what it solves + when to use + code + diagram" reference covering every major backend & architect round.

## 📑 Master Index
1. [Section 1: All 23 Java GoF Design Patterns (Creational, Structural, Behavioral)](#section-1-all-23-java-gof-design-patterns)
2. [Section 2: Microservices Architecture Design Patterns](#section-2-microservices-architecture-design-patterns)
3. [Section 3: Interview SQL Queries (Basic → Window Functions → Tuning)](#section-3-interview-sql-queries-basic--advanced)
4. [Section 4: Spring Boot, Spring Auth (OAuth2/JWT), Spring Batch & JPA/Hibernate](#section-4-spring-boot-spring-auth-spring-batch--jpahibernate)

---

## Section 1: All 23 Java GoF Design Patterns

### Quick Decision Matrix: When to Use Which Pattern

| Category | Pattern | What Problem It Solves | When to Use / Real-World Example |
| :--- | :--- | :--- | :--- |
| **Creational (5)** | **Singleton** | Ensures 1 shared instance globally | Config pools, `ObjectMapper`, Spring default bean scope (`enum` or DCL `volatile`) |
| | **Factory Method** | Decouples object creation from caller | `PaymentFactory.of(type)` creating Card/Wire/UPI without `new` sprawl |
| | **Abstract Factory** | Creates *families* of related objects | Cross-cloud storage suite (`AwsFactory` -> S3 + SQS vs `GcpFactory` -> GCS + PubSub) |
| | **Builder** | Avoids telescoping constructors on optional fields | Immutable DTOs, `HttpRequest.newBuilder()`, `StringBuilder` |
| | **Prototype** | Avoids costly re-initialization by cloning templates | Deep-cloning pre-loaded rule configs / game entities |
| **Structural (7)** | **Adapter** | Makes incompatible interfaces work together | Wrapping legacy SOAP Dealer DMS behind a modern REST interface (`Arrays.asList`) |
| | **Bridge** | Splits abstraction from implementation independently | `Notification(MessageSender)` — Email/SMS × Urgent/Normal without $M \times N$ classes |
| | **Composite** | Treats single items and trees uniformly | Org charts, Menu/Folder trees, UI component trees |
| | **Decorator** | Adds behavior dynamically at runtime without subclassing | `BufferedInputStream(FileInputStream)`, Resilience4j/Spring cache wrappers |
| | **Facade** | Simplifies a complex multi-service subsystem | `CheckoutFacade.placeOrder()` hiding Inventory + Payment + Fraud + Email |
| | **Flyweight** | Shares immutable intrinsic state to slash RAM | `Integer.valueOf(-128..127)`, String Pool, caching shared read-only metadata |
| | **Proxy** | Controls access (lazy load, security, TX, caching) | Spring `@Transactional` / `@Cacheable` CGLIB proxy, Hibernate lazy proxy |
| **Behavioral (11)** | **Strategy** | Swaps algorithms cleanly at runtime without `if/else` | `Comparator`, Spring `Map<String, DiscountStrategy>` injection |
| | **Observer** | Broadcasts state changes to 1-to-many subscribers | `ApplicationEventPublisher`, Kafka/PubSub domain events |
| | **Chain of Responsibility** | Passes request through sequential handlers | Spring Security `FilterChain`, Servlet Filters, approval escalations |
| | **Template Method** | Fixes skeleton steps while subclasses override hooks | Spring `JdbcTemplate`, `RestTemplate`, `AbstractClass.process()` |
| | **State** | Encapsulates state-specific behavior & legal transitions | Order/RepairOrder lifecycle (`DRAFT → IN_REPAIR → INVOICED`) |
| | **Command** | Encapsulates an action as an object (queue, undo, audit) | Job scheduler tasks, Undo/Redo stacks, `Runnable` |
| | **Mediator** | Centralizes chatty many-to-many object communication | Air-traffic-control tower, Saga Orchestrator, Spring `DispatcherServlet` |
| | **Iterator** | Traverses collections uniformly without exposing internals | `java.util.Iterator`, `ResultSet`, Pagination cursors |
| | **Memento** | Captures/restores object snapshots without breaking encapsulation | Transaction rollbacks, editor undo history |
| | **Visitor** | Adds new operations across stable object trees | AST compilers, tax calculators across heterogeneous invoice items |
| | **Interpreter** | Evaluates custom domain grammar / expressions | Spring **SpEL** (`@PreAuthorize`), SQL/Regex parsers |

---

### Creational Patterns (Code + Diagrams)

#### 1. Singleton (Thread-Safe Enum vs Double-Checked Locking)
* **Solves:** Multiple accidental instances wasting DB pools or holding inconsistent state.
```java
// Best in Java: Enum Singleton (thread-safe, serialization-safe, reflection-safe)
public enum ConfigRegistry {
    INSTANCE;
    public String getRegion() { return "us-east-1"; }
}

// Lazy Double-Checked Locking (volatile prevents partial-construction visibility!)
public final class MetricsSingleton {
    private static volatile MetricsSingleton instance;
    private MetricsSingleton() {}
    public static MetricsSingleton getInstance() {
        if (instance == null) {
            synchronized (MetricsSingleton.class) {
                if (instance == null) instance = new MetricsSingleton();
            }
        }
        return instance;
    }
}
```

#### 2. Factory Method & Abstract Factory
* **Solves:** Removes `new ConcreteClass()` coupling from business services so new implementations plug in cleanly.
```mermaid
classDiagram
    class CloudFactory {
        <<interface>>
        +createStorage() StorageClient
        +createQueue() QueueClient
    }
    class AwsFactory
    class GcpFactory
    CloudFactory <|.. AwsFactory
    CloudFactory <|.. GcpFactory
```
```java
interface PaymentRail { void pay(double amt); }
class CardRail implements PaymentRail { public void pay(double a) { System.out.println("Card " + a); } }
class WireRail implements PaymentRail { public void pay(double a) { System.out.println("Wire " + a); } }

class PaymentRailFactory {
    static PaymentRail of(String type) {
        return switch (type.toUpperCase()) {
            case "CARD" -> new CardRail();
            case "WIRE" -> new WireRail();
            default -> throw new IllegalArgumentException("Unknown rail: " + type);
        };
    }
}
```

#### 3. Builder & Prototype
* **Builder:** Enforces required fields + readable fluent construction of immutable objects (avoiding 8-arg constructor confusion).
* **Prototype:** `clone()` / copy constructor (`new RuleConfig(existing)`) when loading defaults from DB is slow.
```java
public final class TransferOrder {
    private final String from;   // required
    private final String to;     // required
    private final String memo;   // optional

    private TransferOrder(Builder b) { this.from = b.from; this.to = b.to; this.memo = b.memo; }
    public static class Builder {
        private final String from, to;
        private String memo = "";
        public Builder(String from, String to) { this.from = from; this.to = to; }
        public Builder memo(String memo) { this.memo = memo; return this; }
        public TransferOrder build() { return new TransferOrder(this); }
    }
}
```

---

### Structural Patterns (Code + Diagrams)

```mermaid
flowchart LR
    Adapter["Adapter: Legacy SOAP -> Canonical Interface"]
    Decorator["Decorator: Wrap & Add Compression/Logging Dynamically"]
    Facade["Facade: Single Simple Entry Over 5 Subsystems"]
    Proxy["Proxy: Spring @Transactional / Cache Interception"]
```

#### Adapter, Decorator, Facade, Proxy, Bridge, Composite & Flyweight
* **Adapter:** Converts incompatible legacy vendor API (`LegacySoapDms.sendXml()`) into `DealerGateway.syncOrder(json)`.
* **Decorator:** Stacks optional features without subclass explosion (`new EncryptedSender(new RetrySender(baseSender))`).
* **Facade:** Single clean `OrderFacade.checkout()` coordinating Inventory, Payment, and Notification services.
* **Proxy:** Controls access/cross-cutting concerns (`@Transactional`, `@Cacheable`, security checks) before forwarding to the real bean.
* **Flyweight:** Stores shared immutable state (`CurrencyMetadata` map) once in memory instead of duplicating across 1M `Order` objects.
* **Composite:** `Component` interface implemented by both `LeafItem` and `CompositeGroup` (e.g., nested organizational permissions).
* **Bridge:** Separates abstraction (`Alert`) from delivery (`SmsChannel` / `SlackChannel`) so both evolve independently.

```java
// Decorator Example: Dynamically stack audit + encryption without subclass explosion
interface MessageSender { void send(String msg); }
class KafkaSender implements MessageSender {
    public void send(String msg) { System.out.println("Kafka sent: " + msg); }
}
class AuditingSender implements MessageSender {
    private final MessageSender delegate;
    AuditingSender(MessageSender delegate) { this.delegate = delegate; }
    public void send(String msg) {
        System.out.println("[AUDIT] Sending payload len=" + msg.length());
        delegate.send(msg);
    }
}
```

---

### Behavioral Patterns (Code + Diagrams)

#### Strategy + Spring DI, Observer, Chain of Responsibility, Template Method & State
```mermaid
classDiagram
    class FeeCalculator {
        -Map~String, FeeStrategy~ strategies
        +calculate(tier, amt)
    }
    class FeeStrategy {
        <<interface>>
        +fee(amt)
    }
    FeeCalculator --> FeeStrategy
    FeeStrategy <|.. RetailFee
    FeeStrategy <|.. FleetVipFee
```

* **Strategy (The #1 Interview Pattern):** Replace `if (tier.equals("VIP")) ... else if ...` with Spring auto-injecting `Map<String, FeeStrategy>` keyed by `@Service("VIP")` bean name!
* **Chain of Responsibility:** Sequential pipeline (`AuthFilter -> RateLimitFilter -> ValidationFilter`), each deciding whether to process, short-circuit, or call `next.handle()`.
* **Template Method:** `abstract class BatchImporter { final void run() { read(); validate(); persist(); } }` — fixes execution order while subclasses customize `read()`/`validate()`.
* **Observer:** `ApplicationEventPublisher.publishEvent(new OrderCreatedEvent(...))` decouples side effects (email, analytics, loyalty) from core checkout.
* **State, Command, Memento, Iterator, Mediator, Visitor, Interpreter:** State replaces giant `switch(status)` blocks; Command turns actions into queueable/undoable objects; Visitor separates algorithm operations from stable element classes (`accept(Visitor)`).

```java
// Strategy + Spring Boot Auto-Map Pattern (Open-Closed Principle in Action)
interface DiscountStrategy { double apply(double amount); }
class StandardDiscount implements DiscountStrategy { public double apply(double a) { return a * 0.95; } }
class VipDiscount implements DiscountStrategy { public double apply(double a) { return a * 0.80; } }

class PricingService {
    private final java.util.Map<String, DiscountStrategy> strategies = java.util.Map.of(
        "STANDARD", new StandardDiscount(),
        "VIP", new VipDiscount()
    );
    double price(String tier, double amt) {
        return strategies.getOrDefault(tier, a -> a).apply(amt);
    }
}
```

---

## Section 2: Microservices Architecture Design Patterns

| Pattern | Category | What Problem It Solves | When to Use / Trade-Off |
| :--- | :--- | :--- | :--- |
| **API Gateway / BFF** | Edge | Auth, routing, rate limit, response aggregation | Always at edge; avoid putting heavy business logic inside gateway |
| **Database per Service** | Data | Tight coupling & schema lock-in across teams | Mandatory for independent deploys; replace SQL joins with APIs/CQRS |
| **Saga (Choreo / Orch)** | Consistency | Distributed transactions without blocking 2PC locks | Multi-service workflows; Choreography for 2–3 steps, Temporal/Orch for 5+ |
| **Transactional Outbox + CDC** | Consistency | Eliminates Dual-Write loss between DB & Kafka | Always when state change + domain event must be atomic |
| **CQRS** | Read/Write | Complex search/joins hurting write-heavy OLTP DB | High read/write skew; accept eventual consistency on read models |
| **Circuit Breaker + Bulkhead** | Resilience | Cascading thread exhaustion when downstream hangs | Every external REST/DMS call (`Resilience4j`) |
| **Sidecar / Service Mesh** | Cross-Cutting | mTLS, OTel, policy enforcement without app code | Standardize infra across polyglot services (Envoy/Istio) |
| **Strangler Fig + ACL** | Migration | Risk of big-bang monolith rewrites | Incremental legacy modernization behind Gateway + Anti-Corruption Layer |
| **DLQ + Non-Blocking Retry** | Messaging | Poison-pill partition stalls & rebalance storms | Kafka `@RetryableTopic` + `.dlt` with headers & replay tool |

```mermaid
flowchart LR
    Client["Web / Mobile"] --> GW["API Gateway / BFF\n(JWT Auth + Rate Limit)"]
    GW --> S1["Order Service + DB"]
    S1 -->|"Outbox CDC"| Kafka["Kafka / PubSub"]
    Kafka --> S2["Billing Service\n(Idempotent + DLQ)"]
    Kafka --> ReadDB[("CQRS Read Store\n(Customer 360)")]
    S1 -->|"Circuit Breaker + Bulkhead"| Ext["Legacy DMS (ACL Adapter)"]
```

---

## Section 3: Interview SQL Queries (Basic → Advanced)

**Canonical Banking Schema Used Below:**
```sql
-- CUSTOMERS(id, name, region, manager_id)
-- ACCOUNTS(id, customer_id, status, balance)
-- TRANSACTIONS(id, account_id, txn_type, amount, created_at)
```

### Basic & Intermediate Queries (1–6)

1. **Customers with Zero Transactions (`LEFT JOIN` + `IS NULL`)** *(Never miss `IS NULL` trap!)*
```sql
SELECT c.id, c.name
FROM customers c
LEFT JOIN accounts a ON a.customer_id = c.id
LEFT JOIN transactions t ON t.account_id = a.id
WHERE t.id IS NULL;
```

2. **High-Activity Accounts (`GROUP BY` + `HAVING`)** *(WHERE filters rows before grouping; HAVING filters groups after!)*
```sql
SELECT account_id, COUNT(*) AS txn_count, SUM(amount) AS net_amount
FROM transactions
WHERE created_at >= CURRENT_DATE - INTERVAL '30 days'
GROUP BY account_id
HAVING COUNT(*) > 5 AND SUM(amount) > 10000;
```

3. **Combine Active + Archive Tables Fast (`UNION ALL` vs `UNION`)**
*(Use `UNION ALL` when datasets are disjoint—skips expensive `Sort/Distinct` pass!)*
```sql
SELECT id, account_id, amount, created_at FROM transactions
UNION ALL
SELECT id, account_id, amount, created_at FROM transactions_archive;
```

4. **Employees Earning More Than Their Manager (`Self-Join`)**
```sql
SELECT e.name AS employee, e.salary, m.name AS manager, m.salary AS manager_salary
FROM employees e
JOIN employees m ON e.manager_id = m.id
WHERE e.salary > m.salary;
```

5. **Accounts With At Least One Failed Payment (`EXISTS` beats `IN` for large subqueries)**
```sql
SELECT a.id, a.customer_id
FROM accounts a
WHERE EXISTS (
    SELECT 1 FROM payments p
    WHERE p.account_id = a.id AND p.status = 'FAILED'
);
```

6. **Duplicate Records Detection (`GROUP BY` + `HAVING COUNT(*) > 1`)**
```sql
SELECT account_id, amount, DATE_TRUNC('minute', created_at) AS min_bucket, COUNT(*)
FROM transactions
GROUP BY account_id, amount, DATE_TRUNC('minute', created_at)
HAVING COUNT(*) > 1;
```

---

### Advanced Window Functions, CTEs & Performance SQL (7–14)

7. **Second / Nth Highest Transaction (`DENSE_RANK` handles ties cleanly!)**
```sql
WITH ranked AS (
    SELECT id, account_id, amount,
           DENSE_RANK() OVER (ORDER BY amount DESC) AS rnk
    FROM transactions
)
SELECT id, account_id, amount FROM ranked WHERE rnk = 2;
```

8. **Latest Transaction Per Account (`ROW_NUMBER` vs `RANK` vs `DENSE_RANK`)**
*(`ROW_NUMBER` = unique `1,2,3`; `RANK` = gaps on ties `1,1,3`; `DENSE_RANK` = no gaps `1,1,2`)*
```sql
WITH latest AS (
    SELECT *, ROW_NUMBER() OVER (PARTITION BY account_id ORDER BY created_at DESC, id DESC) AS rn
    FROM transactions
)
SELECT id, account_id, amount, created_at FROM latest WHERE rn = 1;
```

9. **Running Balance Per Account (`SUM() OVER` Frame)**
```sql
SELECT account_id, created_at, amount,
       SUM(amount) OVER (
           PARTITION BY account_id
           ORDER BY created_at, id
           ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW
       ) AS running_balance
FROM transactions;
```

10. **Detect Suspicious Repeated Payments Within 5 Minutes (`LAG()` Window)**
```sql
WITH diffs AS (
    SELECT id, account_id, amount, created_at,
           LAG(created_at) OVER (PARTITION BY account_id, amount ORDER BY created_at) AS prev_ts
    FROM transactions
)
SELECT * FROM diffs
WHERE prev_ts IS NOT NULL AND created_at - prev_ts <= INTERVAL '5 minutes';
```

11. **Top 3 Customers by Total Volume Per Region (`CTE + DENSE_RANK`)**
```sql
WITH customer_vol AS (
    SELECT c.region, c.id, c.name, COALESCE(SUM(t.amount), 0) AS total_vol
    FROM customers c
    JOIN accounts a ON a.customer_id = c.id
    JOIN transactions t ON t.account_id = a.id
    GROUP BY c.region, c.id, c.name
),
ranked AS (
    SELECT *, DENSE_RANK() OVER (PARTITION BY region ORDER BY total_vol DESC) AS rnk
    FROM customer_vol
)
SELECT region, name, total_vol FROM ranked WHERE rnk <= 3;
```

12. **Month-over-Month Growth % (`DATE_TRUNC` + `LAG`)**
```sql
WITH monthly AS (
    SELECT DATE_TRUNC('month', created_at) AS m, SUM(amount) AS rev
    FROM transactions GROUP BY 1
)
SELECT m, rev,
       ROUND((rev - LAG(rev) OVER (ORDER BY m)) * 100.0 / NULLIF(LAG(rev) OVER (ORDER BY m), 0), 2) AS mom_pct
FROM monthly;
```

13. **Keyset / Cursor Pagination (Replaces Slow `OFFSET 500000`)**
```sql
-- O(1) index seek instead of scanning & discarding 500K rows!
SELECT id, account_id, amount, created_at
FROM transactions
WHERE account_id = 'ACC-1' AND (created_at, id) < ('2026-12-01T00:00:00Z', 998123)
ORDER BY created_at DESC, id DESC
LIMIT 50;
```

14. **Partial Covering Index + Atomic Queue Claim (`SKIP LOCKED`)**
```sql
-- Covering partial index eliminates table heap reads & ignores COMPLETED rows!
CREATE INDEX CONCURRENTLY idx_txn_acc_created
ON transactions (account_id, created_at DESC) INCLUDE (amount) WHERE status = 'POSTED';

-- Atomic worker claim without lock contention:
SELECT id FROM job_queue WHERE status = 'PENDING' AND run_at <= now()
ORDER BY run_at LIMIT 10 FOR UPDATE SKIP LOCKED;
```

---

## Section 4: Spring Boot, Spring Auth, Spring Batch & JPA/Hibernate

### 4.1 Spring Boot Core & Production Internals
* **Auto-Configuration:** `@SpringBootApplication` combines `@Configuration`, `@ComponentScan`, and `@EnableAutoConfiguration`, reading `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` gated by `@ConditionalOnClass`, `@ConditionalOnMissingBean`, and `@ConditionalOnProperty`.
* **Bean Lifecycle & Scopes:** `Instantiate -> Populate Properties -> BeanNameAware / ApplicationContextAware -> BeanPostProcessor.before -> @PostConstruct -> BeanPostProcessor.after (AOP Proxies wrapped here!) -> Ready -> @PreDestroy`.
  * **Trap:** Injecting a `prototype` bean directly into a `singleton` creates it only ONCE! Fix with `ObjectProvider<MyProto>` or `@Lookup`.
* **Filters vs Interceptors:**
  * **Servlet `Filter` (`OncePerRequestFilter`)**: Runs outside DispatcherServlet — best for **JWT Auth, Rate Limiting, Request Correlation (`MDC`), CORS**.
  * **`HandlerInterceptor`**: Runs inside Spring MVC right before `@Controller` — best for **RBAC controller annotations & handler metrics**.
* **Global Exception Handling & Probes:** `@RestControllerAdvice` returning RFC 9457 `ProblemDetail`; Actuator exposing `/actuator/health/liveness` (JVM alive) vs `/actuator/health/readiness` (DB/Kafka ready) + `/actuator/prometheus` on a restricted management port (`8081`).
* **Virtual Threads (Java 21 + Boot 3.2+/4):** `spring.threads.virtual.enabled=true` unlocks massive I/O throughput; guard DB connections via HikariCP/Semaphores and avoid `synchronized` around I/O.

### 4.2 Spring Security & Auth (OAuth2, OIDC, JWT, RBAC/ABAC)

```mermaid
sequenceDiagram
    participant Client as React SPA / Mobile
    participant BFF as Gateway / BFF
    participant IdP as Okta / Keycloak
    participant API as Spring Resource Server
    Client->>BFF: Request + HttpOnly Session Cookie
    BFF->>API: Bearer JWT (Validated via Cached JWKS)
    API->>API: SecurityFilterChain -> JwtDecoder -> @PreAuthorize (RBAC + tenantId)
```

```java
@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        return http
            .csrf(csrf -> csrf.disable()) // Stateless Bearer JWT API
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**", "/actuator/prometheus").permitAll()
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
            .build();
    }
}
// Controller ABAC check:
// @PreAuthorize("hasRole('ADVISOR') and #dealerId == authentication.token.claims['dealer_id']")
```

### 4.3 Spring Batch + Quartz Production Architecture

```mermaid
flowchart LR
    Quartz["Quartz Scheduler (WHEN)\nQRTZ_* Cluster Lock"] -->|"scheduledFireTime param"| Launcher["JobLauncher (Async TaskExecutor)"]
    Launcher --> Job["Spring Batch Job (WHAT)"]
    Job --> Step["Chunk Step (Commit Size = 500)"]
    Step --> Reader["ItemReader (JdbcCursor / Paging)"]
    Reader --> Proc["ItemProcessor (Transform / null=Filter)"]
    Proc --> Writer["ItemWriter (JdbcBatchItemWriter)"]
    Step <-->|"Restart Cursor + Metrics"| Repo[("JobRepository BATCH_*")]
```

* **Core Components:** `Job` → `JobLauncher` (`JobParameters`: pass `scheduledFireTime`, disable boot auto-run `spring.batch.job.enabled=false`) → `Step` (Chunk `Reader -> Processor -> Writer` or `Tasklet`) → `JobRepository` (`JobInstance`, `JobExecution`, `StepExecution`, `ExecutionContext` for crash restartability) → `SkipPolicy` / `RetryPolicy` / `Partitioner`.

```java
@Bean
Step billingChunkStep(JobRepository repo, PlatformTransactionManager tx,
                      ItemReader<Txn> reader, ItemProcessor<Txn, Txn> proc, ItemWriter<Txn> writer) {
    return new StepBuilder("billingChunkStep", repo)
        .<Txn, Txn>chunk(500, tx)
        .reader(reader).processor(proc).writer(writer)
        .faultTolerant().skipLimit(10).skip(ValidationException.class)
        .build();
}
```

### 4.4 JPA & Hibernate Deep Dive (Lifecycle, N+1, Locking, `@Transactional`)

```mermaid
stateDiagram-v2
    [*] --> Transient: "new Order()"
    Transient --> Persistent: "em.persist() / save() (Dirty-Checked in L1 Cache)"
    Persistent --> Detached: "TX Commit / em.clear() / close()"
    Detached --> Persistent: "em.merge()"
    Persistent --> Removed: "em.remove() -> SQL DELETE on Flush"
```

* **1st-Level vs 2nd-Level Cache:** L1 (`EntityManager` Persistence Context) is mandatory per transaction and enables **Dirty Checking** (auto-SQL `UPDATE` on flush/commit). L2 (`Ehcache`/`Redis`) shares read-mostly entities across transactions.
* **Solving the N+1 Query Problem:** Fetching 50 `Order`s with lazy `items` fires `1 + 50 = 51` queries! Fix with:
  1. **`JOIN FETCH`** (`SELECT DISTINCT o FROM Order o JOIN FETCH o.items`) or **`@EntityGraph(attributePaths = "items")`**
  2. **`@BatchSize(size = 50)`** (turns 50 queries into 1 `IN (...)` batch)
  3. **Java `record` / Interface Projections** (`SELECT new ...`) for read-only screens (zero dirty-checking RAM overhead!).
* **Locking & Transactions:**
  * **Optimistic (`@Version`):** Best for low contention—rejects stale overwrites with `OptimisticLockException` (`409 Conflict`).
  * **Pessimistic (`@Lock(LockModeType.PESSIMISTIC_WRITE)`):** Acquires `SELECT ... FOR UPDATE`—reserve for high-contention inventory/ledger rows and always set `jakarta.persistence.lock.timeout`.
  * **Critical Rules:** Set `spring.jpa.open-in-view=false` (OSIV holds DB connections across view rendering!), never call external HTTP APIs inside `@Transactional`, watch `self-invocation` proxy bypass, and set `rollbackFor = Exception.class` on financial writes!

