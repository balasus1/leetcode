# 10: Architecture Modelling (C4, 4+1), Artifacts (HLD/LLD/SAD/SARR), Governance & Technology Selection

> JD §1: *"Apply structured architectural modelling frameworks and visual notation (C4 or 4+1); HLD & LLD; SAD & SARR; deployment, integration, security architectures; drive architecture discussions, technology selection, and technical governance."*

| Level | Questions |
|---|---|
| Basic | B1–B6 |
| Medium | M1–M9 |
| Advanced | A1–A6 (incl. full C4 + 4+1 for the scheduler) |

---

## Basic

### B1. What is the C4 model?
🎤 "Think of **Simon Brown's C4 model** as Google Maps for software architecture—**four zoom levels** where you zoom in only as far as your audience needs. Context shows the system, its users, and external systems for everyone, including business stakeholders. Container maps deployable or runnable units—web apps, APIs, databases, and brokers—and how they communicate, built for architects, developers, and ops. Component zooms into the major building blocks inside a container for developers, while Code shows classes only when useful. Paired with supplementary deployment, dynamic sequence, and system landscape diagrams, C4 shines because it stays **notation-light and audience-oriented**."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    L1["L1: System Context (Users + Externals)"] --> L2["L2: Containers (React, Spring, Kafka, RDS)"]
    L2 --> L3["L3: Components (Services + Repositories)"]
    L3 --> L4["L4: Code & EKS Topology"]
```

### B2. What is the 4+1 view model?
🎤 "Imagine designing an airport: passengers care about terminals, controllers care about runways, and engineers care about wiring. **Kruchten's 4+1 view model** captures architecture through four lenses plus one validation check. The Logical view covers functionality like domain models and components for end users; the Process view maps concurrency, distribution, and runtime behaviour for integrators; the Development view organizes modules, layers, and builds for developers; and the Physical view maps infrastructure deployment for ops. Finally, **+1 Scenarios** thread real use cases across all four views to validate the whole design."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```

### B3. HLD vs LLD?
🎤 "Think of an **HLD** as a city master plan and an **LLD** as a bridge's structural blueprint. The High-Level Design captures system context, major services or components, responsibilities, data ownership, integration styles, technology choices, deployment topology, and how NFRs are addressed. The **Low-Level Design** drills down per component: API contracts, data models and schemas, class or module design, sequence diagrams including error paths, state machines, algorithms, configuration, and specific error handling. Put simply, the HLD answers **what and why**, while the LLD answers **exactly how**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```

### B4. What is an ADR?
🎤 "Code explains *what* we built, yet six months later everyone asks *why* we didn't take another path. An **Architecture Decision Record** captures one significant decision in a concise repo document covering **context, options considered, decision, consequences, and status**. Immutable once accepted, it is superseded rather than edited, preserving the *why* for future teams. One habit I swear by is adding a **'revisit when' trigger**—such as 'revisit if we need long-running stateful workflows,' which accurately predicted our later **Temporal** adoption for the scheduler."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prop["RFC / Blueprint"] --> Trade["Trade-Off Matrix (Cost, Latency, Security)"]
    Trade --> ARB["Architecture Review Board"]
    ARB --> ADR["Immutable Git ADR"]
    ADR --> Guard["Fitness Functions (ArchUnit, OPA, SLO)"]
```

### B5. What's a SAD?
🎤 "Think of a **Solution Architecture Document** as the master blueprint before a single brick of a building is laid. It aligns business sponsors and engineering teams around one shared truth for a specific initiative. Inside, I capture business context, goals, scope, requirements, constraints, and the **architecture drivers**—those make-or-break NFRs. It lays out the solution overview using C4 or 4+1 views, links key decisions to ADRs, details data, integration, security, and deployment, traces every NFR, and maps risks, assumptions, dependencies, and the transition roadmap. The trade-off? Keeping it a living compass, not a 200-page doorstop."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```

### B6. What's a SARR?
🎤 "If a SAD is the blueprint, a **Solution Architecture Review Report** is the building inspector's signed checklist before you break ground or open the doors. Produced from a formal review by an architecture board or an independent architect, it stress-tests your design against requirements, principles, standards, and NFRs. A strong SARR catalogs **findings, severity-ranked risks, recommendations, waivers or exceptions**, and concrete actions with owners and due dates—closing with a clear verdict: approved, approved with conditions, or rejected. It serves as the critical governance checkpoint before build or go-live, trading a brief review pause for catching million-dollar flaws early."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prop["RFC / Blueprint"] --> Trade["Trade-Off Matrix (Cost, Latency, Security)"]
    Trade --> ARB["Architecture Review Board"]
    ARB --> ADR["Immutable Git ADR"]
    ADR --> Guard["Fitness Functions (ArchUnit, OPA, SLO)"]
