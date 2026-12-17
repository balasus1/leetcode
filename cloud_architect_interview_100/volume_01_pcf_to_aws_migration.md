# Volume 1: PCF (Pivotal Cloud Foundry) to AWS Migration & Architecture (Q1 - Q10)
*Targeting Senior Cloud Engineer & Cloud Architect Panels (10+ Years Experience)*
*Candidate Context: Balasubramanian Shanmugham (Enterprise Banking, High-Throughput Distributed Cloud Systems)*

---

## Question 1: Migrating PCF Diego Cells & Gorouters to AWS ALB + EKS
**Interviewer:** *"In Pivotal Cloud Foundry (PCF/Tanzu), developers rely on the Gorouter for dynamic route registration, TLS termination, and Diego Cells for container isolation. When architecting the target AWS infrastructure on Amazon EKS, how do you map these core PCF components to AWS primitives, and how do you handle dynamic service registration and traffic routing without losing sub-millisecond edge routing capabilities?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is how I frame this for leadership: in PCF, the Gorouter is a single traffic cop polling NATS to track apps on Diego Cells; on AWS EKS, we decentralize that role using an AWS Application Load Balancer, the AWS Load Balancer Controller, and Kubernetes Ingress. Rather than polling NATS, the controller watches the Kubernetes API server and runs the ALB in IP target mode via the AWS VPC CNI. That registers Pod IPs directly as targets, bypassing the `kube-proxy` NodePort double-hop, preserving client source IPs, and letting the ALB run Layer-7 checks straight against Spring Boot's `/actuator/health/readiness`. For east-west microservice traffic, CoreDNS plus AWS App Mesh or eBPF-powered Cilium replaces PCF route-services so internal calls never hairpin through external load balancers. The trade-off is speed at scale-out: Gorouter updates in hundreds of milliseconds, while ALB target registration and warm-up take 15 to 30 seconds—so we use pre-warmed ALBs, tuned deregistration delays, and Kubernetes pre-stop hooks to drop zero packets."

### Working Kubernetes Ingress & TargetGroupBinding Manifest
```yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: banking-core-ingress
  namespace: core-banking
  annotations:
    kubernetes.io/ingress.class: alb
    alb.ingress.kubernetes.io/scheme: internet-facing
    alb.ingress.kubernetes.io/target-type: ip # Direct Pod IP targeting (bypasses NodePort)
    alb.ingress.kubernetes.io/listen-ports: '[{"HTTPS":443}]'
    alb.ingress.kubernetes.io/certificate-arn: arn:aws:acm:ap-south-1:123456789012:certificate/abc-123-def
    alb.ingress.kubernetes.io/ssl-policy: ELBSecurityPolicy-TLS13-1-2-2021-06
    alb.ingress.kubernetes.io/healthcheck-path: /actuator/health/readiness
    alb.ingress.kubernetes.io/healthcheck-interval-seconds: "10"
    alb.ingress.kubernetes.io/healthy-threshold-count: "2"
    alb.ingress.kubernetes.io/unhealthy-threshold-count: "2"
    alb.ingress.kubernetes.io/target-group-attributes: deregistration_delay.timeout_seconds=30
spec:
  rules:
    - host: api.banking.internal.com
      http:
        paths:
          - path: /api/v1/payments
            pathType: Prefix
            backend:
              service:
                name: payment-service
                port:
                  number: 8080
---
apiVersion: apps/v1
kind: Deployment
metadata:
  name: payment-service
  namespace: core-banking
spec:
  replicas: 5
  selector:
    matchLabels:
      app: payment-service
  template:
    metadata:
      labels:
        app: payment-service
    spec:
      terminationGracePeriodSeconds: 45
      containers:
        - name: payment-service
          image: 123456789012.dkr.ecr.ap-south-1.amazonaws.com/banking/payment-service:v2.1.0
          lifecycle:
            preStop:
              exec:
                command: ["/bin/sh", "-c", "sleep 15"] # Allow ALB target deregistration before SIGTERM
          ports:
            - containerPort: 8080
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8080
            initialDelaySeconds: 20
            periodSeconds: 5
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    subgraph PCF["PCF (before)"]
      GR["Gorouter"] -->|"polls routes"| NATS["NATS"]
      GR --> Diego["Diego Cell: app instances"]
    end
    subgraph AWS["AWS EKS (after)"]
      ALB["ALB (IP target mode)"] --> Pod["Pod IPs via VPC CNI"]
      LBC["AWS Load Balancer Controller"] -->|"watches Ingress + endpoints"| API["Kubernetes API server"]
      LBC -->|"registers targets"| ALB
    end
    PCF -.->|"Decentralize the router"| AWS
```

