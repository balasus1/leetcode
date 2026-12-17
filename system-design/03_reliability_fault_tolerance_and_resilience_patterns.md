# Reliability, Fault Tolerance & Resilience Patterns
### Master Architecture Guide for Senior & Principal Interviews

---

## 1. Reliability Metrics: SLAs, SLOs, SLIs & The High-Availability Math

Here is how I frame reliability for leadership: if you cannot measure it, you cannot promise it, and if you promise 100%, you just froze every feature release. In production distributed systems, we separate three layers. First, the Service Level Indicator, or SLI, is your hard telemetry—for example, 99.95% of HTTP requests returning status below 500 within 200ms. Second, the Service Level Objective, or SLO, is the target reliability engineering and product agree on, such as 99.99% monthly availability, creating an error budget for safe innovation. Finally, the Service Level Agreement, or SLA, is the legal contract carrying real financial penalties when breached.

```
+---------------------------------------------------------------------------------------------------+
| THE DOWNTIME TOLERANCE PER AVAILABILITY TIER                                                      |
|                                                                                                   |
| Availability "Nines" | Monthly Downtime  | Yearly Downtime   | Typical Architecture Archetype     |
| -------------------- | ----------------- | ----------------- | ---------------------------------- |
| 99.0%  (2 Nines)     | 7.31 Hours        | 3.65 Days         | Single VM, local MySQL, no backup  |
| 99.9%  (3 Nines)     | 43.83 Minutes     | 8.77 Hours        | Multi-AZ VMs, Read Replicas, Auto-scale |
| 99.99% (4 Nines)     | 4.38 Minutes      | 52.60 Minutes     | Multi-AZ Active-Active, Auto Failover|
| 99.999%(5 Nines)     | 26.30 Seconds     | 5.26 Minutes      | Multi-Region Active-Active, Spanner|
+---------------------------------------------------------------------------------------------------+
```

### Composite Availability in Distributed Topologies

When multiple components interact in a distributed path:

1. **Components in Series (Dependent Chains)**:
   Overall system availability is the **product** of individual component availabilities. It is always **lower** than the least reliable component.
   $$A_{\text{series}} = A_1 \times A_2 \times A_3 \times \dots \times A_n$$
   *Example*: Service ($99.9\%$), Cache ($99.9\%$), Database ($99.9\%$):
   $$A_{\text{series}} = 0.999 \times 0.999 \times 0.999 = 0.9970 \quad (99.70\% \text{ Availability})$$

2. **Components in Parallel (Redundant Replicas)**:
   Overall availability increases because failure requires **all** redundant nodes to fail simultaneously.
   $$A_{\text{parallel}} = 1 - (1 - A_1) \times (1 - A_2) \times \dots \times (1 - A_n)$$
   *Example*: Two redundant database replicas, each $99.0\%$ available:
   $$A_{\text{parallel}} = 1 - (1 - 0.99)^2 = 1 - (0.01)^2 = 1 - 0.0001 = 0.9999 \quad (99.99\% \text{ Availability})$$

#### Visual Architecture / Flow

```mermaid
flowchart LR
    UI["React Component"] -->|"Batch / GraphQL / Aggregated BFF"| Net["Deduplicated Network Call (-80% Requests)"]
    Net --> Cache["TanStack Query Server Cache (TTL + Tag Invalidate)"]
    Local["Zustand Minimal UI Store"] --> UI
```

---

## 2. Circuit Breaker Pattern: State Machine & Failure Isolation

What actually kills a microservice architecture is rarely a slow service—it is healthy services waiting politely for a broken one. When a downstream dependency like a third-party payment gateway or recommendation service stalls or fails, upstream callers that block on long timeouts rapidly exhaust their own thread pools, triggering cascading failures across the entire microservice mesh. A circuit breaker acts like an electrical panel's safety switch, tracking failure rates across closed, open, and half-open states. When errors spike, it trips open and fails fast, protecting upstream capacity and giving the struggling dependency breathing room to recover cleanly.

