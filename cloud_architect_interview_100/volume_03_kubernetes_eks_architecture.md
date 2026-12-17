# Volume 3: Kubernetes & AWS EKS Production Architecture (Q21 - Q30)
*Targeting Senior Cloud Engineer & Cloud Architect Panels (10+ Years Experience)*
*Candidate Context: Balasubramanian Shanmugham (Enterprise Banking, High-Throughput Distributed Cloud Systems)*

---

## Question 21: EKS Control Plane Architecture & Private Endpoint Security
**Interviewer:** *"Walk me through the underlying architecture of an Amazon EKS managed control plane. How does AWS isolate control planes across tenants, how do worker nodes communicate with the API server, and how do you configure endpoint access for PCI-DSS banking compliance?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "EKS security starts with a clean separation of powers: the control plane lives in AWS's vault, while worker communication never touches the public internet. AWS runs a managed, highly available control plane—dedicated `etcd` and auto-scaling API servers—across at least three Availability Zones under a 99.95% SLA. It reaches worker-node `kubelet` and `kube-proxy` agents privately through Cross-Account Elastic Network Interfaces placed inside your VPC's private subnets. Because exposing a Kubernetes API to the internet is an instant PCI-DSS or banking audit failure, we enforce `endpoint_public_access = false` and `endpoint_private_access = true`. The API server DNS (`*.yl4.ap-south-1.eks.amazonaws.com`) resolves strictly to private VPC IPs, and `kubectl` or CI/CD runners connect solely over AWS Direct Connect, Transit Gateway, or a security-group-whitelisted internal bastion or VPN."

### Terraform: Hardened Private EKS Cluster Endpoint
```hcl
resource "aws_eks_cluster" "banking_eks" {
  name     = "banking-core-prod-eks"
  role_arn = aws_iam_role.eks_cluster_role.arn
  version  = "1.30"

  vpc_config {
    subnet_ids              = var.private_subnet_ids
    endpoint_private_access = true
    endpoint_public_access  = false # Zero public exposure for PCI-DSS compliance
    security_group_ids      = [aws_security_group.eks_cluster_sg.id]
  }

  enabled_cluster_log_types = [
    "api",
    "audit",
    "authenticator",
    "controllerManager",
    "scheduler"
  ]

  encryption_config {
    provider {
      key_arn = var.kms_key_arn # KMS envelope encryption for Kubernetes Secrets
    }
    resources = ["secrets"]
  }
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    subgraph AWSV["AWS-managed VPC (3 AZ, 99.95% SLA)"]
      API["API servers (auto-scaling)"]
      ETCD[("etcd")]
      API --- ETCD
    end
    X["Cross-account ENIs in your subnets"] --> API
    Node["Worker nodes: kubelet, kube-proxy"] --> X
    Admin["Engineers via VPN / Direct Connect"] -->|"Private endpoint only"| API
    Pub["Public endpoint: disabled or CIDR-restricted"] -.-> API
```

---

## Question 22: Worker Node OS: Bottlerocket vs Amazon Linux 2023
**Interviewer:** *"Why is AWS pushing Bottlerocket OS for EKS worker nodes over traditional Amazon Linux? What are the architectural differences, security advantages, and operational trade-offs?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The real vulnerability on most Kubernetes nodes isn't your containers—it is the general-purpose Linux OS sitting underneath them. Unlike Amazon Linux 2023 or Ubuntu, which ship package managers, Python runtimes, and interactive shells, AWS Bottlerocket strips the host down to `containerd`, `kubelet`, and the AWS CNI, cutting OS-level CVEs by over 80%. Its root filesystem is mounted read-only, so `yum install` doesn't even exist; patches apply via atomic A/B partition flips that roll back automatically if health checks fail. SELinux runs in enforcing mode by default to contain breakouts, and traditional SSH is disabled entirely—emergency access happens through an ephemeral admin container over AWS SSM Session Manager. The trade-off is less ad-hoc SSH debugging, which is exactly why compliant production fleets choose Bottlerocket."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    AL["Amazon Linux 2023 / Ubuntu: shell, package manager, Python"] --> Risk["Bigger attack surface, config drift via SSH"]
    BR["Bottlerocket: containerd + kubelet + CNI only"] --> RO["Read-only root FS, dm-verity"]
    RO --> Imm["Atomic image updates + rollback, no SSH"]
    Imm --> Win["80% fewer OS CVEs, patch by replacing nodes"]
