# 08: AWS, Cloud-Native, Kubernetes/OpenShift & DevOps (Basic → Advanced)

> JD: *"Hands-on experience scaling production workloads on Cloud (AWS/Azure/GCP); cloud-native development; collaborate with DevOps."* Resume: AWS, Docker, Kubernetes, OpenShift, GitHub Actions, Harbor, Prometheus, Grafana, OpenTelemetry, CloudWatch, Vercel/Railway/VPS.
> GenAI-specific AWS architecture: [genai/04_aws_specific_genai_architecture.md](../genai/04_aws_specific_genai_architecture.md).

| Level | Questions |
|---|---|
| Basic | B1–B10 |
| Medium | M1–M14 |
| Advanced | A1–A7 |

---

## Basic

### B1. Regions, AZs, and why they matter?
🎤 "Think of an AWS **region** as a geographic city and **availability zones** as separate neighborhoods wired to independent power and networking. Each AZ comprises one or more isolated data centers, so designing for high availability means spreading workloads across **at least 2–3 AZs**. You expand across multiple regions for disaster recovery, lower latency, or data residency. The architectural rule of thumb is knowing which AWS services are regional out of the box—like S3 and DynamoDB—versus zonal building blocks like EC2 and EBS that you must deliberately distribute."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Reg["Region: geography + data residency"] --> AZ1["AZ-a"]
    Reg --> AZ2["AZ-b"]
    Reg --> AZ3["AZ-c"]
    AZ1 --> HA["Multi-AZ = high availability"]
    AZ2 --> HA
    AZ3 --> HA
```

### B2. EC2 vs ECS vs EKS vs Fargate vs Lambda: when?
🎤 "Choosing AWS compute is choosing how much operational plumbing you want to own. Pick **Lambda** for event-driven, spiky jobs ≤15 minutes with zero ops—watching cold starts and per-invocation cost at steady high load. Pick **ECS/Fargate** as the simplest container platform without managing Kubernetes. Choose **EKS** when you need Kubernetes portability, operators, Helm, service mesh, or a multi-cloud strategy—or **ROSA** if the organization standardizes on OpenShift, as our scheduler did. Reserve EC2 for full OS control, specialized hardware, or legacy workloads."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Q{"Workload"} -->|"Full control, legacy"| EC2["EC2"]
    Q -->|"Simple containers on AWS"| ECS["ECS (+ Fargate)"]
    Q -->|"Kubernetes ecosystem"| EKS["EKS"]
    Q -->|"No servers to manage"| Far["Fargate"]
    Q -->|"Event-driven, short"| Lam["Lambda"]
```

### B3. RDS vs Aurora vs DynamoDB?
🎤 "Choosing an AWS database balances relational flexibility against predictable scale. **RDS** gives you familiar, cost-effective managed Postgres, MySQL, and other engines. Step up to **Aurora** for demanding relational workloads: its cloud-native storage replicates six ways across three AZs with faster failover, up to 15 read replicas, Global Database, and Serverless v2. Pick **DynamoDB** for serverless key-value and document workloads needing single-digit-millisecond latency at any scale, knowing the trade-off is strict access-pattern-first modelling and limited ad-hoc queries."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    RDS["RDS: managed Postgres/MySQL"] --> A["Standard relational"]
    Aur["Aurora: faster, 6-way storage, replicas"] --> B["High-scale relational"]
    DDB["DynamoDB: key-value, single-digit ms at any scale"] --> C["Known access patterns"]
```

### B4. S3 storage classes and lifecycle?
🎤 "S3 is like a smart warehouse that automatically moves files from the front counter to deep cold storage as access cools. Keep active data in **Standard**, use **Intelligent-Tiering** for unknown access patterns, move infrequent files to Standard-IA or One Zone-IA, and archive in **Glacier** Instant, Flexible, or Deep Archive using lifecycle rules that transition and expire objects. Around that, enforce versioning, **Object Lock** for WORM compliance, SSE-KMS encryption, Block Public Access, and bucket policies requiring TLS."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Std["S3 Standard"] --> IA["Standard-IA / Intelligent-Tiering"]
    IA --> Gl["Glacier Instant / Flexible"]
    Gl --> Deep["Deep Archive"]
    LC["Lifecycle rules + versioning + Object Lock"] -.-> Std
```

