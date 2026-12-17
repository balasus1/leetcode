# 07: API Strategy, Integration Patterns & Security (OAuth2, OIDC, JWT, SSO, IAM) (Basic → Advanced)

> JD §4: *"RESTful APIs, event-driven integrations, streaming; API management and governance; enterprise integration patterns; third-party and SaaS integration."*
> JD §5: *"Enterprise security standards and compliance; secure authN/authZ frameworks; IAM, OAuth2, OIDC, JWT, SSO."*

| Section | Questions |
|---|---|
| API: basic / medium / advanced | API-B1–B8, API-M1–M8, API-A1–A3 |
| Integration patterns | INT-M1–M5 |
| Security: basic | SEC-B1–B8 |
| Security: medium | SEC-M1–M12 |
| Security: advanced | SEC-A1–A6 |
| Authentication libraries cheat sheet | §LIB |

---

## API: Basic

### API-B1. What makes an API RESTful?
🎤 "Think of a RESTful API like a well-run library catalog: every item has a clear address, and standard actions carry universal meaning. Concretely, REST relies on **resources identified by URIs**—nouns, not verbs, so `POST /bookings` rather than `/createBooking`—paired with standard HTTP methods, stateless requests, JSON representations with content negotiation, proper status codes, and HTTP cacheability. While HATEOAS is the purist ideal, most enterprise APIs deliberately stop at **level 2 of the Richardson maturity model**, trading hypermedia overhead for simpler, faster client integration."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    R["RESTful API"] --> Res["Resources as nouns + URIs"]
    R --> Verb["HTTP verbs + status codes"]
    R --> SL["Stateless requests"]
    R --> HM["Hypermedia / cacheability"]
    R --> Ct["Content negotiation + uniform interface"]
```

### API-B2. Which HTTP methods are idempotent and safe?
🎤 "Think of **safe** as window-shopping and **idempotent** as pressing an elevator button: press it repeatedly and the same elevator still arrives once. In HTTP, GET, HEAD, and OPTIONS are safe because they cause no side effects. GET, PUT, DELETE, HEAD, and OPTIONS are all idempotent. Because **POST and PATCH are not idempotent** by default, critical endpoints like payments and job triggers require an `Idempotency-Key` header so client retries never create duplicate work."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    GET["GET, HEAD, OPTIONS: safe + idempotent"] --> Retry1["Retry freely"]
    PUT["PUT, DELETE: idempotent"] --> Retry2["Retry safe"]
    POST["POST, PATCH: not idempotent"] --> Key["Add Idempotency-Key"]
```

### API-B3. Status codes you use deliberately?
🎤 "Status codes are your API’s dashboard warning lights—returning 200 or 500 for everything blinds clients and gateways alike. On success, use **200 OK**, **201 Created** with Location, **202 Accepted** returning an async status URL, and **204 No Content**. For client errors, distinguish **400** validation from **422** semantic errors, **401** unauthenticated from **403** forbidden, **404** missing, **409 Conflict** for taken seats or invalid state transitions, **412 Precondition Failed** on ETag mismatch, and **429** with `Retry-After`. Upstream faults return 502, 503, or 504, and all errors follow **RFC 9457** problem details."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    S2["200/201/204 success"] --> Ok["Be specific"]
    S4["400 validation, 401 authn, 403 authz, 404, 409 conflict, 422, 429"] --> Cl["Client fixable"]
    S5["500, 502, 503 + Retry-After"] --> Sv["Server / dependency"]
```

### API-B4. API versioning strategies?
🎤 "Versioning an API is like changing wall outlets in a hotel: you can’t swap them overnight without breaking every guest's adapter. You can version via **URI** like `/v1/`, an `Accept: application/vnd.x.v2+json` header, or a query parameter. I prefer **URI major versions** for clarity across gateways and docs, keeping additive non-breaking changes inside the active version. When retiring old versions, pair consumer notifications with `Deprecation` and `Sunset` headers. Ultimately, versioning is a last resort—**compatibility discipline** always comes first."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    V["Versioning"] --> U["URI /v1/: explicit, simple"]
    V --> H["Header / media type: clean URIs"]
    V --> E["Evolve additively, deprecate with Sunset header"]
```

### API-B5. Pagination: offset vs cursor?
🎤 "Offset pagination is like counting deep into a moving crowd: by the time you get there, people have shifted and you miss or repeat faces. Offset/limit is easy to write, yet slow on deep pages and inconsistent under concurrent inserts. **Cursor (keyset) pagination** solves this using `WHERE (created_at, id) < (?, ?) ORDER BY … LIMIT n` behind an opaque cursor. The trade-off is no arbitrary page jumps, making cursors ideal for large, real-time collections like **job runs and audit logs**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Off["Offset: page=5 -> OFFSET scan, drift on inserts"] --> Small["Small, static data"]
    Cur["Cursor: after=id/token -> index seek, stable"] --> Big["Large feeds, infinite scroll"]
```

### API-B6. REST vs gRPC vs GraphQL?
🎤 "Choosing between REST, gRPC, and GraphQL is matching the protocol to the boundary. **REST** is universal, cacheable, and ideal for public and partner APIs. **gRPC** sends binary Protobuf over HTTP/2—fast, strongly typed, and streaming-ready—making it shine for high-throughput internal service-to-service calls. **GraphQL** lets clients shape exact payloads to eliminate over- and under-fetching for complex UIs, though caching, field-level authorization, and query-cost control become harder. My rule: **REST externally**, **gRPC internally** where latency matters, and GraphQL strictly as a BFF for rich front ends when justified."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Q{"Use case"} -->|"Public / browser, cacheable"| REST["REST"]
    Q -->|"Internal low latency, streaming, strong contracts"| GRPC["gRPC + Protobuf"]
    Q -->|"Many clients, flexible shape"| GQL["GraphQL (watch N+1, cost limits)"]
```

### API-B7. What's contract-first vs code-first? ✅
🎤 "**Contract-first** is drawing the architectural blueprint before pouring concrete; **code-first** is building the house and sketching the plan afterward. With contract-first—the core philosophy behind **getConsenso**—you design the OpenAPI spec first, review it with consumers, and generate stubs, client SDKs, and mocks for parallel development plus automated breaking-change detection. Code-first annotates application code to emit the spec, moving faster for internal prototypes. The trade-off is clean boundaries: code-first tends to leak internal implementation details, while contract-first protects consumer stability."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Spec["OpenAPI contract first"] --> Mock["Mocks + review"]
    Spec --> Gen["Generate server stubs + clients"]
    Spec --> CT["Contract tests in CI"]
    Code["Code-first: faster start, drift risk"] -.-> Spec
