# 13: Legacy Modernization: Strangler Fig, Modular Monolith, Microservices & the Distributed-Systems Challenges

> **Purpose.** A systematic playbook for moving a legacy application to a **modular monolith** and **microservices**, using the **strangler fig** and its companion patterns, then a catalogue of the challenges distributed systems bring and how to solve each. Section 5 is a **5 to 6 minute talk track** for an interview. Section 6 has follow-up questions.
>
> **Basis.** This is a generic, standard playbook, not a record of what you did. The repo's existing stories (the ticketing platform, the centralized scheduler) are good anchors, and they are cross-linked below. **Claim a step as yours only if it is true.** Numbers such as canary percentages are **starting points**, not measurements.
>
> **Already in the repo (short answers).** [epam/04 B1 and B9](../epam_solution_architect/04_microservices_distributed_patterns.md), [epam/01 decomposition and modernization answers](../epam_solution_architect/01_jd_expectations_star_stories.md), [epam/13 saga, outbox, CDC](../epam_solution_architect/13_saga_2pc_temporal_outbox_cdc_implementation.md), [system-design/03 resilience](03_reliability_fault_tolerance_and_resilience_patterns.md), [system-design/05 CAP and transactions](05_distributed_systems_cap_pacelc_consensus_and_transactions.md). This file connects them into one story.

---

## 1. First decision: should you migrate, and to what?

Microservices are a **means**, not a goal. The first architect-level move is to name the actual pain.

```mermaid
flowchart TD
  S["Legacy system is hurting"] --> Q1{"Is the pain in the code and boundaries,<br/>or in process and platform?"}
  Q1 -->|"process and platform"| P["Fix CI/CD, tests, observability first<br/>maybe replatform only"]
  Q1 -->|"code and boundaries"| Q2{"Do parts need independent scale,<br/>deploy cadence or team ownership?"}
  Q2 -->|"no"| MM["Modular monolith<br/>strict module boundaries"]
  Q2 -->|"yes, for a few parts"| HY["Modular monolith core<br/>extract only those parts"]
  Q2 -->|"yes, broadly and many teams"| MS["Microservices by capability<br/>with platform investment"]
  MM -.->|"if pressure grows later"| HY
```

| Style | Gains | Costs | Fits when |
|---|---|---|---|
| **Big ball of mud monolith** | Simple deploy | Everything coupled, slow change | Never a goal. It is the starting point |
| **Modular monolith** | One deploy, in-process calls, ACID transactions, **clear module boundaries** | Needs discipline and tooling to hold boundaries | Small to mid teams, evolving domain, most systems |
| **Microservices** | Independent deploy, scale and failure isolation, team autonomy | Network failures, eventual consistency, ops and cost overhead | Clear bounded contexts, many teams, distinct scaling needs |
| **Distributed monolith** | None, all the costs of both | Lockstep deploys, chatty calls, shared DB | The anti-goal. See challenge 13 |

**The 7R triage per capability** (from [epam/01](../epam_solution_architect/01_jd_expectations_star_stories.md)): retain, retire, rehost, replatform, refactor, re-architect, replace with SaaS. Many capabilities should **not** become microservices. A stable nightly batch can be replatformed as-is, and an unused report can be retired.

**Rule of thumb for the interview:** *"Modular monolith first, extract a service only when scale, release cadence or team ownership proves it."*

---

## 2. The systematic migration playbook

```mermaid
flowchart LR
  P0["0 Assess and<br/>business case"] --> P1["1 Make it safe<br/>tests, observability, CI/CD"]
  P1 --> P2["2 Find boundaries<br/>event storming, DDD"]
  P2 --> P3["3 Modularise inside<br/>modular monolith"]
  P3 --> P4["4 Strangle slice by slice<br/>facade, ACL"]
  P4 --> P5["5 Migrate the data<br/>CDC, expand-contract"]
  P5 --> P6["6 Cut over safely<br/>shadow, canary, rollback"]
  P6 --> P7["7 Decommission<br/>and operate"]
  P6 -.->|"next slice"| P4
```