### B5. VPC fundamentals?
🎤 "A VPC is your private network per region, zoned like a secure campus. **Public subnets** route to an internet gateway and hold load balancers; **private subnets** run applications reaching outbound through one NAT gateway per AZ for high availability; and isolated data subnets house databases. Stateful instance-level security groups act as your primary firewall alongside stateless subnet-level NACLs. Add **VPC endpoints**—gateway endpoints for S3 and DynamoDB, plus PrivateLink interface endpoints for other services—to keep traffic off the internet, and use Transit Gateway to connect many VPCs and on-prem."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    VPC["VPC 10.0.0.0/16"] --> Pub["Public subnets: ALB, NAT"]
    VPC --> Priv["Private subnets: app"]
    VPC --> Data["Isolated subnets: DB"]
    Pub --> IGW["Internet Gateway"]
    Priv --> NAT["NAT / VPC endpoints"]
    SG["Security groups (stateful) + NACLs"] -.-> Priv
```

### B6. IAM: users, roles, policies?
🎤 "Think of IAM as temporary hotel keycards rather than permanent master keys. Policies are JSON permission documents, while **roles** are assumable identities issuing temporary credentials for workloads and federated humans. That is why we avoid IAM users with long-lived access keys. Enforce **least privilege** using conditions, permission boundaries, and organization-level **SCPs** as non-negotiable guardrails."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    User["User / federated identity"] --> Role["Assume IAM role (STS, temp creds)"]
    Role --> Pol["Policies: least privilege"]
    Pol --> Res["AWS resources"]
    Svc["Workloads use roles, never access keys"] -.-> Role
```

### B7. Load balancers: ALB vs NLB vs API Gateway?
🎤 "AWS gives you three distinct front doors depending on protocol and governance needs. **ALB** handles Layer 7 HTTP routing by path or host, WebSockets, gRPC, OIDC authentication, and WAF integration. **NLB** operates at Layer 4 TCP and UDP for ultra-low latency, static IPs, and PrivateLink. **API Gateway** serves as a managed API front door with throttling, API keys, usage plans, authorizers, and direct Lambda integration—ideal for serverless and partner APIs, though watch per-request cost at very high volume."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Q{"Traffic type"} -->|"HTTP/HTTPS, path routing, WAF"| ALB["ALB (L7)"]
    Q -->|"TCP/UDP, static IP, extreme throughput"| NLB["NLB (L4)"]
    Q -->|"Managed API: auth, throttling, usage plans"| AGW["API Gateway"]
```

### B8. Docker best practices?
🎤 "A production Docker image is like a carry-on bag packed for security screening: lean, locked, and containing zero secrets. Use **multi-stage builds** with minimal bases like distroless, Alpine, or `jlink` runtimes for Java. Run one process per container as a **non-root user** with a read-only filesystem where possible, pinning versions and digests. Keep secrets out of layers, add `.dockerignore` and healthchecks, and order layers for caching—dependencies before code, or Spring Boot layered jars. Finally, enforce **image scanning** and signing in your registry, just as I did with **Harbor**."

```dockerfile
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
RUN ./mvnw -q -DskipTests package && java -Djarmode=tools -jar target/app.jar extract --layers --launcher --destination extracted

FROM gcr.io/distroless/java21-debian12:nonroot
WORKDIR /app
COPY --from=build /app/extracted/dependencies/ ./
COPY --from=build /app/extracted/spring-boot-loader/ ./
COPY --from=build /app/extracted/snapshot-dependencies/ ./
COPY --from=build /app/extracted/application/ ./
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Build["Multi-stage build"] --> Slim["Minimal base, non-root"]
    Slim --> Layer["Layer caching order"]
    Layer --> Scan["Scan + sign"]
    Scan --> Pin["Pin digests, no latest"]
```

### B9. Kubernetes core objects?
🎤 "Kubernetes becomes intuitive when you group its objects into four jobs. To run workloads, a **Pod** wraps one or more containers, a **Deployment** manages replicas and rolling updates, a **StatefulSet** keeps stable identity and storage, a **DaemonSet** runs one pod per node, and Job or CronJob handles batch runs. Services provide stable virtual IPs and DNS, while Ingress, OpenShift Routes, or Gateway API handle external routing. ConfigMaps and Secrets supply configuration, while HPA, PDB, NetworkPolicy, ServiceAccount with RBAC, and Namespaces govern scaling, availability, and isolation."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Dep["Deployment"] --> RS["ReplicaSet"] --> Pod["Pods"]
    Svc["Service"] --> Pod
    Ing["Ingress"] --> Svc
    CM["ConfigMap / Secret"] --> Pod
    HPA["HPA"] --> Dep
    PVC["PVC"] --> Pod
```

