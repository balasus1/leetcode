# 11: Production-Grade AI: MLOps/LLMOps, Model Serving & Secure Enterprise AI (Basic → Advanced)

> JD §6: *"Proven experience deploying and scaling AI in production (beyond POCs), including MLOps/LLMOps pipelines, model serving inference engines, and secure enterprise AI integrations."*
> Resume: production RAG Document Q&A agent (event-driven, step observability, retries, throttling, per-user rate limits), AI-driven solutions and agentic platforms, LangChain4j, ZeroMem (MCP server), OpenHands agents, Agentic AI Solution Architect (BeSA).
> **Deep dives (24 GenAI architect Q&As, AWS edition, sidecar governance):** [genai/README.md](../genai/README.md). This file covers the EPAM-flavoured questions and links there for depth.

| Level | Questions |
|---|---|
| Basic | B1–B8 |
| Medium | M1–M10 |
| Advanced | A1–A6 |

---

## Basic

### B1. Traditional ML vs LLMs: when do you use which?
🎤 "Using an LLM to forecast a spreadsheet number is like hiring a novelist to balance your checkbook—expensive and the wrong tool for the job. **Traditional ML**, like gradient boosting and time-series models, owns structured and tabular prediction: forecasting, classification, and anomaly detection, because it's cheaper, explainable, and straightforward to evaluate. **LLMs** shine on unstructured language: summarization, extraction, document Q&A, free-text classification, and tool-using agents. In production, the winning architecture often pairs both—a forecasting model flags an upcoming SLA breach, and an LLM translates that alert into plain English."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Python Object / Expression"] --> DS{"Data Model?"}
    DS -->|"Tuple / List"| Seq["Tuple Immutable Compact vs List Dynamic Over-Allocated Array"]
    DS -->|"Dict / Set"| HT["Open-Addressing Hash Table O(1) Lookup"]
    DS -->|"Generator (yield)"| Gen["Lazy State Machine O(1) Memory"]
```

### B2. What is RAG and why use it?
🎤 "Think of **Retrieval-Augmented Generation** as giving an LLM an open-book exam instead of forcing it to memorize a library. Rather than retraining the model, RAG searches your own data using vector and keyword search, drops the relevant passages right into the prompt, and instructs the model to answer **grounded in that context with citations**. Architects choose RAG because it injects fresh, private knowledge on the fly, sharply reduces hallucinations, and enforces **retrieval-time access control**—exactly how my RAG Document Q&A agent handles PDFs securely."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

### B3. What are embeddings and vector databases?
🎤 "Imagine a massive library where books aren't shelved alphabetically, but by **meaning**—so two pages about the same concept sit side by side regardless of exact wording. An **embedding** turns text into a numeric vector on that semantic map, and a vector database like pgvector, OpenSearch k-NN, Pinecone, or Vertex Vector Search indexes those vectors for fast approximate nearest-neighbor search using HNSW or IVF. Here's the real-world catch: exact identifiers like error codes embed poorly, so in practice I always run **hybrid search** combining vector similarity with BM25 keywords."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

### B4. What causes hallucinations, and how do you reduce them?
🎤 "An LLM doesn't lie out of malice—it's a probabilistic next-word engine designed to sound plausible even when it's guessing in the dark. To curb **hallucinations**, we layer defenses: strong RAG retrieval with reranking so relevant facts win, prompts that force the model to answer only from context or reply "insufficient evidence," lower temperature, and structured outputs with **citations validated in code**. In production, we back that up with automated **faithfulness evaluations in CI** and keep human review in the loop for high-stakes decisions."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Prompt"] --> InG["Input Guardrail: PII + Injection Check"]
    InG --> LLM["LLM (Temp=0, JSON Schema)"]
    LLM --> OutG["Output Faithfulness Check vs Chunks"]
    OutG -->|"Grounded"| User["Cited Response"]
    OutG -->|"Unsupported"| Abstain["Abstain / Escalate"]
```

### B5. Prompt engineering vs fine-tuning vs RAG?
🎤 "Think of adapting an LLM like training a new hire: **prompting** is clear instructions, **RAG** is handing them the company handbook, and **fine-tuning** is months of specialized coaching. Prompt engineering is the cheapest first resort. RAG supplies dynamic, private knowledge with citations and access control. Fine-tuning reshapes behavior, style, or format—or specializes a smaller model for a narrow task—but it's poor for injecting facts and demands data, training pipelines, and retraining. My rule: start with prompts, add RAG for knowledge, and fine-tune only when **evals prove a gap**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

