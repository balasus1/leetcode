# 05: NFRs, SLA/SLO/SLI, CAP/PACELC, HA/DR & Performance Tuning (Basic → Advanced)

> JD §3: *"Define, evaluate, enforce strict NFRs; SLAs vs SLOs; CAP theorem in distributed data stores and multi-region systems; highly available, fault-tolerant systems; architecture-level performance tuning."*

| Level | Questions |
|---|---|
| Basic | B1–B9 |
| Medium | M1–M12 |
| Advanced | A1–A8 |

---

## Basic

### B1. What are NFRs? Name the ones you always define.
🎤 "Features tell you *what* a car does; **non-functional requirements** define *how well* it drives under pressure. They are the qualities that determine whether users trust your platform at scale. My baseline checklist covers **performance** via latency percentiles and throughput, scalability, availability, reliability and recoverability with RTO and RPO, consistency, security and compliance, maintainability, observability, operability, cost, portability, plus usability and accessibility for front ends. The architect's rule is simple: an unmeasured requirement is just a wish, so every NFR gets a concrete number, a verification method, and an owner."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    DAU["1. DAU & Actions/Day"] -->|"Peak = 3x Avg"| QPS["2. Avg & Peak QPS (div 86,400)"]
    QPS -->|"x Payload Bytes"| BW["3. Network Ingress/Egress Gbps"]
    DAU -->|"x Retention Days x 3x Replicas"| Disk["4. Total Storage TB + RAM 20% Hot Cache"]
```


### B2. SLA vs SLO vs SLI?
🎤 "Think of driving on a highway: the speedometer is your **SLI**, your personal target speed is your **SLO**, and the legal speed limit where you get a ticket is your **SLA**. An SLI measures real behavior, like the share of requests under 300 ms. Your SLO is the internal reliability bar, say 99.9% over 28 days, which also defines your **error budget**. Your SLA is the looser customer contract with penalties, perhaps 99.5%, giving your team an intentional safety margin to react before breaching a promise."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["App Services (traceparent)"] -->|"OTLP"| Col["OTel Collector (Tail Sample + PII Scrub)"]
    Col --> Metrics["Prometheus (RED + Burn-Rate Alerts)"]
    Col --> Traces["Tempo / Jaeger Span Waterfall"]
    Logs["Fluent Bit"] --> Loki["Loki / OpenSearch Logs"]
```

### B3. What does "four nines" mean in downtime?
🎤 "People throw around 'four nines' casually until you translate it into actual outage minutes. Over a year, 99% allows 3.65 days of downtime; 99.9% drops to 8.8 hours, or roughly 43 minutes a month; 99.95% is 4.4 hours; **99.99% is just 52.6 minutes**; and five nines leaves 5.3 minutes. Here is the architectural trap: **serial dependencies multiply**. Chain three 99.9% services synchronously and your combined availability drops to roughly 99.7%. That math is why architects push for async decoupling and fewer synchronous hops."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctx["Problem Context & NFRs"] --> Pattern["Architecture Pattern (ADR Trade-Offs)"]
    Pattern --> Impl["Production Guardrails (Resilience, Security, OTel)"]
```

### B4. RTO vs RPO?
🎤 "After a kitchen fire, **RPO** is how many recipes you lost, while **RTO** is how long until the restaurant reopens. RPO—Recovery Point Objective—measures how much data you can afford to lose since the last recoverable snapshot, which dictates your replication and backup strategy. RTO—Recovery Time Objective—measures how fast the service must come back, driving your failover design. In our ticketing platform, booking required an RPO under a minute via synchronous standby or continuous WAL archiving and an RTO under 30 minutes, whereas analytics could comfortably tolerate an RPO of hours."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant DNS as Route 53 Health / ARC
    participant RegA as Region A Primary Active
    participant RegB as Region B Active / Warm
    participant Data as Global DB + MSK MirrorMaker2
    RegA->>Data: Sync Cross-Region Replication (RPO=0/Near-0)
    Note over DNS,RegA: Region A Health Check Fails
    DNS->>RegB: Shift Traffic < 30s RTO
    RegB->>Data: Promote Local Leader + Serve Writes
```