```

---

## Question 23: AWS Load Balancer Controller: IP Mode vs Instance Mode
**Interviewer:** *"When provisioning an AWS Application Load Balancer via the AWS Load Balancer Controller, you must choose between `target-type: instance` and `target-type: ip`. Walk me through the network packet path for both, and why IP mode is required for high-throughput banking workloads."*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Picture mailing a letter to an apartment building's front desk versus delivering it straight to the tenant's door—that is the difference between Instance Mode and IP Mode on the AWS Load Balancer Controller. In legacy Instance Mode, the ALB sends requests to random EC2 nodes on NodePort 30000 to 32767. If the Pod lives elsewhere, `kube-proxy` iptables or IPVS rules execute a second hop across the VPC—adding latency, masking client IPs unless you set `externalTrafficPolicy: Local`, and starving 5-pod nodes relative to 1-pod nodes. In IP Mode, the AWS VPC CNI gives each Pod a native VPC IP via Secondary ENIs or Prefix Delegation. The ALB delivers packets straight from its ENI to the Pod's `veth` interface in a single hop, balancing evenly per Pod while preserving client IPs."

```
INSTANCE MODE (Double Hop):
Client -> ALB -> Node 1 (NodePort) -> [iptables/kube-proxy Hop] -> Node 2 (Pod)

IP MODE (Direct Single Hop):
Client -> ALB ---------------------- Direct Pod IP --------------------> Pod
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    ALB1["ALB, Instance mode"] --> NP["NodePort 30000-32767 on any node"]
    NP -->|"kube-proxy second hop"| Pod1["Pod on another node"]
    ALB2["ALB, IP mode"] -->|"Direct to Pod IP (VPC CNI)"| Pod2["Target pod"]
    Pod2 --> Win["One less hop, true pod health checks, pod readiness gates"]
```

---

## Question 24: Advanced Pod Autoscaling with KEDA & Prometheus Metrics
**Interviewer:** *"Horizontal Pod Autoscaler (HPA) based on CPU and Memory is insufficient for asynchronous payment event consumers. Why does CPU-based scaling fail here, and how do you implement event-driven autoscaling with KEDA based on Kafka consumer lag?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Scaling asynchronous consumers on CPU is like judging highway traffic by engine temperature—it fails at the exact moment you need help. Imagine Apache Kafka or Amazon SQS surging with 500,000 payment events while your 5 consumer pods sit blocked waiting on database I/O. Because threads are waiting rather than computing, CPU hovers at 25%, so standard HPA never scales out; later, garbage collection spikes CPU and blocks scale-in. We break this inverse scaling lag with KEDA—Kubernetes Event-driven Autoscaling—installing lightweight CRDs and an external metrics adapter wired into HPA. KEDA queries Kafka consumer group lag or Prometheus via PromQL directly. The moment `consumer_lag > 50` messages per partition, HPA scales consumers from 5 to 50 replicas immediately—and for batch jobs, KEDA scales to and from zero to cut idle compute spend."

### KEDA ScaledObject Manifest (Kafka Consumer Lag)
```yaml
apiVersion: keda.sh/v1alpha1
kind: ScaledObject
metadata:
  name: payment-consumer-scaler
  namespace: payment-cde
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: payment-event-consumer
  minReplicaCount: 2
  maxReplicaCount: 60
  cooldownPeriod: 300
  pollingInterval: 15
  triggers:
    - type: kafka
      metadata:
        bootstrapServers: b-1.bankingmsk.ap-south-1.kafka.amazonaws.com:9096
        consumerGroup: payment-settlement-group
        topic: payment-transactions
        lagThreshold: "100" # Scale 1 pod per 100 lag
        offsetResetPolicy: latest
      authenticationRef:
        name: keda-msk-iam-auth
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Src["Kafka lag / SQS depth / Prometheus query"] --> KEDA["KEDA ScaledObject"]
    KEDA -->|"Feeds external metric"| HPA["HPA (managed by KEDA)"]
    HPA --> Pods["Consumer pods: 5 -> 60"]
    Pods --> Cap["Cap at partitions count, cooldown 300s"]
    Idle["Queue empty"] -->|"Scale to zero"| KEDA
    CPU["CPU 25% while blocked on DB I/O (HPA on CPU never fires)"] -.-> HPA
