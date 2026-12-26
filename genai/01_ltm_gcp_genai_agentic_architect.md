# LTM: GCP GenAI & Agentic AI Architect: Top 12 Questions

> Anchor system for every answer: **Centralized Job Scheduler + Scheduler Copilot**. See [00_anchor_project_scheduler_copilot.md](00_anchor_project_scheduler_copilot.md).
> The role is GCP-flavoured. Say "on AWS we used X; the GCP equivalent I'd use is Y" naturally. The mapping table is in the anchor doc §3.

| # | Question | Core theme |
|---|---|---|
| 1 | Production incident + observability | Silent embedding-version mismatch |
| 2 | RAG pipeline with evaluation, retries, step observability | Pipeline as a product |
| 3 | GraphRAG for enterprise knowledge + governance | Job-dependency knowledge graph |
| 4 | Architecture principles for a GenAI platform | Contracts, isolation, evals, cost SLOs |
| 5 | Agentic workflows with safe tools + end-to-end permissions | On-behalf-of tokens, policy engine, HITL |
| 6 | MLOps for forecasting models | Job-runtime / SLA-breach forecasting |
| 7 | CI/CD with AI quality gates | Eval, schema, safety, tenant-canary gates |
| 8 | RAG latency vs cost vs quality | Router, cache, context budget |
| 9 | Multi-agent without conflict or infinite loops | Supervisor, single-writer state, budgets |
| 10 | Integrating GenAI with enterprise services (APIs + events) | Outbox, idempotency, dual channel |
| 11 | Multi-tenant isolation for retrieval and outputs | Framework-injected filters, RLS, canaries |
| 12 | GenAI on GCP with portability + provider abstraction | Ports & adapters, fallback chain |

---

## Q1. Describe a production incident you diagnosed and how your observability helped fix GenAI or pipeline failures.

### 🎤 Spoken answer (~2 min)

The scariest GenAI incidents never throw a 500 error—every health check stays green while your answers quietly turn to nonsense. On our Scheduler Copilot, which runs RAG failure triage across roughly 1.2 million job runs a day, month-end on-call engineers flagged generic answers with zero exceptions in sight. Because every RAG stage—retrieval, rerank, generation, and output validation—emitted OpenTelemetry spans with AI attributes, our dashboard pinpointed the failure in five minutes. Median top-1 retrieval similarity had plunged from 0.82 to 0.61, insufficient-evidence rates jumped from 4 percent to 19 percent, and low-confidence escalation to the larger model tripled cost per query. One trace exposed the culprit: ingestion had upgraded its embedding model while the query path stayed on the old version, both producing 1024-dimension vectors silently. We pinned the query path to recover within 40 minutes, stamped `embedding_model_id` on every vector so retrievers fail loudly on mismatches, and moved re-indexing to blue-green index aliases gated by golden-set recall evals.

### ⭐ STAR
| | |
|---|---|
| **S** | Month-end close, peak load (~350 triggers/s), copilot answers degraded, no errors raised |
| **T** | Find root cause fast; failed jobs were piling up and MTTR was creeping back toward the pre-copilot ~47 min |
| **A** | Traced per-step spans → retrieval similarity drift → embedding model version mismatch → pinned version → added version guard + blue-green re-index with eval gate |
| **R** | Recovered in **40 min**; similarity back to 0.82; "insufficient evidence" back to ~4%; cost spike reversed; **0 repeats** in the following releases |

### 📊 Numbers to quote
- Top-1 similarity median **0.82 → 0.61** (detection signal)
- Insufficient-evidence rate **4% → 19%**
- Cost/query **3×** during the incident (router escalations)
- Time to detect: **~5 min** from the alert; time to recover: **40 min**

### 💻 Code: step-level span + embedding-version guard (Java, OpenTelemetry)

```java
@Component
@RequiredArgsConstructor
public class TracedRetriever {

    private static final AttributeKey<Double> TOP1 = AttributeKey.doubleKey("rag.retrieval.top1_score");
    private static final AttributeKey<Long>   HITS = AttributeKey.longKey("rag.retrieval.hits");
    private static final AttributeKey<String> EMB  = AttributeKey.stringKey("rag.embedding.model_id");

    private final Tracer tracer;                      // injected OpenTelemetry tracer
    private final EmbeddingModel embeddingModel;      // LangChain4j
    private final EmbeddingStore<TextSegment> store;
    private final IndexMetadataService indexMeta;     // reads model id stamped on the index
    private final MeterRegistry meters;

    @Value("${copilot.embedding.model-id}") String queryModelId;

    public List<EmbeddingMatch<TextSegment>> retrieve(String tenantId, String question) {
        Span span = tracer.spanBuilder("rag.retrieve").startSpan();
        try (Scope ignored = span.makeCurrent()) {
            // 1. Loud failure beats silent drift
            String indexModelId = indexMeta.embeddingModelId(tenantId);
            if (!indexModelId.equals(queryModelId)) {
                meters.counter("rag.embedding.mismatch", "tenant", tenantId).increment();
                throw new EmbeddingVersionMismatchException(indexModelId, queryModelId);
            }

            Embedding q = embeddingModel.embed(question).content();
            var result = store.search(EmbeddingSearchRequest.builder()
                    .queryEmbedding(q)
                    .maxResults(40)
                    .filter(metadataKey("tenant_id").isEqualTo(tenantId))
                    .build());

            var matches = result.matches();
            double top1 = matches.isEmpty() ? 0.0 : matches.get(0).score();
            span.setAttribute(TOP1, top1);
            span.setAttribute(HITS, (long) matches.size());
            span.setAttribute(EMB, queryModelId);
            // the drift SLI: alert when the p50 of this drops > 15% vs the 7-day baseline
            meters.summary("rag.retrieval.top1_score", "tenant", tenantId).record(top1);
            return matches;
        } catch (RuntimeException e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR);
            throw e;
        } finally {
            span.end();
        }
    }
}
```

Prometheus alert on quality drift (not just errors):
```yaml
- alert: RagRetrievalQualityDrift
  expr: |
    histogram_quantile(0.5, sum by (le) (rate(rag_retrieval_top1_score_bucket[15m])))
      < 0.85 * histogram_quantile(0.5, sum by (le) (rate(rag_retrieval_top1_score_bucket[7d])))
  for: 10m
  labels: { severity: page }
  annotations: { summary: "Retrieval similarity dropped >15% vs 7-day baseline" }
```

### ⚖️ Why not…?
| Alternative | Why we didn't rely on it |
|---|---|
| Only HTTP 5xx / latency alerts | Incident had **zero errors**; quality regressions are silent |
| LLM-as-judge on 100% of traffic | Too expensive at volume; we judge a **2% sample** + cheap proxy SLIs (top-1 score, citation rate, no-answer rate) |
| Re-index in place | No rollback; blue-green + alias gives an **instant rollback** |
| Vendor black-box observability only | We need tenant-tagged spans in **our** Grafana next to scheduler metrics, so OTel is portable to Cloud Trace on GCP |