```
+---------------------------------------------------------------------------------------------------+
| THE CIRCUIT BREAKER FINITE STATE MACHINE (FSM)                                                    |
|                                                                                                   |
|                       ┌──────────────────────────────────────────────┐                            |
|                       │                                              │                            |
|                       ▼                                              │ Success Rate > Threshold   |
|               ┌───────────────┐     Failure Rate > Limit    ┌─────────────────┐                   |
|               │    CLOSED     │ ──────────────────────────► │      OPEN       │                   |
|               │ (Normal Flow) │                             │ (Fail Fast 0ms) │                   |
|               └───────────────┘                             └─────────────────┘                   |
|                       ▲                                              │                            |
|                       │                                              │ Sleep Window Expired       |
|                       │                                              ▼ (e.g. 10 seconds)          |
|                       │                                     ┌─────────────────┐                   |
|                       │                                     │    HALF-OPEN    │                   |
|                       └──────────────────────────────────── │ (Canary Probes) │                   |
|                                                             └─────────────────┘                   |
|                                                                      │                            |
|                                                                      │ Canary Probe Failed        |
|                                                                      └────────────────────────────┘
+---------------------------------------------------------------------------------------------------+
```

### State Transitions & Implementation Mechanics

1. **Closed (Healthy)**: Requests pass through normally. A sliding window (time-based or count-based, e.g., last 100 requests) records successes and failures.
2. **Open (Fault Detected)**: When failure rate exceeds threshold (e.g., $> 50\%$ errors or $> 2000\text{ms}$ latency), the breaker trips to `OPEN`. All incoming calls immediately **fail fast (0ms latency)** without making a network call, returning a cached fallback or error.
3. **Half-Open (Canary Testing)**: After a sleep duration (e.g., 10 seconds), the breaker transitions to `HALF-OPEN`. It permits a small bounded number of trial requests (e.g., 5 probe requests).
   - If trial requests succeed, the breaker returns to `CLOSED`.
   - If any trial request fails, it immediately returns to `OPEN` for another sleep cycle.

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

## 3. Exponential Backoff & Jitter: Mitigating the Thundering Herd

The cruelest irony in distributed systems happens right after you fix an outage: your own clients knock the database straight back offline. When a downstream database recovers from a temporary outage, millions of waiting clients retrying at identical fixed intervals unleash a synchronized Retry Storm—the classic Thundering Herd—that overwhelms the cold instance again. Exponential backoff doubles the wait between attempts so pressure eases quickly, while randomized jitter spreads those retries across a smooth window instead of one lethal spike. An architect pairs both because retries without jitter merely synchronize your next self-inflicted outage under real production load.

```
+---------------------------------------------------------------------------------------------------+
| RETRY POLICIES COMPARISON                                                                         |
|                                                                                                   |
| 1. Naive Fixed Retry:                                                                             |
|    Retry at: t=1s, 2s, 3s, 4s  --> Synchronized spikes crash recovering database.                 |
|                                                                                                   |
| 2. Exponential Backoff:                                                                           |
|    Interval = Base * 2^(Attempt)                                                                  |
|    Retry at: t=1s, 2s, 4s, 8s, 16s                                                                |
|                                                                                                   |
| 3. Full Jitter (AWS Recommended Algorithm):                                                       |
|    Sleep = Random_Between(0, Min(Max_Sleep, Base * 2^(Attempt)))                                  |
|    Spreads requests uniformly across time spectrum, eliminating synchronized traffic peaks.       |
+---------------------------------------------------------------------------------------------------+
```

### Mathematical Jitter Formulas (AWS Architecture Research)