### B6. What is an AI agent?
🎤 "A standard LLM call is a single Q&A; an **AI agent** is a problem-solver in a loop. It reasons, chooses **tools** to invoke—APIs, searches, or code—observes the output, and iterates until the goal is complete. That autonomy is powerful and dangerous, so in production I never leave an agent unbounded. I constrain it with typed tools, strict permissions, step and token budgets, explicit state, human approval gates on risky actions, and full end-to-end tracing."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Hist["Multi-Turn History"] -->|"Trim / Summarize State (Redis)"| Budget["Token Budget Enforcer (System + Top Chunks + Recent Turns)"]
    Budget -->|"Route Simple -> Small Model"| LLM["Cost-Bounded LLM"]
    LLM -->|"Validated Tool Schema + RBAC Check"| Tool["Scoped Tool Call (Zero Escalation)"]
```

### B7. What's MCP?
🎤 "Before USB-C, every gadget dragged along its own proprietary cable; **MCP**, the Model Context Protocol, is the USB-C for AI agents. It's an open client-server standard for exposing **tools, resources, and prompts**, meaning you write an integration once and any MCP-capable agent can plug in. I actually shipped an MCP server for **ZeroMem**, my open-source agent-memory orchestrator, allowing agents to store and recall memories directly inside the user's own Postgres while retaining only cryptographic hashes for audit."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    MCP["External MCP Server"] -->|"tools/list JSON"| Proxy["MCP Security Gateway"]
    Proxy --> Hash{"SHA-256 Matches Pinned Manifest?"}
    Hash -->|"Drift Detected"| Block["Block Tool + Alert SecOps"]
    Hash -->|"Verified"| San["Strip Hidden Instructions + Least-Priv Scope"]
    San --> Agent["LLM Agent Loop"]
```

### B8. MLOps vs LLMOps?
🎤 "Both **MLOps and LLMOps** exist to keep AI reliable in production, sharing a core of reproducibility, automated quality gates, safe rollouts, and monitoring—but their moving parts differ sharply. Classic MLOps revolves around data versioning, feature pipelines, training runs, experiment tracking, model registries, drift monitoring, and retraining. **LLMOps** layers on prompt and model versioning, retrieval pipeline tuning across chunking, embeddings, and indexes, plus **golden-set and LLM-as-judge evaluations**. Because LLMs are non-deterministic and priced per token, you also manage guardrails, token budgets, latency, multi-provider routing with fallbacks, and deep tracing across agent chains."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```

---

## Medium

### M1. What makes an AI system production-grade rather than a POC? ✅
🎤 (~2 min) "Anyone can wire up an impressive AI demo on a Friday afternoon, just like anyone can drive a go-kart around a parking lot—putting passengers on a commercial airline is an entirely different engineering discipline. Across my RAG agent and scheduler copilot design, **eight pillars** separate production from a POC. First, **contracts**: typed JSON schemas validated in code so downstream systems never parse fragile prose. Second, **evaluation**: golden datasets and automated gates for retrieval recall, faithfulness, schema validity, and safety on every prompt, model, or retriever change. Third, **observability**: per-step traces tracking retrieval scores, tokens, cost, latency, guardrails, and quality SLIs beyond raw uptime. Fourth, **resilience**: timeouts, transient-only retries, circuit breakers, fallbacks, degraded modes, and per-user rate limiting and throttling like in my RAG agent. Fifth, **security**: pre-embedding PII redaction, tenant-scoped retrieval, private endpoints, prompt-injection defenses, and least-privilege tools. Add cost control via routing, caching, and context budgets, canary prompt rollouts with auto-rollback, and governance with approved models, use-case inventories, audits, and a kill switch."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Tenant API Request"] --> Lua["Atomic Redis Lua Script
Refill Tokens + Check >= 1"]
    Lua -->|"Allowed"| Up["Upstream + X-RateLimit-Remaining"]
    Lua -->|"Empty"| R429["429 Too Many Requests + Retry-After"]
```