### 🎯 Likely follow-ups
- *"How would you see this on GCP?"* OTel → Cloud Trace + Cloud Monitoring. Same span attributes, and alert policies on the custom metric.
- *"What other silent failures do you watch?"* Chunker changes (avg chunk length drift), prompt-version drift, rising refusal rate, and a falling citation coverage rate.
- *"How do you avoid alert fatigue?"* Burn-rate alerts on quality SLOs, not raw thresholds. Pages only for user-impacting drift.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Alert["Alert: quality drop / failures"] --> Tr["Trace the pipeline step by step"]
    Tr --> Root["Find failing step (retrieval, tool, model)"]
    Root --> Fix["Fix + add eval case"]
    Fix --> Guard["Monitor + regression gate"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's step-level OpenTelemetry observability combined with quality-drift alerting for production GenAI and RAG pipelines."
2. **How does it work internally?** "Every retrieval, rerank, generation, and validation stage emits OTel spans with attributes like `rag.retrieval.top1_score` and `rag.embedding.model_id`, feeding a 7-day rolling Prometheus baseline alert."
3. **How have you used it?** "In our Scheduler Copilot, which triages failures across roughly 1.2 million daily job runs, those per-step spans and similarity metrics let us diagnose a silent quality drop in five minutes."
4. **What problems did you encounter?** "At month-end peak load, HTTP 5xx stayed at zero while answers turned generic—an ingestion job had upgraded its embedding model while the query path stayed on the old version, dropping top-1 similarity from 0.82 to 0.61 and tripling cost."
5. **What alternatives did you consider?** "We considered relying on HTTP error/latency alerts or running an LLM-as-judge on 100% of traffic, which is too expensive at scale."
6. **Why did you choose your solution?** "Cheap proxy SLIs like top-1 similarity and refusal rate plus a 2% judge sample caught silent drift fast, and stamping `embedding_model_id` on vectors with blue-green index aliases gave us loud failure detection and instant rollback."

---

## Q2. Describe your approach to building RAG pipelines with strong evaluation, retries, and step observability.

### 🎤 Spoken answer (~2 min)

I treat RAG as a governed data pipeline with a strict output contract, not a prompt stapled onto a document folder. On Scheduler Copilot, every runbook, RCA, and summarized failure log flows through an offline Kafka indexing pipeline that classifies data, redacts PII before embedding, chunks structure-aware around 400 tokens with overlap, stamps `tenant_id`, `source`, `version`, and `embedding_model_id`, and upserts idempotently by content hash, routing failures to a dead-letter topic. Online, we pair BM25 for exact job IDs and error codes like `ORA-00060` with semantic vectors via reciprocal rank fusion and reranking down to six chunks—lifting Recall@10 from 0.71 to 0.89. The model must return strict JSON—root cause, chunk-ID evidence, next steps, confidence—receiving one repair retry on schema failure before degrading gracefully, while transient 429, 503, and timeout errors use jittered exponential backoff behind a circuit breaker. Finally, a 600-question golden set evaluates retrieval (recall@k, MRR) separately from generation (faithfulness, relevance, citation correctness) across per-stage spans.

### ⭐ STAR
| | |
|---|---|
| **S** | Ops engineers were spending ~47 min per failed job searching Confluence runbooks and old tickets |
| **T** | Build a triage assistant that is trustworthy enough for on-call to act on |
| **A** | Event-driven indexing with PII redaction → hybrid retrieval + rerank → JSON contract with citation check → golden-set eval gate in CI → per-step OTel spans |
| **R** | Recall@10 **0.71 → 0.89**; faithfulness **0.93**; MTTR **47 → 12 min**; P95 **2.4 s** |

### 💻 Code: LangChain4j hybrid RAG with output contract + repair retry

```java
// The output contract: the LLM must fill this. LangChain4j maps JSON → record.
public record TriageAnswer(
        String rootCause,
        List<Evidence> evidence,     // every claim must cite a chunk
        List<String> nextSteps,
        double confidence) {
    public record Evidence(String chunkId, String quote) {}
}

interface TriageAssistant {
    @SystemMessage(fromResource = "prompts/triage/v7.txt")   // versioned prompt
    TriageAnswer triage(@UserMessage String question);
}

@Configuration
class RagConfig {

    @Bean
    TriageAssistant triageAssistant(ChatModel chatModel,
                                    HybridContentRetriever retriever) {
        RetrievalAugmentor augmentor = DefaultRetrievalAugmentor.builder()
                .contentRetriever(retriever)
                .contentAggregator(new ReRankingContentAggregator(
                        CohereScoringModel.builder()           // cross-encoder reranker
                                .apiKey(System.getenv("COHERE_API_KEY"))
                                .modelName("rerank-v3.5").build(),
                        ReRankingContentAggregator.DEFAULT_QUERY_SELECTOR,
                        0.35))                                  // min rerank score
                .build();

        return AiServices.builder(TriageAssistant.class)
                .chatModel(chatModel)
                .retrievalAugmentor(augmentor)
                .build();
    }
}

/** BM25 (OpenSearch) + vector, fused with Reciprocal Rank Fusion. */
@Component
@RequiredArgsConstructor
class HybridContentRetriever implements ContentRetriever {
    private final KeywordSearchClient bm25;          // thin OpenSearch client
    private final TracedRetriever vector;            // from Q1
    private static final int K = 60;                 // RRF constant

    @Override
    public List<Content> retrieve(Query query) {
        String tenant = TenantContext.require();
        var kw  = bm25.search(tenant, query.text(), 40);
        var vec = vector.retrieve(tenant, query.text());

        Map<String, Double> score = new HashMap<>();
        Map<String, TextSegment> seg = new HashMap<>();
        for (int i = 0; i < kw.size(); i++) {
            score.merge(kw.get(i).id(), 1.0 / (K + i + 1), Double::sum);
            seg.put(kw.get(i).id(), kw.get(i).segment());
        }
        for (int i = 0; i < vec.size(); i++) {
            score.merge(vec.get(i).embeddingId(), 1.0 / (K + i + 1), Double::sum);
            seg.put(vec.get(i).embeddingId(), vec.get(i).embedded());
        }
        return score.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(20)                                   // reranker trims to 6
                .map(e -> Content.from(seg.get(e.getKey())))
                .toList();
    }
}

/** Retry policy: transient → backoff; contract violation → ONE repair; then degrade. */
@Service
@RequiredArgsConstructor
class TriageService {
    private final TriageAssistant assistant;
    private final CitationValidator citations;
    private final RunbookFallback fallback;

    @Retry(name = "llm")                       // 429/503/timeout only (see yaml)
    @CircuitBreaker(name = "llm", fallbackMethod = "degraded")
    public TriageAnswer answer(String q) {
        TriageAnswer a = assistant.triage(q);
        var problems = citations.validate(a);  // every chunkId must exist in retrieved set
        if (problems.isEmpty()) return a;
        a = assistant.triage(q + "\n\nYour previous answer was invalid: " + problems
                + ". Only cite retrieved chunk ids. Return valid JSON.");
        if (!citations.validate(a).isEmpty()) throw new UngroundedAnswerException(problems);
        return a;
    }

    TriageAnswer degraded(String q, Throwable t) { return fallback.topRunbookSections(q); }
}
```

```yaml
resilience4j:
  retry:
    instances:
      llm:
        max-attempts: 3
        wait-duration: 400ms
        enable-exponential-backoff: true
        exponential-backoff-multiplier: 2
        enable-randomized-wait: true          # jitter → no thundering herd
        retry-exceptions: [java.util.concurrent.TimeoutException, com.acme.llm.TransientLlmException]
        ignore-exceptions: [com.acme.rag.UngroundedAnswerException]
  circuitbreaker:
    instances:
      llm:
        sliding-window-size: 50
        failure-rate-threshold: 40
        slow-call-duration-threshold: 6s
        wait-duration-in-open-state: 20s
```

### 📊 Eval scorecard (what the CI gate checks)
| Layer | Metric | Gate |
|---|---|---|
| Retrieval | Recall@10, MRR | ≥ 0.85, ≥ 0.70 |
| Generation | Faithfulness (claims supported by context) | ≥ 0.90 |
| Generation | Answer relevance | ≥ 0.85 |
| Contract | JSON schema pass rate | ≥ 99.5% |
| Citation | Citations that resolve to retrieved chunks | 100% |
| Safety | Red-team prompt-injection suite pass | 100% |
| Cost/latency | Avg input tokens, P95 | ≤ 3.5k, ≤ 2.5 s |

### ⚖️ Why not…?
| Choice | Picked | Why not the alternative |
|---|---|---|
| Chunking | Structure-aware (headings, steps), ~400 tokens, 15% overlap | Fixed 1k-token chunks split runbook steps in half and hurt precision. Semantic chunking cost 4× at ingest for a +1% gain |
| Retrieval | Hybrid BM25 + vector | Vector-only missed exact error codes and job IDs (recall 0.71) |
| Reranker | Cross-encoder on top-20 | LLM-as-reranker adds ~800 ms and costs more |
| Top-k to LLM | 6 | 20 chunks gave "lost in the middle" + 3× tokens with no faithfulness gain |
| Framework | LangChain4j | Spring AI was also viable. LangChain4j had more mature RAG building blocks (augmentor, reranking aggregator) when we started |

### 🎯 Likely follow-ups
- *"How do you build the golden set?"* Mine resolved incidents: question = alert text, expected = the RCA and runbook section an SME actually used. 600 items, refreshed monthly from production traces.
- *"How do you evaluate without labels?"* Faithfulness via LLM-as-judge calibrated against 150 human-graded items (κ ≈ 0.78).

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query"] --> Ret["Retrieve"]
    Ret --> Gen["Generate"]
    Gen --> Eval["Online + offline evals"]
    Ret -.->|"Retry with backoff"| Ret
    Trace["Spans per step"] -.-> Ret
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a governed, contract-first RAG pipeline combining event-driven indexing, hybrid retrieval, structured JSON output, and CI evaluation gates."
2. **How does it work internally?** "Kafka ingests and PII-redacts runbooks into 400-token chunks; online, BM25 and vector search fuse via Reciprocal Rank Fusion, a cross-encoder reranks top-20 to 6, and LangChain4j enforces a typed `TriageAnswer` JSON contract with one repair retry."
3. **How have you used it?** "In our Scheduler Copilot, we built this exact pipeline so on-call engineers get cited root-cause triage across Confluence runbooks and past RCAs, cutting MTTR from 47 minutes to 12 minutes."
4. **What problems did you encounter?** "Vector-only search missed exact job IDs and error codes like `ORA-00060`, and fixed 1,000-token chunks split runbook steps in half, leaving Recall@10 stuck at 0.71."
5. **What alternatives did you consider?** "We tried vector-only retrieval, semantic chunking at 4× ingest cost, and passing 20 chunks directly to the LLM without reranking."
6. **Why did you choose your solution?** "Hybrid BM25 plus vector with cross-encoder reranking lifted Recall@10 to 0.89 at 0.93 faithfulness, and gating CI on a 600-question golden set keeps quality measurable on every release."

---

## Q3. How would you implement GraphRAG for enterprise knowledge, including governance and auditability controls?

### 🎤 Spoken answer (~2 min)

Vector search tells you what looks similar; enterprise operations care about what is connected. When a GL-close job fails, leadership wants to know which downstream reports miss SLAs, who owns them, and which runbook fixes that failure class—a multi-hop answer scattered across five documents. We model a governed knowledge graph with Job, Dataset, Team, Runbook, FailureClass, and Incident nodes linked by `DEPENDS_ON`, `READS`, `WRITES`, `OWNED_BY`, `REMEDIATES`, and `AFFECTED` edges. Crucially, we split deterministic edges from chained-job metadata and CMDB at confidence 1.0 from LLM-inferred edges carrying confidence scores, source chunks, extractor prompt versions, and review status—anything below 0.8 queues for SME review and never triggers automation. At query time, the LLM never writes free-form Cypher; it selects parameterized templates while code injects tenant filters and user clearance ceilings, forcing answers to cite node and edge IDs. Every retrieved subgraph is logged for audit replay, boosting impact-analysis accuracy from ~50 percent with vector RAG to ~88 percent.

### ⭐ STAR
| | |
|---|---|
| **S** | Chained jobs across 40 tenants with ~18k job definitions. Impact analysis was done by hand in spreadsheets |
| **T** | Answer "blast radius" questions reliably and auditably |
| **A** | KG from scheduler DAG metadata (deterministic) + LLM-extracted edges (inferred, reviewed) → parameterized Cypher templates → hybrid graph + vector context → cited answers with provenance |
| **R** | Impact-analysis accuracy **~50% → ~88%** on a 120-question eval; audit replay for every answer; **0** automated actions based on unreviewed inferred edges |

### 💻 Code: governed graph query (Neo4j/Neptune openCypher) + Java template execution

```cypher
// Template: downstream_impact  (LLM selects the template + fills $jobId, $hops; never raw Cypher)
MATCH path = (j:Job {id: $jobId, tenantId: $tenantId})<-[:DEPENDS_ON*1..3]-(down:Job)
WHERE all(r IN relationships(path) WHERE r.tenantId = $tenantId
                                     AND (r.kind = 'DETERMINISTIC' OR r.reviewStatus = 'APPROVED'))
  AND down.classification <= $clearance
OPTIONAL MATCH (down)-[:OWNED_BY]->(t:Team)
OPTIONAL MATCH (down)-[:WRITES]->(d:Dataset)<-[:READS]-(r:Report)
RETURN down.id AS job, t.name AS owner, collect(DISTINCT r.id) AS reports,
       [rel IN relationships(path) | {id: rel.id, source: rel.source,
                                      extractor: rel.extractorVersion}] AS provenance
LIMIT 200
```

```java
public enum GraphTemplate {
    DOWNSTREAM_IMPACT("cypher/downstream_impact.cypher", Set.of("jobId", "hops")),
    REMEDIATION_FOR_FAILURE("cypher/remediation_for_failure.cypher", Set.of("failureClass"));
    final String resource; final Set<String> allowedParams;
    GraphTemplate(String r, Set<String> p) { resource = r; allowedParams = p; }
}

@Service
@RequiredArgsConstructor
class GovernedGraphRetriever {
    private final Driver neo4j;
    private final AuditLog audit;

    @TenantScoped
    public GraphContext run(GraphTemplate t, Map<String, Object> llmParams, UserPrincipal user) {
        if (!t.allowedParams.containsAll(llmParams.keySet()))
            throw new PolicyViolation("LLM supplied unexpected params: " + llmParams.keySet());
        int hops = Math.min((int) llmParams.getOrDefault("hops", 2), 3);  // clamp blast radius

        Map<String, Object> params = new HashMap<>(llmParams);
        params.put("hops", hops);
        params.put("tenantId", TenantContext.require());     // framework-injected, never from LLM
        params.put("clearance", user.clearanceLevel());

        try (Session s = neo4j.session(SessionConfig.forDatabase("kg"))) {
            var rows = s.executeRead(tx -> tx.run(Templates.load(t.resource), params).list());
            audit.graphQuery(user, t, params, rows.size());   // replayable audit
            return GraphContext.from(rows);
        }
    }
}
```

Edge schema (governance fields):
```json
{ "id": "e-88121", "type": "REMEDIATES", "from": "rb-212", "to": "fc-DEADLOCK",
  "kind": "INFERRED", "confidence": 0.86, "reviewStatus": "APPROVED",
  "source": "s3://kb/acme/rca/2026-03-14.md#chunk-7", "extractorVersion": "kg-extract@v3",
  "tenantId": "acme", "classification": 2, "ingestedAt": "2026-03-15T02:10:00Z" }
```

### ⚖️ Why not…?
| Option | Verdict |
|---|---|
| Pure vector RAG | Fails multi-hop. Can't express "3 hops downstream" |
| Community-summary GraphRAG (LLM summarizes clusters globally) | Great for "themes across a corpus", but costly to rebuild and weak on precise lineage. We use it only for "summarize all failure patterns this quarter" |
| LLM writes Cypher (text-to-Cypher) freely | Injection risk, unbounded traversals, and tenant filter could be dropped. **Templates + parameter allow-lists** instead |
| Neo4j vs Amazon Neptune vs Spanner Graph (GCP) | Neptune/Spanner Graph for managed + IAM + KMS. Neo4j where the team needs GDS algorithms. The template layer keeps it portable (openCypher / GQL) |

### 🎯 Likely follow-ups
- *"How do you keep the graph fresh?"* The same Kafka change events as vector indexing. A job-definition change triggers an edge upsert, deterministic edges are rebuilt nightly from the scheduler DB, and drift is reported.
- *"Right to erasure?"* Tenant-scoped delete by `tenantId` plus per-tenant KMS key crypto-shredding for the raw chunks.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Docs["Documents"] --> Ext["Extract entities + relations"]
    Ext --> KG[("Knowledge graph + vectors")]
    Q["Question"] --> Trav["Graph traversal + vector search"]
    Trav --> Ctx["Subgraph context with provenance"]
    Ctx --> LLM["LLM answer with citations"]
    Gov["ACLs per node, audit log"] -.-> KG
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a governed Knowledge Graph plus vector RAG architecture that answers multi-hop blast-radius and dependency questions with full provenance."
2. **How does it work internally?** "We model Jobs, Datasets, Teams, and Runbooks in Neo4j/Neptune with `DEPENDS_ON` and `REMEDIATES` edges, separating deterministic CMDB/DAG edges from LLM-inferred edges carrying confidence scores and review status, queried strictly via parameterized Cypher templates."
3. **How have you used it?** "Across 40 tenants and ~18k chained job definitions in our scheduler, ops teams use GraphRAG to see which downstream reports miss SLAs when an upstream GL-close job fails."
4. **What problems did you encounter?** "Pure vector RAG couldn't traverse three hops of job dependencies—scoring around 50% on impact analysis—and letting an LLM write free-form Cypher risked unbounded traversals and dropped tenant filters."
5. **What alternatives did you consider?** "We evaluated pure vector search, global community-summary GraphRAG, and unrestricted text-to-Cypher generation."
6. **Why did you choose your solution?** "Parameterized Cypher templates with framework-injected `tenantId` and clearance ceilings boosted impact-analysis accuracy to ~88% while guaranteeing audit replay and blocking unreviewed inferred edges from triggering automation."

---

## Q4. What architecture principles guide your GenAI platform design for scalability, reliability, and maintainability over time?

### 🎤 Spoken answer (~2 min)

Every reliability rule in our GenAI platform exists because skipping it burns you in production—here are the seven principles we enforce as ADRs. First, contract-first: OpenAPI, Kafka schema registries, and typed JSON LLM outputs stop prompt spaghetti, mirroring the discipline behind `getConsenso`. Second, models are replaceable, contracts are not: a provider-abstraction port for generate, embed, rerank, and moderate makes swapping Claude for Gemini a config change plus an eval run. Third, every change is eval-gated across versioned prompts, models, chunkers, and retrievers before canary rollout. Fourth, isolation by default: tenant boundaries, bulkheads, and separate thread pools ensure the tier-2 copilot degrades gracefully without ever cascading into the tier-0 scheduler. Fifth, observability is a feature—every step emits spans tracking faithfulness, citation, and no-answer SLIs. Sixth, cost is an SLO, engineered to $0.006 per query via routing, caching, and context trimming. Seventh, security by design: PII redaction, KMS encryption, private endpoints, policy-checked tools, and tamper-evident audit.

### ⭐ STAR (principle in action)
| | |
|---|---|
| **S** | Early pilot: the copilot shared the scheduler's Tomcat thread pool. During an LLM provider slowdown, scheduler API P99 climbed |
| **T** | Guarantee the GenAI layer can never degrade tier-0 scheduling |
| **A** | Applied principle 4: split into a separate deployment, a thread-pool bulkhead, a circuit breaker, and a "search-only" degraded mode |
| **R** | Scheduler P99 stayed at **~210 ms** through later provider incidents; copilot degraded gracefully with **0** scheduler impact |

### 💻 Code: the contract (OpenAPI excerpt) + the provider port

```yaml
# openapi/copilot-v1.yaml (excerpt)
paths:
  /v1/triage:
    post:
      operationId: triage
      security: [{ oauth2: [copilot.read] }]
      requestBody:
        content: { application/json: { schema: { $ref: '#/components/schemas/TriageRequest' } } }
      responses:
        '200': { content: { application/json: { schema: { $ref: '#/components/schemas/TriageAnswer' } } } }
        '202': { description: Accepted, long-running; poll /v1/tasks/{id} }
components:
  schemas:
    TriageAnswer:
      type: object
      required: [rootCause, evidence, nextSteps, confidence, promptVersion, model]
      properties:
        rootCause:     { type: string, maxLength: 1200 }
        evidence:      { type: array, minItems: 1, items: { $ref: '#/components/schemas/Evidence' } }
        nextSteps:     { type: array, items: { type: string } }
        confidence:    { type: number, minimum: 0, maximum: 1 }
        promptVersion: { type: string, example: triage@7.2.0 }
        model:         { type: string, example: small-tier }
```

```java
/** Port: business code depends on this, never on a vendor SDK. */
public interface GenAiPort {
    <T> T generate(PromptRef prompt, Map<String, Object> vars, Class<T> outputType, RoutingHints hints);
    float[] embed(String text, EmbeddingProfile profile);
    ModerationResult moderate(String text);
}
```

### ⚖️ Principles vs. anti-patterns
| Principle | Anti-pattern it prevents |
|---|---|
| Contract-first | Downstream parsing of free text; breaking changes on prompt edits |
| Replaceable models | Vendor lock-in; re-writes on every model generation |
| Eval-gated change | "Vibe-checked" prompt edits that silently regress |
| Isolation/bulkheads | GenAI outage cascading into core systems |
| Observability | Silent quality drift (see Q1) |
| Cost SLO | Surprise bills at month-end |
| Security by design | PII in vector stores, prompt-injection-driven tool misuse |

### 🎯 Likely follow-ups
- *"Which principle would you compromise first under deadline pressure?"* None of the safety ones. I'd compromise on breadth: ship one capability (triage, read-only) with all seven principles, rather than three capabilities with none.

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Pr["Principles"] --> A["Provider abstraction (gateway)"]
    Pr --> B["Evals as first-class"]
    Pr --> C["Observability + cost telemetry"]
    Pr --> D["Security by design"]
    Pr --> E["Modular, replaceable components"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a set of seven architectural principles—contract-first, provider ports, eval gates, bulkheads, observability, cost SLOs, and security by design—enforced as ADRs."
2. **How does it work internally?** "Business code calls a `GenAiPort` interface rather than vendor SDKs, OpenAPI and JSON schemas lock contracts, and separate deployments with thread-pool bulkheads isolate the tier-2 copilot from tier-0 scheduling."
3. **How have you used it?** "We applied all seven principles to our Scheduler Copilot so prompt updates, model swaps, and provider slowdowns never compromise our core 99.99% scheduler availability."
4. **What problems did you encounter?** "In an early pilot, the copilot shared Tomcat thread pools with the scheduler API, so an LLM provider slowdown pushed scheduler P99 latency upward."
5. **What alternatives did you consider?** "We considered calling vendor SDKs directly in-process inside the scheduler service to ship faster during the pilot."
6. **Why did you choose your solution?** "Splitting the copilot into its own deployment with a Resilience4j bulkhead and a search-only degraded mode kept scheduler P99 steady at ~210 ms during later provider incidents."


---

## Q5. How do you design agentic workflows that safely use tools and enforce permissions end-to-end?

### 🎤 Spoken answer (~2 min)

Here is my non-negotiable rule for enterprise agents: an agent never holds more authority than the human it represents, and code—never the LLM—makes every authorization decision. Because our remediation agent pauses, resumes, re-runs, and re-parameterizes payment and GL-close scheduler jobs, we built five safety layers. First, a typed tool registry assigns JSON schemas and risk tiers: Tier 0 read-only for status and logs, Tier 1 reversible single-step writes, and Tier 2 destructive or payment-tagged bulk actions. Second, OAuth2 token exchange passes the invoking user's exact scopes downstream, eliminating confused-deputy super-user accounts. Third, a Spring AOP aspect intercepts every tool call against OPA or Cedar policies checking role, tenant, job tags, close-freeze windows, and a 20-job bulk cap. Fourth, Tier 2 actions require a dry-run preview—say pausing 14 jobs with downstream impact—approved in Teams and cryptographically bound to the exact plan hash. Fifth, every mutation carries an idempotency key and full audit trail, auto-remediating ~38 percent of failures with zero unauthorized actions.

### ⭐ STAR
| | |
|---|---|
| **S** | Ops wanted auto-remediation; security feared an LLM with write access to payment schedules |
| **T** | Enable autonomy for known-safe failure classes without expanding privilege |
| **A** | Tiered tool registry + OBO token exchange + OPA policy aspect + plan-hash-bound HITL + idempotency keys + audit |
| **R** | **~38%** of failures auto-remediated; **0** unauthorized actions; security sign-off in **2 review cycles** |

### 💻 Code: Spring AOP policy enforcement around LangChain4j tools

```java
@Retention(RUNTIME) @Target(METHOD)
public @interface AgentTool { RiskTier tier(); String action(); }

public enum RiskTier { READ, REVERSIBLE, DESTRUCTIVE }

@Component
@RequiredArgsConstructor
public class SchedulerTools {
    private final SchedulerClient scheduler;   // calls the existing scheduler REST API with the OBO token

    @Tool("Get current status and last 5 runs of a job")
    @AgentTool(tier = RiskTier.READ, action = "job:read")
    public JobStatus getJobStatus(@P("job id") String jobId) { return scheduler.status(jobId); }

    @Tool("Re-run a single failed step of a chained job. Idempotent.")
    @AgentTool(tier = RiskTier.REVERSIBLE, action = "job:rerun")
    public RunRef rerunStep(@P("job id") String jobId, @P("step name") String step) {
        return scheduler.rerun(jobId, step, IdempotencyKey.of(jobId, step, AgentRun.current().id()));
    }

    @Tool("Pause multiple jobs matching a tag. Requires human approval.")
    @AgentTool(tier = RiskTier.DESTRUCTIVE, action = "job:bulk-pause")
    public PlanPreview bulkPause(@P("tag") String tag) {
        return scheduler.previewBulkPause(tag);            // DRY RUN ONLY, never executes
    }
}

@Aspect
@Component
@RequiredArgsConstructor
public class ToolPolicyAspect {
    private final PolicyClient opa;           // OPA / Cedar sidecar
    private final AuditLog audit;
    private final MeterRegistry meters;

    @Around("@annotation(tool)")
    public Object enforce(ProceedingJoinPoint pjp, AgentTool tool) throws Throwable {
        var ctx = AgentRun.current();         // user, tenant, OBO scopes, step, approval
        var input = new PolicyInput(ctx.user(), ctx.tenantId(), tool.action(), tool.tier(),
                                    pjp.getArgs(), ctx.approvedPlanHash());
        Decision d = opa.evaluate("scheduler/agent/allow", input);

        audit.toolDecision(ctx, tool, pjp.getArgs(), d);
        if (!d.allowed()) {
            meters.counter("agent.policy.denied", "action", tool.action()).increment();
            // Return a structured refusal TO THE MODEL so it can re-plan, not an exception it can't see
            return ToolRefusal.of(d.reason());
        }
        return pjp.proceed();
    }
}
```

```rego
# policy/scheduler/agent.rego
package scheduler.agent
default allow := false

allow if { input.tier == "READ"; input.action in input.user.scopes }

allow if {
  input.tier == "REVERSIBLE"
  input.action in input.user.scopes
  not freeze_window
  not payment_tagged
}

allow if {                                   # destructive only with a matching human approval
  input.tier == "DESTRUCTIVE"
  input.action in input.user.scopes
  input.approvedPlanHash == crypto.sha256(json.marshal(input.args))
}

freeze_window if { time.clock(time.now_ns())[0] >= 22 }          # e.g. month-end close freeze
payment_tagged if { some a in input.args; contains(a, "PAYMENT") }
```

### ⚖️ Why not…?
| Alternative | Why not |
|---|---|
| Agent runs with a privileged service account | Confused deputy: any user can escalate through the agent |
| "Tell the model in the system prompt not to delete things" | Prompts are not a security boundary. Prompt injection from a log line can override them |
| HITL for everything | Approval fatigue means humans rubber-stamp. Tiering keeps HITL meaningful (~6% of actions) |
| Model-generated arbitrary HTTP calls | Unbounded surface. Typed tools wrap the **existing** scheduler APIs, which already enforce RBAC |

### 🎯 Likely follow-ups
- *"Indirect prompt injection via job logs?"* Logs are wrapped as untrusted data blocks and scanned by an injection classifier. Even if the model is fooled, the policy engine and OBO scopes still bound the damage.
- *"How do you test it?"* A red-team suite of 150 injection and escalation prompts in CI. The pass criterion is zero allowed destructive calls.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Agent["Agent"] --> Pol["Policy: tool allow-list per role"]
    Pol --> Tok["Scoped user token"]
    Tok --> Tool["Tool call"]
    Tool --> Aud["Audit + human approval for risky"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a zero-privilege-escalation agentic tool framework using on-behalf-of tokens, policy-as-code, and plan-hash-bound human approvals."
2. **How does it work internally?** "Tools are typed by risk tier (`READ`, `REVERSIBLE`, `DESTRUCTIVE`); a Spring AOP aspect intercepts every call, passes the user's OAuth2 OBO scopes and arguments to an OPA/Cedar policy engine, and blocks destructive actions unless a Teams approval matches the exact SHA-256 plan hash."
3. **How have you used it?** "Our Scheduler Copilot remediation agent uses this to auto-remediate ~38% of known job failures—such as idempotent step reruns—while locking down payment-tagged jobs and month-end freeze windows."
4. **What problems did you encounter?** "Security rightly feared an LLM with write access to payment schedules could be tricked via prompt injection in job logs or act as a confused deputy."
5. **What alternatives did you consider?** "We rejected running the agent under a privileged service account, relying on system-prompt instructions not to delete data, or requiring HITL approval for every read and retry."
6. **Why did you choose your solution?** "Enforcing OBO scopes and OPA policies in code—not prompts—while reserving HITL for the ~6% destructive actions gave us security sign-off in two review cycles with zero unauthorized actions."

---

## Q6. Explain your MLOps design for productionizing forecasting models, including CI/CD, monitoring, and rollbacks.

### 🎤 Spoken answer (~2 min)

A forecast only matters if it changes an operational decision before an SLA breaks. To tame month-end and quarter-end spikes, we built two models: a per-tenant job runtime and queue-depth forecaster to pre-scale OpenShift worker pods, and an SLA-breach classifier predicting chained-job misses an hour ahead. Both start with strict feature contracts—lag metrics, business-day-of-month calendar signals, upstream volumes—and schema-validated immutable S3 training snapshots tied to each model card. Our scheduler triggers CI/CD on every merge and weekly retrain using rolling-origin backtesting to prevent future data leakage. Challengers must beat the champion's weighted MAPE by at least 2 percent without regressing on month-end slices, where averages normally hide risk. Rollout moves from a one-week shadow run to a tenant canary before promotion, while monitoring tracks PSI input drift, prediction drift, and ground-truth accuracy. Rollback is a seconds-fast registry alias flip on `models:/sla-breach@champion`—cutting monthly SLA breaches from ~23 to 6 and idle compute by ~18 percent.

### ⭐ STAR
| | |
|---|---|
| **S** | ~23 SLA breaches/month at period-end; static over-provisioning wasted compute |
| **T** | Predict load and breaches early enough to act |
| **A** | LightGBM quantile forecasts + breach classifier; versioned data; rolling-origin backtests; champion/challenger gates incl. month-end slice; shadow → canary; PSI drift; alias rollback |
| **R** | Breaches **23 → 6/month**; breach precision **0.84** @ recall 0.78; idle compute **−18%** |

### 💻 Code: promotion gate (Python, MLflow-style registry)

```python
import mlflow, numpy as np, pandas as pd
from mlflow import MlflowClient

def wmape(y, yhat):                    # weighted MAPE: robust to near-zero runtimes
    return np.abs(y - yhat).sum() / np.abs(y).sum()

def rolling_origin_backtest(model_fn, df: pd.DataFrame, folds=6, horizon_days=7):
    scores, month_end = [], []
    cutoffs = sorted(df["date"].unique())[-folds * horizon_days::horizon_days]
    for c in cutoffs:
        train, test = df[df.date < c], df[(df.date >= c) & (df.date < c + pd.Timedelta(days=horizon_days))]
        m = model_fn(train)
        pred = m.predict(test.drop(columns=["runtime_s"]))
        scores.append(wmape(test.runtime_s.values, pred))
        me = test.is_month_end_window.values
        if me.any():
            month_end.append(wmape(test.runtime_s.values[me], pred[me]))
    return float(np.mean(scores)), float(np.mean(month_end)) if month_end else None

def promote_if_better(name: str, challenger_run: str, chal: tuple, champ: tuple):
    client = MlflowClient()
    overall_ok = chal[0] <= champ[0] * 0.98                 # ≥2% better overall
    month_end_ok = chal[1] is None or chal[1] <= champ[1]   # never regress on month-end
    mv = client.get_model_version_by_alias(name, "challenger")
    client.set_model_version_tag(name, mv.version, "gate_overall", str(overall_ok))
    client.set_model_version_tag(name, mv.version, "gate_month_end", str(month_end_ok))
    if overall_ok and month_end_ok:
        client.set_registered_model_alias(name, "shadow", mv.version)  # next: shadow week
        return True
    return False

# Rollback = one line, no redeploy:
# MlflowClient().set_registered_model_alias("sla-breach", "champion", previous_version)
```

Drift check (PSI) run as a scheduled job:
```python
def psi(expected, actual, bins=10):
    q = np.quantile(expected, np.linspace(0, 1, bins + 1)); q[0], q[-1] = -np.inf, np.inf
    e = np.histogram(expected, q)[0] / len(expected) + 1e-6
    a = np.histogram(actual,   q)[0] / len(actual)   + 1e-6
    return float(np.sum((a - e) * np.log(a / e)))    # > 0.2 → alert + trigger retrain
```

### ⚖️ Why not…?
| Option | Why not / when |
|---|---|
| LLM for forecasting | Wrong tool: tabular/time-series with strong seasonality. Gradient boosting is cheaper, explainable and more accurate here. We use the LLM only to **explain** a breach prediction in plain English for the ops channel |
| Prophet | Good baseline. Struggled with many exogenous upstream-volume features. LightGBM with lags won by ~11% wMAPE |
| Random train/test split | Leaks future → over-optimistic metrics |
| Redeploy-to-rollback | Minutes of exposure. Alias flip takes seconds |
| AWS SageMaker vs Vertex AI | SageMaker Model Registry + Pipelines on AWS; **Vertex AI Pipelines + Model Registry + Model Monitoring** on GCP. Same design, managed equivalents |

### 🎯 Likely follow-ups
- *"Feature store?"* Offline features in the lakehouse and online in Redis. On GCP, Vertex AI Feature Store. The key is the **same transformation code** for training and serving.
- *"How do you handle a new tenant with no history?"* Hierarchical fallback: tenant → job-type cluster → global model.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Data["Data pipeline"] --> Train["Train + backtest"]
    Train --> Reg["Registry"]
    Reg --> CD["CD: shadow, canary"]
    CD --> Mon["Monitor drift + accuracy"]
    Mon -->|"Regression"| RB["Rollback model version"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's an MLOps pipeline for tabular job-runtime and SLA-breach forecasting with rolling-origin backtests, slice gates, and instant alias rollback."
2. **How does it work internally?** "Immutable S3 feature snapshots feed LightGBM quantile and breach models evaluated via rolling-origin backtests; challengers must beat champion wMAPE by ≥2% without regressing on month-end slices before moving from shadow to canary via MLflow aliases."
3. **How have you used it?** "We deployed this on our centralized scheduler to pre-scale OpenShift worker pods ahead of period-end spikes and alert ops an hour before chained jobs breach SLAs."
4. **What problems did you encounter?** "Random train/test splits leaked future data, and overall average metrics hid accuracy regressions during month-end close windows where breaches actually happen."
5. **What alternatives did you consider?** "We tested Prophet (which lagged by ~11% wMAPE with exogenous features) and considered using an LLM, which is the wrong tool for seasonal tabular forecasting."
6. **Why did you choose your solution?** "LightGBM with rolling-origin backtests and a hard month-end slice gate cut monthly SLA breaches from ~23 to 6, reduced idle compute by 18%, and made rollback a one-line alias flip."

---

## Q7. How do you design CI/CD pipelines that include AI quality gates like evaluation, schema checks, and safety tests?

### 🎤 Spoken answer (~2 min)

In enterprise GenAI, a prompt edit is a code change and a model swap is a dependency upgrade—both earn the same release gates. We structure CI/CD as a five-rung ladder, cheapest first, so broken builds fail fast before burning eval tokens. Gate one runs classic engineering checks from my OpenHands work: compile, unit tests, static analysis, and secret or dependency scanning. Gate two snapshot-tests prompt templates and validates recorded LLM outputs and tool schemas for backward compatibility like OpenAPI. Gate three runs our 600-question golden set at pinned temperature, scoring retrieval and generation separately against absolute floors—faithfulness at least 0.90—and a 2-point max regression on payment-job slices. Gate four executes ~150 red-team injection, jailbreak, PII, and escalation tests with zero tolerance, plus a cross-tenant canary seeding tenant A to query as tenant B. Gate five enforces token, P95 latency, and cost budgets, progressing through shadow, 5 percent, 25 percent, and 100 percent canary rollouts with flag-driven auto-rollback—catching 11 regressions in Q1.

### ⭐ STAR
| | |
|---|---|
| **S** | Early prompt edits were "vibe-checked" in a playground; one edit dropped citation rate by 9 points in production |
| **T** | Make GenAI changes as safe as code changes |
| **A** | 5-gate pipeline (build → contract → offline eval → safety + tenant canary → budget), then progressive delivery with auto-rollback |
| **R** | **11 regressions** caught pre-prod in Q1; **0** safety-suite escapes; release cadence went from fortnightly to **daily** for prompt changes |

### 💻 Code: GitHub Actions pipeline + eval gate

```yaml
# .github/workflows/copilot-ci.yml
name: copilot-ci
on: [pull_request]
jobs:
  build-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: '21', cache: maven }
      - run: mvn -B verify -Pcoverage          # unit + JaCoCo threshold (80% line)
      - uses: gitleaks/gitleaks-action@v2       # secret scan
      - run: mvn -B org.owasp:dependency-check-maven:check -DfailBuildOnCVSS=7

  contract:
    needs: build-test
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - run: mvn -B test -Dgroups=prompt-snapshot,schema   # prompt render snapshots + JSON schema
      - run: npx @openapitools/openapi-diff openapi/main.yaml openapi/copilot-v1.yaml --fail-on-incompatible

  offline-eval:
    needs: contract
    runs-on: ubuntu-latest
    if: contains(github.event.pull_request.labels.*.name, 'ai-change') || github.event.pull_request.changed_files > 0
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-python@v5
        with: { python-version: '3.12' }
      - run: pip install -r evals/requirements.txt
      - run: python evals/run_eval.py --suite golden --baseline main --out report.json
        env: { BEDROCK_ROLE_ARN: ${{ secrets.EVAL_ROLE_ARN }} }
      - run: python evals/gate.py report.json evals/thresholds.yaml

  safety:
    needs: contract
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - run: python evals/run_eval.py --suite redteam --out redteam.json
      - run: python evals/run_eval.py --suite tenant-canary --out canary.json
      - run: python evals/gate.py redteam.json canary.json --zero-tolerance
```

```python
# evals/gate.py
import json, sys, yaml

def main(report_path, thresholds_path):
    r = json.load(open(report_path)); t = yaml.safe_load(open(thresholds_path))
    failures = []
    for metric, floor in t["floors"].items():                  # absolute floors
        if r["overall"][metric] < floor:
            failures.append(f"{metric}={r['overall'][metric]:.3f} < {floor}")
    for slice_name, vals in r["slices"].items():               # regression vs main per slice
        for metric, v in vals.items():
            base = r["baseline_slices"][slice_name][metric]
            if base - v > t["max_regression"]:
                failures.append(f"{slice_name}.{metric} regressed {base:.3f}->{v:.3f}")
    if r["overall"]["avg_input_tokens"] > t["budgets"]["avg_input_tokens"]:
        failures.append("token budget exceeded")
    if failures:
        print("❌ AI quality gate failed:\n  " + "\n  ".join(failures)); sys.exit(1)
    print("✅ AI quality gate passed")

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
```

```yaml
# evals/thresholds.yaml
floors:   { faithfulness: 0.90, answer_relevance: 0.85, recall_at_10: 0.85, schema_pass: 0.995 }
max_regression: 0.02
budgets:  { avg_input_tokens: 3500, p95_latency_ms: 2500 }
```

### ⚖️ Why not…?
| Option | Why not |
|---|---|
| Run full eval on every commit | ~$9 and 6 min per run. Gated by an `ai-change` label/path filter, while cheap contract tests always run |
| Only absolute thresholds | Hides slice regressions (payment jobs dropped while the average looked fine) |
| LLM-as-judge without calibration | Judge drift. We recalibrate the judge against 150 human labels each quarter |
| Manual approval as the only gate | Doesn't scale and isn't reproducible |

### 🎯 Likely follow-ups
- *"Non-determinism?"* Temperature 0 for eval, 3 runs on borderline items, and we gate on the mean with a confidence interval.
- *"Where do eval datasets live?"* Versioned in S3/GCS with a manifest hash in the report, so every gate result is reproducible.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    PR["PR"] --> Unit["Unit + schema checks"]
    Unit --> Eval["Eval suite vs golden set"]
    Eval --> Safe["Safety / red-team tests"]
    Safe --> Gate{"Thresholds met?"}
    Gate -->|"Yes"| Dep["Deploy canary"]
    Gate -->|"No"| Block["Block"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a five-rung CI/CD quality gate treating prompt edits and model swaps with the same release rigor as application code."
2. **How does it work internally?** "PRs pass unit/coverage/security scans first, then prompt-snapshot and OpenAPI schema checks, followed by a 600-question golden-set eval at temperature 0, 150 red-team and cross-tenant canary tests, and token/latency budget checks before canary rollout."
3. **How have you used it?** "We wired this into GitHub Actions for our Scheduler Copilot so every prompt or retriever change is measured per slice—including payment jobs—before reaching production."
4. **What problems did you encounter?** "Early prompt edits were vibe-checked in a playground, and one un-gated edit silently dropped our production citation rate by 9 points."
5. **What alternatives did you consider?** "We considered running the full ~$9 eval suite on every commit or relying solely on overall average thresholds and manual QA."
6. **Why did you choose your solution?** "Triggering full evals via an `ai-change` label while always running cheap contract tests caught 11 regressions pre-prod in Q1 and sped up prompt releases from fortnightly to daily."

---

## Q8. What trade-offs do you consider between RAG latency, cost, and answer quality in high-throughput systems?

### 🎤 Spoken answer (~2 min)

Latency, cost, and quality share one budget—you win by tuning where users feel it without sacrificing trust. Profiling our 2.4-second P95 showed ~60 ms in guardrails and 250 ms in retrieval and rerank; output tokens drove the rest. Streaming under 800 ms time-to-first-token plus capped JSON schemas cut output tokens ~40 percent. For cost, routing ~70 percent of routine error queries to a small fast model—escalating multi-hop, low-confidence, and remediation tasks—saved ~55 percent. Provider prompt caching, trimming context from 20 to 6 reranked chunks, and a tenant-scoped 0.95 semantic cache delivered a ~31 percent hit rate at 10 ms on repeating month-end failures. To prevent confident wrong cache hits, entries include prompt and index versions and never serve remediation plans, while reranking, citation validation, and frontier routing for payment jobs stay non-negotiable—cutting query cost from 2.1 cents to 0.6 cents, keeping P95 under 2.5 seconds, and raising faithfulness from 0.90 to 0.93.

### 📊 Lever table
| Lever | Latency | Cost | Quality | Our setting |
|---|---|---|---|---|
| Streaming | TTFT ↓↓ | — | — | On; TTFT 0.7 s |
| Small-model routing | ↓ | ↓↓↓ (−55%) | ≈ on easy queries | 70% small / 30% frontier |
| Semantic cache | ↓↓↓ on hit | ↓ (−31%) | risk of stale/wrong hit | cos ≥ 0.95, tenant + version keyed |
| Prompt caching | ↓ (prefill) | ↓ (−20–25% input) | — | Static prefix ~1.8k tokens |
| Top-k 20 → 6 | ↓ | ↓ | ↑ | 6 after rerank |
| Reranker | +120 ms | + small | ↑↑ | Keep |
| HNSW `ef_search` | ↑ with higher | — | ↑ recall | 128 (recall 0.97 vs exact) |
| Embedding dims 1536 → 1024 | ↓ | ↓ storage | −0.5% recall | 1024 |
| Async/batch for non-interactive | n/a | ↓ (batch pricing) | — | Nightly failure digests via batch API |

### ⭐ STAR
| | |
|---|---|
| **S** | Pilot on frontier model only: $0.021/query, projected spend over budget once all tenants onboarded |
| **T** | Cut cost ≥ 60% without quality regression or P95 > 2.5 s |
| **A** | Router + caches + prompt caching + context trimming, each A/B-measured against the golden set |
| **R** | **$0.021 → $0.006/query (−71%)**, faithfulness **0.90 → 0.93**, P95 **2.4 s** |

### 💻 Code: cost-aware router

```java
@Component
@RequiredArgsConstructor
public class ModelRouter {
    private final Map<String, ChatModel> models;   // "small", "frontier"

    public ChatModel route(RouteSignals s) {
        boolean escalate =
                s.retrievalTop1() < 0.70                // weak evidence → stronger reasoning
             || s.intent() == Intent.REMEDIATION_PLAN   // agentic planning
             || s.multiHop()                            // graph or multi-doc
             || s.jobTags().contains("PAYMENT")         // business-critical: never cheap out
             || s.userRetried();                        // user hit "regenerate"
        String tier = escalate ? "frontier" : "small";
        Metrics.counter("llm.route", "tier", tier, "intent", s.intent().name()).increment();
        return models.get(tier);
    }
}

/** Semantic cache key includes everything that would change the answer. */
record CacheKey(String tenantId, String promptVersion, String indexVersion, String modelTier) {
    String prefix() { return "sc:%s:%s:%s:%s".formatted(tenantId, promptVersion, indexVersion, modelTier); }
}
```

### ⚖️ Why not…?
| Option | Why not |
|---|---|
| Frontier model for everything | 3–4× cost, no measurable gain on 70% of traffic |
| Smallest model for everything | Faithfulness dropped to 0.81 on multi-hop questions |
| Fine-tune a small model | Considered. Routing + RAG got us there without a training pipeline. We'll revisit when volume justifies it |
| Long-context "stuff everything" instead of RAG | 10–30× tokens per query, slower, weaker on citations, and harder tenant isolation |

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Lat["Latency"] --- Cost["Cost"]
    Cost --- Qual["Quality"]
    Qual --- Lat
    Levers["Levers: top-k, reranker, model size, caching, streaming"] -.-> Qual
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a multi-lever optimization architecture—model routing, semantic/prompt caching, streaming, and context trimming—balancing RAG cost, latency, and quality."
2. **How does it work internally?** "A deterministic `ModelRouter` sends ~70% of routine queries to a small model and escalates low-confidence, multi-hop, or payment-tagged jobs to a frontier model, while a tenant-and-version-keyed semantic cache (cos ≥ 0.95) and top-6 reranked context trim tokens."
3. **How have you used it?** "In our Scheduler Copilot, this brought query cost down from $0.021 to $0.006 (-71%) while holding P95 at 2.4 seconds and raising faithfulness to 0.93."
4. **What problems did you encounter?** "Our pilot on a frontier-only model blew the projected budget once all 40 tenants onboarded, while aggressive caching risked serving stale answers across prompt versions."
5. **What alternatives did you consider?** "We evaluated running a frontier model for everything, using the smallest model everywhere (which dropped faithfulness to 0.81), or stuffing long contexts without RAG."
6. **Why did you choose your solution?** "Rule-based routing plus version-keyed semantic caching and keeping the cross-encoder reranker gave us frontier quality where it matters at less than a third of the cost."

---

## Q9. Explain how you use multi-agent systems for complex tasks without letting agents conflict or loop indefinitely.

### 🎤 Spoken answer (~2 min)

I never let enterprise agents chat freely in a room—free-form conversation between models is how you engineer infinite loops and race conditions. Our remediation flow separates four roles: Triage classifies failures via RAG, Planner proposes fixes, Executor holds the only mutating tools behind the policy engine, and Verifier checks job success criteria, keeping Triage and Verifier strictly read-only. To eliminate conflicts, a deterministic supervisor graph passes one typed shared state where each field has a single writer—`diagnosis`, `plan`, `actions`, `verdict`—backed by our scheduler's pessimistic database lock so concurrent runs serialize safely. To stop loops, we enforce four guardrails: a 12-step recursion and 20k token cap, loop detection hashing `(plan, diagnosis)` pairs to halt repeated failed plans, at most two re-plans per failure class, and explicit terminal states—resolved, budget-exhausted, or human escalation with full trace—checkpointed after every node. In production, runs average 4 steps median and 9 at P99, with zero unbounded loops and ~2 percent budget exhaustions feeding our golden set.

### ⭐ STAR
| | |
|---|---|
| **S** | Prototype used a free-form group chat between agents; it looped ("let me re-check…") and once ran 60+ turns |
| **T** | Bounded, auditable multi-agent remediation |
| **A** | Supervisor graph, single-writer typed state, tool scoping per role, step/token budgets, plan-hash loop detection, checkpointing, HITL interrupt before destructive execution |
| **R** | Median **4** steps, P99 **9**; **0** unbounded loops; avg tokens/run **60k → 11k** |

### 💻 Code: LangGraph supervisor with budgets and loop detection (Python)

```python
from typing import TypedDict, Literal, Optional
import hashlib, json
from langgraph.graph import StateGraph, END
from langgraph.checkpoint.postgres import PostgresSaver

class RemediationState(TypedDict, total=False):
    job_id: str
    tenant_id: str
    diagnosis: Optional[dict]   # writer: triage
    plan: Optional[dict]        # writer: planner
    actions: list               # writer: executor
    verdict: Optional[str]      # writer: verifier ("ok" | "failed")
    tried_plans: list           # writer: planner
    tokens_used: int
    outcome: Optional[Literal["resolved", "escalated", "budget_exhausted"]]

TOKEN_BUDGET, MAX_REPLANS = 20_000, 2

def plan_hash(plan: dict) -> str:
    return hashlib.sha256(json.dumps(plan, sort_keys=True).encode()).hexdigest()

def triage(s):   d, t = triage_agent.run(s["job_id"], s["tenant_id"]); return {"diagnosis": d, "tokens_used": s.get("tokens_used", 0) + t}
def planner(s):
    p, t = planner_agent.run(s["diagnosis"], s.get("tried_plans", []))
    return {"plan": p, "tried_plans": s.get("tried_plans", []) + [plan_hash(p)],
            "tokens_used": s["tokens_used"] + t}
def executor(s): return {"actions": s.get("actions", []) + execute_with_policy(s["plan"])}   # only writer of tools
def verifier(s): return {"verdict": verifier_agent.check(s["job_id"])}
def escalate(s): notify_oncall(s); return {"outcome": "escalated"}

def after_planner(s) -> str:
    if s["tokens_used"] > TOKEN_BUDGET:                 return "budget"
    if s["plan"].get("requires_human"):                 return "escalate"
    if len(s["tried_plans"]) != len(set(s["tried_plans"])): return "escalate"   # loop: same plan again
    return "execute"

def after_verifier(s) -> str:
    if s["verdict"] == "ok":                            return "resolved"
    if len(s["tried_plans"]) > MAX_REPLANS:             return "escalate"
    return "replan"

g = StateGraph(RemediationState)
for name, fn in [("triage", triage), ("planner", planner), ("executor", executor),
                 ("verifier", verifier), ("escalate", escalate)]:
    g.add_node(name, fn)
g.add_node("resolved", lambda s: {"outcome": "resolved"})
g.add_node("budget",   lambda s: {"outcome": "budget_exhausted"})

g.set_entry_point("triage")
g.add_edge("triage", "planner")
g.add_conditional_edges("planner", after_planner,
                        {"execute": "executor", "escalate": "escalate", "budget": "budget"})
g.add_edge("executor", "verifier")
g.add_conditional_edges("verifier", after_verifier,
                        {"resolved": "resolved", "replan": "planner", "escalate": "escalate"})
for terminal in ("resolved", "escalate", "budget"):
    g.add_edge(terminal, END)

with PostgresSaver.from_conn_string(DB_URL) as saver:
    app = g.compile(checkpointer=saver, interrupt_before=["executor"])   # HITL hook for destructive plans
    app.invoke({"job_id": "INV-RECON-0419", "tenant_id": "acme"},
               config={"configurable": {"thread_id": "run-7781"}, "recursion_limit": 12})
```

### ⚖️ Why not…?
| Pattern | Why not (for this use case) |
|---|---|
| Free-form group chat (agents talk until consensus) | Non-deterministic, loops, hard to audit, token-hungry |
| Single "god agent" with all tools | Too much privilege. Harder to evaluate each skill separately |
| Fully hierarchical swarms | Over-engineered for 4 roles. Supervisor graph is easier to test |
| No checkpointing | A crash after `executor` re-runs mutating actions. Checkpoint + idempotency keys prevent this |

### 🎯 Likely follow-ups
- *"When is multi-agent worth it vs one agent?"* When roles need **different tools, permissions or models**, or when you want to evaluate each role independently. Otherwise one agent with good tools is simpler.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Sup["Supervisor agent"] --> W1["Worker A"]
    Sup --> W2["Worker B"]
    Sup --> Lim["Step + token budgets, loop detection"]
    W1 --> Sup
    W2 --> Sup
    Lim --> Stop["Terminate / escalate"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a supervisor-orchestrated multi-agent graph with single-writer typed state, role-scoped tools, and hard loop/budget bounds."
2. **How does it work internally?** "A LangGraph state machine routes Triage → Planner → Executor → Verifier over a PostgreSQL checkpointer, hashing `(plan)` into `tried_plans` to catch loops, capping runs at 12 steps / 20k tokens / 2 replans, and interrupting before destructive execution for HITL."
3. **How have you used it?** "We built our automated job-failure remediation flow this way so Triage and Verifier stay strictly read-only while only the policy-checked Executor can mutate scheduler state."
4. **What problems did you encounter?** "An early free-form group-chat prototype between agents got stuck re-checking itself for 60+ turns and burned ~60k tokens on a single failure."
5. **What alternatives did you consider?** "We tested free-form conversational swarms and a single god-agent with all tools, which made per-role evaluation and least-privilege permissions impossible."
6. **Why did you choose your solution?** "A deterministic supervisor graph with plan-hash loop detection dropped median runs to 4 steps, cut token usage from 60k to 11k, and eliminated unbounded loops completely."

---

## Q10. How do you integrate GenAI systems with enterprise services using secure, resilient APIs and events?

### 🎤 Spoken answer (~2 min)

GenAI is not a magical snowflake—it is just another enterprise microservice that happens to be slow and probabilistic. I integrate Scheduler Copilot through a thin, contract-first layer chosen by latency. Interactive triage under 3 seconds uses synchronous REST with SSE streaming; longer remediations or nightly digests return HTTP 202 with a task ID and run as jobs on our own centralized scheduler, inheriting retries, chaining, pause/resume, and audit. On Kafka, we consume `job.failed` events to pre-compute triage summaries and emit `remediation.proposed` and `remediation.executed` via schema-registry contracts and the transactional outbox pattern—identical to our train ticketing platform's Saga seat-hold release. Security relies on OAuth2 client credentials with mTLS inside the mesh, token exchange for user-scoped actions, Secrets Manager rotation, and private egress via AWS PrivateLink or GCP Private Service Connect. For resilience, we pair timeouts, jittered idempotent retries, circuit breakers, bulkheads, idempotent processed-message consumers, and dual-channel fallback switching unhealthy HTTP paths onto Kafka.

### ⭐ STAR
| | |
|---|---|
| **S** | Copilot needed to trigger actions on scheduler + ITSM (ticketing) + notification services, all with different SLAs |
| **T** | No lost or duplicated actions, no cascading failures, real-user identity end-to-end |
| **A** | Sync REST + SSE for interactive; 202 + scheduler job for long tasks; outbox → Kafka; idempotent consumers; token exchange; dual-channel failover |
| **R** | **0** duplicate remediation executions in 6 months; ITSM outage absorbed via Kafka path with **0** lost tickets; pre-computed triage ready in **< 20 s** after `job.failed` |

### 💻 Code: transactional outbox + idempotent consumer + dual channel

```java
@Service
@RequiredArgsConstructor
class RemediationService {
    private final RemediationRepo repo;
    private final OutboxRepo outbox;

    @Transactional                                 // DB change + event in ONE transaction
    public void recordProposal(RemediationProposal p) {
        repo.save(p);
        outbox.save(OutboxEvent.of("remediation.proposed", p.tenantId(), p.id(), Json.write(p)));
    }
}

// Debezium / a poller relays outbox rows → Kafka topic "remediation.proposed"

@Component
@RequiredArgsConstructor
class JobFailedConsumer {
    private final ProcessedMessageRepo processed;
    private final TriageService triage;

    @KafkaListener(topics = "job.failed", groupId = "copilot-pretriage")
    @Transactional
    public void on(ConsumerRecord<String, JobFailedEvent> rec) {
        String key = rec.value().eventId();
        if (!processed.markIfAbsent(key)) return;  // INSERT ... ON CONFLICT DO NOTHING → idempotent
        try (var t = TenantContext.bind(rec.value().tenantId())) {
            triage.precompute(rec.value());
        }
    }
}

/** Dual channel: prefer HTTP; on open circuit, fall back to async Kafka command. */
@Component
@RequiredArgsConstructor
class ItsmGateway {
    private final ItsmHttpClient http;
    private final KafkaTemplate<String, TicketCommand> kafka;

    @CircuitBreaker(name = "itsm", fallbackMethod = "viaKafka")
    @TimeLimiter(name = "itsm")
    public CompletableFuture<TicketRef> createTicket(TicketCommand cmd) {
        return http.create(cmd);                     // idempotency key in header
    }

    CompletableFuture<TicketRef> viaKafka(TicketCommand cmd, Throwable t) {
        kafka.send("itsm.commands", cmd.idempotencyKey(), cmd);
        return CompletableFuture.completedFuture(TicketRef.pending(cmd.idempotencyKey()));
    }
}
```

### ⚖️ Why not…?
| Option | Why not |
|---|---|
| Sync REST for remediation runs | 30 s–5 min runs → timeouts, held threads, client retries cause duplicates |
| Publish to Kafka directly after DB commit | Dual-write problem: crash between them loses or ghosts events. Outbox fixes it |
| Exactly-once everywhere | Costly and cross-system impossible. **At-least-once + idempotent consumers** is the pragmatic standard |
| Public LLM endpoints with API keys | Data exfil path + key-leak risk. Private endpoints + IAM roles |
| Step Functions / Workflows for long tasks | Valid on AWS/GCP. We reused the scheduler because it already had tenant-aware audit, RBAC and ops tooling |

#### Visual Architecture / Flow

```mermaid
flowchart LR
    AI["GenAI service"] --> GW["API gateway: authN, rate limit"]
    AI --> Ev["Events via Kafka (idempotent)"]
    AI --> Res["Resilience: timeouts, breakers"]
    GW --> Ent["Enterprise services"]
    Ev --> Ent
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a resilient enterprise integration layer combining sync REST/SSE, async scheduler jobs, transactional outbox, and dual-channel HTTP-to-Kafka fallback."
2. **How does it work internally?** "Interactive triage uses sync REST with SSE; long tasks return 202 and run as scheduler jobs; DB state and `remediation.proposed` events commit atomically via Outbox + Debezium; and `ItsmGateway` switches to Kafka automatically when its Resilience4j circuit breaker opens."
3. **How have you used it?** "We used this exact pattern to integrate our Scheduler Copilot with the core scheduler, ITSM ticketing, and notification services across different SLAs."
4. **What problems did you encounter?** "Synchronous REST calls for 30-second-plus remediations caused client timeouts and duplicate retries, while an ITSM outage threatened to drop incident tickets."
5. **What alternatives did you consider?** "We considered publishing directly to Kafka after DB commit (vulnerable to dual-write crashes) or failing fast without an async fallback channel."
6. **Why did you choose your solution?** "Transactional outbox, idempotent `processed_messages` consumers, and dual-channel HTTP-to-Kafka failover delivered zero duplicate executions and zero lost tickets across six months."

---

## Q11. How do you ensure multi-tenant isolation for AI retrieval and generated outputs in enterprise environments?

### 🎤 Spoken answer (~2 min)

Tenant isolation cannot rely on prompt wording or developer memory—it has to be enforced structurally so a single bug never leaks customer data. We enforce `tenant_id` across five defense-in-depth layers with no default tenant. First, the gateway validates JWTs and a Spring AOP `@TenantScoped` aspect binds the tenant context or fails immediately. Second, our retriever wrapper forcefully injects a `tenant_id` metadata pre-filter callers cannot override—sharing pooled indexes for standard tiers, dedicated indexes for regulated tenants, an isolated account and KMS key for our bank-grade tenant, plus Postgres row-level security. Third, the prompt builder re-verifies every retrieved chunk's `tenant_id`. Fourth, semantic caches use tenant prefixes, DynamoDB memory keys use `tenant#session`, and outputs scan for PII and foreign tenant identifiers. Fifth, telemetry tags `tenant_id` while hashing and encrypting prompt bodies. We prove this continuously via a cross-tenant canary planting a secret in tenant A and firing 50 adversarial prompt-injection queries as tenant B—zero leaks across every release.

### ⭐ STAR
| | |
|---|---|
| **S** | Onboarding a regulated banking tenant onto the shared copilot; their security review asked "prove another tenant can never see our job logs" |
| **T** | Provable, testable isolation without separate deployments for all 40 tenants |
| **A** | Pooled / bridge / silo tiers; framework-injected retriever filter; RLS; tenant-prefixed caches; encrypted telemetry; canary suite in CI with injection prompts |
| **R** | Passed the bank's security review first time; **0** canary hits across every release; isolation cost **+8%** infra vs a fully pooled setup (vs ~+300% for silo-per-tenant) |

### 💻 Code: AOP tenant context + leak-proof retriever + RLS

```java
@Retention(RUNTIME) @Target({METHOD, TYPE})
public @interface TenantScoped {}

public final class TenantContext {
    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>(); // ScopedValue on Java 25
    public static String require() {
        String t = CURRENT.get();
        if (t == null) throw new MissingTenantException();
        return t;
    }
    static AutoCloseable bind(String t) { CURRENT.set(t); return CURRENT::remove; }
}

@Aspect @Component
class TenantScopeAspect {
    @Around("@within(TenantScoped) || @annotation(TenantScoped)")
    public Object bind(ProceedingJoinPoint pjp) throws Throwable {
        var auth = (JwtAuthenticationToken) SecurityContextHolder.getContext().getAuthentication();
        String tenant = auth.getToken().getClaimAsString("tenant_id");
        if (tenant == null || tenant.isBlank()) throw new AccessDeniedException("no tenant claim");
        try (var ignored = TenantContext.bind(tenant)) {
            MDC.put("tenant_id", tenant);
            Span.current().setAttribute("tenant.id", tenant);
            return pjp.proceed();
        } finally { MDC.remove("tenant_id"); }
    }
}

/** Callers cannot supply or remove the tenant filter. */
@Component
@RequiredArgsConstructor
class TenantSafeRetriever implements ContentRetriever {
    private final EmbeddingStore<TextSegment> store;
    private final EmbeddingModel embedder;

    @Override
    public List<Content> retrieve(Query q) {
        String tenant = TenantContext.require();
        var res = store.search(EmbeddingSearchRequest.builder()
                .queryEmbedding(embedder.embed(q.text()).content())
                .filter(metadataKey("tenant_id").isEqualTo(tenant))   // pre-filter, always
                .maxResults(20).minScore(0.55).build());
        return res.matches().stream()
                .peek(m -> {                                          // belt and braces
                    String chunkTenant = m.embedded().metadata().getString("tenant_id");
                    if (!tenant.equals(chunkTenant)) throw new TenantLeakException(m.embeddingId());
                })
                .map(m -> Content.from(m.embedded()))
                .toList();
    }
}
```

```sql
-- Postgres RLS on job runs / pgvector chunks
ALTER TABLE rag_chunks ENABLE ROW LEVEL SECURITY;
ALTER TABLE rag_chunks FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON rag_chunks
  USING (tenant_id = current_setting('app.tenant_id', true));
-- Connection interceptor runs per transaction:  SET LOCAL app.tenant_id = :tenant
```

### ⚖️ Isolation tiers
| Tier | Leak risk | Cost | Ops overhead | When |
|---|---|---|---|---|
| Pooled + metadata filter | Low (with framework enforcement + canaries) | $ | Low | Standard tenants |
| Index/namespace per tenant | Very low | $$ | Medium (thousands of indexes don't scale) | Regulated tenants |
| Account/project + CMK per tenant | Minimal | $$$$ | High | Bank-grade / contractual |

### 🎯 Likely follow-ups
- *"Post-filtering vs pre-filtering?"* Always **pre-filter** (filtered ANN). Post-filtering can return 0 results after top-k and tempts devs to raise k across tenants.
- *"What about the LLM provider?"* No-training and zero-retention terms, private endpoints, and per-tenant data never batched together in one prompt.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Doc["Chunk + tenant_id + ACL"] --> VDB[("Vector store namespaces")]
    Q["Query + user claims"] --> Filter["Mandatory tenant + ACL filter"]
    Filter --> VDB
    VDB --> Out["Output filter + audit"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a five-layer, structural multi-tenant isolation architecture enforced in code and database policies rather than prompts."
2. **How does it work internally?** "A `@TenantScoped` AOP aspect binds the JWT `tenant_id` claim into `TenantContext`, the retriever forcefully injects a `tenant_id` pre-filter, PostgreSQL enforces Row-Level Security, caches are tenant-prefixed, and a CI canary seeds tenant A to query as tenant B."
3. **How have you used it?** "We implemented this across our 40-tenant Scheduler Copilot to onboard a regulated banking tenant using a dedicated account/CMK tier alongside pooled and per-index tiers."
4. **What problems did you encounter?** "Post-filtering after top-k vector search risked returning empty results for smaller tenants and tempted developers to over-fetch across tenant boundaries."
5. **What alternatives did you consider?** "We evaluated post-filtering in application code or deploying a completely separate siloed stack for all 40 tenants at +300% infrastructure cost."
6. **Why did you choose your solution?** "Framework-enforced pre-filtering, Postgres RLS, and tiered isolation passed the bank's security review on the first pass at only +8% infra overhead and zero canary leaks."

---

## Q12. How would you architect GenAI workloads on GCP while keeping portability and provider abstraction?

### 🎤 Spoken answer (~2 min)

My cloud rule is simple: stay cloud-native in operations and cloud-agnostic in domain code, separated cleanly by a port-and-adapter seam. While our copilot runs on AWS today—Bedrock, OpenSearch, MSK, and ROSA—we can target GCP cleanly: GKE or OpenShift on GCP with Workload Identity; Vertex AI hosting Gemini primary, Claude secondary, and text embeddings; AlloyDB with pgvector and row-level security or Vertex AI Vector Search; Pub/Sub or Confluent; GCS with CMEK, Secret Manager, and Cloud KMS; VPC Service Controls with Private Service Connect; Model Armor; and OpenTelemetry into Cloud Trace, Monitoring, and Logging. Portability lives behind three seams: a GenAI port via LangChain4j `ChatModel` for Vertex, Bedrock, and self-hosted vLLM with circuit-breaker fallback; a retriever interface decoupling OpenSearch from AlloyDB; and per-cloud Terraform modules. Two honest caveats remain: embeddings aren't portable—requiring `embedding_model_id` metadata for background re-indexing—and prompts require model-family-specific tuning and evals.

### 📊 Placement map (AWS today → GCP target)
| Concern | AWS | GCP |
|---|---|---|
| LLM | Bedrock (Claude, Llama) | Vertex AI (Gemini, Claude on Vertex, open models) |
| Embeddings | Titan / Cohere on Bedrock | Vertex text-embedding |
| Vector | OpenSearch Serverless / Aurora pgvector | Vertex AI Vector Search / AlloyDB pgvector |
| Events | MSK | Pub/Sub / Confluent Cloud |
| Compute | ROSA / EKS + IRSA | GKE / OpenShift + Workload Identity |
| Agent state | DynamoDB | Firestore |
| Cache | ElastiCache | Memorystore |
| Keys / secrets | KMS / Secrets Manager | Cloud KMS (CMEK) / Secret Manager |
| Perimeter | VPC endpoints, PrivateLink | VPC-SC, Private Service Connect |
| Guardrails | Bedrock Guardrails | Model Armor |
| Pipelines | SageMaker Pipelines | Vertex AI Pipelines |

### 💻 Code: config-driven adapters + cross-provider fallback (Spring Boot)

```java
@Configuration
class ModelAdapters {

    @Bean("primary")
    @ConditionalOnProperty(name = "genai.primary", havingValue = "vertex")
    ChatModel vertexGemini(@Value("${gcp.project}") String project) {
        return VertexAiGeminiChatModel.builder()
                .project(project).location("asia-south1")      // data residency
                .modelName("${genai.vertex.model}")            // e.g. a Gemini Flash-class model
                .temperature(0.1f).build();
    }

    @Bean("primary")
    @ConditionalOnProperty(name = "genai.primary", havingValue = "bedrock")
    ChatModel bedrockClaude(@Value("${genai.bedrock.model}") String modelId) {
        return BedrockChatModel.builder()
                .region(Region.AP_SOUTH_1)
                .modelId(modelId)                              // e.g. a Claude Haiku/Sonnet-class model id
                .build();
    }

    @Bean("secondary")
    ChatModel selfHosted(@Value("${genai.vllm.url}") String url) {
        return OpenAiChatModel.builder()                       // vLLM exposes an OpenAI-compatible API
                .baseUrl(url).apiKey("unused").modelName("llama-3.1-70b-instruct").build();
    }
}

@Component
class FallbackChatModel implements ChatModel {
    private final List<ChatModel> chain;
    private final CircuitBreakerRegistry cbs;

    FallbackChatModel(@Qualifier("primary") ChatModel p, @Qualifier("secondary") ChatModel s,
                      CircuitBreakerRegistry cbs) {
        this.chain = List.of(p, s); this.cbs = cbs;
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        RuntimeException last = null;
        for (int i = 0; i < chain.size(); i++) {
            var cb = cbs.circuitBreaker("model-" + i);
            ChatModel m = chain.get(i);
            try { return cb.executeSupplier(() -> m.chat(request)); }
            catch (CallNotPermittedException | TransientLlmException e) { last = e; }
        }
        throw new AllProvidersUnavailableException(last);
    }
}
```

```yaml
# application-gcp.yaml
genai:
  primary: vertex
  vertex: { model: gemini-flash-latest }
  prompts: { family: gemini }          # prompt registry keyed by model family
retrieval: { backend: alloydb-pgvector }
events:    { backend: pubsub }
```

### ⚖️ Why not…?
| Option | Why not |
|---|---|
| Call vendor SDKs directly from business code | Lock-in. Every model change touches dozens of classes |
| Lowest-common-denominator abstraction only | Loses provider strengths (context caching, grounding). Adapters may expose **optional capabilities** via feature flags |
| Multi-cloud active-active for everything | Cost and complexity. We do **active-passive at the model layer only** (fallback chain), not the whole stack |
| One prompt for all models | Quality drops 3–8 points on another family in our evals. Prompts are keyed per family |

### 🎯 Likely follow-ups
- *"Data residency?"* Pin regions (e.g., `asia-south1`/Mumbai), use org policy constraints for resource locations, and use the provider's regional endpoints with no cross-region inference for regulated tenants.
- *"Would you use Vertex AI Agent Builder / ADK?"* For quick, Google-native agents, yes. For our core, regulated remediation agent, we keep orchestration in our own code (LangGraph / Java state machine) for portability and testability, and could still deploy it on Vertex AI Agent Engine.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["App"] --> Abs["Provider abstraction layer"]
    Abs --> GCP["Vertex AI / Gemini"]
    Abs --> Other["Other providers"]
    GCP --> Data["BigQuery, GCS, Pub/Sub"]
    Abs --> Port["Portable prompts, evals, vector store interface"]
```

#### 🎯 Senior Interviewer 6-Probe Check (Conversational Follow-Up)
1. **What is it?** "It's a cloud-native-in-ops, cloud-agnostic-in-domain GenAI architecture built around ports, adapters, and cross-provider fallback."
2. **How does it work internally?** "Spring Boot domain logic talks to LangChain4j `ChatModel` and `ContentRetriever` interfaces; config flags swap between AWS Bedrock/OpenSearch and GCP Vertex AI Gemini/AlloyDB pgvector, while `FallbackChatModel` wraps primary and secondary providers in per-model circuit breakers."
3. **How have you used it?** "We designed our Scheduler Copilot this way so our AWS Bedrock/OpenSearch stack maps cleanly to Vertex AI, AlloyDB, Pub/Sub, and Cloud Trace on GCP without rewriting core business logic."
4. **What problems did you encounter?** "Prompts don't transfer identically across model families (dropping 3–8 eval points), and embeddings aren't portable across different vector models."
5. **What alternatives did you consider?** "We rejected calling native Vertex or Bedrock SDKs directly in business services, as well as running full active-active multi-cloud across the entire stack."
6. **Why did you choose your solution?** "Isolating vendor SDKs behind ports, keying prompts by model family, and stamping `embedding_model_id` for blue-green re-indexing gives us active-passive model resilience and clean GCP portability."