```

### API-B8. How do you secure a public REST API at minimum?
🎤 "Securing a public REST API works like airport security: verify identity at the terminal entrance, then re-check boarding passes at the gate. At minimum, enforce **TLS only**, validate **OAuth2 access tokens** at both gateway and service, and require scopes or roles per operation. Layer on strict input validation, rate limiting and quotas, narrow CORS, security headers, audit logging, and zero sensitive data in URLs. Above all, guard against the **OWASP API Top 10**—especially broken object-level authorization—by always verifying the caller owns the requested resource ID."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    API["Public API"] --> TLS["TLS everywhere"]
    API --> Auth["OAuth2 / JWT validation"]
    API --> Val["Input validation + schema"]
    API --> RL["Rate limits"]
    API --> Log["Audit logs, no secrets in URLs"]
```

---

## API: Medium

### API-M1. What API governance standards would you establish for an enterprise? ✅
🎤 (~1.5 min) "Enterprise API standards fail when they live inside PDFs nobody reads. From building **getConsenso**, my principle is **governance enforced by tooling, not documents**. For design, mandate **contract-first OpenAPI 3.1** with a clear style guide—plural resource nouns, consistent casing, ISO 8601 UTC dates, cursor pagination, filtering rules, problem-details errors, and idempotency keys on POSTs—checked automatically in CI via **Spectral rulesets**. Every public contract change goes through an automated API design review with approval workflows, as getConsenso automates, plus **openapi-diff** on every PR for breaking-change detection alongside semantic versioning and sunset-date deprecation policies. Publish contracts to a central developer portal, enforce gateway policies for auth, quotas, analytics, and per-API SLOs, and auto-generate **Java, TypeScript, Go, and Kotlin SDKs** so consumers never hand-write clients. Governance should make the right thing the easy thing."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Gov["API governance"] --> Style["Style guide: naming, errors, pagination"]
    Gov --> Lint["Spectral linting in CI"]
    Gov --> Life["Lifecycle: design, review, publish, deprecate"]
    Gov --> Cat["Catalog + ownership"]
```

### API-M2. API gateway vs API management platform?
🎤 (~1 min) "Think of an **API gateway** as the bouncer at the door, and an **API management platform** as the entire front-of-house operation. A gateway handles the runtime path: routing, authentication, rate limiting, and request transformation. Full API management—like Apigee, Azure APIM, Kong Enterprise, or AWS API Gateway with usage plans—adds a developer portal, API keys and subscriptions, monetization, analytics, and a lifecycle and versioning catalogue. The architectural trade-off is operational weight versus ecosystem scale: for **public and partner APIs**, you want full management; for **internal east-west traffic**, a lightweight gateway or service mesh is plenty."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Client["Web / Mobile"] --> GW["API Gateway (AuthN + Rate Limit)"]
    GW --> BFF["BFF Aggregator"]
    BFF -->|"Orders Context"| S1["Orders Service + DB"]
    BFF -->|"Inventory Context"| S2["Inventory Service + DB"]
    S1 -.->|"Async Domain Event"| Kafka["Kafka"]
    Kafka -.->|"Subscribe"| S2
```


### API-M3. How do you design async APIs (long-running operations)?
🎤 (~1 min) "Keeping an HTTP connection open for a long-running task is like standing at a coffee counter blocking the register until your beans are roasted. Instead, return **202 Accepted** immediately with a `Location: /operations/{id}` status resource. That resource exposes state, progress, errors, and a final result link. Clients either poll with backoff or subscribe to a **webhook or event** for completion, documented cleanly with **AsyncAPI** just as REST uses OpenAPI. That is how our **scheduler's trigger API** and long-running AI tasks stayed responsive without gateway timeouts."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant A as API
    participant W as Worker
    C->>A: POST /reports
    A-->>C: 202 Accepted + Location /jobs/42
    A->>W: enqueue
    C->>A: GET /jobs/42
    A-->>C: 200 status=running (Retry-After)
    W->>A: complete
    C->>A: GET /jobs/42
    A-->>C: 303 See Other -> /reports/42
```

### API-M4. Designing webhooks reliably (getConsenso + GitHub) ✅
🎤 (~1.5 min) "Webhooks invert polling, but without discipline they invite lost events or self-inflicted outages. When **consuming webhooks**—like GitHub into **getConsenso**—verify the **HMAC signature** (`X-Hub-Signature-256`) using constant-time comparison, respond 2xx fast, and **process asynchronously** via a queue. Because providers retry and deliveries arrive out of order, always de-duplicate by delivery ID, handle reordering gracefully, and respect provider rate limits on callbacks. When **providing webhooks**, sign payloads with a per-subscriber secret and timestamp to prevent replay, retry with exponential backoff into a dead-letter, and offer a delivery log with a redelivery button. Keep payloads small—just an ID and type so subscribers fetch details under auth—and always support secret rotation."

```java
boolean valid(String payload, String signatureHeader, byte[] secret) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(secret, "HmacSHA256"));
    String expected = "sha256=" + HexFormat.of().formatHex(mac.doFinal(payload.getBytes(UTF_8)));
    return MessageDigest.isEqual(expected.getBytes(UTF_8), signatureHeader.getBytes(UTF_8)); // constant-time
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ev["Event"] --> Out["Outbox"]
    Out --> Send["Sender: HMAC signature + timestamp + id"]
    Send --> Rec["Receiver endpoint"]
    Rec -->|"2xx"| Done["Done"]
    Rec -->|"fail"| Retry["Exponential backoff + DLQ + replay UI"]
```

### API-M5. Rate limiting and quotas: algorithms and placement?
🎤 (~1 min) "Rate limiting is traffic engineering for your APIs—protecting backend capacity and tenant fairness at the same time. For algorithms, **token bucket** is my usual choice because it permits controlled bursts, whereas leaky bucket smooths output evenly, fixed windows risk boundary bursts, and sliding-window logs or counters stay tightly accurate. Placement matters just as much: enforce coarse limits at the **gateway** per API key, user, or tenant; enforce fine-grained limits **inside the service** for expensive calls, like the per-user limit in my **RAG agent**; and apply **outbound** limits to respect partner quotas. Distributed limits run on **Redis with Lua** or **Bucket4j**, returning 429 with `Retry-After` and rate-limit headers."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Algo["Token bucket (bursts)"] --> Where["Edge: gateway / WAF"]
    Algo2["Sliding window (fair)"] --> Where2["Per-key in Redis (Lua)"]
    Where --> Resp["429 + Retry-After + quota headers"]
    Where2 --> Resp
```

### API-M6. ETags and optimistic concurrency over HTTP?
🎤 (~45 s) "Imagine two editors opening the same contract, making conflicting changes, and hitting save: without version checks, the second save silently erases the first. Over HTTP, **ETags** solve optimistic concurrency cleanly. A GET returns an `ETag` mapped directly to the entity’s `@Version` column. On PUT or PATCH, the client echoes it in an `If-Match` header; if someone else modified the resource first, the server returns **412 Precondition Failed**. As a built-in bonus, the same `ETag` pairs with `If-None-Match` to serve **304 Not Modified** for efficient caching."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant S as Server
    C->>S: GET /orders/1
    S-->>C: 200 ETag "v7"
    C->>S: PUT /orders/1 If-Match "v7"
    alt unchanged
        S-->>C: 200
    else changed
        S-->>C: 412 Precondition Failed
    end