### M2. Model serving / inference engines: what are the options and how do you choose?
🎤 (~1.5 min)

| Option | What it is | Choose when |
|---|---|---|
| **Managed APIs**: Amazon Bedrock, Azure OpenAI, Vertex AI | Serverless access to frontier and open models, IAM, private endpoints | Default for enterprises: fastest, compliant, no GPU ops |
| **SageMaker / Vertex endpoints** | Managed hosting of your own or open models on chosen GPUs | Custom or fine-tuned models, steady volume, VPC control |
| **vLLM** | High-throughput open-source LLM server (PagedAttention, continuous batching), OpenAI-compatible API | Self-hosting open models at scale on Kubernetes |
| **Hugging Face TGI** | LLM inference server with similar optimizations | Hugging Face ecosystem |
| **NVIDIA Triton / TensorRT-LLM** | Multi-framework server; optimized kernels | Max GPU efficiency, mixed model types (vision, embeddings, LLM) |
| **TorchServe / KServe / Seldon / BentoML** | Model serving frameworks; KServe for Kubernetes-native serverless inference | Classic ML models, multi-model platforms |
| **Ollama / llama.cpp** | Local, quantized models | Dev, edge, air-gapped small workloads |

"My decision factors: **data residency and compliance**, volume (managed is cheaper below steady high utilization), latency targets, model choice (closed frontier vs open weights), and team ops capability. Typical enterprise answer: managed APIs (Bedrock) as primary, a self-hosted vLLM on EKS for an open-weight model as fallback or for sovereignty, both behind one internal interface."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Prompt (System Prefix + Query)"] --> Radix{"KV Prefix Hit?"}
    Radix -->|"Yes"| Skip["Reuse Pre-Computed KV Blocks"]
    Radix -->|"No"| Prefill["Prefill Phase -> Paged KV Blocks"]
    Skip --> Decode["Decode Phase (Continuous Batching)"]
    Prefill --> Decode
```

### M3. Key inference optimizations?
🎤 (~1 min) "Think of a GPU like an expensive commercial airliner: every second it sits half-empty waiting on one passenger, you burn margin. To keep inference fast and affordable, I stack four levers. First, **continuous batching** with `vLLM` or `TGI`, paired with `PagedAttention` for **KV-cache management**, lets the GPU serve multiple requests concurrently instead of idling. Second, **quantization**—such as `INT8`, `INT4`, `AWQ`, or `GPTQ`—cuts memory and cost with minimal quality loss, always validated by evals. Third, speculative decoding, provider-side prompt caching for static prefixes, and streaming shrink time-to-first-token. Finally, **model routing** sends simple queries to small models while trimming context to fewer, better chunks. The key architectural rule is autoscaling on queue depth or tokens per second rather than CPU, while keeping warm capacity because GPU cold starts are slow."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Prompt (System Prefix + Query)"] --> Radix{"KV Prefix Hit?"}
    Radix -->|"Yes"| Skip["Reuse Pre-Computed KV Blocks"]
    Radix -->|"No"| Prefill["Prefill Phase -> Paged KV Blocks"]
    Skip --> Decode["Decode Phase (Continuous Batching)"]
    Prefill --> Decode
```

### M4. Describe your production RAG agent architecture ✅
🎤 (~2 min) "Imagine a legal research desk where every file is indexed the moment it arrives, and each clerk sees only the binders they are cleared to open. That is how I built my containerized PDF RAG agent. **Ingestion is event-driven**: uploading a PDF lands it in object storage and emits an event. Workers extract text, run structure-aware chunking with overlap, embed it, and upsert into the vector store with document ID, owner, and page metadata. Every stage is **retryable and idempotent** using content-hash IDs, routing failures to a dead-letter queue. On query, we authenticate the user, enforce **per-user rate limiting** and throttling, filter retrieval by metadata, rerank, and generate answers instructed to cite pages or admit insufficient evidence. **Step-level observability** records timings, token counts, and retrieval scores so we pinpoint retrieval versus generation failures, backed by provider timeouts, backoff retries, and fallback to top passages. At architecture scale for the scheduler copilot, I added hybrid search, golden-set CI evals, a model router, and tenant isolation."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