---

## Question 2: Translating PCF `manifest.yml` to Kubernetes Manifests & Helm Charts
**Interviewer:** *"PCF developers are accustomed to running `cf push` using a declarative `manifest.yml` specifying buildpacks, memory limits, instances, and service bindings. How do you construct an automated migration pipeline that refactors these `manifest.yml` files into standardized Helm charts, and what hidden configuration discrepancies (such as memory overhead and env vars) must you guard against?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most engineers assume migrating a PCF `manifest.yml` is a simple one-to-one copy—in reality, mapping `memory: 2G` straight to a `2Gi` Kubernetes limit almost guarantees an OOMKilled Exit Code 137 crash. During `cf push`, the Java Buildpack automatically sizes heap, metaspace, thread stacks, and native memory before injecting `-Xmx`. Kubernetes leaves that math to us. In our migration factory, an automated parser converts `manifest.yml` into parameterized Helm charts across four mappings. First, we decouple requests from limits: a `2G` PCF app gets a `2.5Gi` Kubernetes limit with `-XX:MaxRAMPercentage=75.0`, leaving 25%—roughly 600MB—for Metaspace, thread stacks, off-heap buffers, and GC. Second, we unwrap the `VCAP_SERVICES` JSON blob into Kubernetes Secrets and ConfigMaps synced from AWS Secrets Manager via the External Secrets Operator. Third, PCF `routes` become AWS Ingress objects with ALB annotations. Finally, `health-check-type: http` translates into `livenessProbe` and `readinessProbe` pointing at Spring Boot Actuator."

### Production Helm `values.yaml` vs PCF Translation
```yaml
# Target Helm values.yaml generated from PCF manifest.yml
replicaCount: 3

image:
  repository: 123456789012.dkr.ecr.ap-south-1.amazonaws.com/banking/account-service
  tag: "1.4.2"
  pullPolicy: IfNotPresent

resources:
  requests:
    cpu: "500m"
    memory: "1536Mi"
  limits:
    cpu: "2000m"
    memory: "2560Mi" # Buffer over PCF 2G to prevent Linux OOM-killer on JVM off-heap

jvm:
  maxRamPercentage: "75.0"
  initialRamPercentage: "50.0"
  metaspaceSize: "256m"
  maxMetaspaceSize: "384m"

envFromSecrets:
  - secretRef: "aurora-db-credentials"
  - secretRef: "redis-auth-token"

probes:
  readiness:
    path: /actuator/health/readiness
    initialDelaySeconds: 25
    periodSeconds: 10
  liveness:
    path: /actuator/health/liveness
    initialDelaySeconds: 40
    periodSeconds: 15
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    M["PCF manifest.yml (memory: 2G, instances, routes, services)"] --> P["Automated parser"]
    P --> Math["Memory math: Heap + Metaspace + Stacks + Native"]
    Math --> Res["resources.requests/limits sized with headroom"]
    P --> H["Helm values.yaml + Deployment, Service, Ingress"]
    Res --> H
    H --> Out["No OOMKilled 137, reviewed in PR"]
```

---

## Question 3: Replacing Spring Cloud Services (Eureka, Config Server) with AWS Native Solutions
**Interviewer:** *"Many legacy PCF Java workloads leverage Spring Cloud Eureka for client-side discovery, Spring Cloud Config Server for centralized Git-backed configuration, and Spring Cloud Hystrix for circuit breaking. As we move to AWS, do we keep running these Spring Cloud servers on EKS or migrate them? Justify your architectural choice."*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The fastest way to simplify an EKS migration is to retire Eureka and Spring Cloud Config Server immediately. Running Eureka inside Kubernetes creates two competing registries: Kubernetes already updates CoreDNS and `kube-proxy`—or eBPF/Cilium—instantly via API server watches, whereas Eureka polls heartbeats every 30 seconds and leaves stale routes during rapid scale-downs. Likewise, a Git-backed Config Server adds an unnecessary failure domain at startup. Instead, we move configuration and secrets to AWS Secrets Manager and AWS Systems Manager Parameter Store, synced into EKS through the External Secrets Operator or AWS Secrets Store CSI Driver as native environment variables or mounted files. For deprecated Hystrix, we switch to Resilience4j with Spring Boot Actuator and Prometheus, or offload retries and circuit breaking to an Envoy service mesh. The trade-off is config reload speed: instead of instant `/actuator/bus-refresh` over RabbitMQ, ESO reconciles on a window like 60 seconds—though Spring Cloud AWS Parameter Store with `@RefreshScope` restores zero-restart updates."