```typescript
export class RetryPolicy {
  public static calculateFullJitter(attempt: number, baseMs: number = 100, maxMs: number = 10000): number {
    const exponentialCap = Math.min(maxMs, baseMs * Math.pow(2, attempt));
    return Math.floor(Math.random() * exponentialCap); // Uniform distribution [0, exponentialCap]
  }

  public static calculateDecorrelatedJitter(previousSleep: number, baseMs: number = 100, maxMs: number = 10000): number {
    const sleep = Math.min(maxMs, Math.random() * (previousSleep * 3 - baseMs) + baseMs);
    return Math.floor(sleep);
  }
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

---

## 4. Bulkhead Pattern: Thread & Resource Isolation

Named after the watertight bulkheads in naval ships that stop a hull breach in one compartment from sinking the entire vessel, the bulkhead pattern brings strict blast-radius containment to software. Without isolation, a single noisy neighbor or slow downstream endpoint drains a shared thread or connection pool, taking down unrelated critical features. By partitioning threads, semaphores, or compute pools per dependency, an architect trades a small amount of peak resource sharing for guaranteed survival: one subsystem can flood completely while checkout, login, and core revenue flows keep sailing unaffected.

```
+---------------------------------------------------------------------------------------------------+
| BULKHEAD RESOURCE ISOLATION                                                                       |
|                                                                                                   |
| [ Global Service ThreadPool (100 Threads) ] -- NAIVE SPOF:                                        |
| If /analytics becomes slow, it consumes all 100 threads. /checkout and /auth are starved and die! |
|                                                                                                   |
| [ BULKHEAD ISOLATION (Dedicated Thread Pools per critical path) ]:                                |
| ┌─────────────────────────┐  ┌─────────────────────────┐  ┌─────────────────────────┐             |
| │  Auth & Identity Pool   │  │  Checkout & Order Pool  │  │  Analytics & Recs Pool  │             |
| │  (30 Dedicated Threads) │  │  (50 Dedicated Threads) │  │  (20 Dedicated Threads) │             |
| └─────────────────────────┘  └─────────────────────────┘  └─────────────────────────┘             |
|  * If Analytics degrades, its 20 threads fill up and reject with HTTP 429.                        |
|  * Checkout & Auth continue operating at 100% throughput and zero impact.                         |
+---------------------------------------------------------------------------------------------------+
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

## 5. Rate Limiting Algorithms: Architectural Comparison & Redis Lua

Every public API faces two threats: malicious attackers and well-meaning customers having a sudden traffic spike. Rate limiting is the front-door bouncer that shields your platform from denial-of-service, abusive scraping, brute-force attacks, and cascading queue overflows. Choosing the right algorithm is a classic trade-off between burst flexibility, memory footprint, and boundary accuracy: token buckets allow brief bursts, leaky buckets enforce steady pacing, and sliding windows prevent edge-of-minute spikes. In distributed fleets, running these counters inside atomic Redis Lua scripts eliminates read-modify-write race conditions across stateless gateways, trading one fast in-memory hop for consistent global enforcement.

```
+---------------------------------------------------------------------------------------------------+
| RATE LIMITING ALGORITHMS                                                                          |
|                                                                                                   |
| 1. Token Bucket: Tokens added at constant rate. Burst allowed up to bucket capacity.             |
| 2. Leaky Bucket: Requests enter FIFO queue; processed at smooth constant leak rate. Zero bursts.  |
| 3. Fixed Window: Counts requests per discrete minute. Flaw: 2x burst across window boundaries.    |
| 4. Sliding Window Log: Stores timestamp per request in Sorted Set. High memory: O(Requests).      |
| 5. Sliding Window Counter: Approximates rate using weighted sum of previous & current window.     |
+---------------------------------------------------------------------------------------------------+
```

### Sliding Window Counter (Weighted Interpolation Formula)

Given window size $W = 60\text{s}$, previous window count $C_{\text{prev}}$, current window count $C_{\text{curr}}$, and current time offset into current window $t_{\text{offset}}$:

$$\text{Estimated Requests} = C_{\text{prev}} \times \left( \frac{W - t_{\text{offset}}}{W} \right) + C_{\text{curr}}$$

If $\text{Estimated Requests} \ge \text{Limit}$, reject with `HTTP 429 Too Many Requests`. Memory footprint is constant: **$O(1)$ space (2 integers per user)**.