### M5. How do you evaluate an LLM application?
🎤 (~1.5 min) "Evaluating an LLM solely on its final sentence is like grading a student's essay without checking whether they opened the right textbook. That is why I separate **retrieval and generation metrics**. For retrieval, I measure `recall@k` and `MRR` against labelled evidence. For generation, I score faithfulness—are claims supported by the context—alongside answer relevance, reference correctness, schema validity, and citation accuracy. The foundation is a **golden set from real data**, built from historical tickets or incidents with SME-approved answers, including negative cases where refusing is the right response. I scale scoring with an **LLM-as-judge** from a different model family than the generator, calibrated against human labels. In CI, I gate releases on both **absolute floors and per-slice regressions**. Once live, I sample production traces for ongoing judging, capture user feedback, and feed failures straight back into the golden set."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Python Object / Expression"] --> DS{"Data Model?"}
    DS -->|"Tuple / List"| Seq["Tuple Immutable Compact vs List Dynamic Over-Allocated Array"]
    DS -->|"Dict / Set"| HT["Open-Addressing Hash Table O(1) Lookup"]
    DS -->|"Generator (yield)"| Gen["Lazy State Machine O(1) Memory"]
```

### M6. CI/CD for AI: what quality gates?
🎤 (~1 min) "Shipping an AI change without staged gates is like deploying code that never compiled—except failures burn tokens and risk data leaks. I treat prompts and models as **versioned artifacts**, just like code, and run CI gates ordered cheapest first. We start with build, unit tests, and security scans, followed by **prompt-template snapshot and schema tests**. Next comes offline evaluation on the golden set, enforcing both absolute thresholds and regression deltas. Before any rollout, a **safety and red-team suite** probes for prompt injection, PII extraction, tool escalation, and cross-tenant leaks, paired with strict **cost and latency budgets**. Finally, changes ship through a canary deployment watched by online metrics, with automatic rollback wired to feature flags. The trade-off is slightly slower merges, in exchange for zero silent quality drops or surprise production bills."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```

### M7. Integrating AI into a Java/Spring estate?
🎤 (~1 min) "You would never rewrite a mature Java banking core in Python just to call an LLM—you integrate AI the same way you integrate any critical external gateway. In a Spring estate, I use **LangChain4j or Spring AI**, which provide a unified chat and embedding interface across `Bedrock`, `Azure OpenAI`, `Vertex`, and `Ollama`, plus structured outputs to Java records, tool calling, and RAG building blocks. Crucially, they plug straight into `Spring Security`, `Resilience4j`, `Micrometer`, and `AOP`. I wrap provider SDKs behind our own **domain port**, and use **AOP aspects** for tenant binding, auditing, and metrics around every AI call, treating the service with standard timeouts and circuit breakers. When we need Python-first **agent orchestration** like `LangGraph`, I run it as a separate service behind an explicit contract rather than tangling runtimes."

```java
interface TriageAssistant {
    @SystemMessage("Answer only from the provided context. Cite chunk ids. If insufficient, say INSUFFICIENT_EVIDENCE.")
    TriageAnswer triage(@UserMessage String question);     // JSON → Java record
}
TriageAssistant assistant = AiServices.builder(TriageAssistant.class)
        .chatModel(chatModel)                               // Bedrock / Azure OpenAI / Vertex via adapter
        .retrievalAugmentor(retrievalAugmentor)             // hybrid retriever + reranker, tenant filter injected
        .build();
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

### M8. Securing enterprise AI integrations?
🎤 (~1 min) "Securing enterprise AI is like running an international airport border: nothing enters or leaves without passing inspection and showing valid credentials. First, traffic stays on private connectivity via `PrivateLink` or `Private Service Connect`, backed by zero-retention, no-training contracts and an IAM-enforced inventory of approved models. Before prompts or embeddings leave our boundary, we apply **PII redaction or tokenization** and enforce strict tenant isolation across retrieval, caches, and logs. Both inputs and outputs pass through **guardrails**—catching prompt injection and off-topic requests on the way in, and PII, toxicity, schema breaks, and grounding on the way out. Agents operate only on **delegated user permissions** through a policy engine, requiring human approval for destructive actions, with hashed or encrypted prompt audits. I package this cleanly using a **governance sidecar** pattern."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Prompt"] --> InG["Input Guardrail: PII + Injection Check"]
    InG --> LLM["LLM (Temp=0, JSON Schema)"]
    LLM --> OutG["Output Faithfulness Check vs Chunks"]
    OutG -->|"Grounded"| User["Cited Response"]
    OutG -->|"Unsupported"| Abstain["Abstain / Escalate"]
```