### Spring Boot 3 `application.yml` with AWS Parameter Store
```yaml
spring:
  application:
    name: trade-settlement-service
  config:
    import:
      # Native AWS SSM Parameter Store resolution without Config Server
      - "aws-parameterstore:/config/trade-settlement-service/"
      - "aws-secretsmanager:/secrets/trade-settlement-service/db"

aws:
  paramstore:
    enabled: true
    prefix: /config
    default-context: application
    profile-separator: _
    fail-fast: true
  secretsmanager:
    enabled: true
    prefix: /secrets

management:
  endpoints:
    web:
      exposure:
        include: health,metrics,prometheus,env
  endpoint:
    health:
      probes:
        enabled: true
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Eu["Eureka (30s heartbeat, stale routes)"] -->|"Replace with"| DNS["K8s Service + CoreDNS (instant via API watch)"]
    CC["Spring Cloud Config Server (Git-backed, extra hop)"] -->|"Replace with"| PS["SSM Parameter Store / Secrets Manager"]
    DNS --> App["Spring Boot app on EKS"]
    PS -->|"External Secrets Operator + IRSA"| App
    App --> Win["Fewer moving parts, no second registry"]
```

---

## Question 4: PCF User-Provided Service Instances (UPSI) & Tiles to AWS Managed Services
**Interviewer:** *"In PCF, stateful services were bound using Pivotal Marketplace tiles (e.g., Pivotal MySQL, RabbitMQ tile) or User-Provided Service Instances (UPSI). How do you plan the migration of these data stores to AWS RDS Aurora and Amazon MSK, and how do you handle credential rotation and VPC isolation?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Picture moving from a shared apartment building into a gated compound—that is how we migrate PCF tiles and `VCAP_SERVICES` to AWS managed services. Pivotal MySQL moves to Multi-AZ Amazon Aurora PostgreSQL or MySQL, RabbitMQ tiles move to Amazon MQ or Amazon MSK for Kafka, and Redis moves to Amazon ElastiCache Redis Cluster. We execute this in three disciplined layers. First, network isolation: unlike PCF's shared CIDRs, we enforce a 3-tier VPC where EKS Pods sit in private app subnets, datastores sit in isolated database subnets with zero internet or NAT routes, and security groups allow only EKS traffic on ports 5432 or 9092. Second, we eliminate static credentials: Spring Boot fetches short-lived tokens via AWS IAM Database Authentication for Aurora, while password-based stores use AWS Secrets Manager with automated 30-day Lambda rotation. Third, we strip out `cf-java-client` and Cloud Foundry connectors, wiring standard Spring Boot starters and HikariCP straight to decrypted secrets."

### Terraform: Isolated Aurora PostgreSQL Subnet Group & Security Group
```hcl
resource "aws_db_subnet_group" "aurora_subnet_group" {
  name       = "aurora-db-subnet-group"
  subnet_ids = var.database_subnet_ids

  tags = {
    Environment = var.environment
    Compliance  = "PCI-DSS"
  }
}

resource "aws_security_group" "aurora_sg" {
  name        = "aurora-banking-sg"
  description = "Strict DB access from EKS Pods only"
  vpc_id      = var.vpc_id

  ingress {
    description     = "PostgreSQL from EKS Node Security Group"
    from_port       = 5432
    to_port         = 5432
    protocol        = "tcp"
    security_groups = [var.eks_nodes_security_group_id]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

resource "aws_rds_cluster" "aurora_cluster" {
  cluster_identifier      = "banking-core-aurora"
  engine                  = "aurora-postgresql"
  engine_version          = "15.4"
  database_name           = "bankingdb"
  master_username         = "dbadmin"
  manage_master_user_password = true # Auto-managed in AWS Secrets Manager
  db_subnet_group_name    = aws_db_subnet_group.aurora_subnet_group.name
  vpc_security_group_ids  = [aws_security_group.aurora_sg.id]
  storage_encrypted       = true
  kms_key_id              = var.kms_key_arn
  deletion_protection     = true
  backup_retention_period = 35
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    V["VCAP_SERVICES bindings (shared PCF network)"] --> Map{"Map each tile"}
    Map -->|"Pivotal MySQL"| Aur[("Aurora Multi-AZ")]
    Map -->|"RabbitMQ"| MQ["Amazon MQ / MSK"]
    Map -->|"Redis"| EC[("ElastiCache cluster")]
    Aur --> Net["Private subnets + SG per service"]
    MQ --> Net
    EC --> Net
    Net --> Sec["KMS encryption + Secrets Manager creds"]
```