```
+---------------------------------------------------------------------------------------------------+
| SLIDING WINDOW INTERPOLATION DIAGRAM                                                              |
|                                                                                                   |
|  [ Previous Window: 12:00 - 12:01 ]      [ Current Window: 12:01 - 12:02 ]                        |
|  Count = 80 Requests                     Count = 30 Requests                                      |
|                                          Current Time = 12:01:18 (Offset = 18s / 30% of window)   |
|                                                                                                   |
|  Weight of Previous Window = 70% (100% - 30%)                                                     |
|  Estimated Requests = (80 * 0.70) + 30 = 56 + 30 = 86 Requests                                    |
|  If Limit = 100: PASS (86 < 100). Increment current counter to 31.                               |
+---------------------------------------------------------------------------------------------------+
```

### Production Distributed Rate Limiter in Redis (Atomic Lua Script)

```lua
-- KEYS[1]: Rate limit key (e.g., "ratelimit:user_45892:1201")
-- KEYS[2]: Previous window key (e.g., "ratelimit:user_45892:1200")
-- ARGV[1]: Max limit per window (e.g., 100)
-- ARGV[2]: Current window elapsed percentage (0.0 to 1.0, e.g., 0.30)
-- ARGV[3]: Window TTL in seconds (e.g., 120)

local current_count = tonumber(redis.call('get', KEYS[1]) or '0')
local previous_count = tonumber(redis.call('get', KEYS[2]) or '0')
local limit = tonumber(ARGV[1])
local elapsed_percent = tonumber(ARGV[2])
local ttl = tonumber(ARGV[3])

local estimated_requests = math.floor(previous_count * (1.0 - elapsed_percent) + current_count)

if estimated_requests >= limit then
    return 0 -- REJECT (HTTP 429)
else
    redis.call('incr', KEYS[1])
    redis.call('expire', KEYS[1], ttl)
    return 1 -- ALLOW
end
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Tenant API Request"] --> Lua["Atomic Redis Lua Script
Refill Tokens + Check >= 1"]
    Lua -->|"Allowed"| Up["Upstream + X-RateLimit-Remaining"]
    Lua -->|"Empty"| R429["429 Too Many Requests + Retry-After"]
```

---

## 6. Health Checks & Kubernetes Probes: Liveness vs Readiness vs Startup

```
+---------------------------------------------------------------------------------------------------+
| KUBERNETES PROBE LIFE CYCLE                                                                       |
|                                                                                                   |
| 1. Startup Probe:                                                                                 |
|    - Runs on container launch until initialization completes (DB schema migrations, JVM warmup).  |
|    - Disables liveness/readiness probes until it passes, preventing premature kill cycles.        |
|                                                                                                   |
| 2. Readiness Probe (/health/ready):                                                               |
|    - Validates if pod can accept live traffic (e.g., DB pool connected, cache primed).            |
|    - If FAIL: Removes pod IP from K8s Service / Ingress endpoints. DOES NOT RESTART CONTAINER.     |
|                                                                                                   |
| 3. Liveness Probe (/health/live):                                                                 |
|    - Validates if container process is deadlocked or in a fatal unrecoverable loop.               |
|    - If FAIL: Kubelet immediately sends SIGKILL and restarts the container.                       |
|    * CRITICAL RULE: NEVER check downstream external dependencies (DB/Redis) in Liveness probes.   |
|      If DB goes down, every pod's liveness probe fails, restarting all pods in a catastrophic      |
|      global crash loop!                                                                           |
+---------------------------------------------------------------------------------------------------+
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    DNS["GeoDNS / Anycast IP"] --> L4["L4 NLB (TCP Pass-Through, Ultra-Low Latency)"]
    L4 --> L7["L7 ALB / Envoy (TLS Terminate, Path Route, WAF, Sticky)"]
    L7 -->|"Health Probe /healthz"| Back["Healthy App Instances"]
```
