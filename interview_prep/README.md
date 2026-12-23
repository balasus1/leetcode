# Interview Preparation Master Repository

This directory contains comprehensive, master interview preparation guides tailored specifically for **Balasubramanian Shanmugham** (16+ years IT, 8+ years as Technical Architect) targeting premier **AI Architect, Solutions Architect, and Engineering Leadership** positions.

## Primary Master Guides
0b. 🚘 🏗️ **[`ford_senior_ba_solution_architect_master_qa.md`](./ford_senior_ba_solution_architect_master_qa.md)**: **Ford Motor Company — Senior Business Analyst & Solution Architect: 40 Master Q&As**
   - **2+ Min Centralized Job Scheduler Intro + Flagship Mapping:** Full 2+ min executive intro covering Centralized Job Scheduler (`1.2M runs/day`, `680ms→210ms`, `99.99%`), Train Ticketing (`1M/day`), Morgan Stanley CRM (`7,000/s`), getConsenso, and GenAI Copilot (`MTTR 47m→12m`).
   - **Automotive & Ford JD Coverage:** Connected Vehicle Uptime, Fleet Service, Repair Orders (RO State Machine), Legacy DMS Anti-Corruption Layer, CRC 360, Omnichannel Retail, MuleSoft 3-Tier APIs, GCP Architecture (Cloud Run/GKE, Pub/Sub, Cloud SQL/Spanner, BigQuery, Apigee), Java/Spring Boot (`ProblemDetail`, `@Transactional`, `@Version`, Virtual Threads), Distributed Exceptions/Outbox/Saga/DLQ, OAuth2+RLS, OTel, and Agentic AI HITL.