### B10. What's CI/CD, and what's in your pipeline? ✅
🎤 "A strong CI/CD pipeline is an automated quality tollbooth: flawed changes stop early, and verified artifacts advance without manual guesswork. In **CI**, every pull request runs builds, unit and Testcontainers integration tests, static analysis, **coverage thresholds**, contract and breaking-change checks, and dependency plus image security scans—mirroring my **OpenHands** work enforcing Jest and JUnit 5 coverage thresholds and dependency scanning before merge. In **CD**, we build and sign an immutable image once, push it to the registry, and promote it dev to staging to prod via ArgoCD GitOps or pipeline stages with smoke tests, canary analysis, and one-click rollback."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Commit"] --> Build["Build + unit tests"]
    Build --> Sec["SAST + SCA + image scan"]
    Sec --> Img["Push signed image"]
    Img --> Dev["Deploy dev (GitOps)"]
    Dev --> Test["Integration + smoke"]
    Test --> Prod["Promote with approval + canary"]
```

---

## Medium

### M1. Design a highly available 3-tier Java application on AWS
🎤 (~1.5 min) "Imagine a three-tier skyscraper built to keep serving even if an entire city block loses power. At the **edge**, Route 53 routes into CloudFront—serving static React assets from S3 with OAC and caching safe API responses—guarded by AWS WAF and Shield. In the API tier, an **ALB across 3 AZs** or API Gateway for partner APIs fronts Spring Boot services on EKS or ECS Fargate, backed by HPA, Karpenter or cluster autoscaler, PDBs, and AZ topology spread. In the data tier, **Aurora PostgreSQL Multi-AZ** sits behind RDS Proxy for connection pooling, alongside Multi-AZ cluster-mode ElastiCache Redis, 3-AZ MSK with RF=3, and S3 for documents. Security relies on private subnets, VPC endpoints, pod IRSA, Secrets Manager, and KMS everywhere, while CloudWatch and ADOT OpenTelemetry feed X-Ray or Managed Prometheus and Grafana. For DR, Aurora Global Database or cross-region snapshots, S3 CRR, and **Terraform deployed via GitHub Actions with OIDC** recreate the full stack cleanly."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    U["Users"] --> CF["CloudFront + WAF"]
    CF --> ALB["ALB across 3 AZs"]
    ALB --> App["Java app tier (ASG / EKS, multi-AZ)"]
    App --> Cache["ElastiCache"]
    App --> DB[("Aurora Multi-AZ + replicas")]
    App --> Q["SQS / MSK"]
```

### M2. EKS vs ROSA vs ECS: how would you advise a client? ✅
🎤 (~1 min) "Choosing a container platform is not a feature checklist—it is matching operational complexity to the team paying the bill. I advise **ECS/Fargate** when a client wants containers with minimal platform engineering and is committed to AWS. I choose **EKS** when they have a platform team and need Kubernetes portability, operators, Helm, or multi-cloud skills. And I recommend **ROSA** when they already run OpenShift on-prem, which was our exact situation: developers kept Routes, BuildConfigs, operators, and built-in SCC security alongside Red Hat support, enabling a smoother lift-and-shift of our scheduler. The real decision hinges on team skills, existing investment, compliance and support, and **total cost including people**—not just node prices."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Q{"Client context"} -->|"Kubernetes skills, portability, ecosystem"| EKS["EKS"]
    Q -->|"Already OpenShift, enterprise support"| ROSA["ROSA"]
    Q -->|"Simplicity, AWS-only, small team"| ECS["ECS / Fargate"]