### Phase 0: Assess and build the business case

| Do | Output |
|---|---|
| Map **capabilities**, not code packages | Capability map with owner, change frequency, incident cost |
| Score each on four lenses: **business change rate, technical health, operational pain, security or end-of-life risk** | A ranked backlog, not a big-bang plan |
| Baseline delivery metrics: **lead time, deploy frequency, change-failure rate, MTTR** | Proof later that migration helped |
| Quantify **cost of delay** and incident cost | Funding that survives a budget freeze |
| Pick the **target per capability** (Section 1) | Modular monolith, service, replatform or retire |

### Phase 1: Make the legacy safe to change

You cannot strangle what you cannot test or see.

- **Characterization tests** (golden master): record what the legacy actually does today, including its quirks, and lock that in as a regression net.
- **Observability** on the monolith first: correlation IDs, structured logs, RED metrics per endpoint, traces. You need a **before** picture to compare against.
- **CI/CD** that can build and deploy it reliably, plus **feature flags** to switch behaviour without redeploying.
- **Dependency mapping**: call graph, shared tables, code churn heatmap, and which modules always change together.

### Phase 2: Find the boundaries

| Technique | What it tells you |
|---|---|
| **Event storming** with domain experts | Domain events, commands, and natural **bounded contexts** |
| **Data coupling analysis** | Which tables are written by which modules. Tables written by many modules mark a hard seam |
| **Change coupling** from git history | Modules that always change together probably belong together |
| **Four service tests** | Does it own its data, deploy independently, scale distinctly, and fit one team? |
| **Journey call count** | Count cross-boundary calls per user journey. Many calls means a bad boundary |

Split by **business capability and data ownership**, never by technical layer (UI, logic, database).

### Phase 3: Modularise inside the monolith (the pivotal step)

Draw the boundaries **in the monolith first**, because moving a boundary in code is cheap and moving a network contract is expensive. For many systems this is also the destination.

```mermaid
flowchart TB
  subgraph MONO["One deployable, one process"]
    direction LR
    subgraph M1["Orders module"]
      A1["Public API<br/>interface only"] --- I1["Internals<br/>private"] --- S1[("orders schema")]
    end
    subgraph M2["Billing module"]
      A2["Public API"] --- I2["Internals"] --- S2[("billing schema")]
    end
    subgraph M3["Catalog module"]
      A3["Public API"] --- I3["Internals"] --- S3[("catalog schema")]
    end
    EB["In-process event bus<br/>domain events"]
  end
  M1 -->|"calls public API only"| A2
  M1 -->|"publishes events"| EB
  EB -->|"subscribes"| M2
  GATE["ArchUnit or Spring Modulith tests in CI<br/>fail the build on illegal dependency"] -.-> MONO
```

| Rule | Enforced by |
|---|---|
| Modules talk only through **public interfaces** or **domain events** | ArchUnit or Spring Modulith tests that **fail the build** |
| **Each module owns its tables** (schema per module). No cross-module joins or foreign keys | Schema ownership checks, code review, DB grants |
| Cross-module reads go through an API or a read model | Convention plus tests |
| Domain events are in-process now, and **become Kafka topics later** | Same event contracts, different transport |

The payoff: when a module later needs to become a service, its boundary, its data and its contract **already exist**. Extraction becomes mostly plumbing.

### Phase 4: Strangle, one slice at a time

Place a **facade** (API gateway or reverse proxy) in front of the legacy system, then move **one capability at a time** behind it.

