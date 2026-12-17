# Cloud-Native Infrastructure, Kubernetes & Object Storage
### Master Architecture Guide for Senior & Principal Interviews

---

## 1. Kubernetes (K8s) Architecture & Networking Primitives

Before containers had orchestration, deploying software across a fleet felt like hand-herding fragile pets onto individual servers. Kubernetes (K8s) changed that by becoming the industry-standard orchestrator for automating the deployment, scaling, and operational lifecycle of containerized workloads. Its power comes from declarative reconciliation: control-plane components continuously drive cluster state toward what you specified, while networking primitives like Services and Ingress abstract ephemeral pod IPs into stable endpoints. The real trade-off for leadership is straightforward—you accept meaningful control-plane and networking complexity upfront in exchange for portable, self-healing infrastructure across any cloud.

```
+---------------------------------------------------------------------------------------------------+
| KUBERNETES CONTROL PLANE & WORKER NODE ARCHITECTURE                                               |
|                                                                                                   |
| [ CONTROL PLANE / MASTER NODES ]                                                                  |
| ┌───────────────────────────────────────────────────────────────────────────────────────────────┐ |
| │  [ kube-apiserver ] (REST API & Auth Hub) ◄──► [ etcd ] (Raft-based Distributed State Store)   │ |
| │           ▲                                                                                   │ |
| │           ├──► [ kube-scheduler ] (Assigns Unscheduled Pods -> Best Worker Node)              │ |
| │           └──► [ kube-controller-manager ] (Deployment, ReplicaSet, Node Lifecycle Loops)    │ |
| └───────────────────────────────────────────────┬───────────────────────────────────────────────┘ |
|                                                 │                                                 |
| ┌───────────────────────────────────────────────┴───────────────────────────────────────────────┐ |
| │ [ WORKER NODE ]                                                                               │ |
| │  - [ kubelet ] (Agent that communicates with API Server & drives Container Runtime CRI)       │ |
| │  - [ kube-proxy ] (Manages iptables / IPVS packet forwarding rules for Services)             │ |
| │  - [ Pod 1 (App Container) ]   [ Pod 2 (App Container + Envoy Sidecar) ]                      │ |
| └───────────────────────────────────────────────────────────────────────────────────────────────┘ |
+---------------------------------------------------------------------------------------------------+
```

### Kubernetes Service Networking & Traffic Routing

```
+---------------------------------------------------------------------------------------------------+
| SERVICE NETWORKING TAXONOMY                                                                       |
|                                                                                                   |
| 1. ClusterIP (Default):                                                                           |
|    - Internal Virtual IP accessible ONLY within the K8s cluster.                                  |
|    - Load-balances across healthy matching Pod endpoints via kube-proxy iptables/IPVS.           |
|                                                                                                   |
| 2. NodePort:                                                                                      |
|    - Exposes service on a static high port (30000 - 32767) on EVERY worker node's physical IP.    |
|                                                                                                   |
| 3. LoadBalancer:                                                                                  |
|    - Provisions external Cloud Provider Load Balancer (AWS NLB/ALB, GCP Cloud LB) pointing to node|
|                                                                                                   |
| 4. Ingress Controller (Nginx / Traefik / Envoy / AWS ALB Controller):                             |
|    - Single entrypoint L7 reverse proxy managing TLS termination, path routing (`/api` vs `/app`)|
|      and virtual host name routing across internal ClusterIP services.                            |
+---------------------------------------------------------------------------------------------------+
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

## 2. Service Mesh Architecture: Istio & Envoy Sidecars

Most engineering teams start by baking retries and security straight into microservice code—and six months later, nobody can upgrade a library without breaking production. When hundreds of microservices talk over internal networks, cross-cutting concerns like Mutual TLS encryption, circuit breaking, distributed tracing, and retries quickly pollute business logic. A Service Mesh like Istio solves this by pairing each service with an Envoy sidecar proxy that intercepts network traffic out-of-process. As an architect, you pick this pattern to decouple infrastructure policy from application teams, trading a tiny bit of sidecar CPU and hop latency for uniform, language-agnostic reliability.

```
+---------------------------------------------------------------------------------------------------+
| SERVICE MESH SIDECAR PATTERN (ENVOY PROXY)                                                        |
|                                                                                                   |
|   [ Pod: Order Service ]                               [ Pod: Payment Service ]                   |
| ┌─────────────────────────┐                         ┌─────────────────────────┐                   |
| │ [ Order App Container ] │                         │[ Payment App Container ]│                   |
| │         │               │                         │            ▲            │                   |
| │         ▼ Localhost     │                         │            │ Localhost  │                   |
| │ ┌─────────────────────┐ │     Encrypted mTLS      │ ┌─────────────────────┐ │                   |
| │ │ Envoy Sidecar Proxy │ │ ──────────────────────► │ │ Envoy Sidecar Proxy │ │                   |
| │ └─────────────────────┘ │ (Auto Retry, Trace ID,  │ └─────────────────────┘ │                   |
| └─────────────────────────┘  Rate Limit, Metrics)   └─────────────────────────┘                   |
|                                                                                                   |
| * Transparent to application code. Provides Zero-Trust security and end-to-end telemetry.        |
+---------------------------------------------------------------------------------------------------+
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant SvcA as Order Service Pod
    participant EnA as Envoy Sidecar A
    participant EnB as Envoy Sidecar B
    participant SvcB as Ledger Service Pod
    SvcA->>EnA: Plain HTTP localhost:8080
    EnA->>EnB: mTLS 1.3 with SPIFFE X.509 SVID
    Note over EnA,EnB: Auto-rotated 24h certs and L7 AuthorizationPolicy
    EnB->>SvcB: HTTP with X-Forwarded-Client-Cert
    SvcB-->>SvcA: 200 OK over mTLS tunnel