```

### API-M7. BFF (Backend for Frontend): when?
🎤 (~1 min) "Forcing web, mobile, and partner clients onto one generic API is like forcing every traveler into the same suitcase—some overpack, others make endless trips. A **Backend for Frontend (BFF)** sits right behind a single UI, aggregating multiple downstream service calls into one tailored payload so the browser isn’t making ten round trips. It is also the safest place to **hold OAuth tokens server-side** for SPAs using `httpOnly` session cookies. The architectural trade-off is **logic duplication** across BFFs, so keep BFFs thin and leave all business rules inside domain services."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Web["Web client"] --> BFF1["Web BFF"]
    Mob["Mobile client"] --> BFF2["Mobile BFF"]
    BFF1 --> S["Domain services"]
    BFF2 --> S
    Use["Use when clients need different shapes / aggregation"] -.-> BFF1
```

### API-M8. How do you document and test APIs?
🎤 (~45 s) "API docs that live apart from tests go stale before the sprint ends. I treat **OpenAPI as the source of truth**, rendered in a developer portal via Redoc or Swagger UI complete with examples. To keep specs honest in CI, integration tests validate requests and responses directly against the contract, backed by **consumer-driven contracts** for key consumers and behavioral suites in **Postman/Newman** or **REST Assured**. Finally, I run automated fuzzing with **Schemathesis** to surface edge-case crashes and schema drift before consumers hit them in production."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Spec["OpenAPI spec"] --> Docs["Docs portal"]
    Spec --> Lint["Lint + breaking-change check"]
    Spec --> CT["Contract tests (Pact / Schemathesis)"]
    CT --> CI["CI gate"]
```

---

## API: Advanced

### API-A1. Designing an enterprise integration architecture: what's in the document? ✅
🎤 (~1.5 min) "An enterprise integration architecture document is the air-traffic control map for every boundary where systems exchange data. Start with a **C4 context and container diagram** plus a full **integration inventory**: every interface’s source, target, protocol (REST, gRPC, Kafka, SFTP, SOAP), pattern (request-reply, pub-sub, batch, streaming), data classification, volume and peak, SLA, error handling, retry and idempotency policy, owner, and security mechanism. Define **canonical models or anti-corruption layers** so external quirks never bleed into core domains. Lock down cross-cutting standards—correlation IDs, schema registry, versioning, DLQ handling, and per-partner monitoring—alongside **non-functional mapping** showing which critical-path integrations need circuit breakers and fallbacks. For our **ticketing platform**, that covered payment gateways, SMS and email providers, the CDN, and internal Kafka topics."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Doc["Integration architecture document"] --> Ctx["Context + systems inventory"]
    Doc --> Pat["Patterns: sync, async, batch, EIPs"]
    Doc --> Sec["Security + data contracts"]
    Doc --> NFR["NFRs + SLAs per integration"]
    Doc --> Ops["Monitoring, error handling, runbooks"]
```

### API-A2. Migrating a large API estate with breaking changes: how?
🎤 (~1 min) "Retiring a live API is like replacing a highway bridge while rush-hour traffic is still crossing it—you never blow up the old lane before opening the new one. First, I inventory every active caller using gateway analytics, because teams always forget who depends on what. Next, I deploy v2 alongside v1 and implement v1 as a thin **adapter façade over v2** wherever possible, so we maintain one core engine instead of two diverging codebases. Then we publish a clear deprecation timeline, emit `Sunset` headers on v1 responses, and reach out directly to our heaviest consumers. We watch v1 traffic telemetry until it hits zero before pulling the plug. The real accelerator is shipping **generated SDKs**—as we did in **getConsenso**, when upgrading is a smooth dependency update rather than hand-editing HTTP clients, consumers actually migrate on schedule."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    V1["v1 clients"] --> GW["Gateway + translation layer"]
    GW --> V2["v2 service"]
    Dep["Telemetry: who still uses v1?"] --> Sun["Sunset timeline + migration guides"]
    Sun --> Off["Decommission v1"]
```

### API-A3. REST API design for the scheduler (show me)
🎤 (~1 min) "Think of a job scheduler API like ordering at a coffee counter: you register your drink recipe once, track every cup made from it, and change its status without rewriting the whole menu. I split the resources cleanly into `/v1/jobs` for definitions, `/v1/jobs/{id}/runs` for a job's execution history, and `/v1/runs/{id}` for direct run lookups. For lifecycle actions, rather than abusing generic PATCH calls, I model explicit **state-transition commands**—either Google API style with `POST /v1/jobs/{id}:pause` or `POST /v1/jobs/{id}/state-transitions` carrying `{"to":"PAUSED"}`. If a transition breaks the state machine, the API rejects it with `409` Conflict. Finally, I require `If-Match` for **optimistic concurrency** so two operators don't overwrite each other, and `Idempotency-Key` so network retries stay completely safe."

```yaml
/v1/jobs/{jobId}/state-transitions:
  post:
    operationId: transitionJob
    security: [{ oauth2: [jobs:operate] }]
    parameters:
      - { name: If-Match, in: header, required: true, schema: { type: string } }
      - { name: Idempotency-Key, in: header, required: true, schema: { type: string, format: uuid } }
    requestBody:
      content: { application/json: { schema: { type: object, required: [to], properties: { to: { enum: [PAUSED, RESUMED, STOPPED, DELETED] }, reason: { type: string } } } } }
    responses:
      '200': { description: Transitioned }
      '409': { description: Invalid transition, content: { application/problem+json: {} } }
      '412': { description: ETag mismatch }
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    A["POST /jobs"] --> Cr["Create job"]
    B["PATCH /jobs/{id}/pause"] --> St["State transition"]
    C["GET /jobs?status=&cursor="] --> List["Filtered, paginated list"]
    D["GET /jobs/{id}/runs"] --> Runs["Run history"]
    Err["RFC 7807 errors + 409 for invalid transitions"] -.-> St
```


---

## Enterprise Integration Patterns (EIP)

### INT-M1. Which EIPs do you use most, and where? ✅
🎤 (~1.5 min) "Enterprise integration patterns are like the postal system—they stop your services from shouting directly across a crowded room. At the core, I rely on **message channels and pub-sub** over Kafka topics with **competing consumers** in consumer groups to scale throughput. A content-based router steers scheduler commands to per-service topics, while a **process manager** orchestrates multi-step scheduler chains using a `bookingId` correlation identifier across Saga events. When talking to Factiva or payment gateways, a message translator maps into a canonical data model, and for CRM ingestion a normalizer folds email, SMS, voice, and chat into one interaction model. Large jobs use a splitter and aggregator, huge payloads use S3 claim checks, retries lean on an inbox-table idempotent receiver and DLT/DLX dead letter channels, and a **wire tap** feeds audit and analytics. Apache Camel or Spring Integration work well, though plain Spring Kafka with clean code is often enough."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Src["Source"] --> Router["Content-based router"]
    Router --> Tr["Message translator"]
    Tr --> Idem["Idempotent receiver"]
    Idem --> Dst["Target"]
    Idem -.-> DLQ["Dead letter channel"]
```

