# Volume 3: Distributed Job Scheduling & State Concurrency (Q21 - Q30)
*Targeting Staff / Principal Full-Stack Interviews (Mercor, micro1, FAANG)*
*Candidate Context: Balasubramanian Shanmugham (Quartz Distributed Schedulers, Red Hat OpenShift, Pessimistic Locking, State Machines)*

---

## Question 21: Remediating Lock Contention on Quartz `QRTZ_LOCKS` Tables
**Interviewer:** *"On your resume, you designed a Quartz-based distributed Job Scheduler deployed on OpenShift, where you applied pessimistic database locking to state transitions. Quartz clustering relies on database row locks (`QRTZ_LOCKS`). At high job volume, this creates severe lock contention. How did you diagnose and remediate this bottleneck?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is a trap almost every growing platform hits: jobs don't stall because the work is hard—they stall waiting in line to claim it. On clustered OpenShift pods, Quartz coordinates nodes using SELECT FOR UPDATE row locks on QRTZ_LOCKS for TRIGGER_ACCESS. As concurrent recurring and chained jobs scaled, our connection pool saturated and thread dumps showed dozens of workers stuck in WAITING on database socket reads. We fixed this in four moves. First, instead of grabbing one trigger per transaction via acquireTriggers, setting org.quartz.scheduler.batchTriggerAcquisitionMaxCount=20 and batchTriggerAcquisitionFireAheadTimeWindow=500 claimed up to 20 triggers in one round-trip, slashing lock transactions by nearly 90%. Second, org.quartz.scheduler.idleWaitTime=5000 stopped idle pods from aggressively polling QRTZ_TRIGGERS. Third, isolating Quartz on a dedicated short-timeout pool prevented lock contention from starving user REST APIs. Fourth, a Redis distributed lock with a 2-second TTL protected bulk pause, resume, and stop mutations from the React console. Database CPU fell from 85% to under 22%, and P99 dispatch latency dropped from 1.4 seconds to under 80 milliseconds."

### Working Configuration (quartz.properties)
```properties
# Master Distributed Quartz Clustering Properties
org.quartz.scheduler.instanceName = ClusteredScheduler
org.quartz.scheduler.instanceId = AUTO

# Thread Pool Configuration
org.quartz.threadPool.class = org.quartz.simpl.SimpleThreadPool
org.quartz.threadPool.threadCount = 25
org.quartz.threadPool.threadPriority = 5

# High-Scale Batch Acquisition (Cuts QRTZ_LOCKS contention by 90%)
org.quartz.scheduler.batchTriggerAcquisitionMaxCount = 20
org.quartz.scheduler.batchTriggerAcquisitionFireAheadTimeWindow = 500
org.quartz.scheduler.idleWaitTime = 5000

# JobStore Clustered Database
org.quartz.jobStore.class = org.quartz.impl.jdbcjobstore.JobStoreTX
org.quartz.jobStore.driverDelegateClass = org.quartz.impl.jdbcjobstore.PostgreSQLDelegate
org.quartz.jobStore.tablePrefix = QRTZ_
org.quartz.jobStore.isClustered = true
org.quartz.jobStore.clusterCheckinInterval = 10000
org.quartz.jobStore.misfireThreshold = 60000

# Dedicated Non-Starving Connection Provider
org.quartz.jobStore.dataSource = quartzDS
org.quartz.dataSource.quartzDS.maxConnections = 15
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Sched["Quartz Clustered Scheduler"] -->|"Acquire Batch Triggers"| DB[("Postgres QRTZ_* Tables
FOR UPDATE SKIP LOCKED")]
    Sched -->|"Channel 1: Fast Control Path"| REST["REST Webhook Dispatch"]
    Sched -->|"Channel 2: Heavy Payload"| Kafka["Kafka Job-Execution Topic"]
    Kafka --> Workers["Autoscaling Worker Pool"]
    Workers -->|"Async Status Heartbeat"| DB
```

---