```

---

## Question 25: Node Autoscaling: Karpenter v1 vs Kubernetes Cluster Autoscaler
**Interviewer:** *"Cluster Autoscaler has been the default Kubernetes node scaler for years. Why has AWS shifted to Karpenter as the recommended autoscaler for EKS, how does Karpenter's consolidation algorithm work, and how does it handle Spot instance interruptions?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most teams blame Kubernetes when scaling feels sluggish—in reality, Cluster Autoscaler is handcuffed by AWS Auto Scaling Groups. Because it only adjusts an ASG’s `DesiredCapacity`, you end up managing dozens of rigid ASGs per instance type, Availability Zone, and capacity type. Worse, when a pod goes `Pending`, waiting for ASG calculations, EC2 launch, and node bootstrap takes 3 to 6 minutes, while weak multi-resource bin-packing often leaves nodes 40% empty. Karpenter v1 skips ASGs altogether and talks directly to the AWS EC2 Fleet API. It reads exact pending pod CPU, memory, and architecture needs and provisions a custom-tailored EC2 instance in under 45 seconds. Its consolidation loop continuously trims waste: if three pods across two $100/month nodes fit onto one $60/month node, Karpenter launches the cheaper node, cordons and drains the old ones, and terminates them. It even watches AWS Spot Interruption Notifications via an SQS queue, proactively replacing and gracefully draining nodes inside the 2-minute termination window."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Pend["Pod Pending (unschedulable)"] --> CA["Cluster Autoscaler: edits ASG DesiredCapacity (3-6 min)"]
    Pend --> K["Karpenter: reads pod requests directly"]
    K --> Pick["Picks best-fit instance across types/AZs, Spot + On-Demand"]
    Pick --> EC2["EC2 Fleet API: node in about 60s"]
    K --> Cons["Consolidation: bin-pack and remove idle nodes"]
    NP["NodePool + EC2NodeClass (v1)"] --> K
```

---

## Question 26: Storage in EKS: AWS EBS CSI Driver vs EFS CSI Driver (ReadWriteMany)
**Interviewer:** *"When stateful workloads in EKS require persistent storage, how do you choose between the AWS EBS CSI Driver and the AWS EFS CSI Driver, and what are the concurrency, performance, and multi-AZ trade-offs?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is how I frame storage in Amazon EKS for leadership: you are trading raw speed for multi-zone flexibility. The AWS EBS CSI Driver gives you `ReadWriteOnce` block storage—attaching to a single EC2 node at a time—with high IOPS and sub-millisecond latency on `gp3` or `io2` with Provisioned IOPS. The catch is Availability Zone lock-in: if a pod anchored in `ap-south-1a` crashes and reschedules into `ap-south-1b`, it stalls in `ContainerCreating` with a volume attachment failure. By contrast, the AWS EFS CSI Driver delivers `ReadWriteMany` over a managed NFS file system, letting hundreds of Pods mount shared media assets, configuration stores, or legacy files concurrently across every node and AZ, at 2 to 7 milliseconds of network latency. So our enterprise rule is clear: for stateful databases like PostgreSQL, Kafka, or Elasticsearch, we mandate EBS `gp3` with Topology Spread Constraints pinned to one AZ; for shared read/write directories, we use EFS with provisioned throughput."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    EBS["EBS CSI: gp3 / io2, ReadWriteOnce"] --> AZ["Locked to one AZ"]
    AZ --> Fix["Use WaitForFirstConsumer + topology spread, or StatefulSet per AZ"]
    EFS["EFS CSI: ReadWriteMany, multi-AZ NFS"] --> Shared["Shared by many pods and nodes"]
    EBS --> Use1["Databases, Kafka brokers: low latency"]
    EFS --> Use2["Shared content, ML artifacts: higher latency"]