### INT-M2. Integrating with a flaky third-party payment gateway ✅
🎤 (~1.5 min) "Integrating a flaky payment gateway is like dealing with an unreliable courier—if they don't answer the phone, you can't just keep shipping duplicate parcels. I isolate each provider behind an adapter implementing a `PaymentPort`, and stamp every charge with the `bookingId` as an **idempotency key** so retries never double-charge. I tune timeouts to the gateway's P99 latency; if a call times out, I mark the outcome **UNKNOWN** rather than failed and reconcile by querying the gateway or verifying signed callbacks and webhooks. A **circuit breaker per gateway** lets us fail over to a secondary provider when commercially viable, backed by a daily settlement reconciliation batch against gateway reports. Using hosted payment pages or tokenization keeps card data off our servers to minimize **PCI scope**, while per-partner latency and success dashboards give us hard evidence for vendor tickets."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["Service"] --> CB["Circuit breaker + timeout"]
    CB --> Pay["Payment gateway (flaky)"]
    App --> Key["Idempotency key per attempt"]
    Pay -->|"unknown"| Rec["Reconcile via status API / webhooks"]
    CB -->|"open"| Q["Queue + retry later"]
```

### INT-M3. Integrating SaaS tools (Jira, Linear, GitHub) into a product ✅
🎤 (~1 min) "Connecting SaaS tools like Jira, Linear, and GitHub into your product is like hiring contractors—you give each one only the keys they need and translate their jargon at the door. We use **OAuth apps** with minimal scopes per tenant, store tokens **encrypted at rest** using KMS envelope encryption, and refresh them automatically under a per-tenant integration configuration. Inbound updates arrive via webhooks, while outbound API calls flow through a queue with rate-limit-aware backoff that respects `X-RateLimit-Remaining` and `Retry-After` headers. To stop vendor schemas from leaking into our core domain, an **anti-corruption layer** maps Jira issues and Linear issues into our own ticket abstraction. And, just as I built in **getConsenso**, every single action is audited with `tenant_id` so compliance and debugging stay crystal clear."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    SaaS["Jira / Linear / GitHub"] -->|"Webhooks"| Hook["Verify signature + enqueue"]
    Hook --> W["Idempotent worker"]
    W --> Sync["Sync state, per-tenant OAuth tokens"]
    Poll["Reconciliation poll (rate-limit aware)"] -.-> Sync
```

### INT-M4. File-based / batch integration with legacy systems?
🎤 (~45 s) "Legacy batch integration is like receiving shipping containers at a dock—you inspect the manifest and seal before unloading anything onto the factory floor. Even today, file drops over SFTP or S3 are everywhere. I require checksums and manifest files to guarantee completeness, PGP encryption for sensitive payloads, and **idempotent processing** keyed by file ID plus row number so partial reruns never duplicate data. On the Java side, **Spring Batch** gives us clean restartability and skip reports out of the box. Just as critical is a **heartbeat SLA** that alerts when an expected file is late or missing. And whenever we modernize that legacy core, we wrap it in an API or event façade first so downstream consumers stop coupling to nightly files."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Legacy["Legacy drops file (SFTP)"] --> Ing["Ingest + checksum + schema check"]
    Ing --> Stage["Staging"]
    Stage --> Proc["Batch process + audit"]
    Proc --> Ack["Ack / reject file"]
```

### INT-M5. ESB vs microservices integration?
🎤 (~1 min) "Choosing between an ESB and microservices integration is the difference between a single air-traffic control tower handling every baggage cart and pilots following shared flight rules. An **ESB** centralizes routing, transformation, and orchestration in one hub—which looks tidy early on, until that hub turns into a runtime bottleneck and a single team's backlog queue. In microservices, I prefer **smart endpoints and dumb pipes**: domain services own their business logic, a lightweight broker simply transports events, and partner-specific mapping lives inside the domain or thin per-partner integration services. The trade-off is distributed ownership over central convenience. That said, I still reach for **iPaaS tools** like MuleSoft or Boomi for SaaS-to-SaaS flows where business teams own the automation."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    ESB["ESB: central smart pipe, bottleneck, coupling"] -.->|"Move to"| MS["Smart endpoints + dumb pipes (Kafka / HTTP)"]
    MS --> Own["Teams own integrations"]
```


---

## Security: Basic

### SEC-B1. Authentication vs authorization?
🎤 "Think of entering an office building: showing your passport at reception proves who you are, while your badge decides which floors you can open. **Authentication** is that identity check—via login, MFA, or a client certificate—handled in modern stacks by **OIDC**. **Authorization** governs what you're allowed to do using roles, scopes, and policies, where **OAuth2** handles delegated access. In HTTP terms, `401` asks 'who are you?' while `403` says 'I know exactly who you are, and the answer is no.'"

#### Visual Architecture / Flow

```mermaid
flowchart LR
    AuthN["Authentication: who are you?"] --> Id["Identity (token / session)"]
    Id --> AuthZ["Authorization: what may you do?"]
    AuthZ --> Dec["Allow / deny with policy"]
```

### SEC-B2. OAuth2 roles and main grant types?
🎤 "OAuth2 works like a hotel keycard system: you, the resource owner, ask the authorization server (IdP) to hand the client app a scoped key to your API resource server. For web, SPA, and mobile apps with users, use **Authorization Code + PKCE**. Services talking without users use **Client Credentials**; TVs and CLIs use Device Code; long sessions use Refresh Tokens; and RFC 8693 **Token Exchange** lets a service act on a user's behalf. Never use deprecated Implicit or Resource Owner Password grants."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    RO["Resource Owner"] --> C["Client"]
    C --> AS["Authorization Server"]
    AS --> RS["Resource Server"]
    G1["Auth Code + PKCE: user apps"] -.-> AS
    G2["Client Credentials: service to service"] -.-> AS
    G3["Device code: input-limited"] -.-> AS
```

### SEC-B3. OIDC vs OAuth2?
🎤 "OAuth2 is a valet key—it proves your app can open the trunk, not who is driving the car. **OAuth2** focuses purely on **access**, issuing an access token for APIs without defining user identity. **OpenID Connect** layers **identity** on top: it adds an **ID token**—a JWT carrying user identity claims—plus a `userinfo` endpoint, `.well-known/openid-configuration` discovery, and standard `openid profile email` scopes. Keep the rule strict: the client uses the ID token for login, uses the access token for APIs, and never sends ID tokens to APIs."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    OA["OAuth2: delegated authorization (access token)"] --> API["Call APIs"]
    OIDC["OIDC: adds identity (ID token, userinfo)"] --> Login["Sign users in"]
```