---

## Question 5: Zero-Downtime Database Migration during Cutover: Dual-Write vs AWS DMS
**Interviewer:** *"We have a critical financial ledger database running in on-premise Oracle/MySQL backing a PCF application. We cannot afford more than 2 minutes of maintenance window during the cutover to AWS Aurora. How do you design the database migration strategy, and when do you choose Change Data Capture (CDC via AWS DMS) over application-level dual-writes?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "When you have a two-minute maintenance window on a financial database, application-level dual-writes are a trap. Without distributed 2-Phase Commit and its locking bottlenecks, writing to two databases across a hybrid link cannot guarantee atomicity—one timeout leaves you with silent data drift or messy compensation queues. Instead, we use Change Data Capture with AWS Database Migration Service over a 10Gbps AWS Direct Connect private VIF. First, DMS loads initial snapshots into Amazon Aurora while continuously tailing Oracle Redo Logs or MySQL binlogs at sub-second lag. In parallel, DMS Data Validation verifies row-by-row checksums and record counts so leadership has proof before cutover. On cutover night, our window takes under 60 seconds: we scale PCF apps down with `cf scale app -i 0`, let in-flight transactions drain, watch CloudWatch `CDCLatencySource` hit zero, stop the DMS task, flip DNS to AWS EKS, and boot the new microservices cleanly."

```
[On-Premises Database] (MySQL/Oracle)
         │
         │ (Transaction Logs / Binlog)
         ▼
[AWS Direct Connect (DX)] 10 Gbps Private VIF
         │
         ▼
[AWS DMS Replication Instance] (Multi-AZ, Memory-Optimized)
         │
         │ (Sub-second CDC Streaming)
         ▼
[AWS Amazon Aurora] (Multi-AZ Target)
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant PCF as On-prem DB
    participant DMS as AWS DMS (CDC)
    participant Aur as Aurora
    participant App as Application
    PCF->>DMS: Full load (over Direct Connect)
    PCF->>DMS: Stream redo/binlog changes
    DMS->>Aur: Apply changes continuously
    Note over PCF,Aur: Validate row counts + checksums, lag near 0
    App->>PCF: Freeze writes (2-min window)
    DMS->>Aur: Drain final changes
    App->>Aur: Flip connection string, resume writes
```

---

## Question 6: PCF Loggregator / Firehose to AWS CloudWatch & OpenSearch
**Interviewer:** *"In PCF, application logs, metrics, and router events flow through the Loggregator Firehose (Loggregator Doppler -> Traffic Controller). How do you architect a high-throughput, compliant logging architecture on AWS EKS that matches or exceeds PCF's logging pipeline without crashing under 50,000 logs/sec?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The real bottleneck in PCF logging is the Loggregator Firehose—when traffic spikes, Firehose nozzles back up and silently drop logs. On AWS EKS, we eliminate that choke point with a buffered, lightweight pipeline built around Fluent Bit, Amazon Kinesis Data Streams, Amazon OpenSearch—or Datadog—and S3 Glacier. Applications simply emit structured JSON via Logstash or SLF4J to `stdout` and `stderr`. On every worker node, a C-based Fluent Bit DaemonSet tails `/var/log/containers/`, consuming under 30MB of RAM and 1% CPU—dramatically leaner than Java Logstash or Fluentd. Fluent Bit attaches Kubernetes pod, namespace, and container metadata, strips noisy health-check logs, and ships straight to Amazon Kinesis Data Streams. Because Kinesis absorbs bursts up to 100,000 logs per second without backpressuring application pods, nothing gets dropped. From there, Kinesis Firehose delivers hot 14-day indexes to OpenSearch and writes compressed Parquet to encrypted S3 with 7-year compliance archiving."