```mermaid
flowchart LR
  C["Clients<br/>web, mobile, partners"] --> F["Strangler facade<br/>API gateway"]
  F -->|"rule: /search, tenant list, 5 percent"| NEW1["New Search service"]
  F -->|"rule: /notifications"| NEW2["New Notification service"]
  F -->|"everything else"| LEG["Legacy monolith"]
  NEW1 --- ACL1["Anti-corruption layer<br/>translate legacy model"]
  ACL1 --- LEG
  LEG -->|"CDC or events"| BUS[("Kafka")]
  BUS --> NEW1
  BUS --> NEW2
  NEW2 -.->|"commands via ACL"| LEG
```

**Routing rules** at the facade can use path, header, tenant, user cohort or percentage. That one control point gives you **canary, rollback and gradual migration**.

**Choosing the first slice** (the most important early decision):

| Prefer | Avoid first |
|---|---|
| Loosely coupled, few inbound dependencies | The core transactional heart (booking, payments, ledger) |
| High business value or high pain | Anything entangled with many shared tables |
| **Read-heavy or asynchronous** (search, notifications, reporting) | Hard real-time consistency requirements |
| A team ready to own it end to end | A capability with no clear owner |

Typical order on a ticketing-style platform: **Notifications → Search (read model) → Catalog → Booking last.** This matches [epam/04 B1](../epam_solution_architect/04_microservices_distributed_patterns.md), where Search had 100 times the reads and tolerated staleness, while Booking stayed tightly bounded around seat consistency.

**The anti-corruption layer (ACL).** A translation layer between the new service's clean model and the legacy model, so legacy quirks and naming never leak into new code. When the legacy is gone, you delete the ACL and nothing else changes.

### Phase 5: Migrate the data (the hard part)

The code is the easy half. The shared database is the real monolith.

```mermaid
flowchart LR
  D1["1 Shared database<br/>everyone reads and writes"] --> D2["2 Schema per module<br/>ownership enforced"]
  D2 --> D3["3 New service reads a replica<br/>via CDC, writes still in legacy"]
  D3 --> D4["4 New service owns writes<br/>legacy reads through API or events"]
  D4 --> D5["5 Legacy tables dropped<br/>contract step"]
```

| Technique | How | Watch for |
|---|---|---|
| **Expand and contract** | Add new columns and tables, dual-read, migrate, then remove the old ones | Never a breaking schema change in one step |
| **CDC (Debezium) or the outbox pattern** | Stream committed changes from legacy tables to Kafka, and build the new service's store from them | Ordering, duplicates, initial snapshot. See [epam/13 D4 to D7](../epam_solution_architect/13_saga_2pc_temporal_outbox_cdc_implementation.md) |
| **Reads first, writes later** | Migrate the read path of a slice before its write path | Read-your-writes gaps while the stores differ |
| **Single writer per datum** | At any moment exactly one system owns writes for an entity | **Avoid dual writes** (two systems updated in app code). Prefer CDC or events |
| **Backfill and reconcile** | Bulk copy historical data, then a **reconciliation job** compares old and new counts and checksums | Run it continuously until cutover, not once |
| **Break shared joins** | Replace cross-table joins with API composition or a read model (CQRS) | Report and screen performance |

### Phase 6: Cut over without fear

```mermaid
sequenceDiagram
  autonumber
  participant C as Client
  participant F as Facade
  participant L as Legacy
  participant N as New service
  participant R as Reconciler
  Note over C,R: Stage 1 shadow, new service receives a copy and its answer is discarded
  C->>F: request
  F->>L: forward and return legacy answer
  F->>N: mirrored copy
  N-->>R: new answer
  L-->>R: legacy answer
  R->>R: compare responses and data, record diffs
  Note over C,R: Stage 2 canary, 1 then 5 then 25 then 100 percent with rollback criteria
  C->>F: request
  F->>N: routed by rule, small percentage
  N-->>C: response
  Note over C,R: Stage 3 flip the default, keep legacy as warm standby for a period
```