### SEC-B4. What's inside a JWT, and how is it validated?
🎤 "A JWT is like a tamper-evident sealed postcard—anyone can read the writing, so the wax seal is what guarantees nobody forged it. It has three base64url parts: a **header** (`alg`, `kid`), a **payload** (`iss`, `sub`, `aud`, `exp`, `iat`, `scope`, `roles`, `tenant`), and a **signature**. To validate it, fetch the issuer's public key by `kid` from **JWKS**, verify the signature, enforce an algorithm allow-list (blocking `none` and HS/RS confusion), and check `iss`, `aud`, and `exp`/`nbf` with small clock skew. Because JWTs are signed, not encrypted, never put secrets inside—use JWE when confidentiality matters."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    JWT["header.payload.signature"] --> V1["Verify signature via JWKS"]
    V1 --> V2["Check iss, aud, exp, nbf"]
    V2 --> V3["Check scopes / roles"]
    V3 --> Ok["Accept"]
```

### SEC-B5. Session cookies vs tokens?
🎤 "Server sessions are like checking your coat at a counter with a claim ticket; JWTs are like wearing a stamped wristband. A **server session cookie** keeps tokens out of the browser and makes instant revocation trivial, at the cost of shared session storage as you scale. **Stateless JWTs** scale effortlessly across nodes, but you cannot easily revoke them before expiry. That's why enterprise architectures combine both: a **BFF with a session cookie** facing the browser, and JWTs between the BFF and backend APIs."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Cookie["Session cookie: server state, HttpOnly, SameSite"] --> Web["Browser apps (BFF)"]
    Token["Bearer token: stateless, short TTL"] --> API["APIs / mobile"]
```

### SEC-B6. What is SSO, and how is it achieved?
🎤 "Single sign-on works like airport security at a connecting hub: you clear screening once and move between gates without showing your ID at every door. With **SSO**, users sign in once at the IdP via modern **OIDC** or enterprise **SAML 2.0**, and the IdP session cookie mints tokens for other apps silently. **Federation** connects your IdP to customers' corporate directories like Azure AD/Entra or Okta—just remember to design single logout and session lifetime policies from day one."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant U as User
    participant A as App A
    participant I as IdP
    participant B as App B
    U->>A: Open
    A->>I: Redirect to login
    I-->>A: Code / token (session at IdP)
    U->>B: Open
    B->>I: Redirect
    I-->>B: Token (already logged in)
```

### SEC-B7. RBAC vs ABAC vs ReBAC?
🎤 "Think of access control as moving from job titles to context to social graphs. **RBAC** grants permissions via roles like admin or operator—simple until role counts explode. **ABAC** evaluates attributes such as department, resource owner, time, and tenant for fine-grained control. **ReBAC** models relationships—user is a member of team that owns job—powering systems like Google Zanzibar, OpenFGA, and SpiceDB. I pair RBAC for coarse access with ABAC or ReBAC for resource rules via **OPA**, Cedar, or `@PreAuthorize` with custom beans."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    RBAC["RBAC: roles"] --> Simple["Simple, coarse"]
    ABAC["ABAC: attributes + policy (OPA)"] --> Ctx["Context-aware rules"]
    ReBAC["ReBAC: relationships (Zanzibar / OpenFGA)"] --> Share["Sharing, hierarchies"]
```

### SEC-B8. Encryption in transit and at rest?
🎤 "Think of data security as armored trucks on the highway and locked vaults at the bank. **In transit**, I enforce TLS 1.2+ everywhere, service-mesh **mTLS** between internal workloads, and HSTS at the edge. **At rest**, databases and disks use KMS-managed encryption, paired with **envelope encryption** for sensitive fields or application secrets, per-tenant keys for regulated customers, and automated key rotation. For the highest-sensitivity keys—something I've integrated at IBM—we back them with HSMs or PKCS#11."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Transit["In transit: TLS 1.2+/mTLS"] --> Safe["Confidentiality"]
    Rest["At rest: AES-256, KMS envelope keys"] --> Safe
    Keys["Rotate keys, separate duties"] -.-> Rest
```

---

## Security: Medium

### SEC-M1. Authorization Code + PKCE for a React SPA: walk me through it
🎤 (~1.5 min) "PKCE is like sending a sealed envelope with a secret riddle only you know the answer to—even if a thief intercepts the pass, they can't cash it. Before redirecting, the React SPA generates a random `code_verifier`, its SHA-256 `code_challenge`, plus `state` for CSRF and a `nonce`. It sends the user to `/authorize` with `response_type=code`, `client_id`, `redirect_uri`, scope `openid profile api.read`, and the challenge. After MFA or SSO login, the IdP returns a `code`. The SPA checks `state`, posts `code` and `code_verifier` to `/token`, and the IdP validates the challenge before issuing access, ID, and refresh tokens. Now comes the real architectural call: **where tokens live**. In-memory works for short-lived tokens, never `localStorage` because of XSS, but my preferred enterprise pattern is a **BFF** acting as the confidential OAuth client—holding tokens server-side and giving the browser an `httpOnly`, `Secure`, `SameSite` cookie."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant S as React SPA
    participant IdP as Authorization Server
    participant API
    S->>S: Generate code_verifier + challenge
    S->>IdP: /authorize (challenge, state)
    IdP-->>S: code
    S->>IdP: /token (code + verifier)
    IdP-->>S: access token (+ refresh in memory / BFF)
    S->>API: Bearer token
```

### SEC-M2. Spring Security as an OAuth2 resource server: how do you configure it? ✅
🎤 (~1.5 min) "Configuring Spring Security as an OAuth2 resource server is like hiring a bouncer who checks IDs against the embassy's live guest list rather than trusting what's printed on the badge. You drop in `spring-boot-starter-oauth2-resource-server` and point `issuer-uri` at your identity provider; Spring automatically fetches the **JWKS** and validates signatures, issuers, and expiry on every request. From there, the real security engineering starts. I plug in an **audience validator** so tokens minted for another service can't sneak in, and wire a custom claims-to-authorities converter—handling realm roles in Keycloak or groups in Entra. I enforce **stateless sessions** so nothing leaks across requests, and enable `@EnableMethodSecurity` so `@PreAuthorize` enforces business rules right at the method boundary."