### Production Fluent Bit `fluent-bit.conf` ConfigMap
```ini
[SERVICE]
    Flush         1
    Log_Level     info
    Daemon        off
    Parsers_File  parsers.conf

[INPUT]
    Name              tail
    Tag               kube.*
    Path              /var/log/containers/*.log
    Parser            docker
    DB                /var/log/flb_kube.db
    Mem_Buf_Limit     50MB
    Skip_Long_Lines   On
    Refresh_Interval  10

[FILTER]
    Name                kubernetes
    Match               kube.*
    Kube_URL            https://kubernetes.default.svc:443
    Kube_CA_File        /var/run/secrets/kubernetes.io/serviceaccount/ca.crt
    Kube_Token_File     /var/run/secrets/kubernetes.io/serviceaccount/token
    Merge_Log           On
    Keep_Log            Off
    K8S-Logging.Parser  On
    K8S-Logging.Exclude On

[OUTPUT]
    Name            kinesis_streams
    Match           kube.*
    region          ap-south-1
    stream          banking-eks-log-stream
    time_key        @timestamp
    auto_retry      On
    retry_limit     5
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    App["Pods log JSON to stdout"] --> FB["Fluent Bit DaemonSet (buffered)"]
    FB --> KDS["Kinesis Data Streams (absorbs spikes)"]
    KDS --> OS["OpenSearch / Datadog: search + dashboards"]
    KDS --> S3["S3 -> Glacier (retention, audit)"]
    FH["PCF Firehose nozzle (drops under load)"] -.->|"Replaced by"| FB
```

---

## Question 7: PCF Autoscaling (`cf scale`) vs EKS Karpenter & Kubernetes HPA/KEDA
**Interviewer:** *"PCF makes scaling trivial with `cf scale` and the PCF App Autoscaler tile. How do you implement a dual-layer autoscaling strategy in EKS that handles both horizontal Pod scaling and rapid EC2 worker node provisioning, especially when sudden flash-crowd traffic hits our services?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "With PCF `cf scale`, you can only pack Garden containers onto pre-provisioned Diego Cells—once memory fills up, you wait on manual BOSH scaling. On AWS EKS, we pair two autonomous layers so compute elasticity becomes real-time. At the Pod layer, Horizontal Pod Autoscaler scales web tiers on CPU, memory, or custom Prometheus metrics like ALB requests per second, while KEDA watches Amazon SQS depth or Kafka consumer lag to scale event consumers from zero to hundreds in seconds, bypassing CPU lag. At the Node layer, we replace the legacy Cluster Autoscaler—whose AWS ASG workflow takes 3 to 5 minutes—with Karpenter v1. Talking directly to the EC2 fleet API, Karpenter reads pending Pod requests and launches right-sized Graviton3 ARM64 or Spot nodes in under 45 seconds. Better yet, continuous consolidation bin-packs pods as traffic recedes, trimming compute waste by up to 35%."

### Karpenter v1 `NodePool` & `EC2NodeClass`
```yaml
apiVersion: karpenter.sh/v1
kind: NodePool
metadata:
  name: banking-workload-pool
spec:
  template:
    spec:
      requirements:
        - key: kubernetes.io/arch
          operator: In
          values: ["arm64", "amd64"]
        - key: karpenter.sh/capacity-type
          operator: In
          values: ["on-demand", "spot"]
        - key: karpenter.k8s.aws/instance-category
          operator: In
          values: ["c", "m", "r"]
        - key: karpenter.k8s.aws/instance-generation
          operator: Gt
          values: ["5"]
      nodeClassRef:
        group: karpenter.k8s.aws
        kind: EC2NodeClass
        name: default-node-class
      expireAfter: 720h # 30-day node rotation for security patching
  disruption:
    consolidationPolicy: WhenEmptyOrUnderutilized
    consolidateAfter: 60s
---
apiVersion: karpenter.k8s.aws/v1
kind: EC2NodeClass
metadata:
  name: default-node-class
spec:
  amiFamily: Bottlerocket # Fast booting, minimal attack surface
  role: KarpenterNodeRole-banking-cluster
  subnetSelectorTerms:
    - tags:
        karpenter.sh/discovery: banking-cluster
  securityGroupSelectorTerms:
    - tags:
        karpenter.sh/discovery: banking-cluster
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Load["Traffic / queue depth"] --> HPA["HPA: CPU, memory, ALB req/s"]
    Load --> KEDA["KEDA: SQS depth, Kafka lag"]
    HPA --> Pods["More pods"]
    KEDA --> Pods
    Pods -->|"Pending, no capacity"| Karp["Karpenter: pick instance type, Spot + On-Demand"]
    Karp --> Node["New node in about 60s"]
    Node --> Pods
```