### B5. What does the CAP theorem say?
🎤 "Imagine two bank branches whose phone line gets cut: when a customer walks in, do you freeze withdrawals until the line returns, or let them withdraw and reconcile later? That is the **CAP theorem**. In a distributed data store, when a **network partition** occurs, you must choose **consistency**—every read sees the latest write or fails—or **availability**—every request gets a non-error response, even if stale. Because real networks always drop packets, partition tolerance is mandatory; the true design choice is CP versus AP during partitions, and different data types deserve different choices."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Part{"Network Partition P?"}
    Part -->|"Yes -> Choose CP"| CP["CP (Ledgers): Reject Without Quorum (R + W > N)"]
    Part -->|"Yes -> Choose AP"| AP["AP (Cart/Feed): Local Writes + CRDT Merge"]
    Part -->|"No (Else)"| EL["Trade Off Latency vs Consistency
Async Replica vs Sync Quorum"]
```

### B6. Horizontal vs vertical scaling?
🎤 "Scaling **vertically** is buying a bigger truck; scaling **horizontally** is adding more trucks to the fleet. Vertical scaling is simple, yet it hits hardware ceilings and leaves a single point of failure. Horizontal scaling lets you grow by adding instances, provided you build **stateless services**, proper load balancing, and smart partitioning for state. Stateless application tiers scale horizontally with little friction. The real engineering battleground is always the **database layer**, where you step carefully through read replicas, partitioning, sharding, or managed distributed databases."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    K1["Key Hash 140"] --> Ring["Hash Ring (0 to 2^32 - 1)"]
    Ring --> V1["vNode A1 -> Shard A"]
    Ring --> V2["vNode B1 -> Shard B"]
    Ring --> V3["vNode C1 -> Shard C"]
    Add["Add Shard D: Only K/N Keys Move"] --> Ring
```

### B7. Why P95/P99 rather than average latency?
🎤 "Saying your average flight delay is ten minutes hides the passengers sleeping at the gate for four hours. Averages lie by hiding the **long tail**. If your P99 latency is 4 seconds, one in every hundred requests feels broken—and if one web page triggers 50 backend calls, most page loads will hit that slow tail. Users live in the tail, not the average. That is why I anchor SLOs on **P95 and P99** and test at peak load—cutting our ticketing checkout P99 from 4.2 s down to 240 ms."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Hot Path"] -->|"JFR Flamegraph + Thread Dump"| Root{"Bottleneck?"}
    Root -->|"Lock Contention"| Fix1["Partition State / StampedLock / ConcurrentMap"]
    Root -->|"GC Pause Spike"| Fix2["Off-Heap Buffer / Primitive Reuse / ZGC"]
```

### B8. Availability vs reliability vs resilience?
🎤 "People often blend availability, reliability, and resilience, yet each plays a distinct role. **Availability** asks: is the shop door unlocked right now—the proportion of time the service is usable? **Reliability** asks: does it fulfill orders accurately over time without errors? **Resilience** asks: when a storm hits, can it absorb the shock and recover gracefully? You cannot wish high availability into existence; you earn **availability through resilience**—combining redundancy, failure isolation, and rapid automated recovery."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctx["Problem Context & NFRs"] --> Pattern["Architecture Pattern (ADR Trade-Offs)"]
    Pattern --> Impl["Production Guardrails (Resilience, Security, OTel)"]
```


### B9. What is graceful degradation?
🎤 "When a restaurant loses its espresso machine, it does not lock the front door—it serves drip coffee. **Graceful degradation** means returning a reduced yet useful experience when a downstream dependency fails, rather than throwing a hard error. In practice, that looks like serving cached search results, hiding optional recommendations, deferring scheduler jobs through Kafka instead of failing requests, or having an AI copilot fall back to plain runbook search. The secret is designing those **degraded modes** up front, never improvising them mid-incident."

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

## Medium

### M1. How do you make NFRs testable and enforce them? ✅
🎤 (~1.5 min) "An NFR without a test is just a polite suggestion on a wiki page. To make NFRs enforceable, I write every one as a **quality-attribute scenario**: source, stimulus, environment, response, and measure. For instance: at 3,500 booking requests per second during the morning peak, 99% of checkouts finish under 1 second with zero double-bookings. Each requirement gets an explicit **verification method**—JMeter or Gatling load tests at 1.5× peak, chaos experiments, DR drills, security scans, and static-analysis gates. A **traceability matrix** in the SAD links NFR to architectural tactic, test, and live production SLI. Enforcement stays automated wherever possible through CI performance budgets, **architecture fitness functions** like ArchUnit dependency rules and API breaking-change checks, and SLO burn-rate alerts. Non-negotiable NFRs block the release; accepted exceptions go straight into the SARR as tracked risks."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["App Services (traceparent)"] -->|"OTLP"| Col["OTel Collector (Tail Sample + PII Scrub)"]
    Col --> Metrics["Prometheus (RED + Burn-Rate Alerts)"]
    Col --> Traces["Tempo / Jaeger Span Waterfall"]
    Logs["Fluent Bit"] --> Loki["Loki / OpenSearch Logs"]
```

### M2. Error budgets and burn-rate alerting?
🎤 (~1.5 min) "Imagine a monthly household budget: spending half your groceries money on day one is far more alarming than being slightly over on day twenty. With a 99.9% SLO over 30 days, your **error budget** is 0.1%—roughly 43 minutes of allowed 'bad'. **Burn rate** measures how fast you spend it: a rate of 1 consumes the budget evenly over the window, while 14.4 burns 2% of your monthly budget in a single hour. Instead of noisy static thresholds, I wire **multi-window, multi-burn-rate alerts**: page immediately on a fast burn, like 14.4× across 1 hour *and* 5 minutes, and file a ticket on a slow burn, like 1× over 3 days. Crucially, we agree the policy with the product owner beforehand: once the budget runs dry, feature launches pause and reliability work takes priority."

```yaml
- alert: SchedulerTriggerSLOFastBurn      # SLO: 99.9% triggers fired within 5s
  expr: |
    (sum(rate(trigger_late_total[1h])) / sum(rate(trigger_total[1h]))) > (14.4 * 0.001)
    and
    (sum(rate(trigger_late_total[5m])) / sum(rate(trigger_total[5m]))) > (14.4 * 0.001)
  labels: { severity: page }
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["App Services (traceparent)"] -->|"OTLP"| Col["OTel Collector (Tail Sample + PII Scrub)"]
    Col --> Metrics["Prometheus (RED + Burn-Rate Alerts)"]
    Col --> Traces["Tempo / Jaeger Span Waterfall"]
    Logs["Fluent Bit"] --> Loki["Loki / OpenSearch Logs"]
```

### M3. Explain PACELC and why it's more practical than CAP.
🎤 (~1 min) "CAP gets all the textbook spotlight, yet **PACELC** is the model architects actually live by every Tuesday afternoon. It says: if there is a Partition, choose Availability or Consistency; Else—during normal operation—choose Latency or Consistency. Network partitions are rare, whereas the latency-versus-consistency trade-off happens on every single request. Look at real databases through that lens: DynamoDB and Cassandra default to PA/EL—fast, eventually consistent reads, with strong reads costing extra latency. Cloud Spanner and single-primary Postgres sit on PC/EC—paying synchronization latency for consistency. Even within one system you split the choice by workflow. In our ticketing platform, train search ran **EL**—cached, blazing fast, slightly stale—while seat booking ran **EC**, happily paying the latency tax to read straight from the primary."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Part{"Network Partition P?"}
    Part -->|"Yes -> Choose CP"| CP["CP (Ledgers): Reject Without Quorum (R + W > N)"]
    Part -->|"Yes -> Choose AP"| AP["AP (Cart/Feed): Local Writes + CRDT Merge"]
    Part -->|"No (Else)"| EL["Trade Off Latency vs Consistency
Async Replica vs Sync Quorum"]
```

### M4. Consistency models you design with?
🎤 (~1 min) "Treating consistency as a single global switch is like serving every meal either frozen or piping hot—it ruins half the menu. In practice, I design with five distinct consistency models. **Strong or linearizable** guarantees every read sees the latest write, essential for seat holds. Sequential or causal preserves cause and effect so a reply never precedes the original post. **Read-your-writes** ensures a user sees their own action immediately, critical right after hitting 'pause job' in an admin console. Monotonic reads guarantee a user's view never steps backward in time. Finally, **eventual consistency** works cleanly for search projections and notifications. In every HLD, I map the exact consistency model **per use case**, because both 'strong everywhere' and 'eventual everywhere' are costly architectural mistakes."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Part{"Network Partition P?"}
    Part -->|"Yes -> Choose CP"| CP["CP (Ledgers): Reject Without Quorum (R + W > N)"]
    Part -->|"Yes -> Choose AP"| AP["AP (Cart/Feed): Local Writes + CRDT Merge"]
    Part -->|"No (Else)"| EL["Trade Off Latency vs Consistency
Async Replica vs Sync Quorum"]
```

### M5. Designing HA within a region on Kubernetes/OpenShift or AWS ✅
🎤 (~1.5 min) "High availability inside a region is about removing every single-point-of-failure domino before one tips over. On Kubernetes, OpenShift, or AWS, I design in four layers. First, compute: run at least 3 replicas across **availability zones** using topology spread constraints, **PodDisruptionBudgets**, readiness and liveness probes, graceful shutdown, and HPA. Second, state: deploy Aurora Multi-AZ or Postgres with Patroni for automatic failover, clustered or replicated Redis, and Kafka with replication factor 3, `min.insync.replicas=2`, and AZ rack awareness. Third, keep **services stateless** so any pod handles any request, spread load balancers and NAT gateways across zones, and isolate failures with bulkheads and circuit breakers. Fourth, prove it in game days by killing pods and failing over databases. In our scheduler, clustered Quartz across OpenShift pods used database locks so losing a pod meant another node picked up its triggers—sustaining **99.99%** availability."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Git["Git Repo (Helm / Kustomize)"] -->|"Pull Sync"| Argo["Argo CD + Rollouts"]
    Argo -->|"Canary 10% -> 50% -> 100%"| GW["K8s Gateway API (HTTPRoute)"]
    GW --> Pods["EKS Pods (PreStop + ReadinessProbe)"]
    HPA["HPA / KEDA Lag"] -->|"Pending Pods"| Karp["Karpenter Spot/On-Demand Node"]
```

### M6. DR strategies, and how you choose?
🎤 (~1 min)

| Strategy | RTO / RPO | Cost | Use |
|---|---|---|---|
| Backup & restore | hours / hours | $ | Internal tools, analytics |
| Pilot light | tens of min / minutes | $$ | Core data replicated, compute off |
| Warm standby | minutes / seconds–minutes | $$$ | Booking, scheduler |
| Active-active multi-region | ~0 / ~0 (per data model) | $$$$ | Global, revenue-critical, with conflict strategy |

"Choose by the business cost of downtime and data loss. And **drill it**: an untested DR plan is a hope, not a plan."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant DNS as Route 53 Health / ARC
    participant RegA as Region A Primary Active
    participant RegB as Region B Active / Warm
    participant Data as Global DB + MSK MirrorMaker2
    RegA->>Data: Sync Cross-Region Replication (RPO=0/Near-0)
    Note over DNS,RegA: Region A Health Check Fails
    DNS->>RegB: Shift Traffic < 30s RTO
    RegB->>Data: Promote Local Leader + Serve Writes
```

### M7. Capacity planning: do the math for the ticketing peak.
🎤 (~1.5 min) "Capacity planning is back-of-the-envelope physics before you write a line of Terraform. Our ticketing platform serves roughly 1M users a day, yet traffic concentrates sharply in a **morning rush**: around 3,500 booking requests per second at peak, with search running 10–20× higher. Never guess pod capacity—our load tests measured one booking pod at roughly 250 req/s within our P99 target. Divide 3,500 by 250 for 14 pods, multiply by **1.5× headroom** for 21 pods, and spread 7 per AZ across 3 AZs. At 3–4 writes per booking including the outbox, Postgres would face 12–14k writes/s—which is exactly why seat holds lived in Redis and only confirmations hit Postgres. On Kafka, 4 events per booking means roughly 14k msgs/s, or 14 MB/s at 1 KB each, so we sized 24–48 partitions for **consumer parallelism**, validated at 1.5× peak, and kept a scaling runbook."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    DAU["1. DAU & Actions/Day"] -->|"Peak = 3x Avg"| QPS["2. Avg & Peak QPS (div 86,400)"]
    QPS -->|"x Payload Bytes"| BW["3. Network Ingress/Egress Gbps"]
    DAU -->|"x Retention Days x 3x Replicas"| Disk["4. Total Storage TB + RAM 20% Hot Cache"]
```

### M8. Caching strategies and their failure modes?
🎤 (~1.5 min) "A cache is like a kitchen counter: brilliant for speed until it overflows or serves yesterday's soup. Most systems start with **cache-aside**—the app checks cache, falls back to the DB, and populates on miss, which our scheduler used with Redis—alongside read-through, write-through, risky write-behind, and refresh-ahead patterns. What separates senior architects is planning for five failure modes: **stampedes** when a hot key expires, solved with single-flight, `refreshAfterWrite`, and jittered TTLs; stale data, solved with TTLs plus event-driven invalidation like our Redis pub/sub setup; **cache penetration** from bogus keys, stopped with negative caching or bloom filters; avalanches from mass expiry or node loss, cushioned by jitter, replicas, and DB circuit breakers; and cold starts, handled via warm-up. In ticketing, we layered **L1 + L2** caching using Caffeine and Redis behind CDN and browser caches for static schedules."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["App Request"] --> L1{"L1: Caffeine Local Cache?"}
    L1 -->|"Hit"| Ret["Return < 1ms"]
    L1 -->|"Miss"| L2{"L2: Redis / Valkey
+ Singleflight / XFetch?"}
    L2 -->|"Hit"| Ret
    L2 -->|"1 Winner Rebuilds"| DB[("Primary DB")]
    DB -->|"Write + Redis Pub/Sub Invalidation"| L1
```

### M9. Database scaling options in order?
🎤 (~1 min) "When a database groans under load, jumping straight to sharding is like demolishing your house to fix a leaky faucet. I scale databases in strict order of return on complexity. One: fix slow queries and missing indexes with **`EXPLAIN ANALYZE`**—always the cheapest, biggest win. Two: add connection pooling and right-size pools using PgBouncer or Hikari. Three: offload repeated reads with caching. Four: add read replicas for read-heavy workloads, watching replication lag and read-your-writes guarantees. Five: introduce time- or key-based **partitioning** to keep indexes small and enable partition pruning, as we did in the CRM engine. Six: scale vertically when hardware headroom is cheaper than engineering time. Seven: only as a last resort, adopt **sharding** or a distributed database—or apply **CQRS** to route reads into a purpose-built store."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["40 EKS Pods (HikariCP Max=10)"] -->|"400 App Conns"| Proxy["AWS RDS Proxy / PgBouncer
(Transaction Multiplexing)"]
    Proxy -->|"40-80 Persistent DB Conns
(2*Cores + Spindles)"| RDS[("Aurora PostgreSQL Primary")]
    App -->|"Hold TX ONLY During SQL"| Note["Never Wrap HTTP Calls Inside @Transactional"]
```

### M10. How do you run a load test that actually tells you something? ✅
🎤 (~1.5 min) "Running a load test against an empty database with uniform traffic is just generating flattering fiction. A meaningful load test begins with a **production workload model**: real request mixes, think times, skewed data like hot trains, and the true peak shape. Run it in an environment matching production sizing with realistic data volumes, because an empty DB always lies. I run five distinct test shapes: baseline, expected peak load, **stress** to locate the breaking point, **soak** for 8+ hours to expose memory leaks and pool exhaustion, and spike tests. Observe client-side percentiles alongside server signals—CPU, GC, connection pools, DB waits, and Kafka lag—and **change one variable at a time** between runs. I used JMeter with Lighthouse for the front end, though Gatling and k6 shine for code-based scenarios in the repo, complemented by a fast CI smoke test to catch regressions early."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```


### M11. Frontend performance as an NFR ✅
🎤 (~1 min) "Think of a storefront window: even if the warehouse is fast, shoppers leave if the front door takes five seconds to slide open. That is why I treat frontend speed as a first-class NFR using **Core Web Vitals**—LCP under 2.5 seconds, INP under 200 milliseconds, and CLS under 0.1—enforced by **Lighthouse** in CI and real-user monitoring in production. To hit those numbers, we cut payload and blocking work: code splitting with lazy routes, image optimization, caching behind a CDN, SSR or static generation in Next.js where SEO and first paint matter, eliminating render-blocking requests, virtualized long lists, and memoization only where profiling proves re-render cost. The trade-off is build and hydration complexity, so we optimize where telemetry hurts. In ticketing, Lighthouse flagged an oversized booking dashboard bundle; **splitting that bundle** was part of the end-to-end fix."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    User["Global User"] --> Edge["CDN Edge PoP (< 20ms RTT)"]
    Edge -->|"Cache Hit (Cache-Control: immutable)"| User
    Edge -->|"Origin Shield Miss + OAC"| Origin["Private S3 / ALB Origin"]
```


### M12. Observability: logs, metrics, traces. What's your standard?
🎤 (~1 min) "Flying a distributed system without unified telemetry is like driving at night with three dashboards that never share a clock. My observability standard starts with **metrics** via Micrometer to Prometheus for SLIs and alerting: RED—rate, errors, duration—for services, and USE—utilization, saturation, errors—for resources. Second, distributed **traces** with OpenTelemetry reveal exactly where time disappears across services. Third, **structured JSON logs** carrying `traceId`, tenant, and hashed user IDs flow centrally into Loki or ELK. The trade-off is cardinality and storage cost, so high-cardinality IDs live in logs and traces while metrics stay lean. Every service ships with golden-signal dashboards, SLO burn alerts, and linked runbooks—the exact **Prometheus, Loki, and Grafana** stack I ran on getConsenso."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Svc["App Services (traceparent)"] -->|"OTLP"| Col["OTel Collector (Tail Sample + PII Scrub)"]
    Col --> Metrics["Prometheus (RED + Burn-Rate Alerts)"]
    Col --> Traces["Tempo / Jaeger Span Waterfall"]
    Logs["Fluent Bit"] --> Loki["Loki / OpenSearch Logs"]
```

---

## Advanced

### A1. Multi-region design: what's CP, what's AP? ✅
🎤 (~2 min) "Treating a multi-region system as uniformly consistent is like locking every door in a city to guard one bank vault. I start with **data classification by consistency need**. In ticketing, **seat inventory is CP** so we never double-sell: either a single-writer home region owns each train or route with other regions forwarding writes, or consensus-based distributed SQL like Spanner, CockroachDB, or Aurora DSQL pays cross-region write latency. During a partition, non-owner regions reject or queue bookings—staying available for search, not booking. Schedules, train positions, and search are **AP**, replicated asynchronously via Aurora Global Database or DynamoDB global tables, accepting seconds of staleness and their conflict semantics; user profiles use AP with last-writer-wins or merge since conflicts are rare and cheap. Payments stay anchored to the provider's region, idempotent with reconciliation. Pair that with Route 53 latency or geo DNS, health checks, failover runbooks, and regular failover tests, making **trade-offs explicit per dataset** in the SAD rather than claiming the whole system is highly available and consistent."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant DNS as Route 53 Health / ARC
    participant RegA as Region A Primary Active
    participant RegB as Region B Active / Warm
    participant Data as Global DB + MSK MirrorMaker2
    RegA->>Data: Sync Cross-Region Replication (RPO=0/Near-0)
    Note over DNS,RegA: Region A Health Check Fails
    DNS->>RegB: Shift Traffic < 30s RTO
    RegB->>Data: Promote Local Leader + Serve Writes
```

### A2. End-to-end performance tuning case: from symptom to proof ✅
🎤 (~2 min) "When a highway jams with every engine idling, you don't add horsepower—you find the tollbooth blocking traffic. In our scheduler, the symptom was a **680 ms P99** on the state-transition API during batch windows while CPU stayed calm—pointing straight to contention, not compute. Thread dumps showed request threads waiting on Hikari connections; `pg_stat_activity` caught sessions waiting on row locks; `pg_locks` confirmed `FOR UPDATE` holds spanning full trigger evaluation and validation; and `pg_stat_statements` flagged repeated job-metadata reads as top queries. We made three targeted fixes: narrow the **pessimistic lock** strictly to atomic state acquisition—claim, transition, commit—moving validation and downstream calls outside the transaction; cache job definitions and cron metadata in Redis with a ~10-minute TTL plus pub/sub invalidation, cutting ~80% of reads; and add a lock timeout to fail fast. Re-running the identical JMeter load proved it: **P99 dropped from 680 to 210 ms**, lock waits fell ~75%, delivering ~3× concurrent capacity, guarded afterward by lock-wait dashboards and pipeline perf tests."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    DAU["1. DAU & Actions/Day"] -->|"Peak = 3x Avg"| QPS["2. Avg & Peak QPS (div 86,400)"]
    QPS -->|"x Payload Bytes"| BW["3. Network Ingress/Egress Gbps"]
    DAU -->|"x Retention Days x 3x Replicas"| Disk["4. Total Storage TB + RAM 20% Hot Cache"]
```


### A3. Define NFRs as architecture fitness functions in CI
🎤 (~1.5 min) "An architecture rule written only in a wiki is like a speed limit with no radar—everyone ignores it under deadline pressure. **Architecture fitness functions** turn NFRs into automated CI checks. On every build, I enforce **dependency rules** with ArchUnit—blocking module cycles and keeping domain code independent of Spring—and fail builds on breaking OpenAPI diffs. For **performance budgets**, a Gatling smoke test on every merge to main checks P95 under X at Y rps, alongside a Lighthouse budget for bundle size and LCP. Security gates enforce dependency CVE thresholds, container image scans, and secret scans. For resilience and operability, custom ArchUnit or lint rules verify every outbound client sets a timeout and every service exposes health and metrics endpoints. The trade-off is slightly heavier builds, kept fast with smoke-scale runs, so NFRs become **part of the build** instead of a forgotten document."

```java
@ArchTest
static final ArchRule domain_is_framework_free =
    noClasses().that().resideInAPackage("..domain..")
               .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "jakarta.persistence..");
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    User["Global User"] --> Edge["CDN Edge PoP (< 20ms RTT)"]
    Edge -->|"Cache Hit (Cache-Control: immutable)"| User
    Edge -->|"Origin Shield Miss + OAC"| Origin["Private S3 / ALB Origin"]
```


### A4. Design for 10× growth: what changes?
🎤 (~1.5 min) "Building for 10× scale on day one is like laying a ten-lane bridge for a village—you burn budget before traffic ever arrives. Instead, I use a capacity model to find the **first thing that breaks**. Usually it is the **database write path**, requiring partitioning, CQRS, or moving hot contended data to purpose-built stores; synchronous fan-out needing async decoupling, caching, or collapsed requests; and single-partition hot keys that must be re-keyed or split. You also hit **operational limits**—connection counts, Kafka partition counts, cloud quotas—plus unacceptable linear cost growth and organizational scaling around service-aligned teams, a platform team, and paved roads. I present a **phased plan with clear triggers**—at 2× add read replicas, at 5× partition bookings by date—so you neither over-build today nor block 10× growth tomorrow."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prod["Producer (Avro / Protobuf)"] -->|"Fetch Schema ID"| SR["Schema Registry (BACKWARD)"]
    Prod -->|"hash(key) % N"| B["Broker Leader Partition (Page Cache)"]
    B -->|"ISR Sync acks=all"| Rep["Follower Brokers"]
    B -->|"sendfile() Zero-Copy -> NIC"| Cons["Consumer Group"]
```

### A5. Chaos engineering: how do you introduce it safely?
🎤 (~1 min) "You don't test fire sprinklers by burning down the building—you run controlled drills with an extinguisher in hand. Chaos engineering begins with a **steady-state hypothesis** tied to SLIs. We run experiments in staging first, then enter production with a tight **blast radius** and an abort switch. Using Chaos Mesh, Litmus, or AWS FIS, we kill pods or nodes, inject dependency latency to verify timeouts and circuit breakers, fail over the DB, drop a broker, expire certificates, and exhaust disk. The trade-off is controlled operational risk, which strict guardrails contain, and every finding becomes a fix plus a regression experiment. In our scheduler, injecting downstream latency validated **dual-channel failover**, proving jobs moved cleanly to Kafka without loss."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### A6. How do you balance consistency, latency and cost in a data-store decision?
🎤 (~1 min) "Choosing a database before mapping access patterns is like buying a truck before knowing if you're hauling parcels or concrete. I write down **access patterns first**—queries per second, read/write ratio, item size, consistency need, latency target, and growth—then score candidates on an **evaluation matrix**: fit to access patterns, consistency model, operational burden, cost at 1× and 10×, team skills, and ecosystem. That decision and its future triggers go into an ADR. Because no single engine wins everywhere, the balanced answer is often **polyglot**: Postgres for transactional truth, Redis for holds and caches, a search engine for discovery, and object storage plus a table format for analytics."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    DAU["1. DAU & Actions/Day"] -->|"Peak = 3x Avg"| QPS["2. Avg & Peak QPS (div 86,400)"]
    QPS -->|"x Payload Bytes"| BW["3. Network Ingress/Egress Gbps"]
    DAU -->|"x Retention Days x 3x Replicas"| Disk["4. Total Storage TB + RAM 20% Hot Cache"]
```


### A7. What is tail-latency amplification and how do you fight it?
🎤 (~1 min) "Imagine a group dinner where nobody eats until the slowest dish leaves the kitchen—at a table of a hundred, someone's plate is always late. That is **tail-latency amplification**: when one request fans out to N services, the slowest call dominates. Across 100 sub-calls, even a 1% slow rate per call makes most overall requests slow. To fight it, I shrink fan-out first by aggregating data or building **CQRS read models**, and keeping hot paths in memory. Where fan-out remains, we apply request coalescing, timeouts with partial results, and **hedged requests**—sending a backup call after the P95 delay to another replica. Because hedging amplifies traffic, the strict trade-off is limiting it to idempotent reads."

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

### A8. NFR decisions that could have been better ✅
🎤 (~1 min) "Strong architecture isn't about never slipping—it's about spotting where convenient shortcuts age poorly. Three NFR decisions stand out for me. First, setting **one SLO for the whole scheduler** was too coarse; a payment batch job and a nightly report don't deserve the same objective, and per-tier SLOs would have focused effort far better. Second, load testing ticketing with **synthetic uniform data** completely missed hot-train skew, which an incident forced us to fix with production-shaped data. Third, running **DR drills only annually** allowed runbook drift to accumulate; quarterly, smaller drills would have caught gaps much earlier. The trade-off is upfront discipline, which always costs less than production surprises."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Old["One SLO for whole scheduler (99.9%)"] --> Pain["Critical booking path hidden behind low-risk batch jobs"]
    Pain --> Better["Tier SLOs per user journey"]
    Better --> T1["Booking API: 99.95% / p99 < 300 ms"]
    Better --> T2["Notifications: 99.5% / async, retries"]
    Better --> T3["Reports: 99% / best effort"]
    T1 --> Budget["Error budget policy: freeze releases when burn rate is high"]
```