```

---

## Question 27: Multi-AZ Pod Topology Spread Constraints & Anti-Affinity
**Interviewer:** *"In a multi-AZ EKS cluster, how do you guarantee that a deployment of 6 replicas is evenly distributed across 3 Availability Zones, and that the scheduler does not pack all pods onto the same node or the same AZ during a cluster scale-up?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "If you still rely on pod anti-affinity to balance a cluster, you are probably running lopsided Availability Zones without realizing it. Because `podAntiAffinity` with `preferredDuringSchedulingIgnoredDuringExecution` is binary, it only asks whether any matching pod sits in a domain, leaving you with 4 pods in one zone and 1 in another. Kubernetes solves this mathematically with `topologySpreadConstraints`. Setting `maxSkew: 1` with `topologyKey: topology.kubernetes.io/zone` guarantees the pod count difference between any two AWS Availability Zones never exceeds 1. You control strictness via `whenUnsatisfiable`: `DoNotSchedule` enforces a hard boundary, while `ScheduleAnyway` allows temporary imbalance if an AZ runs out of capacity. In production, we stack two constraints together—spreading across `topology.kubernetes.io/zone` for regional resilience, and across `kubernetes.io/hostname` so multiple replicas never co-locate on the same physical VM."

### Deployment with TopologySpreadConstraints
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: core-banking-service
  namespace: banking-prod
spec:
  replicas: 6
  selector:
    matchLabels:
      app: core-banking-service
  template:
    metadata:
      labels:
        app: core-banking-service
    spec:
      topologySpreadConstraints:
        # Constraint 1: Balance evenly across AWS Availability Zones
        - maxSkew: 1
          topologyKey: topology.kubernetes.io/zone
          whenUnsatisfiable: DoNotSchedule
          labelSelector:
            matchLabels:
              app: core-banking-service
        # Constraint 2: Prevent co-locating on the exact same EC2 instance
        - maxSkew: 1
          topologyKey: kubernetes.io/hostname
          whenUnsatisfiable: ScheduleAnyway
          labelSelector:
            matchLabels:
              app: core-banking-service
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Cons["topologySpreadConstraints: maxSkew 1, topologyKey zone, DoNotSchedule"] --> Z1["AZ-a: 2 pods"]
    Cons --> Z2["AZ-b: 2 pods"]
    Cons --> Z3["AZ-c: 2 pods"]
    AA["podAntiAffinity (preferred): binary"] -.-> Skew["4 pods in one AZ, 1 in another"]
    Z1 --> HA["AZ outage costs at most 1/3 capacity"]
    Z2 --> HA
    Z3 --> HA
```

---

## Question 28: AWS VPC CNI & Overcoming Subnet IPv4 Exhaustion
**Interviewer:** *"By default, the AWS VPC CNI assigns an individual VPC private IP address to every single Pod. In large enterprise EKS clusters with hundreds of microservices, subnets quickly run out of IPv4 addresses. How do you resolve subnet IP exhaustion without rebuilding the entire VPC?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The real scaling wall in enterprise EKS is rarely CPU—it is running out of IPv4 addresses. Because each EC2 instance supports only so many ENIs and secondary private IPs, standard `/32` pod assignments quickly starve a subnet. We break that ceiling with a two-step strategy. First, we enable Prefix Delegation by setting `ENABLE_PREFIX_DELEGATION=true` in `aws-node`. Instead of requesting single `/32` IPs, AWS assigns entire `/28` IPv4 CIDR blocks—16 IPs per ENI slot—lifting pod density up to 4x while slashing EC2 API throttling. Second, if the primary VPC CIDR like `10.0.0.0/16` is completely tapped out, we attach a secondary RFC 6598 Carrier-Grade NAT CIDR (`100.64.0.0/10`) for dedicated Pod subnets and switch on Custom Networking via `AWS_VPC_K8S_CNI_CUSTOM_NETWORK_CFG=true`. Worker nodes stay on `10.0.0.0/16`, Pods pull from `100.64.0.0/10`, and AWS SNAT seamlessly translates packets to the node's primary IP when reaching on-premises systems."

### Enabling Prefix Delegation in AWS VPC CNI
```bash
# Enable IPv4 Prefix Delegation on aws-node DaemonSet
kubectl set env daemonset aws-node -n kube-system ENABLE_PREFIX_DELEGATION=true
kubectl set env daemonset aws-node -n kube-system WARM_PREFIX_TARGET=1

# Verify Pod allocation density on m5.large (jumps from 29 to 110 pods)
kubectl describe daemonset aws-node -n kube-system | grep ENABLE_PREFIX_DELEGATION
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prob["/32 per pod: ENI and IP limits drain the subnet"] --> Fix1["Prefix Delegation: /28 per ENI slot (16 IPs)"]
    Prob --> Fix2["Custom networking: pods use secondary CIDR 100.64.0.0/16"]
    Fix1 --> Win["10x pod density per node"]
    Fix2 --> Win2["Node subnets stay small, pods get big range"]
    Long["Long term: IPv6 EKS clusters"] -.-> Win2
```