---

## Question 8: Hybrid Cloud Network Interconnect: Direct Connect + Transit Gateway
**Interviewer:** *"During our 12-month phased migration, 40% of microservices will reside in AWS EKS while 60% remain in on-premises PCF. How do you design the hybrid network connectivity to ensure sub-5ms latency, zero IP conflicts, and high throughput between PCF and AWS?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Think of a phased hybrid migration like building an interstate highway before tearing down the local roads—you cannot afford a single point of failure. We anchor connectivity on dual 10 Gbps AWS Direct Connect links terminating at diverse facilities for 99.99% availability, backed by IPsec VPN failover and eBGP with Bidirectional Forwarding Detection for sub-second failure recovery. At the cloud edge, a Direct Connect Gateway plugs into a hub-and-spoke AWS Transit Gateway connecting our EKS, Shared Services, and Data VPCs, giving every on-premises PCF container transitive routing to every EKS Pod without VPC peering sprawl. To prevent IP collisions with Diego Cells, we allocate dedicated RFC 1918 ranges like `10.200.0.0/16`, falling back to AWS PrivateLink or Transit Gateway NAT where space is tight. Finally, enabling 9001 MTU Jumbo Frames maximizes throughput and slashes CPU overhead during heavy database replication."

```
[On-Premises Data Center]
  ├── PCF Foundation (Diego Cells / Gorouters)
  └── Enterprise Core Switch
         │
         ├── [10G DX Primary (BGP + BFD)] ──────┐
         └── [10G DX Secondary (Diverse Path)] ──┼──> [Direct Connect Gateway]
                                                 │             │
                                                 │             ▼
                                                 └──> [AWS Transit Gateway]
                                                               │
                                         ┌─────────────────────┼─────────────────────┐
                                         ▼                     ▼                     ▼
                                   [EKS App VPC]        [Aurora DB VPC]      [Shared Security VPC]
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    DC["On-prem DC"] -->|"2 x 10 Gbps Direct Connect, diverse sites"| DXGW["Direct Connect Gateway"]
    DC -.->|"IPsec VPN failover"| TGW
    DXGW --> TGW["Transit Gateway"]
    TGW --> VPC1["Prod VPC"]
    TGW --> VPC2["Shared Services VPC"]
    BGP["eBGP + BFD: sub-second failover"] -.-> DXGW
```

---

## Question 9: Blue-Green & Canary Cutover using Route 53 & ALB Weighted Target Groups
**Interviewer:** *"When cutover day arrives for our primary consumer banking API, how do you orchestrate the traffic transition from PCF (Blue) to AWS EKS (Green) so that we can validate real-world production traffic with 1% canary shifting before committing 100%?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Big-bang cutovers belong in the past; instead, we turn migration into a dimmer switch using Route 53 Weighted DNS and AWS ALB Weighted Target Groups. First, we stand up EKS with identical TLS certificates and run automated synthetic tests against a private endpoint like `green-api.banking.com` to verify IAM roles, latency, and database paths. Even before shifting public users, ALB rules inspect a custom `X-Route-Target: EKS-Green` header so internal QA can validate AWS live while 100% of customers stay on PCF. Next comes a 1% canary on `api.banking.com`—99% to the PCF F5/Gorouter VIP and 1% to the AWS ALB—watched on Datadog APM for 30 minutes. Over a 4-hour window, we step weights through 10%, 25%, 50%, and 100%. With a 30-second DNS TTL, any 5xx spike or latency regression lets us snap traffic back to PCF inside 60 seconds."