0a. 🔐 📐 **[`security_oauth_okta_owasp_back_of_envelope_master.md`](./security_oauth_okta_owasp_back_of_envelope_master.md)**: **Security, Okta OAuth2/OIDC/SAML, AuthN vs AuthZ, AppSec/CloudSec Tooling, OWASP Top 10 & Back-of-the-Envelope Playbook**
   - **Okta & Login Deep Dive:** End-to-end OIDC Auth Code + PKCE + BFF `sequenceDiagram`, OAuth2 vs OIDC vs SAML comparison, AuthN vs AuthZ enforcement layers (Gateway + Cedar/OPA + Postgres RLS), JWT claim anatomy, Silent Refresh mutex, Step-Up MFA (`acr_values`), and RFC 8693 On-Behalf-Of (OBO).
   - **Real-World Security Tooling & OWASP:** Complete Shift-Left to Runtime toolchain (Gitleaks, Semgrep, SonarQube, Trivy/Snyk, CycloneDX SBOM, Cosign, Kyverno, OWASP ZAP, Vault/AWS Secrets Manager, CloudHSM PKCS#11, AWS WAF/Shield, GuardDuty, MCP SHA-256 Pinning) + OWASP Top 10 & API Top 10 defenses.
   - **Back-of-the-Envelope Math:** 8 ready-to-speak capacity formulas & worked numbers (QPS/Peak, Storage/Retention, Bandwidth, Redis RAM, Kafka Partitions, HikariCP Pool Math, LLM KV Cache VRAM, Token/RAG Cost).

0. 🚀 🛡️ **[`modern_2026_architect_gaps_lld_debugging_master.md`](./modern_2026_architect_gaps_lld_debugging_master.md)**: **Modern 2025–2026 Architect Gaps, Concurrent Java Machine Coding (LLD) & Live Triage Master**
   - **Closes Every Real-Time 2025–2026 Industry Gap:** MCP Security (Tool Poisoning, Rug Pulls, SHA-256 Schema Pinning), Google **Agent2Agent (A2A)** vs MCP, Reasoning / Test-Time Compute (`thinking_budget` Cascade Routing), **GRPO vs DPO/PPO**, **ElastiCache for Valkey**, **Kubernetes Gateway API (`HTTPRoute`)**, **HTTP/3 QUIC**, and **FinOps FOCUS**.
   - **Live 60-Min Concurrent Java LLD (`javac 27` Verified):** Multi-Tenant Thread-Safe Rate Limiter (Token Bucket + Sliding Window), Concurrent Splitwise with `long` cents + Dual-Heap Settlement, and Async In-Memory Pub/Sub Broker with Filters & DLQ.
   - **Live Broken-Artifact Triage Drills:** Raw Java Thread Dump (`@Transactional` + HikariCP starvation), Slow Postgres `EXPLAIN (ANALYZE, BUFFERS)` (`Seq Scan` -> Partial Index), and Kafka Consumer Lag / `max.poll.interval.ms` Rebalance Storm.

1. ☕ 💻 **[`sixty_eight_core_java_coding_master.md`](./sixty_eight_core_java_coding_master.md)**: **68 Essential Core Java Coding Interview Problems: Visual Dry Runs & Optimal Code**
   - **8-Module Complete Coding Track (68/68 Compiled & Verified on JDK 27):** Numbers & Math (1–14), Arrays (15–28), Hashing (29–34), Strings (35–43), Matrix (44–46), Sorting / Sliding Window / Stack (47–54), Prefix Sum & Bits (55–59), and Scenarios / Binary Search / Linked Lists (60–68).
   - **Format per Problem:** 30–60s optimal intuition pitch + step-by-step ASCII visual state dry run + Mermaid flowchart + complete working Java `<code>` snippet + Time/Space complexity & interview edge cases.

1. 🏗️ ⚡ **[`hdsupply_fullstack_architect_55_master_qa.md`](./hdsupply_fullstack_architect_55_master_qa.md)**: **HD Supply & Full-Stack Enterprise Solution Architect: 93 Master Interview Questions (100% Resume + Today's Full-Stack/Auth/SD + Deployment Ops)**
   - **Full JD & 100% Resume Grounding:** Covers every single company, project, skill, and certification from Balasubramanian Shanmugham's 16+ year CV: Synova / IBM JTC (PKCS#11 JCA/JCE on z/OS), Digital Harbor / Detica (AML Watchlist/Scenario Manager + Factiva), Genpact / Morgan Stanley CRM (12M records, 7,000/s, 4x), Bahwan CyberTek (Spark/HBase/Hive/AWS ELT, Train Ticketing 1M/day 4.2s→240ms Saga, OpenShift Job Scheduler 1.2M runs/day 680ms→210ms Dual-Channel REST/Kafka, Scheduler GenAI Copilot MTTR 47→12m $0.006/q, Pre-Sales/RFPs/SRS/ADRs), getConsenso (TS/Node.js/Next.js/React, Java/TS/Go/Kotlin stubs, 850 users, 50k+ visits, Prometheus/Loki/Grafana), ZeroMem MCP, Prod RAG PDF agent, OpenHands (spec-driven + JUnit 5/Jest/security gates), System Design Studio (React Flow/Mermaid/Tailwind/PostHog), B.Tech EEE Pondicherry Univ & all 5 certs (SCJP 5.0, BeSA Agentic AI, Cloud, DataLakes, IIT Chennai Blockchain & IoT).
   - **Comprehensive 11-Section Curriculum (93 Q&As):** Intro, flagship projects & challenges (Q1–Q7); Strategy, Modernization & Microservices (Q8–Q18); Java Concurrency/Virtual Threads/Resilience4j/API Governance/Caching/Starters (Q19–Q25); Modern React/Next.js/TS Frontend, State, Core Web Vitals & BFF Auth (Q26–Q32); **SAP BODS & ETL/ELT Integration Flows**, Scheduling, Lineage, Checkpointing & SQL Tuning (Q33–Q40); NFRs/SLOs/CAP/Debugging/Secrets/Guardrails/OTel (Q41–Q48); TOGAF 9, Runway/C4/SARR, AI Enablement, CoP, Metrics & GTC Leadership (Q49–Q55); **Resume AI Deep Dive (Q56–Q62)**: AI Governance Sidecar, Temporal Multi-Agent Role Isolation & HITL `planHash`, Agentic Hybrid RAG, Sizing Math, Sample Events & User Actions; **100% Resume Drill-Down (Q63–Q66)**: Pre-Sales/RFPs/SRS/DDD, OpenShift/Harbor/Compliance, Node/Next/Go/Kotlin/OpenHands & Certifications Matrix; **Deployment Books, Dev-to-DevOps SOPs & Strangler Fig Ops (Q67–Q71)**; **Today's 39-Q Deep Dive (Q72–Q93)**: React Fiber/`key` misuse, `useMemo`/`useCallback`, Controlled vs Uncontrolled, Reusable Multi-Tenant DataTable, SPA Memory Leaks, Next.js Hydration, Multi-Tenant CSS Theming, `AbortController`, Idempotency Keys, Node/Express Token Bucket vs Sliding Window Rate Limits, Cursor Pagination, High-Throughput Usage Events API, Hybrid Node+Java BFF, OAuth2/PKCE `id_token` vs `access_token`, Single-Flight Silent Refresh, Step-Up `acr` MFA, Nested Resource IDOR CI Guards, 10->10k Multi-Tenant Scaling, Multi-Tier Caching & Epoch Invalidation, SQL vs NoSQL Trade-Offs, Shared-to-Schema-per-Tenant Zero-Downtime Postgres Migration & 39/39 Master Index (`Q93`).
   - **Format:** 1–2 minute verbatim spoken response + STAR breakdown + **Why & How We Decided (options rejected + interactive pushback Q&A)** + **93/93 Mermaid architectural diagrams** + code/runbook/event/sizing artifact + Architect reflection + follow-up probe per question.

1. 🏛️ 💎 **[`capital_markets_enterprise_solution_architect_100_master_qa.md`](./capital_markets_enterprise_solution_architect_100_master_qa.md)**: **Capital Markets Enterprise Solution Architect: 100 Master Interview Questions & Spoken Responses**
   - **Target Position:** Enterprise Solution Architect / Software Enterprise Architect in Capital Markets (FX, Swaps, OTC Derivatives, Trade Lifecycle: Front, Middle, Back Office, Risk, Finance, Operations, Reporting).
   - **Full 4-Stage Interview Journey:**
     - *Stage 1: HirePro Online Assessment (60 Mins)*: Low-latency Java 17/21 memory models, LMAX Disruptor, KRaft consensus, pessimistic locking, SBE zero-copy, Esper CEP, False Sharing padding, Netty FIX gateway on AWS NLB, Caffeine L1/L2 tuning, multi-region transit routing, token bucket Lua, Aurora partitioning, and Route 53 ARC.
     - *Stage 2: L1 Technical Discussion with Acuity Analytics Team*: Databricks Medallion lakehouse, Spark Structured Streaming, Photon engine Monte Carlo VaR, Delta Live Tables (DLT), BCBS 239 Unity Catalog lineage, Adaptive Query Execution (AQE), CVA/SIMM margin sensitivities, Exactly-Once streaming, Debezium CDC from Oracle, FinOps Spot management, trade surveillance, and multi-currency FX settlement netting.
     - *Stage 3: L2/L3 Client Technical & Managerial Discussion*: Master EDA blueprint, topic taxonomy, Transactional Outbox, Kafka EOS v2, Temporal choreographed/orchestrated Sagas, non-blocking DLQ retries, Event Sourcing & CQRS, dual-publishing zero downtime, Virtual Threads (Loom), gRPC vs REST vs Kafka, OpenAPI 3.0 & ICDs, Istio Zero-Trust mTLS, AWS KMS vs CloudHSM FIPS Level 3, Aurora RLS multi-tenancy, AWS FIS chaos engineering, ISDA Common Domain Model (CDM), trade allocations, SWIFT MT vs ISO 20022 MX, central clearing CCP novation, CLS PvP settlement, Front-to-Back reconciliation, MiFID II RTS 22/25, Dodd-Frank Part 43/45, EMIR Refit UTI waterfall, and multi-region active-active trade booking.
     - *Stage 4: L4 HR & Executive Leadership Discussion*: Stakeholder alignment (traders vs risk vs compliance), technical debt contracts, distributed team leadership across US/UK/India, culture transformation from monolith to EDA, live trading P0 incident command & blameless post-mortems, Build vs Buy vs Partner frameworks, vendor SLA governance (Bloomberg/Refinitiv/Murex), and 5-year vision for event-driven AI, lakehouses, and T+0 real-time atomic settlement.
   - **Format:** 1–2 minute verbatim spoken responses in first person (*"In my architecture..."*), realistic quantitative metrics ($12B–$35B daily notional, 50k trades/sec, sub-5ms P99, zero data loss), working code/config snippets (Spring Boot 3, Java 21, Kafka, Avro, DLT, Terraform, Lua, SQL), and structured STAR methodology breakdowns.

1. 🗓️ 🏆 **[`TEN_DAY_MASTER_AI_ARCHITECT_STUDY_PLAN.md`](./TEN_DAY_MASTER_AI_ARCHITECT_STUDY_PLAN.md)**: **The Complete 10-Day Full-Stack to Enterprise AI Solution Architect Master Curriculum**
   - Hour-by-hour structured daily schedule (07:30 to 22:30) with morning deep dives, midday coding sprints, afternoon architecture design, and nightly spoken drills.
   - 100% self-contained roadmap with direct clickable links to all DSA algorithms, React 18/19, Spring Boot 3, Kafka Sagas, System Design, OpenShift/Temporal, Capacity math, KV Cache/PagedAttention, Vector DBs/Hybrid RRF, LangGraph/MCP, and FinOps.

1. 🌟 👉 **[`tringapps_ai_architect_50_master_prep.md`](./tringapps_ai_architect_50_master_prep.md)**: **50 High-Yield AI Architect Interview Questions & Spoken Responses** tailored specifically for the **tringapps AI Architect** role:
   - Progressive complexity from enterprise fundamentals (OAuth/OIDC, React, Spring Boot, DB, Spring AOP, Sidecars, Temporal, ADRs, SRS, SBOM) to cutting-edge AI architecture (KV Cache, PagedAttention vLLM, GQA, HNSW Vector DBs, Hybrid Search RRF, LangGraph, MCP, ZeroMem, Guardrails, Hallucination defense, Back-of-the-envelope calculations, and tringapps enterprise scenarios).
   - Each question includes an architectural model/diagram, open-source tooling, and an elaborate 1–2 minute candidate spoken response (~180–250 words).

2. 🏢 🎯 **[`naukri_360_solution_architect_84_master_qa.md`](./naukri_360_solution_architect_84_master_qa.md)**: **84 High-Yield Solution Architect Interview Questions & Responses** from the Naukri360 Solution Architect Question Bank:
   - Tailored specifically to Balasubramanian Shanmugham's production architecture (16+ years IT, 8+ years as Technical Architect).
   - Deep dive into Production RAG pipelines (orchestration, caching, retries, per-user rate limiting), Kubernetes / OpenShift microservices, Kafka event-driven Sagas, distributed Quartz job scheduling, pessimistic locking, JVM ergonomics & GC tuning, Spark streaming lakehouse architectures (HBase + Hive), OAuth2/JWT RBAC, and React 18/19 SSR optimizations cutting HTTP requests by 80%.
   - Full question-by-question table of contents with direct anchor links.

3. 🤖 🚀 **[`production-rag/`](./production-rag/)**: **Production RAG Interview Master Suite (60 High-Yield Questions & Spoken Responses)**
   - Complete 4-tier production RAG interview curriculum (freeCodeCamp / Paulo Dichone + enterprise production patterns) targeting Senior AI Engineer & Enterprise AI Solution Architect roles:
     - 📋 [`00-cheatsheet.md`](./production-rag/00-cheatsheet.md): 60-question one-liner cheatsheet (3 key terms each), end-to-end tool stack, design-decision trade-offs matrix, and 8-stage 60–90 second architect answer frame.
     - 🟢 [`01-basic.md`](./production-rag/01-basic.md): Questions B1–B15 covering foundational concepts.
     - 🟡 [`02-intermediate.md`](./production-rag/02-intermediate.md): Questions I1–I15 covering building & debugging (including LangSmith trace debugging stories).
     - 🟠 [`03-advanced.md`](./production-rag/03-advanced.md): Questions A1–A15 covering production operations, formulas, and security.
     - 🔴 [`04-architect.md`](./production-rag/04-architect.md): Questions S1–S15 covering architecture & system design (with Mermaid flowcharts and STAR incident post-mortem).

4. 👉 **[`epam_technical_architect_50_master_qa.md`](./epam_technical_architect_50_master_qa.md)**: 50 detailed interview questions structured for Staff Architect & Engineering Manager rounds (AI vision, 10+ person team leadership, distributed Sagas, Kafka EOS, P99 tuning, FinOps).

5. 👉 **[`twenty_four_master_dsa_backend_system_design.md`](./twenty_four_master_dsa_backend_system_design.md)**: 24 targeted interview modules across DSA (1-8), Java Backend (9-16), and System Design (17-24) with Mermaid/ASCII architecture diagrams and working Java code.

---

## 50 Questions Structure & Coverage Matrix

| Section | Topic Domain | Questions | Key Production Systems Covered |
| :--- | :--- | :--- | :--- |
| **Section 1** | Architectural Leadership & Flagship Projects | Q1 – Q5 | Train Ticketing (1M/day), Job Scheduler (OpenShift), Morgan Stanley CRM (7k ops/sec), getConsenso SaaS |
| **Section 2** | Domain-Driven Design, Microservices & APIs | Q6 – Q10 | Bounded Contexts, OpenAPI Contract-First, Backward Compatibility, gRPC/REST/GraphQL, OpenShift / Docker |
| **Section 3** | Event-Driven Architecture, Kafka & Sagas | Q11 – Q16 | Kafka Saga Pattern, Compensating Transactions, Partition Ordering, Idempotency, EOS, DLQ, Spark ELT Lakehouse |
| **Section 4** | Concurrency, Performance & Scalability | Q17 – Q22 | Disruptor Lock-Free Buffers, P99 Profiling, Pessimistic DB Locking, L1/L2 Caching (Caffeine+Redis), JVM ZGC/G1GC, PostgreSQL `EXPLAIN ANALYZE` |
| **Section 5** | Fault Tolerance, Resilience & Streaming | Q23 – Q27 | Resilience4j Circuit Breakers, Dual-Channel REST+Kafka Failover, Bulkheads, Token Bucket, WebSockets Live Tracking, CAP Theorem, K8s Probes |
| **Section 6** | Enterprise Security, Cryptography & GDPR | Q28 – Q32 | AuthN vs AuthZ, Zero-Trust OAuth2/JWT, RBAC `@PreAuthorize`, PKCS#11 Hardware HSMs (IBM Tivoli/z/OS), Detica AML Factiva, GDPR Crypto-Shredding |
| **Section 7** | Spring Boot Internals & Core Java Depth | Q33 – Q38 | IoC & Bean Lifecycle, `@Transactional` Pitfalls (Self-Invocation/Rollback), `map` vs `flatMap`, Sealed Classes/Interfaces, `Optional` Patterns, Deadlock Diagnostics (`ThreadMXBean`) |
| **Section 8** | Schedulers, Distributed Locking & Temporal | Q39 – Q42 | Quartz vs Spring `@Scheduled`, Overlap Prevention (`@DisallowConcurrentExecution`), Misfire Handling, IST Half-Hour Offset Trap (UTC+05:30), Redis Lua Rate Limiting |
| **Section 9** | Generative AI, RAG & Agentic Systems | Q43 – Q47 | Production RAG PDF Q&A, Vector Re-Ranking, LLM Guardrails (Injection/PII), `ZeroMem` PostgreSQL MCP Server, OpenHands AI Coding Agents, Semantic Caching |
| **Section 10** | Frontend Architecture, Governance & EPAM Fit | Q48 – Q50 | React Hooks/Context vs Zustand/Redux, Architecture Decision Records (ADRs) & Technical Debt, EPAM Remote Governance & Logistics |

---

## Logistical Profile Summary for EPAM Recruiter
- **Experience:** 16+ Years Total in Enterprise IT (8+ Years as Technical Architect)
- **Current Notice Period:** 60 Days (negotiable transition buffer)
- **Target Compensation:** 45 – 55 LPA Fixed (aligned with senior architect band)
- **Time-Zone Flexibility:** 2–3 Hours Daily Overlap with CET (Central European Time) and EST (US East Coast)
- **Target Practice:** Enterprise Java, Cloud-Native Platform Engineering & Generative AI Solutions