```

---

## Medium

### M1. What sections do you put in a SAD? ✅
🎤 (~1.5 min) "When I wrote the SAD for our ticketing platform, I treated it like a flight manual—structured so an executive grasps page one and an engineer builds from page twenty. It opens with document control for version, reviewers, and approvals, a one-page **executive summary** of problem, solution, and key decisions, plus business context covering goals, KPIs, stakeholders, and in-and-out scope. Next come functional links to the SRS, **NFRs as quantified scenarios**, constraints across technology, regulation, budget, and timeline, and applied architecture principles. The core pairs a C4 context and container overview with seven detailed views: logical, process, data, integration, security, deployment, and operational. I finish with an ADR table, an **NFR traceability** map from NFR to tactic to verification, a RAID log, transition and rollout plans, a cost and capacity model, and open questions, glossary, and appendices. Keeping it lean at 20 to 40 pages while linking volatile API specs and schemas as docs-as-code stops it from rotting."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prop["RFC / Blueprint"] --> Trade["Trade-Off Matrix (Cost, Latency, Security)"]
    Trade --> ARB["Architecture Review Board"]
    ARB --> ADR["Immutable Git ADR"]
    ADR --> Guard["Fitness Functions (ArchUnit, OPA, SLO)"]
```

### M2. How do you conduct an architecture review that produces a SARR? ✅🟡
🎤 (~1.5 min) "The best architecture reviews feel like a pit-crew huddle, not a courtroom trial. I run them in four deliberate moves. First, **prepare**: I gather the SAD, ADRs, and NFRs ahead of time and lock a checklist covering principles, NFRs, security, data, integration, operability, cost, and compliance. Second, **run a 90-minute live walkthrough** anchored in real failure scenarios—what happens when the payment gateway times out, an AZ goes down, or tenant B tries to read tenant A's data? Using lightweight **ATAM-style quality-attribute scenarios** surfaces hidden sensitivity points and trade-offs fast. Third, **document the SARR**: every finding is tagged critical, major, or minor with its risk, recommendation, owner, and due date, while any waiver gets an expiry date and compensating controls. Finally, **follow up** by tracking actions to closure and re-reviewing critical gaps. Tone is everything—we're there to help the team succeed safely, never to embarrass them."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prop["RFC / Blueprint"] --> Trade["Trade-Off Matrix (Cost, Latency, Security)"]
    Trade --> ARB["Architecture Review Board"]
    ARB --> ADR["Immutable Git ADR"]
    ADR --> Guard["Fitness Functions (ArchUnit, OPA, SLO)"]
```

### M3. What goes in deployment, integration and security architecture documents? ✅
🎤 (~1.5 min) "Think of these three documents as answering where software lives, how it shakes hands, and who guards the doors. The **deployment architecture** maps the physical terrain: environments, clusters, namespaces, regions, AZs, network topology across VPCs, subnets, ingress, and egress, plus scaling policies, resource sizing, CI/CD promotion, canary release strategy, backup and DR, and configuration and secrets management. The **integration architecture** catalogs every handshake: an interface inventory specifying protocol, pattern, payload, schema, volume, SLA, security, error and retry policy, idempotency, and owner, alongside context and sequence diagrams, canonical models or ACLs, and per-integration monitoring. Finally, the **security architecture** defines trust boundaries and data-flow diagrams, data classification, identity and access via IdP, OAuth2 flows, token lifetimes, and roles, encryption and key management, secrets, network controls, SIEM audit logging, a **STRIDE threat model** with mitigations, GDPR and PCI compliance mapping, and vulnerability management. Separating these views avoids blind spots without drowning one monolithic doc."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```

### M4. How do you run technology selection? ✅
🎤 (~1.5 min) "Picking technology by hype is like buying a sports car for a mountain expedition—exciting until the first snowstorm. I run a disciplined seven-step funnel. First, **frame the problem**, the quality attributes that matter most, and hard constraints like skills, licensing, cloud, budget, and compliance. Second, narrow a long list to two or three contenders. Third, build a **weighted scoring matrix** where stakeholders lock criteria weights before we score, blocking post-hoc rationalization. Fourth, run a time-boxed, hands-on proof of concept on the single riskiest criterion—I build these myself. Fifth, calculate total cost of ownership: licenses, infrastructure, people and skills, plus migration and exit costs. Sixth, capture an ADR with consequences and a revisit trigger. Seventh, communicate honestly about what we gain and what we give up—just like weighing clustered Quartz versus Spring @Scheduled with ShedLock versus Temporal for our scheduler."