### M9. Cost management for LLM workloads?
🎤 (~1 min) "Without FinOps discipline, an LLM feature is an open tab where every verbose prompt quietly erodes your margin. My rule is simple: **treat cost as an SLO** alongside latency, starting with measuring cost per request and per tenant. Once you see where spend goes, you stack practical optimizations. **Model routing** sends routine traffic to small models, while tenant- and version-scoped exact and semantic caching—plus provider prompt caching for static prefixes—avoid paying twice for the same tokens. On every call, I **trim retrieved context** to 6 strong chunks instead of 20 and cap output tokens using structured outputs. For offline workloads, **batch inference** cuts `Bedrock` costs roughly in half. Finally, per-tenant budgets and alerts ensure no single team or runaway loop surprises finance."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Python Object / Expression"] --> DS{"Data Model?"}
    DS -->|"Tuple / List"| Seq["Tuple Immutable Compact vs List Dynamic Over-Allocated Array"]
    DS -->|"Dict / Set"| HT["Open-Addressing Hash Table O(1) Lookup"]
    DS -->|"Generator (yield)"| Gen["Lazy State Machine O(1) Memory"]
```

### M10. MLOps for a classic model (forecasting) in production?
🎤 (~1 min) "A forecasting model in production is like fresh milk—the moment real-world patterns shift, yesterday's accuracy begins to spoil. To keep classic ML reliable, I start with **versioned data and features** using the exact same transformation code for both training and serving, preventing training-serving skew. For time series, I validate with **rolling-origin backtesting** and enforce strict promotion gates: a new model must beat the champion by X% with zero regression on critical slices like month-end. Models live in a **model registry with aliases**—`champion` and `challenger`—rolling out through shadow then canary deployments. In production, we watch **feature drift via PSI** and track accuracy as ground truth arrives, backed by scheduled retraining and instant rollback through a simple alias flip."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```

---

## Advanced

### A1. Design an enterprise RAG platform serving many teams and tenants
🎤 (~2 min) "Letting every product team build its own RAG pipeline is like letting every department wire its own power grid—you get outages, data leaks, and triple the bill. I separate an enterprise RAG platform into four planes. The **ingestion plane** runs event-driven on `Kafka` from `S3`, `SharePoint`, `Confluence`, and CDC connectors through PII redaction, structure-aware chunking, and hybrid indexing—using content-hash incremental updates, DLQs, and tenant, source, ACL, classification, and embedding-model metadata. The **query plane** adds an `OIDC` gateway, tenant- and ACL-filtered hybrid retrieval, reranking, a model router, guardrails, cited structured outputs, and streaming. The **LLMOps plane** provides a prompt registry, golden-set CI evals, canaries, and tracing, while **governance** enforces approved models, audits, use-case registries, and cost showback. Most tenants share pooled filtered indexes while regulated ones get dedicated indexes or accounts, all consuming `/rag/query` and `/rag/ingest` APIs or an SDK—scaling ingestion on Kafka lag, query pods on RPS, and GPUs only for self-hosted models."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

### A2. Scaling self-hosted LLM inference on Kubernetes
🎤 (~1.5 min) "Autoscaling LLM GPUs on CPU is like judging a restaurant kitchen's backlog by watching the cashier's keyboard—the real bottleneck is the queue at the stove. On Kubernetes, I deploy **vLLM, TGI, or Triton** onto dedicated GPU node pools provisioned by `Karpenter` with node taints so only inference pods land there. To avoid slow cold starts, we keep **warm minimum replicas** and pre-load weights via container image layers or shared volumes. The core scaling decision is **autoscaling on queue depth, in-flight requests, and token throughput** through `KEDA` custom metrics, never CPU. A routing layer multiplexes models and `LoRA` adapters, applies per-tenant rate limits, and batches requests, while quantization fits models onto smaller GPUs when evals hold. We size capacity in tokens per second per GPU from load tests, monitor time-to-first-token, GPU memory, and queue wait, and use `KServe` for **serverless scale-to-zero** on low-traffic models."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Git["Git Repo (Helm / Kustomize)"] -->|"Pull Sync"| Argo["Argo CD + Rollouts"]
    Argo -->|"Canary 10% -> 50% -> 100%"| GW["K8s Gateway API (HTTPRoute)"]
    GW --> Pods["EKS Pods (PreStop + ReadinessProbe)"]
    HPA["HPA / KEDA Lag"] -->|"Pending Pods"| Karp["Karpenter Spot/On-Demand Node"]