---

## Question 29: Zero-Downtime EKS Cluster Upgrades (e.g., 1.28 to 1.30)
**Interviewer:** *"Upgrading an EKS cluster across minor versions (e.g. from 1.28 to 1.29 and 1.30) touches the control plane, CoreDNS, VPC CNI, and hundreds of worker nodes. Walk me through your zero-downtime cluster upgrade playbook and how you prevent dropped traffic."*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Upgrading a banking EKS cluster without dropping a single transaction is like swapping jet engines mid-flight: you never mutate in place. Our 5-step sequence starts before a single node changes. First, we run Pluto or `kube-no-trouble` against our Helm charts and Git repos to catch deprecated APIs like `v1beta1` moving to `v1`. Second, we upgrade core add-ons—VPC CNI, CoreDNS, and `kube-proxy`—to versions compatible with both releases. Third, we bump the EKS control plane in Terraform (such as `version = "1.29"`), letting AWS roll it smoothly across 3 control plane AZs with zero API disruption. Fourth, we enforce Pod Disruption Budgets like `minAvailable: 50%` or `maxUnavailable: 1` on every deployment so draining never takes down too many replicas at once. Finally, instead of in-place node upgrades, we spin up a blue-green Target Managed Node Group on the new EKS AMI, run `kubectl drain --ignore-daemonsets --delete-emptydir-data`, and cleanly delete the old group in Terraform."

### PodDisruptionBudget (PDB) Manifest
```yaml
apiVersion: policy/v1
kind: PodDisruptionBudget
metadata:
  name: payment-api-pdb
  namespace: banking-prod
spec:
  minAvailable: 2 # Guarantees at least 2 pods are always active during node drains
  selector:
    matchLabels:
      app: payment-api
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    S1["1. Pluto / kubent: find deprecated APIs"] --> S2["2. Upgrade add-ons: VPC CNI, CoreDNS, kube-proxy"]
    S2 --> S3["3. Control plane 1.28 -> 1.29 -> 1.30 (one minor at a time)"]
    S3 --> S4["4. New managed node group / Karpenter drift replaces nodes"]
    S4 --> S5["5. PDBs + surge drain, then verify SLOs"]
    S5 --> Done["Zero dropped transactions"]
```

---

## Question 30: Multi-Cluster Disaster Recovery with GitOps & Velero
**Interviewer:** *"If AWS experiences a catastrophic multi-AZ regional failure in `ap-south-1` (Mumbai), how do you restore our EKS workloads into `ap-southeast-1` (Singapore) within an RTO of 15 minutes and RPO under 1 minute?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The secret to a sub-15-minute Kubernetes disaster recovery is refusing to treat stateless code and stateful data the same way. We split them cleanly. For stateless workloads, Terraform pre-provisions a warm-standby EKS cluster in Singapore (`ap-southeast-1`), while Argo CD continuously mirrors Deployments, Services, Ingresses, and ConfigMaps from Git so both clusters stay identical without manual scripts. For cluster state like CRDs, Secrets, and Persistent Volumes, Velero runs encrypted backups every 15 minutes into S3 with AWS S3 Cross-Region Replication (CRR) to Singapore, paired with cross-region EBS snapshots via AWS Backup. Meanwhile, our Amazon Aurora PostgreSQL Global Database replicates transactions asynchronously from Mumbai to Singapore in under 1 second—giving us an RPO under 1 second. When an outage hits, an automated AWS Route 53 Application Recovery Controller (ARC) routing control promotes the Singapore Aurora cluster and flips global DNS to the Singapore ALB, achieving failover in under 5 minutes."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Git["Git (Helm / Kustomize)"] --> A1["Argo CD: Mumbai cluster"]
    Git --> A2["Argo CD: Singapore warm standby"]
    Vel["Velero: PV snapshots + object backups"] --> S3["S3 cross-region replication"]
    S3 --> Rest["Restore PVs in Singapore"]
    DB[("Aurora Global Database")] -->|"Under 1s replication"| DB2[("Secondary region")]
    R53["Route 53 health-check failover"] --> A2
    A2 --> RTO["RTO under 15 minutes"]
```