| Safeguard | Purpose |
|---|---|
| **Shadow traffic or parallel run** | Compare behaviour on real traffic without user impact |
| **Canary by percentage or cohort** | Limit the blast radius. Start with internal users or one tenant |
| **Explicit rollback criteria** written before cutover | For example error rate above the baseline, p99 above target, any reconciliation mismatch |
| **Kill switch** (feature flag at the facade) | Revert in seconds, no redeploy |
| **Keep the legacy path alive** for a defined period | Rollback must be possible until you are confident |

### Phase 7: Decommission and operate

- **Delete the old code and tables.** An unremoved legacy path is a permanent liability. Track decommissioning as a deliverable.
- Build a **platform** teams can reuse: service template, CI/CD pipeline, observability defaults, secrets, gateway config, a contract-test harness.
- Set **SLOs and ownership** per service, so there is an owner and a pager for each.
- Re-measure the Phase 0 metrics and show the **before and after**.

### Companion patterns (say these by name)

| Pattern | One line |
|---|---|
| **Strangler fig** | Replace capability by capability behind a facade. Every step reversible |
| **Anti-corruption layer** | Protect the new model from legacy semantics |
| **Branch by abstraction** | Put an interface in front of the legacy code **inside** the monolith, build the new implementation behind it, switch with a flag, then delete the old. Good when there is no network seam yet |
| **Parallel run / shadow traffic** | Run both, compare, trust only after the outputs match |
| **Feature toggles and dark launch** | Decouple deploy from release |
| **Change data capture / outbox** | Sync data reliably without dual writes |
| **Expand and contract** | Evolve schemas and APIs without breaking consumers |
| **Event interception** | Put a broker or proxy in front to capture the legacy's events and feed new components |
| **UI strangling (micro-frontends)** | Replace screens gradually, route by URL. See [reactjs/07](../reactjs/07_code_splitting_bundling_and_microfrontends.md) |
| **Sidecar** | Attach new capability (for example AI governance) to the legacy app without rewriting it. See [genai/05](../genai/05_sidecar_pattern_ai_governance.md) |
| **Big-bang rewrite** | Avoid. Value arrives only at the end, requirements drift, and the old system keeps evolving under you |

---

## 3. A worked example (illustrative, adapt it to your own story)

**Legacy Java monolith, one Oracle or Postgres database, a booking platform.** Pain: releases every six weeks, search slows down booking, notification code breaks checkout.

| Step | Action | Outcome |
|---|---|---|
| 0 | Capability map and baseline: lead time, deploy frequency, MTTR | Notifications and Search ranked high pain and low coupling |
| 1 | Characterization tests for checkout. Tracing and a feature-flag library | Safe to touch |
| 2 | Event storming finds contexts: Catalog, Inventory, Booking, Payments, Notifications, Search | Boundaries agreed |
| 3 | Re-package into modules, ArchUnit gates in CI, schema per module, in-process events | Same deploy, clean seams |
| 4a | **Notifications** extracted. Booking emits `BookingConfirmed` through the outbox, the new service consumes from Kafka | First win, low risk |
| 4b | **Search** extracted as a read model fed by CDC, with its own store. Facade routes `/search` by percentage | Search load leaves the primary DB |
| 5 | Catalog data moves to its own store via expand and contract. Reconciler runs continuously | Single writer, verified |
| 6 | Each slice: shadow, canary, flip, warm standby, then delete | Fully reversible |
| 7 | **Booking and Payments stay in the modular core**, because they need strong consistency | Not everything should be a service |

The last row is a **maturity signal**: you explain what you chose *not* to extract, and why.

---

## 4. Challenges in distributed systems, and how to solve them

### 4.1 The root cause: the eight fallacies

Peter Deutsch's list of false assumptions is the shortest way to frame the whole topic: the network is reliable, latency is zero, bandwidth is infinite, the network is secure, topology does not change, there is one administrator, transport cost is zero, and the network is homogeneous. **Every challenge below is one of these assumptions failing.** Once you split a monolith, a method call becomes a network call, and the network does not honour the method-call contract.

### 4.2 The catalogue