```

### A3. Agentic AI in production: how do you keep it safe? ✅
🎤 (~1.5 min) "Giving an autonomous agent open-ended tools in production is like handing a new intern the root password and hoping for the best. Instead, I model the agent as an **explicit state machine**—using a durable workflow like `Temporal` or checkpointed `LangGraph`—never an unbounded loop. Every tool is typed and assigned a risk tier, exposing only tools valid for the current state. Crucially, agents act **on behalf of the user** via token exchange so they never exceed user permissions, and a deterministic **policy engine** approves every tool call rather than trusting the model. Destructive actions require **human approval** bound to the exact plan hash, backed by step, token, and replan budgets, loop detection, idempotency keys on mutations, full audit traces, and CI red-team prompt-injection tests. In our scheduler remediation agent design, this targeted roughly 38% auto-remediation with zero unauthorized actions."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Task Input"] --> Router["Classifier / Semantic Cache"]
    Router -->|"Simple (70%)"| Fast["Small Fast Model"]
    Router -->|"Complex (30%)"| Orch["LangGraph State Machine (Max 6 Steps)"]
    Orch -->|"Side-Effect Tool?"| HITL{"High-Risk?"}
    HITL -->|"Yes"| Approve["Pause State -> Human Approval"]
    HITL -->|"No"| Tool["Sandboxed Execution"]
```

### A4. How do you move an organization from AI POCs to production?
🎤 (~1.5 min) "Ninety percent of AI demos stall before production—not because the model isn't smart enough, but because nobody built the runway underneath it. To cross that chasm, I establish six foundations. First, **a shared AI platform**—a common gateway or sidecar for security, routing, and observability, plus shared RAG ingestion and evals—so teams stop reinventing plumbing. Second, a **tiered governance path** with fast data, security, and legal checklists for low-risk cases. Third, **evaluation as the definition of done**: no golden set, no production. Fourth, a **phased autonomy curve** starting with read-only, high-value use cases, moving to human-in-the-loop operations, and only then bounded remediation—exactly how we phased our copilot from read-only triage to confirmed actions and guarded remediation. Fifth, measure business outcomes like `MTTR`, handling time, and deflection rather than raw usage, and sixth, enable teams with reference starters."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

### A5. AI decisions that could be better ✅
🎤 (~1 min) "Every early AI build teaches humbling lessons the moment real queries hit it, and my RAG agent was no exception. First, I started with **fixed-size chunking and vector-only search**, which struggled whenever users asked about exact identifiers; moving to structure-aware chunking and hybrid `BM25` search fixed that precision gap immediately. Second, my early testing relied on a handful of manual questions—building a **proper golden set from day one** would have caught regressions much sooner. Third, I initially logged **full prompts for debugging**, which is unacceptable once real user data arrives. Today, those logs store hashed and encrypted content with tightly sampled, access-controlled traces—giving engineers debugging visibility without exposing sensitive data."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

### A6. What's your view on AI-assisted software delivery (your OpenHands work)? ✅
🎤 (~1 min) "AI coding agents without engineering guardrails don't ship software faster—they just generate technical debt at superhuman speed. In my `OpenHands` work, I orchestrated self-hosted AI engineering agents from functional requirements all the way to tested deployments across `Vercel`, `Railway`, and a VPS. What actually made it work was **spec-driven skills**: agents had to produce API contracts, data models, and acceptance criteria before writing a single line of implementation code. Every change then passed **automated security gates**—dependency scanning and input-validation checks—and **quality gates** enforcing `Jest` and `JUnit 5` coverage thresholds prior to merge. The real takeaway is that AI accelerates delivery only inside a **disciplined engineering system** of clear contracts, automated tests, and human architectural review—the exact governance mindset I bring to `EPAM` client delivery."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```