| Criterion (weight) | `@Scheduled` + ShedLock | **Quartz clustered (chosen)** | Temporal |
|---|---|---|---|
| No duplicate runs across pods (25%) | 3 | 5 | 5 |
| Persistence & misfire handling (20%) | 2 | 5 | 5 |
| Chained/long-running workflows (15%) | 1 | 3 | 5 |
| Team skills / time to deliver (20%) | 5 | 4 | 2 |
| Infra footprint on OpenShift (10%) | 5 | 4 | 2 |
| Operability / UI (10%) | 2 | 3 | 5 |
| **Weighted** | 3.0 | **4.25** | 3.95 |

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### M5. How do you keep architecture documentation alive?
🎤 (~1 min) "Architecture diagrams die the moment they leave the codebase and move into a dusty shared drive. To keep documentation alive, I treat it like production code. Everything lives **docs-as-code**—Markdown, ADRs, and diagrams-as-code in Structurizr DSL, Mermaid, or PlantUML—right inside the repository and reviewed in pull requests. Whatever we can generate, we never hand-draw: OpenAPI and AsyncAPI docs come straight from specs, dependency graphs from code, and deployment views partly from manifests. Every document carries an explicit owner and review date, while the SAD stays lean by linking to those living artifacts. Most importantly, we wire **architecture fitness functions** into CI so the pipeline enforces our boundaries automatically, rather than relying on stale slides and good intentions."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    L1["L1: System Context (Users + Externals)"] --> L2["L2: Containers (React, Spring, Kafka, RDS)"]
    L2 --> L3["L3: Components (Services + Repositories)"]
    L3 --> L4["L4: Code & EKS Topology"]