```java
@Configuration @EnableMethodSecurity
class SecurityConfig {
    @Bean
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/actuator/health/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/v1/jobs/**").hasAuthority("SCOPE_jobs:read")
                .requestMatchers("/v1/jobs/**").hasAuthority("SCOPE_jobs:operate")
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(rolesConverter())))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(AbstractHttpConfigurer::disable)            // stateless bearer API (keep CSRF for cookie-based BFF)
            .build();
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer) {
        NimbusJwtDecoder decoder = JwtDecoders.fromIssuerLocation(issuer);
        OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<List<String>>("aud",
                aud -> aud != null && aud.contains("scheduler-api"));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer), audience));
        return decoder;
    }

    Converter<Jwt, AbstractAuthenticationToken> rolesConverter() {
        var scopes = new JwtGrantedAuthoritiesConverter();
        return jwt -> {
            Collection<GrantedAuthority> auth = new ArrayList<>(scopes.convert(jwt));
            Optional.ofNullable(jwt.getClaimAsStringList("roles")).orElse(List.of())
                    .forEach(r -> auth.add(new SimpleGrantedAuthority("ROLE_" + r)));
            return new JwtAuthenticationToken(jwt, auth, jwt.getSubject());
        };
    }
}

// Resource-level rule: operators can pause only jobs owned by their team (ABAC)
@PreAuthorize("hasRole('OPERATOR') and @jobAccess.ownedByCallerTeam(#jobId, authentication)")
public void pause(String jobId) { ... }
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Request + Bearer JWT"] --> F["Spring Security filter chain"]
    F --> Dec["JwtDecoder (issuer-uri / JWKS)"]
    Dec --> Conv["JwtAuthenticationConverter: roles from claims"]
    Conv --> Auth["@PreAuthorize / authorizeHttpRequests"]
```

### SEC-M3. JWT revocation: how do you handle logout or compromise?
🎤 (~1 min) "Revoking a stateless JWT is like cancelling a printed concert ticket—once it's out in the wild, the gatekeeper doesn't know it's void unless you change the rules at the door. First, I keep access tokens **short-lived**—five to fifteen minutes—so any exposure window stays tiny. Second, I enforce **refresh-token rotation with reuse detection**: if an old refresh token ever reappears, we revoke the entire token family immediately. When a user logs out or a key is compromised and you need instant cutoff, you trade pure statelessness for control: check a **`jti` denylist** in Redis at the gateway, or switch high-risk APIs to **opaque tokens with introspection**, paired with IdP session revocation and back-channel logout to clients."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Short["Short-lived access tokens (5-15 min)"] --> Rev["Revocation window small"]
    Rev --> Deny["Denylist jti in Redis until exp"]
    Rev --> Refresh["Rotate refresh tokens, revoke family"]
    Comp["Compromise: rotate signing keys"] -.-> Rev
```

### SEC-M4. Service-to-service authentication?
🎤 (~1 min) "Securing service-to-service traffic is like staff moving through a secure hospital—badge identity tells you which department is knocking, and patient context tells you whose chart they're allowed to open. Never share one 'god' service account across services. For pure machine calls, each service gets its own **client credentials** identity with minimal scopes, caching tokens until near expiry, or **mTLS** with workload identities via a service mesh and SPIFFE/SPIRE. In practice I often layer both: mTLS secures the transport channel, while a JWT enforces fine-grained authorization. When a service acts on behalf of an end user, I use **token exchange** so downstream services see the user's identity and scopes, cleanly eliminating the **confused-deputy problem**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    A["Service A"] -->|"mTLS (SPIFFE identity)"| B["Service B"]
    A -->|"Client credentials JWT"| C["Service C"]
    Mesh["Mesh / workload identity (IRSA)"] -.-> A
```

### SEC-M5. Choosing an IdP: Keycloak vs Okta/Auth0 vs Entra ID vs Cognito?
🎤 (~1.5 min)

| IdP | Strengths | Watch out for |
|---|---|---|
| **Keycloak** (self-hosted / Red Hat build) | Open source, full OIDC/SAML, federation, fine control, runs on OpenShift | You operate it: HA, upgrades, DB, security patching |
| **Okta / Auth0** | Excellent developer experience, enterprise SSO connectors, MFA, B2B orgs | Cost per MAU at scale; data residency |
| **Microsoft Entra ID** | Natural for Microsoft-centric enterprises, conditional access, B2B | Customization limits for consumer (CIAM) flows |
| **AWS Cognito** | Cheap, AWS-native, integrates with API Gateway/ALB | Less flexible customization; migration constraints (password hashes) |

"For an enterprise on OpenShift with on-prem requirements, I'd pick Keycloak. For a SaaS with many B2B customers needing their own SSO, Auth0/Okta. For a Microsoft shop, Entra. For AWS-native consumer apps, Cognito. The application side stays standard OIDC with Spring Security, so the IdP stays swappable."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Q{"Need"} -->|"Self-host, open source, control"| KC["Keycloak"]
    Q -->|"SaaS, fast, enterprise SSO"| OK["Okta / Auth0"]
    Q -->|"Microsoft estate"| EN["Entra ID"]
    Q -->|"AWS native apps"| CG["Cognito"]
```

### SEC-M6. How do you design multi-tenant authorization? ✅
🎤 (~1.5 min) "Multi-tenant security is like a luxury apartment building—every resident walks through the same lobby, yet your keycard never opens someone else's door. Rule one: the tenant always comes from a **trusted token claim**, never a request parameter. Then I enforce **defense in depth** across every layer. At the gateway, tokens are checked against tenant routes. Inside the service, a filter or aspect binds tenant context and scopes every repository query, with **PostgreSQL RLS** at the database as an unbreakable backstop. We partition caches and search indices by tenant, propagate tenant headers into async messages for consumer re-validation, and keep roles tenant-scoped—admin of tenant A. Machine API keys are hashed at rest, scoped, and rotatable, and every audit event logs `tenant_id` plus `api_key_id`, just as I designed in **getConsenso**. Finally, an automated CI test tries reading tenant B's data with tenant A's token on every build."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    JWT["JWT carries tenant_id + roles"] --> Ctx["TenantContext (per request)"]
    Ctx --> Pol["Policy: tenant match + role"]
    Ctx --> Data["Row-level filter / schema routing"]
    Pol --> Aud["Audit with tenant id"]
```

### SEC-M7. OWASP API Security Top 10: which bite most often?
🎤 (~1 min) "Think of the OWASP API Top 10 as the unlocked side doors attackers try while everyone watches the front gate. The number-one offender is **broken object-level authorization**—swapping an ID in the URL to read someone else's booking—which requires explicit ownership checks on every resource fetch. Right behind it are **broken authentication** from weak token or missing audience checks, and broken function-level authorization when admin routes leak to regular users. Over-exposed fields or mass assignment—broken object property-level authorization—are solved by strict, explicit DTOs. For **unrestricted resource consumption**, we enforce rate limits, pagination caps, and payload bounds. Webhooks and URL fetchers invite **SSRF**, blocked via allow-lists and egress controls. Finally, security misconfiguration and improper inventory—like forgotten v1 endpoints—remind us that unmonitored legacy surfaces are silent liabilities."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Top["OWASP API Top 10"] --> B1["BOLA: object-level authz"]
    Top --> B2["Broken auth"]
    Top --> B3["Excessive data exposure / mass assignment"]
    Top --> B4["No rate limits"]
    B1 --> Fix["Check ownership on every object access"]