| # | Challenge | Why it is hard | Solutions |
|---|---|---|---|
| 1 | **Unreliable network and partial failure** | A call can succeed, fail or **time out with an unknown result** | **Timeouts** on every call, **retries with backoff and jitter**, **circuit breaker**, **bulkhead**, fallbacks. See [system-design/03](03_reliability_fault_tolerance_and_resilience_patterns.md) and [doc 12 section 3](12_centralized_job_scheduler_end_to_end_hld_lld.md) |
| 2 | **Data consistency without distributed ACID** | No single transaction spans services | **Database per service**, **Saga** (choreography or orchestration), **outbox + CDC**, TCC for reservations, accept **eventual consistency** and design the UX for it (pending states). See [epam/13](../epam_solution_architect/13_saga_2pc_temporal_outbox_cdc_implementation.md) |
| 3 | **Duplicate and out-of-order messages** | Brokers give at-least-once. Retries create duplicates | **Idempotency keys**, dedupe table or `SET NX`, **partition by entity key** for per-key order, version numbers or sequence checks, idempotent consumers |
| 4 | **No global clock, no total order** | Clocks drift, so timestamps from different machines cannot be trusted | Logical clocks and **version vectors**, let one DB sequence arbitrate, **leases with fencing tokens**, avoid last-write-wins on wall-clock time |
| 5 | **Cascading failure, retry storms, thundering herd** | One slow dependency exhausts everyone's threads | **Breakers, bulkheads, load shedding, backpressure, per-tenant rate limits, retry budgets**, jitter, single-flight on cache misses |
| 6 | **Leader election and split brain** | Two nodes can both believe they lead | Use proven consensus (etcd, ZooKeeper, Raft-based, DB lease). **Quorum** plus **fencing tokens**. Do not hand-roll |
| 7 | **Distributed queries and reporting** | No joins across service databases | **API composition**, **CQRS read models**, CDC into a warehouse or search store, a BFF for screens |
| 8 | **API and schema evolution** | You cannot upgrade every consumer at once | **Backward-compatible changes**, expand and contract, tolerant reader, **schema registry** (Avro or Protobuf compatibility), versioning and a deprecation policy |
| 9 | **Observability and debugging** | One request crosses ten services | **Correlation IDs**, **distributed tracing (OpenTelemetry)**, structured logs, RED and USE metrics, **SLOs per user journey** |
| 10 | **Testing** | End-to-end tests become slow and flaky | **Consumer-driven contract tests**, component tests with Testcontainers, a small number of E2E smoke tests, **chaos experiments**, synthetic monitoring in production |
| 11 | **Security surface** | Every hop is an attack surface | **Zero trust**, mTLS, JWT with audience checks, **token exchange** to avoid confused deputy, least-privilege scopes, secrets in a vault. See [doc 12 section 7](12_centralized_job_scheduler_end_to_end_hld_lld.md) |
| 12 | **Config, discovery and deployment coupling** | Many moving parts and versions | Platform DNS or mesh, central config, **GitOps**, progressive delivery (canary), compatibility testing |
| 13 | **The distributed monolith** | Services that must deploy together, share a DB or chain sync calls | **Detect:** lockstep releases, shared tables, deep sync call chains. **Fix:** merge chatty services, redraw boundaries by capability, replace sync chains with events, give each service its data |
| 14 | **Operational overhead and cost** | N pipelines, N dashboards, N on-call rotations | A **platform team**, golden-path templates, avoid **nano-services**, FinOps, standardised runtime |
| 15 | **Hot spots and data skew** | A few keys take most of the traffic | Better partition keys, **consistent hashing**, key salting, caching, per-tenant isolation |
| 16 | **Organisation (Conway's law)** | The architecture mirrors team communication | **Team Topologies**: stream-aligned teams own services end to end, **inverse Conway** so teams match boundaries |

```mermaid
flowchart LR
  FAL["Eight fallacies<br/>network is not a method call"] --> F1["Failure<br/>timeouts, retries, breakers"]
  FAL --> F2["Consistency<br/>saga, outbox, idempotency"]
  FAL --> F3["Time and order<br/>logical clocks, fencing"]
  FAL --> F4["Evolution<br/>contracts, schema registry"]
  FAL --> F5["Operability<br/>tracing, SLOs, platform"]
  FAL --> F6["People<br/>team ownership, Conway"]
```

### 4.3 Choosing a consistency approach

```mermaid
flowchart TD
  Q["Operation spans services"] --> A{"Can it live in one service<br/>and one database?"}
  A -->|"yes"| ONE["Redraw the boundary, use a local ACID transaction"]
  A -->|"no"| B{"Must the user see the final<br/>result immediately?"}
  B -->|"no"| SAGA["Saga with outbox and idempotent steps<br/>show a pending state"]
  B -->|"yes"| C{"Resource reservation<br/>with short expiry?"}
  C -->|"yes"| TCC["Reserve then confirm or cancel<br/>TCC pattern"]
  C -->|"no"| SYNC["Orchestrated sync call with compensation<br/>or reconsider the split"]
```

Two honest lines that read as senior:
1. **"Avoid 2PC across services."** It blocks, ties availability together and few brokers support it. Prefer sagas and the outbox.
2. **"Exactly-once is a property inside one system. End to end you build it from at-least-once plus idempotency."**

---

## 5. The 5 to 6 minute talk track

Read it aloud with a timer. Each block is one beat, so you can pause, take a question, or skip ahead without losing the thread.

### Beat 1 (0:00 to 0:50) The stance

> "Every legacy system is a success story that got too old to change. It earned its place by working, so my first rule of modernization is respect: never rewrite what you cannot yet measure.
>
> Before any migration I ask one question: what is actually hurting? If the pain is slow releases and no tests, microservices will not cure it; a pipeline will. If the pain is that one part of the business needs to scale or change ten times faster than the rest, then we have a real candidate for extraction.
>
> So my default destination is a modular monolith, one deployable with hard internal walls, and I extract a service only when scale, release cadence or team ownership proves it. Microservices are a tool for organizations, not a badge for architects."

### Beat 2 (0:50 to 2:20) The playbook

> "My method has seven steps, and the order matters.
>
> One: assess. I map capabilities, not code, and score each on change rate, technical health, operational pain and risk. I baseline lead time, deploy frequency and recovery time, so I can prove the result later.
>
> Two: make the legacy safe. Characterization tests that record what it does today, quirks included, plus tracing and feature flags. You cannot strangle what you cannot see.
>
> Three: find the boundaries. Event storming with the business, and the data tells the truth: tables written by five modules are the hard seams.
>
> Four, and this is the pivotal one: modularize inside the monolith first. Public interfaces only, a schema per module, and architecture tests that fail the build on an illegal dependency. Boundaries are cheap to move in code and expensive to move on a network.
>
> Five: strangle. A facade, usually the gateway, sits in front, and we move one capability at a time, starting with something read-heavy and loosely coupled, like search or notifications, never the transactional heart first."

### Beat 3 (2:20 to 3:20) The data and the cutover

> "The code is the easy half; the shared database is the real monolith. So we walk it in stages. Each module first owns its schema. Then the new service builds its own store from the legacy's changes, using change data capture or the outbox pattern, never two systems written by application code, because dual writes silently diverge. Reads move first, writes later, and at any instant exactly one system owns each fact. A reconciliation job compares old and new continuously.
>
> Cutover is a ladder, not a jump: shadow traffic where the new service answers but nobody sees it, then a canary at one percent, five, twenty-five, a hundred. Rollback criteria are written down before we start, and a kill switch at the gateway reverts in seconds. The old path stays warm until we trust the new one, and then, crucially, we delete it. A legacy path nobody removes is a permanent tax."

### Beat 4 (3:20 to 4:45) The challenges

> "Now the honest part: the day you split a monolith, a method call becomes a network call, and the network does not keep promises. Every distributed-systems problem is one of the old fallacies failing: the network is reliable, latency is zero, there is one clock.
>
> So, failure: every call gets a timeout, retries with backoff and jitter, a circuit breaker and a bulkhead, because a timeout means unknown, not failed. Consistency: there is no distributed transaction, so we use sagas and the outbox, and we design the screen to show a pending state honestly. Duplicates: delivery is at least once, so every handler is idempotent, with a key that survives retries. Time: clocks drift, so we order by version numbers and use fencing tokens, never wall-clock timestamps.
>
> Then the quieter ones. Debugging: correlation IDs, distributed tracing and SLOs per journey, or you will be blind. Evolution: backward-compatible contracts and a schema registry, because you cannot upgrade every consumer at once. And the sneakiest failure of all, the distributed monolith: services that deploy in lockstep, share a database, or chain synchronous calls. If I see that, I merge them back or redraw the boundary."

### Beat 5 (4:45 to 5:40) The close

> "Last, the people side. Architecture mirrors communication, so I align each service to one team that owns it end to end, with its own SLO and its own pager, supported by a platform team that provides golden paths so the tenth service costs a fraction of the first.
>
> And I measure. Same metrics as day zero: lead time, deploy frequency, change failure rate, recovery time. If those do not improve, we have not modernized, we have only redistributed our problems.
>
> The maturity signal for me is knowing what not to extract. In a booking system, search and notifications became services, while booking and payments stayed in the modular core, because seat consistency matters more than independent deployment. Strangle for value, modularize for clarity, distribute only for a reason."

**Timing check:** about 780 words, which is about 5.5 minutes at a calm pace of 140 words a minute. For a **3-minute** version, say Beats 1, 2 (steps one, four and five only), and the first half of 4, then the last two sentences of 5.

---

## 6. Follow-up questions and spoken answers (60 to 90 seconds each)

### Q1. "Why not just rewrite it from scratch?"

> "Because a rewrite delivers all its value on the last day, and the last day keeps moving. Meanwhile the old system is still gaining features and fixes, so you are chasing a moving target with a team that is also on call for it. Big-bang rewrites tend to run long and lose the undocumented behaviour that the old code quietly encodes. The strangler approach inverts that: value ships every slice, each step is reversible, and the characterization tests carry the hidden rules across. I would only consider a rewrite for a small, well-understood system, or when the platform itself is end-of-life."

### Q2. "How do you pick the first service to extract?"

> "I want the first win to be safe, visible and educational. So I look for low coupling, few inbound dependencies, a clear owner, and ideally a read-heavy or asynchronous capability, like search, notifications or reporting. It teaches the team the whole pipeline, facade, events, data sync, cutover, without risking the money path. I deliberately avoid the transactional core first. The first extraction also builds the platform assets, templates, tracing and the contract-test harness, that every later service reuses."

### Q3. "How do you split the database?"

> "Gradually, and never in one weekend. First, enforce ownership inside the monolith: a schema per module, no cross-module joins. Next, the new service builds its own copy from change data capture. Then ownership of writes flips for that entity, and the legacy reads through an API or events. Finally the old tables are dropped in a contract step. Throughout, there is a single writer per fact, a continuous reconciliation job, and expand-and-contract migrations so nothing breaks consumers. What I never do is let two systems write the same data from application code."

### Q4. "How do you keep data in sync while both systems run?"

> "With the outbox or change data capture, not dual writes. The legacy commits its change and the event in one transaction, a publisher or Debezium streams it to Kafka, and the new service applies it idempotently. Ordering comes from partitioning by entity key. The risk is lag, so I measure it, and for flows that need read-your-writes, I read from the owner. A reconciliation job compares counts and checksums continuously, because trust in a migration comes from evidence, not from hope."

### Q5. "How do you know it's safe to cut over?"

> "I define 'safe' in numbers before starting. Shadow traffic first: the new service gets a copy, and we diff responses and data. Then a canary, one percent, five, twenty-five, with automatic rollback criteria: error rate, p99 latency, and any reconciliation mismatch. A kill switch at the gateway reverts in seconds, and the legacy path stays warm for a defined period. The point is to make cutover boring. If it is exciting, the preparation was incomplete."

### Q6. "When do you stop at a modular monolith?"

> "When the benefits of independent deployment do not outweigh the tax of a network. If one team owns the domain, the scale profile is uniform, and release cadence is acceptable, a modular monolith gives you clear boundaries, in-process speed and real ACID transactions. I extract only what shows evidence: a different scaling curve, a different release cadence, a different team, or a different failure-isolation need. Many successful systems end as a modular core with a few well-chosen services around it."

### Q7. "How do you recognize and fix a distributed monolith?"

> "By symptoms: services must be deployed together, a change in one forces changes in three more, they share a database, or one user request fans out into a chain of synchronous calls. The fix is not more tooling, it is boundaries. Merge chatty services, redraw by business capability, give each service its data, and replace synchronous chains with events where the business allows delay. I count cross-service calls per user journey before and after. If a journey needs eight hops, the split was wrong."

### Q8. "How do you handle a transaction that spans services?"

> "First, I ask whether it should span services at all; often the answer is to redraw the boundary. If it must, I avoid two-phase commit, because it couples availability and blocks on failure. I use a saga: a sequence of local transactions, each with a compensating action, orchestrated by a workflow engine such as Temporal for complex flows, or choreographed through events for simple ones. Each step is idempotent and written with the outbox, and the UI shows a pending state until the saga settles. For resource reservations, reserve-then-confirm with an expiry works well."

### Q9. "How do you convince the organization and manage the people side?"

> "I tie the work to outcomes the business already feels: delivery speed, incident cost and risk, with a baseline so we can show the movement. I start with a small, visible win rather than a grand programme. Then I align services to team ownership, one team, one service, one pager, supported by a platform team so autonomy does not mean reinventing the pipeline. Architecture decision records capture the why. And I keep the funding story honest: modernization is a portfolio of small, reversible bets, not a two-year promise."

### Q10. "What metrics tell you the migration worked?"

> "The same ones I baselined at the start: lead time for changes, deployment frequency, change failure rate and mean time to recover, plus the pain-specific ones, such as incident count for the extracted capability, p99 latency, and infrastructure cost per transaction. I also watch the anti-metrics: cross-service calls per journey and the number of services that must release together. If delivery metrics did not improve, the migration moved the complexity without removing it."

---

## 7. Quick reference

| Question | One-line answer |
|---|---|
| What is the default target? | **Modular monolith**, extract services on evidence |
| First step of any migration? | Baseline metrics, characterization tests, observability |
| Strangler fig in one line | Facade in front, move one capability at a time, every step reversible |
| What is the ACL? | A translation layer so legacy semantics never leak into the new model |
| Branch by abstraction? | Interface inside the monolith, new implementation behind it, flip a flag, delete the old |
| First service to extract? | Read-heavy or async and loosely coupled. Not the transactional core |
| How to sync data? | CDC or outbox. Never dual writes. Single writer per fact |
| How to cut over? | Shadow, canary, kill switch, warm legacy, then delete |
| Why not 2PC? | Blocks, couples availability, poor broker support. Use saga plus outbox |
| Exactly-once? | At-least-once plus idempotent consumers |
| Distributed monolith signs? | Lockstep deploys, shared DB, deep sync call chains |
| Maturity signal? | Say what you chose **not** to extract, and why |

**Claim checklist.** Before saying "we did X", confirm it for yourself: Did you run characterization tests? Did a facade exist, and what routed traffic? How was data synced (CDC, outbox or something else)? What were the actual cutover and rollback criteria? Which capabilities stayed in the monolith? If you cannot answer, present it as "the approach I would take".