```

### M6. Architecture governance without slowing teams down? ✅
🎤 (~1.5 min) "Great governance works like highway guardrails and rumble strips—not a tollbooth every two miles. My rule is **proportionate and mostly automated**. Teams get a one-page list of principles, a tech radar spanning adopt, trial, assess, and hold, plus golden reference architectures and starters. Clear **decision rights** let squads move fast inside their own service, reserving lightweight ADR reviews for cross-cutting or hard-to-reverse choices like a new datastore, new language, public API break, or security model shift. In CI, **automated guardrails** catch API breaking changes, dependency violations, security flaws, test coverage gaps, and policy-as-code drift before human eyes ever look. An architecture guild shares patterns horizontally, while the review board handles only high-impact items under a strict one-week decision SLA. Finally, we measure decision lead time, waiver counts, and incidents traced to architecture gaps so governance stays an accelerator, never a bottleneck."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### M7. How do you present architecture to executives vs engineers? ✅
🎤 (~1 min) "Presenting the same architecture slide deck to a CFO and a staff engineer is like handing a pilot's wiring schematic to a passenger—both want a safe flight, but they care about completely different altitudes. For **executives**, I zoom out to business outcomes, risks, cost, timeline, and clear options with trade-offs—at most a C4 context diagram, paired with one crisp recommendation and ask. **Product owners** want capabilities, user journeys, and what lands in each release. **Engineers** need container and component views, contracts, sequence diagrams, failure handling, and NFR tactics, while **Ops and SREs** focus on deployment, scaling, observability, and runbooks. In pre-sales and RFPs, I anchor first on the client's business problem and success metrics, then show how phased delivery reaches them while de-risking execution."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### M8. ATAM / quality-attribute scenarios: what and why?
🎤 (~1 min) "Every architectural decision is a tug-of-war between competing virtues, and **ATAM**—the Architecture Tradeoff Analysis Method—puts that tension under a spotlight before we write code. We start by building a **utility tree** with stakeholders to prioritize concrete quality-attribute scenarios, rather than vague wishes like "make it fast." Then we test our design against each scenario to surface three things: **sensitivity points**, where one choice heavily drives an attribute; **trade-off points**, where helping one attribute hurts another—like adding a cache to slash latency while sacrificing consistency; and hidden risks. Full academic ATAM is too heavy for everyday sprints, so I run a lightweight version in design reviews, keeping the rigorous scenario discipline without the bureaucracy."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### M9. How do you handle disagreement with enterprise architects or client stakeholders?
🎤 (~1 min) "Architecture debates go sideways when they turn into ego battles over personal opinions. My playbook is simple: shift the conversation from **opinions to shared criteria**. First, I align everyone on the decision drivers and weights before debating solutions, and I explicitly check for constraints I might not see—enterprise standards, licensing rules, or support contracts. Then we evaluate options with hard data or a fast POC. When a gap remains, I escalate cleanly with a concise options paper detailing each path's risks, log the outcome in an ADR, and commit fully. On one engagement, an enterprise standard mandated a specific message broker. Instead of arguing theory, I documented the throughput risk, we agreed on a load test as the acceptance bar, the broker passed, and the standard held with total buy-in."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

---

## Advanced

### A1. Walk through the C4 model of the centralized job scheduler ✅

🎤 (~2 min) "Think of the C4 model for our centralized job scheduler like zooming a map from country to street level. At **Level 1 Context**, the Scheduler Platform serves operations engineers and product developers via an admin console and APIs, connecting to downstream billing, reporting, and data-sync microservices, the corporate IdP for SSO, Kafka, monitoring, and an audit store. At **Level 2 Containers**, a React SPA on a CDN or Route calls a Spring Boot OAuth2 Scheduler API, while clustered Spring Boot and Quartz worker pods run on OpenShift. PostgreSQL holds Quartz JDBC state, job definitions, runs, and audits, paired with a Redis metadata cache and invalidation pub/sub, Kafka for async commands and events, plus Prometheus, Grafana, and an OTel collector. Inside **Level 3 Workers**, a Trigger Manager, lock-scoped Job State Machine, Channel Selector, Resilience4j Downstream Invoker with breaker, bulkhead, and timeouts, Outbox Publisher, Audit Publisher, and Metadata Cache isolate failure—plus dynamic failover views to Kafka and a three-zone OpenShift deployment with primary-standby Postgres."

```text
workspace "Centralized Job Scheduler" {
  model {
    ops = person "Operations Engineer"
    dev = person "Product Team Developer"
    idp = softwareSystem "Corporate IdP" "OIDC/SSO" "External"
    downstream = softwareSystem "Downstream Business Services" "Billing, reports, sync" "External"
    scheduler = softwareSystem "Scheduler Platform" {
      console = container "Admin Console" "React + TypeScript SPA"
      api     = container "Scheduler API" "Spring Boot, OAuth2 resource server"
      workers = container "Scheduler Workers" "Spring Boot + Quartz (clustered)" {
        trigger = component "Trigger Manager" "Quartz listeners"
        fsm     = component "Job State Machine" "Lock-scoped transitions"
        channel = component "Channel Selector" "REST ↔ Kafka by breaker state"
        invoker = component "Downstream Invoker" "Resilience4j breaker/bulkhead/timeout"
        outbox  = component "Outbox Publisher" "Transactional outbox → Kafka"
      }
      db    = container "PostgreSQL" "Quartz store, jobs, runs, audit" "Database"
      cache = container "Redis" "Metadata cache, pub/sub invalidation" "Database"
      kafka = container "Kafka" "job-commands, job-events" "Queue"
    }
    ops -> console "Manages jobs"
    dev -> api "Registers jobs via API"
    console -> api "REST/JSON (OIDC token)"
    api -> idp "Validates tokens (JWKS)"
    api -> db "Reads/writes"
    workers -> db "Clustered locks, state"
    workers -> cache "Job metadata"
    trigger -> fsm "Fires"
    fsm -> channel "Dispatch"
    channel -> invoker "Sync path"
    channel -> outbox "Async path (breaker open)"
    invoker -> downstream "REST"
    outbox -> kafka "Publishes commands"
    kafka -> downstream "Consumes commands"
  }
  views {
    systemContext scheduler { include * autolayout lr }
    container scheduler     { include * autolayout lr }
    component workers       { include * autolayout lr }
  }
}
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

### A2. Map the same scheduler to 4+1 views ✅
🎤 (~1.5 min)

| View | Content for the scheduler | Audience |
|---|---|---|
| **Logical** | Domain: JobDefinition, Trigger, JobRun, Chain, StateTransition, AuditEvent; components as in C4 L3 | Architects, product |
| **Process** | Clustered Quartz pods competing for triggers via `QRTZ_LOCKS`; lock-scoped state transitions; async channel through outbox/Kafka; thread pools and bulkheads per downstream | Developers, performance engineers |
| **Development** | Hexagonal modules (domain, application, adapters-in REST/Kafka, adapters-out JPA/REST/Kafka); platform starter; CI pipeline with ArchUnit, Testcontainers, coverage gates | Developers |
| **Physical** | OpenShift: 3+ worker pods across zones, API pods behind Routes, Postgres primary + standby, Redis replicas, Kafka 3 brokers; network policies; monitoring stack | Ops / DevOps |
| **+1 Scenarios** | "Pod dies mid-job" (another node recovers trigger via misfire handling); "downstream slow" (breaker → Kafka); "two operators pause/delete simultaneously" (row lock serializes; 409 to loser) | Everyone, used to validate views |