```

### SEC-M8. Secrets management?
🎤 (~45 s) "Hardcoding secrets in code or config is like taping your house key to the front door—it feels convenient right up until someone walks past. Production secrets belong exclusively in **Vault or AWS Secrets Manager**, never in git, container images, or ConfigMaps. At runtime, workloads inject them cleanly via a **CSI driver** or Spring Cloud Vault, while **dynamic secrets** rotate database credentials automatically with zero downtime. Better yet, I eliminate static cloud keys altogether using **workload identity**—such as IRSA on EKS—so pods authenticate natively. On top of that, `gitleaks` scans every pull request in CI, and we audit every secret access."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Sec["Secrets"] --> Store["Vault / Secrets Manager (not Git, not env files)"]
    Store --> Rot["Automatic rotation"]
    Store --> Inj["Inject at runtime: ESO / CSI driver"]
    Inj --> Aud["Audit access"]
```

### SEC-M9. IAM on AWS: principles you apply?
🎤 (~1 min) "AWS IAM works best when you treat permissions like hotel master keys—nobody gets a skeleton key when a single room key does the job. I start with **least privilege**, scoping policies tightly to explicit resource ARNs and conditions. Workloads never use static IAM users; they assume **short-lived roles** via IRSA or EKS Pod Identity for pods, instance profiles for EC2, and OIDC federation for GitHub Actions so CI holds zero long-lived keys. Humans sign in through **IAM Identity Center** SSO with MFA and clean permission sets. Across accounts, **SCPs** act as non-negotiable guardrails alongside permission boundaries for delegated admins, while Access Analyzer trims unused rights and CloudTrail records every action."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Id["Identity: user, role, workload"] --> Pol["Identity policy (least privilege)"]
    Pol --> Eval{"Policy evaluation"}
    SCP["Org SCP guardrail"] --> Eval
    Boundary["Permission boundary"] --> Eval
    Res["Resource policy / KMS key policy"] --> Eval
    Eval -->|"Explicit deny wins"| Deny["Deny"]
    Eval -->|"Allowed by all layers"| Allow["Allow + STS short-lived creds + CloudTrail audit"]
```

### SEC-M10. Compliance frameworks: how do you design for them? ✅
🎤 (~1.5 min) "Compliance isn't a paperwork scramble before launch—it's like building fire exits into a skyscraper's blueprints from day one. I start by identifying which frameworks apply: **GDPR** for personal data minimization, erasure, and residency; **PCI-DSS** for cardholder isolation via tokenization, hosted pages, and network segmentation; **SOC 2 and ISO 27001** for access, change, and incident controls; plus sector mandates like AML/KYC from my Detica work or capital-markets record-keeping at Morgan Stanley. Next, I translate each rule into concrete **architecture controls**: data classification and flow maps, KMS encryption, regular IAM reviews, retention policies, vulnerability scanning, CI/CD change approvals, and tamper-evident audit logs—like the `tenant_id` and `api_key_id` audit trail I built for getConsenso's GDPR compliance. Finally, I automate evidence collection via pipeline logs, config-as-code, and AWS Config rules so audits become a single report."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Fw["Frameworks: PCI, GDPR, SOC2, ISO 27001"] --> Map["Map controls to architecture"]
    Map --> Auto["Automate evidence: IaC scan, logs, access reviews"]
    Auto --> Scope["Reduce scope: tokenize, isolate"]
```

### SEC-M11. JCA/JCE and PKCS#11: what did you do, and what's the architect's takeaway? ✅
🎤 (~1 min) "Think of a bank vault where the teller never touches the master stamp—you slide the contract through a slot, the mechanism seals it inside, and it slides back out. At the IBM Java Technology Centre, I implemented that exact security model for **IBM Tivoli** using **PKCS#11**, the standard API for talking to HSMs and cryptographic tokens, integrated with **Java Cryptography Architecture and Extension** providers on **z/OS**. Every cryptographic operation ran inside hardware-backed providers, so private keys never left the HSM in clear text. The architect's rule is simple: never roll your own crypto. By programming against the provider model, your application holds handles rather than raw keys, keeping algorithms and hardware pluggable. That gives you algorithm agility—rotating keys or deprecating SHA-1 and RSA-1024 without rewriting business logic—the exact pattern behind AWS KMS, CloudHSM, and envelope encryption today."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["Java app"] --> JCA["JCA / JCE providers"]
    JCA --> P11["PKCS#11 provider"]
    P11 --> HSM["HSM: keys never leave device"]
    Take["Takeaway: abstract crypto behind an interface, keep keys in HSM / KMS"] -.-> JCA
```

### SEC-M12. Securing Kafka-based event-driven services ✅
🎤 (~1 min) "Securing an event stream is like securing a high-speed postal hub: locking the loading dock is not enough—you also seal every envelope and verify who can drop off or open each mailbag. On Kafka, we enforce TLS plus broker authentication using **mTLS or SASL/OAUTHBEARER** tied to the same central IdP, paired with strict **topic ACLs** so each service gets only producer-only or consumer-only rights and its own consumer group. Never put PII in keys, encrypt or tokenize sensitive payload fields, and enforce schema-registry access control. Finally, propagate an **event-level authorization context**—carrying the tenant and acting user in headers—so downstream consumers enforce rules independently. That matches my event-driven services on Kafka with OAuth2/JWT security and RBAC."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    P["Producer"] -->|"mTLS / SASL"| B["Kafka"]
    B --> ACL["Topic ACLs"]
    B --> Enc["Encryption in transit + at rest"]
    Sch["Schema + PII field encryption"] -.-> P
```

---

## Security: Advanced

### SEC-A1. Design an enterprise SSO and identity architecture for multiple apps and tenants
🎤 (~2 min) "An enterprise identity architecture works like an international airport: one central passport control verifies travelers once and hands out short-lived boarding passes that every gate trusts. We anchor on a central **IdP**—Keycloak, Okta, or Entra—for OIDC login, SAML for legacy apps, MFA, and conditional access. B2B customers connect via **per-tenant identity-provider brokering**, mapping their tenant directly from their corporate SSO. For clients, SPAs use Auth Code plus PKCE behind a **BFF**, mobile apps use Auth Code plus PKCE with system browsers, and server apps act as confidential clients. APIs act as resource servers validating JWTs by audience and scopes, while services use client credentials or mTLS plus token exchange for on-behalf-of calls. We keep tokens small with coarse roles and offload fine-grained decisions to a **policy engine** like OPA, Cedar, or OpenFGA. Finally, SCIM automates provisioning and deprovisioning from HR or customer directories alongside access reviews, session policies, single logout, multi-AZ IdP high availability, overlapping JWKS key rotation, and SIEM auditing."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Apps["Apps + tenants"] --> Broker["Identity broker (Keycloak / Okta)"]
    Broker --> Fed["Federation: SAML / OIDC to customer IdPs"]
    Broker --> Dir["Directory + MFA"]
    Broker --> Tok["Tokens with tenant + roles"]