```

### M3. SQS vs SNS vs EventBridge vs MSK vs Kinesis?
🎤 (~1 min) "AWS messaging services look similar until you ask how events are routed, retained, and replayed. Use **SQS**—standard or FIFO—as queues for straightforward decoupling and buffering. Pair **SNS** with multiple SQS queues whenever one publisher needs pub/sub fan-out. Choose **EventBridge** as an event bus with content-based routing rules, SaaS integrations, a schema registry, and archive-and-replay. Pick **MSK** as a managed Kafka event backbone for stream processing, CDC, and replay—the clear choice when migrating existing Kafka workloads like ours. Finally, use Kinesis Data Streams for AWS-native shard-based streaming when you want simpler ops than Kafka and need fewer ecosystem tools."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Need{"Messaging need"} -->|"Queue, one consumer, DLQ"| SQS["SQS"]
    Need -->|"Fan-out pub/sub"| SNS["SNS"]
    Need -->|"Event routing + SaaS + schedules"| EB["EventBridge"]
    Need -->|"Replay, ordering, throughput"| MSK["MSK (Kafka)"]
    Need -->|"Real-time ingest, shards"| KIN["Kinesis"]
```

### M4. Autoscaling on Kubernetes and AWS?
🎤 (~1 min) "Autoscaling is like staffing a restaurant: if you wait until the lobby overflows to call in cooks, guests are already leaving. On Kubernetes, **HPA** scales pods on CPU, memory, or better yet, custom metrics like requests per second and latency, while **KEDA** scales reactively on Kafka lag, SQS queue depth, or cron. VPA provides right-sizing recommendations, and **Karpenter** handles cluster scaling by spinning up right-sized nodes fast and leveraging Spot. None of this works without accurate resource requests so the scheduler and HPA make sound decisions. Always measure **scale-up latency against traffic spikes**, and pre-scale ahead of predictable surges like our morning booking rush."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Load["Load"] --> HPA["HPA / KEDA: pods"]
    HPA --> Pend["Pods pending"]
    Pend --> Karp["Karpenter / Cluster Autoscaler: nodes"]
    ASG["EC2 ASG target tracking"] -.-> Karp
```

### M5. AWS cost optimization levers?
🎤 (~1 min) "Cloud cost optimization is not a panic exercise after the bill arrives—it is an engineering discipline built into every architecture decision. Start by **right-sizing** with Compute Optimizer and VPA, then move Java workloads onto **Graviton ARM instances** for 20–40% better price-performance. Cover steady baselines with **Savings Plans or Reserved Instances**, and let Karpenter manage Spot interruptions for stateless and batch tiers. Auto-scale down off-peak, switch gp2 to gp3, enforce S3 lifecycle tiers, delete idle resources, and cache to shrink database sizes. Trim cross-AZ and NAT data transfer with VPC endpoints, and **tag everything** for FinOps showback so teams own their architectural cost."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Cost["Cost levers"] --> Right["Right-size + Graviton"]
    Cost --> Spot["Spot for stateless"]
    Cost --> SP["Savings Plans for baseline"]
    Cost --> Tier["Storage tiering + endpoints"]
    Cost --> Sched["Scale down off-hours"]
```

### M6. Terraform vs CloudFormation vs CDK?
🎤 (~45 s) "Choosing Infrastructure as Code is balancing ecosystem breadth against AWS-native simplicity. **Terraform** gives you multi-cloud reach, a huge provider ecosystem, and mature modules, with the trade-off of managing remote state via S3 and DynamoDB locking. **CloudFormation** is AWS-native with no state to manage and built-in drift detection, though it can lag new features. **CDK** lets developers write TypeScript or Java that synthesizes to CloudFormation for richer abstractions. Across multi-account and multi-cloud estates, I default to Terraform using reusable modules, policy-as-code checks like Checkov or OPA, and plan reviews in every pull request."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Need["Choose IaC tool"] --> Q1{"Multi-cloud or SaaS providers?"}
    Q1 -->|"Yes"| TF["Terraform / OpenTofu: HCL, state, huge module ecosystem"]
    Q1 -->|"AWS only"| Q2{"Team prefers code or declarative?"}
    Q2 -->|"Real languages, loops, tests"| CDK["AWS CDK: synthesizes to CloudFormation"]
    Q2 -->|"Plain declarative, no state to manage"| CFN["CloudFormation: native rollback, StackSets"]
    TF --> Gov["Add policy-as-code + remote state + drift detection"]
    CDK --> Gov
    CFN --> Gov