"I use C4 for day-to-day communication and 4+1 when the client's architecture board uses it. The scenarios view is the most valuable part: it's where the design gets stress-tested."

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

### A3. Write an ADR live: "Saga over 2PC for booking" ✅

```markdown
# ADR-007: Use choreographed Saga (Kafka) instead of XA/2PC for booking consistency
Status: Accepted (supersedes none)   Date: 2023-03   Deciders: Solution Architect, Tech Leads, Payments PO

## Context
Booking spans Inventory, Payment, Booking, Invoicing (separate DBs). Peak ~3,500 booking req/s.
Requirement: zero double-bookings; no lost seats on payment failure. Payment gateway is external (no XA).

## Options
1. XA/2PC across Inventory DB + Payment DB (+ JMS)
2. Choreographed Saga on Kafka with compensations, Redis TTL holds, outbox/inbox
3. Orchestrated Saga (central orchestrator)

## Decision
Option 2. Orchestration (3) reconsidered for refunds/partial cancellations (see ADR-019).

## Consequences
+ No distributed locks; scales with partitions; services deploy independently
+ Explicit PENDING/UNKNOWN states; reconciliation for payment timeouts
− Eventual consistency visible in UX; need Saga monitor + tracing
− Compensation logic must be idempotent and tested (failure matrix in LLD §4.3)

## Revisit when
Flow exceeds ~6 steps, needs human approval steps, or cross-team visibility complaints arise.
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

### A4. HLD vs LLD: show what the LLD contains for one service ✅
🎤 (~1 min) "If the HLD draws the city skyline, the **Low-Level Design** is the electrician's wiring diagram for one building—for our Booking service, it removes every ounce of guesswork before coding starts. It opens with the exact OpenAPI contract, including idempotency keys and ETag rules, plus produced and consumed events with Avro schemas, partition keys, topics, and compatibility rules. Next comes the data model—tables, indexes, constraints, partitioning, and the outbox table—anchored by a strict **state machine** governing transitions from PENDING to CONFIRMED, FAILED, EXPIRED, or CANCELLED. I include **sequence diagrams** for the happy path, payment failure, payment timeout, and hold expiry, alongside error problem types, retry and DLT policies, timeout and TTL configuration, endpoint security scopes, PII tagging, observability metrics, spans, and log fields, and a targeted test strategy. The trade-off? Keeping volatile specs linked as code so it never rots."

```mermaid
stateDiagram-v2
  [*] --> PENDING: POST /bookings (hold placed)
  PENDING --> CONFIRMED: PaymentSucceeded
  PENDING --> FAILED: PaymentFailed / SeatReleased
  PENDING --> EXPIRED: HoldExpired (TTL 7 min)
  PENDING --> PAYMENT_UNKNOWN: gateway timeout
  PAYMENT_UNKNOWN --> CONFIRMED: reconciliation = paid
  PAYMENT_UNKNOWN --> FAILED: reconciliation = not paid
  CONFIRMED --> CANCELLED: user cancel → refund saga
```

### A5. How would you lead an RFP / pre-sales solution? ✅
🎤 (~1.5 min) "Winning an RFP isn't about throwing the thickest architecture diagram over the wall—it's about proving you understand the client's business risk better than anyone else in the room. I start by decoding the **business drivers and evaluation criteria** behind the technical checklist, then use the Q&A window to smoke out hidden assumptions early. Next, I shape a pragmatic solution: context and container views, key decisions, NFR tactics, integration, security, compliance, and a realistic transition plan. For **estimation**, I break work down by capability with complexity drivers, apply a three-point estimate, and state assumptions and exclusions upfront. To de-risk delivery, I propose a phased path—discovery sprint, MVP slice, then incremental rollouts—backed by a clear team model, governance, risk mitigations, and accelerators like reusable starters, reference implementations, and **AI-assisted delivery**. Finally, I tell it as one cohesive story: their problem, our approach, proof we've done it, and a low-risk path forward."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### A6. Architecture modelling decisions that could be better ✅
🎤 (~45 s) "Two painful lessons shaped how I model today. Earlier in my career, we poured weeks into massive Visio diagrams and Word LLDs that **drifted from reality** almost before the ink dried—which is why I now insist on lean docs and diagrams-as-code. Even more memorably, I once skipped the **scenarios view** to save time and missed a nasty failover edge case where a pod died mid-chain. A fifteen-minute scenario walkthrough would have caught it immediately. Today, failure scenarios are non-negotiable in every review I run."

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