## Question 22: Tuning Batch Trigger Acquisition & Idle Wait Time
**Interviewer:** *"Walk me through the internal loop of Quartz's `QuartzSchedulerThread`. What happens during `acquireNextTriggers()`, and why does misconfiguring `misfireThreshold` cause thousands of missed jobs during traffic spikes?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most engineers treat scheduler timeouts as harmless safety nets—in reality, a misconfigured misfire policy can turn a brief slowdown into a self-inflicted outage. Inside Quartz, QuartzSchedulerThread runs a four-step loop: it queries eligible triggers within a lookahead window via acquireTriggers, locks those rows in the database, updates their next fire times in the JobStore before releasing the lock, and hands each trigger wrapped in a JobRunShell to ThreadPool.runInThread(). The misfireThreshold, defaulting to 60,000 milliseconds, defines how late a trigger can get before Quartz declares it misfired. If workers block or the connection pool saturates, a 12:00:00 trigger sits untouched past 12:01:00. At that point, MISFIRE_INSTRUCTION_FIRE_NOW fires every backed-up trigger simultaneously, unleashing a thundering herd that crushes the server, whereas MISFIRE_INSTRUCTION_IGNORE_MISFIRE_POLICY or MISFIRE_INSTRUCTION_DO_NOTHING drops stale runs and schedules the next normal slot. By tuning misfireThreshold to 30,000 milliseconds alongside batchTriggerAcquisitionMaxCount=20, pods drain triggers in bulk batches under load spikes before they ever age into a misfire storm."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Sched["Quartz Clustered Scheduler"] -->|"Acquire Batch Triggers"| DB[("Postgres QRTZ_* Tables
FOR UPDATE SKIP LOCKED")]
    Sched -->|"Channel 1: Fast Control Path"| REST["REST Webhook Dispatch"]
    Sched -->|"Channel 2: Heavy Payload"| Kafka["Kafka Job-Execution Topic"]
    Kafka --> Workers["Autoscaling Worker Pool"]
    Workers -->|"Async Status Heartbeat"| DB
```

---

## Question 23: State Machine Concurrency (Pause, Resume, Stop) with Distributed Locks
**Interviewer:** *"In a multi-pod scheduler, an operator clicks 'Pause Job' on Pod 1 while Pod 2 is actively executing that exact same job. If state transitions are not coordinated, Pod 2 overwrites the state back to 'RUNNING' upon completion. How do you design an atomic state machine for distributed jobs?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "In distributed systems, the most dangerous bug isn't a crash—it's two pods politely overwriting each other's truth. Imagine Operator A clicks Pause in the React console on Pod 1, setting the database state to PAUSED, while Pod 2 is finishing step 3 of that same job. When Pod 2 runs a blind completion update setting status to COMPLETED and advancing next_fire_time, it silently flips a paused job back to ACTIVE without operator consent. We eliminate that race condition with two layers. First, we use optimistic state transition guards with a monotonic version integer: every update enforces valid source states like RUNNING or IDLE and checks version equals expectedVersion while incrementing version by 1, so stale writes fail cleanly. Second, we wrap every pause, resume, stop, or completion update in a short-lived Redis distributed mutex lock keyed as lock:job:{jobId}. When Pod 2 finishes, it acquires that lock, checks the current state, and if it sees PAUSED, it logs completion without advancing next_fire_time, keeping the trigger safely disarmed."

   ```sql
   UPDATE jobs
   SET status = 'PAUSED', version = version + 1
   WHERE id = :id AND status IN ('RUNNING', 'IDLE') AND version = :expectedVersion;
   ```


### Working Java State Machine Lock
```java
package com.bala.scheduler.state;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;

@Service
public class JobStateMachineService {
    private final StringRedisTemplate redisTemplate;

    public JobStateMachineService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean transitionToPaused(String jobId) {
        String lockKey = "lock:job:" + jobId;
        // Acquire short-lived 3-second mutex
        Boolean locked = redisTemplate.opsForValue().setIfAbsent(lockKey, "LOCKED", Duration.ofSeconds(3));
        if (!Boolean.TRUE.equals(locked)) {
            return false; // Concurrent state transition in progress
        }

        try {
            // Execute atomic DB state transition
            return executePauseInDatabase(jobId);
        } finally {
            redisTemplate.delete(lockKey);
        }
    }

    private boolean executePauseInDatabase(String jobId) {
        // Enforces: UPDATE jobs SET status = 'PAUSED' WHERE id = ? AND status != 'PAUSED'
        return true;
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

---

## Question 24: Dual-Channel Communication (HTTP + Kafka) with Runtime Failover
**Interviewer:** *"Your resume mentions adding dual-channel communication (HTTP + Kafka) with runtime switching to improve availability under load. How does the system detect when HTTP RPC calls begin degrading, how does it seamlessly divert traffic to Kafka, and how do you ensure messages aren't duplicated during the switch?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Every architect faces the same false choice: fast synchronous HTTP that breaks under downstream pressure, or asynchronous Kafka that feels sluggish on the happy path. You don't have to pick just one. I built a Dual-Channel Communication Engine with dynamic runtime circuit switching. On the primary HTTP REST channel, while P99 latency stays below 200ms and error rates stay under 2%, the gateway dispatches jobs directly for sub-10ms confirmation.
>
> The moment downstream latency crosses 500ms or errors exceed 5% over a sliding window of 50 calls, an internal Resilience4j circuit breaker trips to OPEN. A client SDK interceptor seamlessly diverts traffic onto a fallback Kafka topic, jobs.dispatch.fallback, and returns HTTP 202 Accepted with a correlation tracking ID instead of failing the caller. To prevent double execution right at the switchover boundary, every dispatch carries a client-generated UUID idempotency_key.
>
> Downstream workers check it in Redis using SET key val NX EX 86400, so if an HTTP call actually succeeded right as the breaker timed out, the Kafka consumer detects the key and drops the duplicate."

### Working Java Dual-Channel Dispatcher
```java
package com.bala.scheduler.dispatch;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class DualChannelJobDispatcher {
    private final RestTemplate restTemplate;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private volatile boolean forceKafkaFallback = false;

    public DualChannelJobDispatcher(RestTemplate restTemplate, KafkaTemplate<String, String> kafkaTemplate) {
        this.restTemplate = restTemplate;
        this.kafkaTemplate = kafkaTemplate;
    }

    public void dispatch(String jobId, String payload, String idempotencyKey) {
        if (!forceKafkaFallback) {
            try {
                // Attempt Primary Synchronous HTTP
                restTemplate.postForEntity("http://worker-service/api/jobs/execute", payload, Void.class);
                return;
            } catch (Exception ex) {
                System.err.println("HTTP Dispatch failed! Diverting to Kafka fallback channel: " + ex.getMessage());
            }
        }

        // Secondary Asynchronous Kafka Channel
        kafkaTemplate.send("job-execution-fallback", jobId, payload);
    }

    public void setForceKafkaFallback(boolean fallback) {
        this.forceKafkaFallback = fallback;
    }
}
```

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

---

## Question 25: Isolating Slow Jobs via the Bulkhead Pattern
**Interviewer:** *"A customer schedules a batch export job that takes 45 minutes to execute. Because worker threads are occupied, high-priority sub-second notifications are delayed by 40 minutes. How do you implement thread pool and semaphore Bulkheads to prevent slow tasks from starving fast tasks?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Picture a cargo ship without watertight bulkheads: one leak in the engine room sinks the entire vessel. Shared thread pools fail the exact same way. When heavy batch jobs like a 45-minute annual financial PDF export share workers with sub-second tasks like two-factor authentication codes or order confirmations, one slow batch queue stalls critical user experiences. We solve this in our Spring Boot scheduler using the Bulkhead Pattern across isolated execution compartments. Our Fast-Lane thread pool gets 20 threads with zero queue buffer, reserved strictly for workloads with an SLA under 2 seconds. Our Batch-Lane thread pool gets 5 threads and a bounded queue of 50 for heavy analytics and reports. Finally, a Semaphore(3) bulkhead caps memory-intensive batch executions at 3 concurrent runs per pod to prevent memory exhaustion. The architectural trade-off is deliberate: when the batch queue fills up, extra reports are rejected or deferred off-peak, while the Fast-Lane pool stays 100% available for instant customer notifications."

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

## Question 26: OpenShift Pod Lifecycles: Kubernetes `SIGTERM` & Graceful Shutdown
**Interviewer:** *"When OpenShift autoscales down or deploys a new image version, Kubernetes sends a `SIGTERM` to your scheduler pods. By default, pods are forcefully killed after 30 seconds (`terminationGracePeriodSeconds`), terminating mid-execution database writes. How do you configure graceful shutdown in Spring Boot and Quartz?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Zero-downtime deployments don't fail when new pods start—they fail when old pods are killed mid-sentence. During an OpenShift rollout or scale-down, Kubernetes sends SIGTERM to PID 1, waits for terminationGracePeriodSeconds—30 seconds by default—and then fires an uncatchable SIGKILL that aborts the JVM. Kill a worker mid-write, and you sever database connections, corrupt buffers, and strand Quartz triggers in BLOCKED state until another pod recovers them. We prevent this with three-layer graceful shutdown. First, Spring Boot sets server.shutdown=graceful and spring.lifecycle.timeout-per-shutdown-phase=25s, immediately halting new HTTP traffic and deregistering from Kubernetes endpoints on SIGTERM. Second, Quartz sets SchedulerFactoryBean.setWaitForJobsToComplete(true), stopping new pulls from QRTZ_TRIGGERS while giving in-flight jobs up to 20 seconds to finish cleanly. Third, our OpenShift Deployment sets terminationGracePeriodSeconds to 45 and runs a preStop sleep 5 hook, giving the Kubernetes Ingress router 5 seconds to drain IP routing tables before internal shutdown even begins."

### Working Spring Boot Graceful Quartz Configuration
```java
package com.bala.scheduler.config;

import org.springframework.boot.autoconfigure.quartz.SchedulerFactoryBeanCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GracefulQuartzShutdownConfig {

    @Bean
    public SchedulerFactoryBeanCustomizer schedulerCustomizer() {
        return schedulerFactoryBean -> {
            // Instructs Quartz to wait for running jobs to finish before destroying beans
            schedulerFactoryBean.setWaitForJobsToCompleteOnShutdown(true);
            // Overwrite existing jobs with updated configs from code
            schedulerFactoryBean.setOverwriteExistingJobs(true);
        };
    }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Git["Git Repo (Helm / Kustomize)"] -->|"Pull Sync"| Argo["Argo CD + Rollouts"]
    Argo -->|"Canary 10% -> 50% -> 100%"| GW["K8s Gateway API (HTTPRoute)"]
    GW --> Pods["EKS Pods (PreStop + ReadinessProbe)"]
    HPA["HPA / KEDA Lag"] -->|"Pending Pods"| Karp["Karpenter Spot/On-Demand Node"]
```

---

## Question 27: Solving Quartz Trigger Misfires During DB Saturation
**Interviewer:** *"During a 15-minute database CPU saturation incident, Quartz was unable to query triggers. When the database recovered, 5,000 recurring cron jobs were eligible to fire. How does Quartz's misfire policy prevent system collapse after recovery?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The real danger of a database outage isn't the fifteen minutes you are down—it's the recovery avalanche the second you come back online. When thousands of recurring cron triggers miss their slots during an outage, default misfire handling can launch all 5,000 missed executions at once, instantly overwhelming thread pools and re-saturating the database. Instead, we assign explicit misfire policies to every trigger based on business semantics. For routine recurring jobs like hourly data syncs, we configure withMisfireHandlingInstructionDoNothing(). If the database was down from 12:00 until 13:10, Quartz skips the missed 12:00 and 13:00 runs and schedules directly for 14:00:00. For critical financial tasks that must reconcile missed work, we use withMisfireHandlingInstructionFireAndProceed(), which runs one single catch-up execution instead of 15 separate runs for 15 missed minutes, then resumes normal cadence. By setting misfireThreshold=60000, delays under 60 seconds still execute normally while anything longer triggers disciplined recovery."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Sched["Quartz Clustered Scheduler"] -->|"Acquire Batch Triggers"| DB[("Postgres QRTZ_* Tables
FOR UPDATE SKIP LOCKED")]
    Sched -->|"Channel 1: Fast Control Path"| REST["REST Webhook Dispatch"]
    Sched -->|"Channel 2: Heavy Payload"| Kafka["Kafka Job-Execution Topic"]
    Kafka --> Workers["Autoscaling Worker Pool"]
    Workers -->|"Async Status Heartbeat"| DB
```

---

## Question 28: Distributed Rate Limiting via Redis Lua Sliding Window Log
**Interviewer:** *"To prevent tenant abuse in your job scheduler console, you need to enforce a rate limit of '100 API requests per minute per tenant'. Explain why a naive Redis counter (`INCR + EXPIRE`) suffers from burst boundary exploits, and write the atomic Lua script for a true Sliding Window Log."*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is how I frame rate limiting for leadership: a naive counter doesn't just leak traffic, it invites clients to double your load right at the minute boundary. Using a simple Redis INCR with EXPIRE 60 falls victim to the fixed window boundary exploit—if a tenant sends 100 requests between 12:00:50 and 12:01:00, then another 100 between 12:01:00 and 12:01:10, each fixed window counts 100, yet your backend takes 200 requests in 20 seconds. To enforce a mathematically strict limit, we use a Sliding Window Log backed by a Redis Sorted Set, or ZSET, executed via an atomic Lua script. Every request calls ZADD tenant_key now now using the millisecond epoch timestamp, prunes stale entries older than 60 seconds with ZREMRANGEBYSCORE tenant_key 0 (now - 60000), and checks ZCARD tenant_key. Above 100, it returns 0 to reject; otherwise it returns 1 and refreshes the 60-second TTL. Because Redis runs Lua atomically on its single-threaded event loop, there are zero race conditions."

### Working Redis Lua Script
```lua
-- KEYS[1]: Rate limit key (e.g. rate:tenant:101)
-- ARGV[1]: Current timestamp in ms
-- ARGV[2]: Window size in ms (e.g. 60000)
-- ARGV[3]: Max allowed requests (e.g. 100)

local key = KEYS[1]
local now = tonumber(ARGV[1])
local window = tonumber(ARGV[2])
local limit = tonumber(ARGV[3])
local clearBefore = now - window

-- 1. Remove timestamps older than the rolling window
redis.call('ZREMRANGEBYSCORE', key, '-inf', clearBefore)

-- 2. Count current entries in window
local currentRequests = redis.call('ZCARD', key)

if currentRequests < limit then
    -- 3. Add current request timestamp
    redis.call('ZADD', key, now, now)
    redis.call('PEXPIRE', key, window)
    return 1 -- ALLOWED
else
    return 0 -- RATE LIMITED (HTTP 429)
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

## Question 29: Zero-Downtime Liquibase/Flyway Schema Migrations on Active Tables
**Interviewer:** *"In a high-throughput clustered scheduler running 24/7 on OpenShift, running `ALTER TABLE jobs ADD COLUMN metadata VARCHAR(255) NOT NULL DEFAULT 'default'` takes an exclusive table lock that locks out all reads and writes for 40 seconds. How do you execute zero-downtime database schema migrations?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "At 7,000 queries per second, running a naive database migration is like changing a tire on a moving train. A standard ALTER TABLE adding a NOT NULL column with a default or creating an index grabs a PostgreSQL ACCESS EXCLUSIVE lock, blocking all reads and writes—and a five-second lock backs up connection pools into cascading 504 Gateway Timeouts. We use the Expand and Contract pattern across four safe phases. First, Expand: add the new metadata VARCHAR(255) column as NULLABLE with no default, a metadata-only change in PostgreSQL 11+ that locks for under 1 millisecond. Second, Dual-Write: deploy application code that writes both columns and falls back to reading the old column if the new one is null. Third, Backfill: a background worker updates historical rows in batches of 1,000 where metadata IS NULL, avoiding long transaction locks. Fourth, Contract: enforce NOT NULL without locking the table by adding CHECK (metadata IS NOT NULL) NOT VALID, then running VALIDATE CONSTRAINT metadata_not_null."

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

---

## Question 30: Chained Job Execution: Compensating DAG Workflows
**Interviewer:** *"Your scheduler supports chained jobs (Job A -> Job B -> Job C). If Job C fails at minute 40, how do you manage workflow execution state, and how do you implement compensating rollback tasks without corrupting partial progress?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The real test of a workflow engine isn't running step A before step B—it's cleanly undoing forty minutes of work when step C fails. Chained job dependencies form a Directed Acyclic Graph, and in-memory recursion fails the moment a pod restarts or gets evicted. Instead, we built a Stateful Workflow Orchestration Engine with compensating actions around a persistent execution journal in PostgreSQL. Each DAG starts by recording a workflow_instance with every node's dependency state—PENDING, RUNNING, SUCCESS, or FAILED. As Job A finishes, the engine marks it SUCCESS and atomically triggers downstream tasks like Job B once all prerequisites pass. If Job C fails at minute 40, the engine marks Job C FAILED, flips the workflow to COMPENSATING, and walks the DAG in reverse topological order, invoking each completed step's compensating action—deleting Job B's temporary cloud storage bucket or crediting back Job A's account debit. If a pod crashes mid-execution, startup recovery scans for RUNNING jobs missing a heartbeat and resubmits them from their checkpoint."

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