```

### M7. GitHub Actions to AWS securely? ✅
🎤 (~1 min) "Think of **OIDC federation** like a diplomat's single-entry visa instead of handing out a permanent house key. Long-lived AWS keys sitting in repository secrets are a breach waiting to happen, so we eliminate them completely. When a GitHub Actions workflow runs, GitHub issues a short-lived OIDC token that assumes an AWS IAM role—and the role's trust policy strictly locks it to a specific repository, branch, or environment. From there, we layer **defense in depth**: pin third-party actions by immutable commit SHA so nobody can hijack a tag, enforce least-privilege roles per environment, and require human reviewers on protected production environments. Finally, we run gitleaks and dependency scanning on every build, and sign and attest artifacts with **Sigstore and cosign** so only verified code ever reaches production."

```yaml
permissions: { id-token: write, contents: read }
jobs:
  deploy:
    environment: prod
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: aws-actions/configure-aws-credentials@v4
        with:
          role-to-assume: arn:aws:iam::111122223333:role/gha-deploy-prod
          aws-region: ap-south-1
      - run: ./scripts/deploy.sh   # e.g. update image tag in GitOps repo, ArgoCD syncs
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant GH as GitHub Actions
    participant OIDC as GitHub OIDC
    participant STS as AWS STS
    participant AWS
    GH->>OIDC: Request token
    GH->>STS: AssumeRoleWithWebIdentity
    STS-->>GH: Short-lived creds
    GH->>AWS: Deploy (least-privilege role)
```

### M8. Deployment strategies: rolling vs blue-green vs canary?
🎤 (~1 min) "Choosing a deployment strategy is like deciding how to remodel a busy restaurant without closing for dinner. With a **rolling deployment**, you swap out pods gradually. It costs nothing extra, but old and new versions serve live traffic side by side, so your APIs must stay backward-compatible. **Blue-green** builds an identical second environment and flips the switch all at once. You get instant rollback, at the trade-off of double infrastructure cost during the cutover. **Canary releases** give you the lowest risk: you route a sliver of traffic—say 5%, then 25%, then 100%—using Argo Rollouts, Flagger, App Mesh, or ALB weighted target groups while automated checks watch error rates and latency. Whichever you pick, **feature flags** decouple deployment from release, and database schemas always follow the **expand–contract** pattern."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    R["Rolling: replace gradually"] --> Rs["Cheap, slower rollback"]
    BG["Blue-green: two full envs, switch"] --> Bs["Fast rollback, 2x cost"]
    Ca["Canary: small % + metrics"] --> Cs["Safest, needs good telemetry"]
```

### M9. Kubernetes probes and graceful shutdown? ✅
🎤 (~1 min) "Think of Kubernetes probes like a hospital triage system: you don't perform CPR on a patient who is just waking up from anesthesia. That is what the **startup probe** solves—it shields slow-starting JVMs so liveness doesn't kill them mid-boot. Once running, **readiness** acts as the traffic gate: fail it during warm-up or when a critical dependency drops so Kubernetes stops sending requests. **Liveness** is strictly for restarting a deadlocked process—never check external databases in liveness, or a momentary DB blip triggers a cluster-wide restart storm. During **graceful shutdown**, SIGTERM flips readiness to false, a short `preStop` sleep absorbs endpoint propagation lag, Spring's `server.shutdown=graceful` drains in-flight HTTP calls, Kafka consumers commit and close, and in our Quartz scheduler we enabled `waitForJobsToCompleteOnShutdown`—all cleanly inside `terminationGracePeriodSeconds`."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant K as kubelet
    participant LB as Load balancer
    participant P as Pod
    K->>LB: Pod terminating (deregister)
    K->>P: preStop sleep, then SIGTERM
    P->>P: Readiness false, drain in-flight
    P-->>K: Exit within grace period
    Note over P: Liveness never checks dependencies
```

### M10. Observability stack on AWS vs self-managed? ✅
🎤 (~1 min) "Choosing between self-managed and AWS-managed observability is the classic **rent-versus-own trade-off**. On **getConsenso** and OpenShift, I ran a self-managed stack: Prometheus, Grafana, Loki, and Tempo or Jaeger wired up with OpenTelemetry. You get complete control and predictable unit costs, but you own every upgrade, retention policy, and outage. On AWS, you trade that operational toil for managed services: **CloudWatch** for logs, metrics, alarms, and Application Signals, **X-Ray** for tracing, plus Amazon Managed Prometheus and Managed Grafana. The bridge between both worlds is the **ADOT collector**. By instrumenting every service with **OpenTelemetry and Micrometer** from day one, telemetry stays completely portable—so we can swap backends between self-managed and AWS without rewriting a single line of application code."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    A["Apps (OTel)"] --> Aws["AWS: CloudWatch, X-Ray, Managed Prometheus/Grafana"]
    A --> Self["Self-managed: Prometheus, Loki, Tempo, Grafana"]
    Aws --> Pro["Less ops, per-use cost"]
    Self --> Con["Control + portability, more ops"]
```