```

---

## 3. Object Storage Deep Dive: AWS S3, GCP Cloud Storage & Erasure Coding

When executives ask why we do not just put media files on a network drive, I point to a single number: eleven nines of durability, or 99.999999999%. Object storage systems like AWS S3 and GCP Cloud Storage are built to hold petabytes of unstructured binary objects—images, videos, backups, and machine learning checkpoints—over flat HTTP APIs. Instead of wasting massive disk space on brute-force full copies, they use erasure coding to slice objects into parity shards across failure domains. You accept slightly higher CPU and rebuild math in exchange for planet-scale durability at a fraction of block-storage cost.

```
+---------------------------------------------------------------------------------------------------+
| ERASURE CODING IN DISTRIBUTED OBJECT STORAGE (REED-SOLOMON 8+4 CONFIGURATION)                     |
|                                                                                                   |
| Original File (800MB)                                                                             |
| ┌────────┬────────┬────────┬────────┬────────┬────────┬────────┬────────┐                         |
| │ Chunk1 │ Chunk2 │ Chunk3 │ Chunk4 │ Chunk5 │ Chunk6 │ Chunk7 │ Chunk8 │ (8 Data Chunks, 100MB)  |
| └────────┴────────┴────────┴────────┴────────┴────────┴────────┴────────┘                         |
|                                        │                                                          |
|                                        ▼ Reed-Solomon Parity Matrix Calculation                   |
| ┌────────┬────────┬────────┬────────┐                                                             |
| │Parity 1│Parity 2│Parity 3│Parity 4│ (4 Parity Chunks, 100MB)                                    |
| └────────┴────────┴────────┴────────┘                                                             |
|                                                                                                   |
| * All 12 chunks are written across 12 independent failure domains (Separate Racks / Datacenters). |
| * Durability Guarantee: The system can SURVIVE THE LOSS OF ANY 4 DRIVES/RACKS SIMULTANEOUSLY      |
|   without losing a single byte of customer data!                                                  |
| * Storage Overhead: 12 / 8 = 1.5x (50% overhead) vs 3.0x (200% overhead) for 3-way replication!   |
+---------------------------------------------------------------------------------------------------+
```

### High-Scale S3 Upload Patterns: Presigned URLs & Multipart Uploads

1. **Multipart Upload ($> 100\text{MB}$ Objects)**:
   - Client splits large file into $5\text{MB} - 50\text{MB}$ parts.
   - Uploads parts in parallel across multiple worker threads.
   - Failed parts retry independently without re-uploading the entire multi-gigabyte file.
2. **Direct-to-S3 Uploads via Presigned URLs (Bypassing App Servers)**:
   - Application server authenticates user and generates a time-limited cryptographically signed URL (`s3.getSignedUrlPromise('putObject', ...)`).
   - Client uploads raw media bytes **directly from browser/mobile to S3 bucket**.
   - Preserves application server CPU, RAM, and network bandwidth.

#### Visual Architecture / Flow

```mermaid
flowchart LR
    DAU["1. DAU & Actions/Day"] -->|"Peak = 3x Avg"| QPS["2. Avg & Peak QPS (div 86,400)"]
    QPS -->|"x Payload Bytes"| BW["3. Network Ingress/Egress Gbps"]
    DAU -->|"x Retention Days x 3x Replicas"| Disk["4. Total Storage TB + RAM 20% Hot Cache"]
```

---

## 4. Cloud Native Super-Databases: Google Spanner vs AWS DynamoDB

```
+---------------------------------------------------------------------------------------------------+
| GOOGLE SPANNER TRUETIME & EXTERNAL CONSISTENCY                                                    |
|                                                                                                   |
| The Hard Problem in Distributed Systems: Physical clocks drift (NTP skew ±100ms - 500ms).         |
| Google Spanner Solution: TrueTime API backed by GPS Receivers + Atomic Clocks in every DC!        |
|                                                                                                   |
| TrueTime.now() returns time interval: [ t.earliest, t.latest ] where uncertainty ε <= 7ms.        |
| Commit Wait Rule: Spanner waits 2 * ε before committing a transaction.                            |
| Result: Globally Linearizable (Serializable) ACID transactions across continents without locking! |
+---------------------------------------------------------------------------------------------------+
```

### AWS vs GCP Distributed Cloud Services Comparison

| Functional Area | AWS Ecosystem | Google Cloud Platform (GCP) |
| :--- | :--- | :--- |
| **Distributed NoSQL** | DynamoDB (Single-table, Partition Keys, Global Secondary Indexes). | Cloud Bigtable (HBase API, Petabyte analytics/IoT). |
| **Global NewSQL** | Amazon Aurora Multi-Master / Global Database. | Cloud Spanner (TrueTime, Distributed Global ACID). |
| **Data Warehouse** | Amazon Redshift (Columnar, MPP). | BigQuery (Serverless, Dremel, Capacitor Storage). |
| **Event Streaming** | Amazon Kinesis Data Streams. | Cloud Pub/Sub (Global routing, automatic partition autoscaling). |
| **Serverless Compute** | AWS Lambda. | Cloud Run (Container-based, automatic 0-to-N scale). |

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Need{"Access Pattern?"}
    Need -->|"Complex Joins + ACID Money"| SQL["PostgreSQL / Aurora"]
    Need -->|"Predictable Key-Value / Single-Digit ms Scale"| NoSQL["DynamoDB / Cassandra"]
    Need -->|"Global Multi-Region ACID"| NewSQL["CockroachDB / Spanner"]
```