### Terraform: Route 53 Weighted DNS Cutover Records
```hcl
resource "aws_route53_record" "pcf_blue" {
  zone_id = var.hosted_zone_id
  name    = "api.banking.com"
  type    = "A"
  ttl     = 30

  weighted_routing_policy {
    weight = 90 # Step 1: 90% traffic to PCF
  }

  set_identifier = "pcf-blue-production"
  records        = [var.onprem_pcf_gorouter_vip]
}

resource "aws_route53_record" "aws_eks_green" {
  zone_id = var.hosted_zone_id
  name    = "api.banking.com"
  type    = "A"

  weighted_routing_policy {
    weight = 10 # Step 1: 10% canary traffic to EKS
  }

  set_identifier = "aws-eks-green-production"

  alias {
    name                   = aws_lb.eks_alb.dns_name
    zone_id                = aws_lb.eks_alb.zone_id
    evaluate_target_health = true
  }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    U["Users"] --> R53["Route 53 weighted records"]
    R53 -->|"90%"| PCF["PCF (blue)"]
    R53 -->|"10% then 25, 50, 100"| ALB["ALB weighted target groups"]
    ALB --> EKS["EKS (green)"]
    Syn["Synthetic tests on green-api endpoint"] --> EKS
    Hdr["X-Route-Target header: internal testers first"] --> ALB
```

---

## Question 10: Rollback Engineering & Automated Circuit-Breaker Aborts
**Interviewer:** *"Imagine you are 30 minutes into a live cutover: 25% of traffic is routed to AWS EKS, and suddenly downstream database connection pool timeouts trigger a 4% error spike on payment transactions. What is your automated and manual rollback runbook?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "A cutover plan is only as credible as its undo button, so we engineer rollback as an automated circuit breaker rather than a manual panic drill. If ALB `HTTPCode_Target_5XX_Count` breaches our SLO—over 1% 5xx errors for 3 consecutive minutes—a CloudWatch Alarm triggers an EventBridge rule and a Lambda function that instantly sets Route 53 weights to 0% AWS and 100% PCF, backed by a one-click emergency runbook. On the ALB, `deregistration_delay.timeout_seconds=30` gives in-flight transactions 30 seconds to drain cleanly while new requests return to PCF. Most importantly, we never lose writes committed during a partial 25% shift: AWS DMS runs reverse CDC from Aurora back to on-premises Oracle or MySQL throughout the migration window, keeping both databases reconciled. Before any pods recycle, an automated script captures logs and JVM thread dumps for root-cause analysis."

### Automated Rollback AWS Lambda (Python 3.11)
```python
import boto3
import os

route53 = boto3.client('route53')
HOSTED_ZONE_ID = os.environ['HOSTED_ZONE_ID']
DOMAIN_NAME = "api.banking.com"
ONPREM_VIP = os.environ['ONPREM_VIP']
ALB_DNS = os.environ['ALB_DNS']
ALB_ZONE_ID = os.environ['ALB_ZONE_ID']

def handler(event, context):
    print("CRITICAL: Automated Rollback Triggered by CloudWatch Alarm!")
    
    change_batch = {
        'Comment': 'EMERGENCY ROLLBACK: Revert 100% traffic to PCF',
        'Changes': [
            {
                'Action': 'UPSERT',
                'ResourceRecordSet': {
                    'Name': DOMAIN_NAME,
                    'Type': 'A',
                    'TTL': 30,
                    'SetIdentifier': 'pcf-blue-production',
                    'Weight': 100,
                    'ResourceRecords': [{'Value': ONPREM_VIP}]
                }
            },
            {
                'Action': 'UPSERT',
                'ResourceRecordSet': {
                    'Name': DOMAIN_NAME,
                    'Type': 'A',
                    'SetIdentifier': 'aws-eks-green-production',
                    'Weight': 0,
                    'AliasTarget': {
                        'HostedZoneId': ALB_ZONE_ID,
                        'DNSName': ALB_DNS,
                        'EvaluateTargetHealth': True
                    }
                }
            }
        ]
    }
    
    response = route53.change_resource_record_sets(
        HostedZoneId=HOSTED_ZONE_ID,
        ChangeBatch=change_batch
    )
    print(f"Rollback completed. Route53 Change ID: {response['ChangeInfo']['Id']}")
    return {"status": "SUCCESS", "traffic": "REVERTED_TO_PCF"}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    M["CloudWatch: 5xx > 1% for 3 min"] --> Al["Alarm"]
    Al --> EB["EventBridge rule"]
    EB --> L["Lambda"]
    L -->|"Route 53: AWS 0%, PCF 100%"| Back["Traffic back on PCF"]
    L --> Page["PagerDuty + runbook link"]
    DB["DB: reverse DMS keeps PCF in sync"] -.-> Back
```