### M11. Handling configuration and secrets on EKS?
🎤 (~45 s) "Good configuration hygiene on EKS works like a hotel safe: separate the public directory from the vault. Non-secret configuration lives in version-controlled **ConfigMaps** deployed via GitOps, so every change is audited and repeatable. Actual secrets—API keys, database passwords—never touch Git. Instead, we use the **Secrets Store CSI Driver** or External Secrets Operator to sync them dynamically from AWS Secrets Manager or Parameter Store, backed by **KMS envelope encryption** for Kubernetes secrets at rest. For AWS API permissions, pods authenticate via **IRSA or EKS Pod Identity**, eliminating static credentials altogether. And for runtime toggles that change faster than a deployment, we externalize feature flags to **AWS AppConfig** so teams can flip behavior safely without restarting a single pod."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Cfg["ConfigMap: non-secret config"] --> Pod["Pod"]
    SM["Secrets Manager / Vault"] --> ESO["External Secrets Operator (IRSA)"]
    ESO --> K8s["K8s Secret"] --> Pod
    Seal["GitOps: SOPS / Sealed Secrets, never plaintext in Git"] -.-> K8s
```

### M12. Multi-account strategy (landing zone)?
🎤 (~1 min) "Building everything inside one AWS account is like putting every tenant of an office building on one shared circuit breaker—one mistake trips the entire floor. An **account boundary** is AWS's strongest blast-radius and billing isolation primitive. Using **AWS Organizations with Control Tower**, I structure a landing zone with dedicated foundation accounts for security and log archiving, shared networking, and shared services like CI and container registries. Workloads then live in **per-environment accounts**—dev, stage, and prod—or separate accounts per team or tenant tier. **Service Control Policies** enforce non-negotiable guardrails, like blocking unapproved regions or preventing anyone from disabling CloudTrail. Centralizing logs, GuardDuty, and Security Hub in the security account alongside **IAM Identity Center** for SSO gives teams autonomy without sacrificing governance."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Org["AWS Organizations"] --> Sec["Security OU: log archive, audit"]
    Org --> Inf["Infrastructure OU: network, shared services"]
    Org --> Wl["Workloads OU: prod, non-prod"]
    SCP["SCP guardrails + Control Tower"] -.-> Org
```

### M13. Container image supply-chain security? ✅
🎤 (~45 s) "Treating container security as an afterthought is like inspecting cargo only after it is already in the warehouse. A trustworthy **software supply chain** starts by building images exclusively in CI on minimal base images, then generating an **SBOM** so we know every library inside. Next, we scan every image—using Trivy, ECR scanning, or the **Harbor built-in scanner** we relied on—and hard-block builds with critical CVEs, while rebuilding regularly to pick up OS patches. Before an image leaves CI, we **sign it with cosign**. The real enforcement happens at the cluster gate: **Kyverno or Gatekeeper** admission policies verify that signature and ensure pods pull only from approved registries, guaranteeing unverified code can never start."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Src["Source"] --> Scan["Scan + SBOM"]
    Scan --> Sign["Sign (cosign)"]
    Sign --> Reg["Registry (ECR)"]
    Reg --> Adm["Admission policy verifies signature"]
    Adm --> Run["Run"]