```

### SEC-A2. Zero-trust architecture for microservices
🎤 (~1.5 min) "Traditional perimeter security is a castle with a moat—once someone crosses the drawbridge, they can roam any room. **Zero trust** assumes you can never trust the network, so every request must be authenticated and authorized. Every workload gets a cryptographic identity through **SPIFFE IDs or mesh certificates**, enforcing **mTLS everywhere** alongside mesh AuthorizationPolicies on every service-to-service path. User identity propagates end-to-end via token exchange, backed by **least-privilege** IAM, default-deny network policies, and short-lived credentials. At the edge, conditional access continuously verifies device posture and risk signals, while comprehensive telemetry feeds threat detection. And for high-sensitivity workloads, we segment blast radius completely—putting PCI workloads into their own namespace, account, or cluster."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Never["Never trust, always verify"] --> Id["Strong workload + user identity"]
    Id --> Seg["Micro-segmentation: network policies"]
    Seg --> Enc["mTLS everywhere"]
    Enc --> Pol["Least-privilege policy per call"]
    Pol --> Tel["Continuous telemetry"]
```

### SEC-A3. Threat modelling: how do you run it?
🎤 (~1 min) "Threat modelling is a fire drill on the blueprint before you pour a single drop of concrete—fixing a design flaw on paper costs hours, whereas fixing it in production costs fortunes. Starting from the design's data-flow diagram, I mark every **trust boundary** and walk **STRIDE** per element: Spoofing drives authentication, Tampering drives integrity and signatures, Repudiation drives audit trails, Information disclosure drives encryption and authorization, Denial of service drives rate limits and quotas, and Elevation of privilege drives authorization checks and least privilege. We rate each risk, turn mitigations into backlog items, and revisit the model whenever the design changes. For **AI features**, we expand the review to cover prompt injection, data poisoning, and over-privileged agents from the OWASP LLM Top 10."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    DFD["Draw data-flow diagram"] --> Th["STRIDE per element"]
    Th --> Rk["Rate risk"]
    Rk --> Mit["Mitigations as backlog + tests"]
    Mit --> Rev["Revisit on change"]
```

### SEC-A4. Securing a GenAI/LLM integration in an enterprise
🎤 (~1 min) "Integrating an enterprise LLM is like hiring a brilliant outside consultant: you give them a private conference room, redact client names from the briefing packet, and forbid them from carrying your notes to their next job. Traffic travels over **private endpoints** with zero public egress and contractual **no-training-on-our-data** terms. Before prompts or embeddings leave our boundary, we apply PII redaction and tenant-scoped retrieval. Input and output **guardrails** handle prompt-injection detection, content filtering, and schema validation. Agents operate strictly with the **user's delegated permissions** via token exchange, governed by a policy engine and human approval for destructive actions—backed by hashed or encrypted prompt and response audits, an approved-model inventory, and the patterns in `genai/05_sidecar_pattern_ai_governance.md`."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    User["User prompt"] --> Gw["LLM gateway: authn, PII redaction, rate limit"]
    Gw --> Pol["Prompt-injection + policy filters"]
    Pol --> LLM["Model (private endpoint)"]
    LLM --> Out["Output filter + citations"]
    Gw --> Aud["Audit log, no training on data"]
```

### SEC-A5. A security decision you'd make differently ✅
🎤 (~1 min) "The riskiest security shortcuts never look reckless on day one—they look like harmless developer convenience until a review forces you to pay the interest. Early in one project, we stored the SPA's tokens in `localStorage` for speed; after a security review, we moved to a **BFF with httpOnly cookies**. On another project, services shared a single client credential for convenience, which worsened auditability and blast radius; today I enforce one client per service plus **token exchange** for user context. And in **getConsenso**, I would introduce Postgres **RLS** much earlier as an unbreakable database backstop to application-level tenant filtering."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Past["Past security shortcut"] --> Risk["Late threat modelling, long-lived keys"]
    Risk --> Now["Now: shift-left scans, short-lived creds, review gates"]
```

### SEC-A6. Data protection: tokenization vs encryption vs masking?
🎤 (~45 s) "Protecting sensitive data is not one lock—it is matching the protection to the data classification. **Encryption** is reversible with a key and secures data at rest and in transit. **Tokenization** swaps the real value for a token backed by a secure vault, removing downstream systems from compliance scope such as PCI. **Masking** reveals only partial values like `****1234` for screens or logs. **Hashing** is one-way, using a salt or HMAC so you can match values without storing the raw secret. In production, you combine all four deliberately."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Data["Sensitive field"] --> T["Tokenization: swap with token, vault holds value"]
    Data --> E["Encryption: reversible with key"]
    Data --> M["Masking: irreversible display"]
    T --> Scope["Shrinks compliance scope"]
```

---

## §LIB: Authentication & security libraries cheat sheet

| Layer | Library / product | Use |
|---|---|---|
| Java resource server | **Spring Security OAuth2 Resource Server** (Nimbus JOSE + JWT under the hood) | JWT/opaque token validation, scopes → authorities |
| Java OAuth2 client | **Spring Security OAuth2 Client** | Login (OIDC), client credentials, token exchange (6.3+), token relay |
| Own authorization server | **Spring Authorization Server** | When you must host OAuth2/OIDC yourself (prefer a product IdP) |
| JWT low-level | **Nimbus JOSE + JWT**, **jjwt**, Auth0 java-jwt | Custom signing/validation (avoid unless needed) |
| Gateway | **Spring Cloud Gateway** (TokenRelay filter), Kong/Apigee/AWS API Gateway JWT authorizers | Edge validation |
| Keycloak | Use standard Spring Security OIDC (Keycloak's Java adapters are deprecated) | — |
| Policy engines | **OPA** (Rego), **AWS Cedar / Verified Permissions**, **OpenFGA/SpiceDB** (ReBAC), Spring `@PreAuthorize` | Fine-grained authorization |
| React / SPA | **oidc-client-ts / react-oidc-context**, **@azure/msal-react**, **@auth0/auth0-react**, **AWS Amplify Auth** | PKCE flows in the browser (prefer BFF) |
| Next.js / Node | **Auth.js (NextAuth)**, **openid-client**, **passport** strategies, **jose** | OIDC in Node/Next (getConsenso-style stack) |
| Crypto | **JCA/JCE providers**, **Bouncy Castle**, **PKCS#11 (SunPKCS11)**, AWS KMS / CloudHSM SDKs | Keys, signing, HSM integration |
| Secrets | **Spring Cloud Vault**, AWS Secrets Manager + CSI driver | Runtime secret injection |
| Scanning | OWASP Dependency-Check, Snyk, Trivy, gitleaks, SonarQube | CI security gates |

🎤 (~45 s) "In Java I stay on **Spring Security** for both resource server and client, because it handles JWKS rotation, validation and authority mapping correctly, and I avoid hand-rolled JWT parsing. In the browser I prefer a **BFF** so tokens never reach JavaScript. Where needed, oidc-client-ts or MSAL implement PKCE. For fine-grained rules, a policy engine keeps authorization out of tokens and out of scattered `if` statements."