```

### M14. OpenShift specifics vs vanilla Kubernetes? ✅
🎤 (~1 min) "If vanilla Kubernetes is a box of raw engine parts, **OpenShift** is a factory-tuned car with safety inspections baked in. It adds **Routes** for traffic, an integrated registry with S2I and BuildConfigs, OperatorHub, an OAuth-integrated console, and a built-in monitoring stack—all as one opinionated, supported platform. The sharpest difference day-to-day is **Security Context Constraints**: OpenShift assigns every pod an arbitrary non-root UID by default, which immediately breaks standard images that expect root. When we deployed our **Quartz scheduler** on OpenShift, that constraint shaped our architecture: we engineered non-root, read-only-friendly container images, exposed endpoints through **Routes with TLS edge termination**, and wired Micrometer straight into the cluster monitoring stack for Prometheus scraping without standing up our own observability stack."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    OS["OpenShift"] --> R["Routes + SCCs + Operators"]
    OS --> B["Built-in CI/CD, registry, RBAC"]
    OS --> S["Stricter security defaults (non-root)"]
    K8s["Vanilla K8s: assemble yourself"] -.-> OS
```

---

## Advanced

### A1. Migrate the on-prem OpenShift scheduler to AWS: plan it ✅
🎤 (~2 min) "Migrating a live distributed scheduler is like changing jet engines mid-flight—you never cut over blind. First, **assess** dependencies: Postgres, Redis, Kafka, data volumes, compliance, and whether downstream services remain on-prem, since network latency over **Direct Connect or VPN** directly hits job execution. For the target platform, **ROSA** offers the lowest friction by preserving OpenShift SCCs and Routes, while **EKS** fits teams standardizing on vanilla Kubernetes, paired with **Aurora PostgreSQL** for Quartz's JDBC store—testing lock and failover timing early—plus ElastiCache Redis and **MSK**. For migration, replicate data via AWS DMS or logical replication and stream Kafka topics with **MirrorMaker 2**. Stand up AWS Quartz nodes in **standby mode** with triggers paused to validate. In a quiet window, pause on-prem schedulers, finish the final sync, and unpause AWS—letting **misfire policies** absorb the gap. Keep on-prem warm for reverse-replication rollback, then optimize post-move with IRSA, CloudWatch and AMP, Graviton nodes, and multi-AZ Aurora, documenting every transition architecture in the **SAD**."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    A["Assess: apps, data, dependencies"] --> B["Landing zone + network"]
    B --> C["Replatform to EKS / ROSA, keep manifests"]
    C --> D["Data migration with DMS / CDC"]
    D --> E["Cutover: weighted DNS + rollback"]
    E --> F["Optimize + decommission"]
```

### A2. Design DR for a critical service on AWS
🎤 (~1.5 min) "Disaster recovery starts with a business conversation, not an architecture diagram: agree on **RTO and RPO** first. Suppose the business demands a 30-minute RTO and 1-minute RPO—that points straight to a **warm standby** in a second region. Data leads the design: **Aurora Global Database** delivers typically sub-second replication and managed failover, paired with DynamoDB global tables for AP data, S3 cross-region replication, and MirrorMaker 2 for MSK—or better yet, topics regenerable from an outbox. We replicate container images in ECR, provision the second region with Terraform, keep a reduced-size EKS cluster ready to scale on failover, and let **Route 53** health checks steer traffic. The real traps live in **in-flight Saga state**, idempotency stores, and **multi-region KMS keys** so secrets decrypt cleanly everywhere. Finally, pair automated failover scripts and runbooks with quarterly **game days**—because an untested DR plan is just wishful thinking."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Tier{"Tier by RTO / RPO"} --> BR["Backup/restore"]
    Tier --> PL["Pilot light"]
    Tier --> WS["Warm standby"]
    Tier --> AA["Active-active"]
    WS --> Test["Regular game-day failover tests"]
```

### A3. Well-Architected review: how do you run one?
🎤 (~1 min) "A **Well-Architected review** isn't an audit to blame a team—it's a structured health check before small cracks become outages. I anchor the session on AWS's **six pillars**—operational excellence, security, reliability, performance efficiency, cost optimization, and sustainability—adding specialized **lenses** like serverless, SaaS, or generative AI when relevant. Rather than trusting verbal answers, I interview the engineering team against the Well-Architected Tool questions and verify **concrete evidence**: Terraform templates, live dashboards, and incident runbooks. Together, we surface high and medium risks and turn them into a prioritized remediation roadmap with clear owners and dates. In practice, this workflow maps seamlessly into an EPAM-style **SARR**: crisp findings, quantified risks, and actionable next steps that executives and engineers can execute immediately."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Scope["Pick workload + owners"] --> Ask["Answer questions per pillar"]
    Ask --> P["Ops Excellence | Security | Reliability | Performance | Cost | Sustainability"]
    P --> Risk["Rank findings: High / Medium Risk Issues"]
    Risk --> Plan["Improvement plan with owners and dates"]
    Plan --> Track["Track in backlog, re-review each quarter"]
    Track --> Ask
```


### A4. Serverless vs containers for a new service?
🎤 (~1 min) "Picking between serverless and containers is like choosing between rideshare and leasing a fleet—it comes down to utilization and predictability. **Serverless**—Lambda, API Gateway, DynamoDB, and SQS—shines for spiky or unpredictable traffic, event-driven glue code, and lean teams that want zero server management and pure pay-per-use economics. **Containers** win when throughput is steady and high, where fixed capacity becomes far cheaper per request. They are also essential for long-running or stateful jobs, custom runtimes, strict portability, and low-latency **Java services** where cold starts hurt—even though SnapStart softens that edge. Most mature architectures don't pick one dogmatically; they go **hybrid**, running core low-latency APIs on EKS while offloading event glue and scheduled maintenance to Lambda."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Q{"New service"} -->|"Spiky, event-driven, short"| L["Lambda / serverless"]
    Q -->|"Steady, long-running, JVM warm"| C["Containers"]
    L --> Watch["Watch cold start, limits, lock-in"]
    C --> Watch2["Watch ops overhead"]
```

### A5. Kubernetes multi-tenancy?
🎤 (~1 min) "Kubernetes multi-tenancy is a spectrum between shared apartment living and owning separate houses—the right boundary depends entirely on **trust and blast radius**. For trusted internal teams, **soft tenancy** in a shared cluster works well: give each team or tenant a dedicated namespace enforced by RBAC, ResourceQuotas, LimitRanges, default-deny NetworkPolicies, Pod Security admission, and isolated service accounts and IAM roles. When workloads handle untrusted external tenants or strict regulatory boundaries, soft isolation isn't enough—you step up to **hard tenancy** with separate clusters, virtual control planes like **vcluster**, or separate AWS accounts. And for noisy neighbors or sensitive workloads, combine either model with **taints and dedicated node pools** for true compute isolation."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    MT["K8s multi-tenancy"] --> NS["Namespaces + RBAC"]
    MT --> NP["NetworkPolicies"]
    MT --> Q["ResourceQuota + LimitRange"]
    MT --> PSA["Pod Security + policy engine"]
    Strong["Strong isolation: separate clusters / vCluster"] -.-> MT
```

### A6. Platform engineering: what would you build for 20 product teams?
🎤 (~1 min) "If you give 20 product teams twenty blank canvases, you end up with twenty fragile snowflakes. As an architect, I build **paved roads**—making the secure, observable, compliant path the fastest way to ship. Concretely, that starts with a **Backstage** self-service portal hosting a service catalog, docs, and opinionated templates—like a Spring Boot starter pre-wired with security, resilience, and OpenTelemetry defaults. Behind the scenes sit **golden CI/CD pipelines**, standard Helm charts or Kustomize bases, **policy-as-code guardrails**, and self-service data stores via Crossplane or Terraform modules, all emitting auto-generated dashboards and alerts per service. Most importantly, you treat the platform like a product: measure voluntary **adoption and DORA metrics** to ensure developers choose the paved road willingly."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    IDP["Internal developer platform"] --> GP["Golden paths: templates + modules"]
    IDP --> Self["Self-service portal (Backstage)"]
    IDP --> Guard["Guardrails: policy as code"]
    IDP --> Obs["Built-in observability + cost"]
```

### A7. Cloud decisions that could be better ✅
🎤 (~1 min) "Every honest architect has a highlight reel of expensive lessons. On **getConsenso**, self-managing Prometheus, Loki, and Grafana kept cloud bills tiny at small scale, yet for a solo founder it created steady operational drag—in hindsight, **managed Grafana Cloud or AMP and AMG** would have bought back precious engineering time. On another project, **NAT gateway data-transfer charges** spiked unexpectedly because high-volume pulls from S3 and ECR routed over public NAT instead of free **VPC gateway and interface endpoints**. And early on, our container images ran as root until **OpenShift's SCCs** broke them in staging—teaching us to bake non-root execution into every base template by default."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Past["Cloud choices"] --> Gap["Over-built early, weak tagging, manual DR"]
    Gap --> Now["FinOps tags, IaC, tested DR, simpler defaults"]
```
