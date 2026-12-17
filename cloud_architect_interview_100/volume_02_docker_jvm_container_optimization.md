# Volume 2: Containerization (Docker) & JVM Optimization in Containers (Q11 - Q20)
*Targeting Senior Cloud Engineer & Cloud Architect Panels (10+ Years Experience)*
*Candidate Context: Balasubramanian Shanmugham (Enterprise Banking, High-Throughput Distributed Cloud Systems)*

---

## Question 11: Production Multi-Stage Dockerfile for High-Throughput Java Microservices
**Interviewer:** *"Many enterprise teams migrate to Docker by running `mvn package` and copying a 120MB fat JAR onto an openjdk:17 image. Why is this an anti-pattern in high-security, high-scale environments? Walk me through how you architect an enterprise-grade multi-stage Docker build, and what optimizations you apply for layer caching, security, and image size."*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Dropping a fat JAR onto a generic Linux image is the fastest way to ship bloat, CVEs, and slow deployments. Packaging 100MB of static libraries with 200KB of business code invalidates the entire Docker cache on every commit, while leftover shells, `apt` or `yum`, and root UID 0 fail PCI-DSS audits on sight. Instead, our production standard is a multi-stage build. Our builder stage uses Eclipse Temurin JDK 17 and Spring Boot `layertools` to split the JAR into four layers: `dependencies`, `spring-boot-loader`, `snapshot-dependencies`, and `application`. We then copy them—least-changed first, business classes last—into Google Distroless Java 17 or Chiseled Ubuntu, which ship with zero shells, zero package managers, and an unprivileged UID 65532 user. Because 95% of layers stay cached, build-and-deploy times drop from 4 minutes to 8 seconds."

### Production Multi-Stage Dockerfile with Spring Boot `layertools`
```dockerfile
# Stage 1: Build & Layer Extraction
FROM eclipse-temurin:17-jdk-jammy AS builder
WORKDIR /workspace

# Cache Maven dependencies independently of application code
COPY pom.xml mvnw ./
COPY .mvn .mvn/
RUN ./mvnw dependency:go-offline -B

# Copy source and build fat JAR
COPY src src/
RUN ./mvnw package -DskipTests && \
    java -Djarmode=layertools -jar target/*.jar extract

# Stage 2: Minimal Distroless Runtime
FROM gcr.io/distroless/java17-debian11:nonroot
WORKDIR /app

# Copy layers in order of least frequent change to most frequent change
COPY --from=builder /workspace/dependencies/ ./
COPY --from=builder /workspace/spring-boot-loader/ ./
COPY --from=builder /workspace/snapshot-dependencies/ ./
COPY --from=builder /workspace/application/ ./

# Enforce non-root execution (UID 65532 is built-in nonroot in Distroless)
USER nonroot:nonroot

# Production JVM Flags: cgroups v2 awareness + GC tuning
ENV JAVA_TOOL_OPTIONS="\
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=75.0 \
  -XX:InitialRAMPercentage=50.0 \
  -XX:+UseG1GC \
  -XX:+ExitOnOutOfMemoryError \
  -Djava.security.egd=file:/dev/./urandom \
  -Dnetworkaddress.cache.ttl=30"

EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    S1["Stage 1: Temurin JDK 17 + Maven (cache deps layer)"] --> Jar["Build + extract Spring Boot layers"]
    Jar --> S2["Stage 2: distroless / JRE-only runtime"]
    S2 --> Hard["Non-root UID, no shell, no package manager"]
    Hard --> Img["Small, cache-friendly, PCI-clean image"]
```

---

## Question 12: JVM Container Awareness & cgroups v1 vs v2 Memory Limits
**Interviewer:** *"Historically, Java applications inside Docker containers frequently suffered from unexplainable crashes or ran out of memory even when plenty of host RAM was available. How does the Linux kernel enforce cgroup memory limits, how did Java evolve to handle them, and what is the difference between cgroups v1 and cgroups v2?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Hidden inside Linux's `/proc` filesystem is the trap that broke early Java containers. Because older JVMs queried `/proc/meminfo` and `/proc/cpuinfo`, a 2GB container on a 64GB host defaulted `-Xmx` to 16GB—25% of the host—inviting an immediate `SIGKILL` from the Linux OOM Killer. Java 8u191+, 11, 17, and 21 solve this with `-XX:+UseContainerSupport` enabled by default. Under cgroups v1, the JVM reads `/sys/fs/cgroup/memory/memory.limit_in_bytes`; under cgroups v2—standard on Kubernetes v1.25+ with Amazon Linux 2023 or Bottlerocket—it reads a unified tree via `/sys/fs/cgroup/memory.max` and `memory.current`, alongside `memory.high` soft limits and `memory.swap.max` to stop thrashing. In production, we forbid hardcoded flags like `-Xmx2048m` and enforce `-XX:MaxRAMPercentage=75.0`, so resizing a Pod in YAML scales the JVM automatically."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Old["Old JVM reads /proc/meminfo (64 GB host)"] --> Bad["Xmx = 16 GB inside a 2 GB container -> OOM Killer"]
    Fix["UseContainerSupport (default 8u191+, 11, 17, 21)"] --> V1["cgroups v1: /sys/fs/cgroup/memory/..."]
    Fix --> V2["cgroups v2: /sys/fs/cgroup/memory.max"]
    V1 --> Size["MaxRAMPercentage = 75% of the container limit"]
    V2 --> Size
```

---

## Question 13: Eliminating Kubernetes OOMKilled (Exit Code 137): The Exact JVM Memory Equation
**Interviewer:** *"In production, we frequently see Java Pods terminated with Exit Code 137 (OOMKilled) even when their heap usage shows only 60% utilization on Prometheus. Walk me through the mathematical breakdown of a containerized JVM's memory footprint, and how you size container limits to prevent this."*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is the math mistake behind almost every Exit Code 137 outage: developers treat `-Xmx` as total JVM memory, while the Linux kernel enforces cgroup limits against total Resident Set Size. Your real container footprint equals Heap plus Metaspace, Thread Stacks, Direct Off-Heap Memory, and Native JVM Overhead. At 1MB per `-Xss` stack, 200 Tomcat threads alone consume 200MB. Enterprise Spring Boot class metadata takes 250MB to 400MB of Metaspace. Netty—powering WebFlux, gRPC, and AWS SDK v2 async clients—allocates off-heap `ByteBuffer.allocateDirect()` buffers, and G1GC Remembered Sets and Card Tables add up to 10% of heap. Put `-Xmx1800m` inside a `2Gi` Pod, and that 248MB margin evaporates, triggering `SIGKILL`. Our production rule is `-XX:MaxRAMPercentage=70.0` to `75.0` paired with `-XX:MaxMetaspaceSize=384m`, guaranteeing a dedicated 25% to 30% off-heap runway."

### Memory Sizing Breakdown Table
| Memory Segment | Typical Allocation for 4Gi Pod Limit | JVM Flag / Configuration |
| :--- | :--- | :--- |
| **Heap Memory** | ~2.8 GiB (70%) | `-XX:MaxRAMPercentage=70.0` |
| **Metaspace** | ~384 MiB | `-XX:MaxMetaspaceSize=384m` |
| **Thread Stacks** | ~200 MiB (200 threads × 1MB) | `-Xss1m` |
| **Direct / Netty Buffers** | ~256 MiB | `-XX:MaxDirectMemorySize=256m` |
| **GC Overhead & Native C-libs**| ~400 MiB | Reserved cgroup buffer |
| **Total Container Limit** | **4.0 GiB** | `resources.limits.memory: "4096Mi"` |

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Limit["Container limit 2 GiB (cgroup counts total RSS)"] --> Heap["Heap: Xmx"]
    Limit --> Meta["Metaspace"]
    Limit --> Stk["Thread stacks: 200 x 1 MB"]
    Limit --> Dir["Direct / off-heap buffers"]
    Limit --> Nat["Native JVM, code cache, GC"]
    Heap --> Rule["Rule: Xmx <= 50-70% of limit, leave headroom -> no Exit 137"]
```

---

## Question 14: Multi-Architecture Docker Builds for AWS Graviton3 (ARM64)
**Interviewer:** *"Management has mandated migrating our Java microservices from Intel x86_64 EC2 instances to AWS Graviton3 (ARM64) to capture 25% cost savings and 20% higher performance. How do you implement a cross-platform multi-arch Docker build pipeline using Docker Buildx, and what native library hurdles do you look out for in Java?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The 'write once, run anywhere' promise breaks the moment Java meets native C code on AWS Graviton3. While 98% of pure Java bytecode runs unmodified on ARM64, the container's ELF runtime and native bindings must match the host CPU. In CI/CD, we create a Docker Buildx builder using the `docker-container` driver—backed by QEMU emulation or multi-arch remote runners—and push an OCI Image Index via `docker buildx build --platform linux/amd64,linux/arm64 --push`. When an EKS node pulls from AWS ECR, `containerd` inspects the CPU architecture and pulls only the `linux/arm64` layer. The critical Java gotcha is auditing JNI libraries: Netty's `netty-transport-native-epoll`, RocksDB C++ binaries, and Snappy `.so` files throw `UnsatisfiedLinkError` if compiled only for x86, so we enforce multi-arch JARs like `netty-all` or `linux-aarch_64` classifiers."

### GitHub Actions Workflow: Multi-Arch Buildx to AWS ECR
```yaml
name: Build and Push Multi-Arch Image

on:
  push:
    branches: [main]

jobs:
  build-and-push:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout Code
        uses: actions/checkout@v4

      - name: Set up QEMU
        uses: docker/setup-qemu-action@v3

      - name: Set up Docker Buildx
        uses: docker/setup-buildx-action@v3

      - name: Configure AWS Credentials (OIDC)
        uses: aws-actions/configure-aws-credentials@v4
        with:
          role-to-assume: arn:aws:iam::123456789012:role/github-actions-ecr-push
          aws-region: ap-south-1

      - name: Login to Amazon ECR
        id: login-ecr
        uses: aws-actions/amazon-ecr-login@v2

      - name: Build and Push Multi-Arch Container
        uses: docker/build-push-action@v5
        with:
          context: .
          platforms: linux/amd64,linux/arm64
          push: true
          tags: ${{ steps.login-ecr.outputs.registry }}/banking/core-ledger:${{ github.sha }}
          cache-from: type=gha
          cache-to: type=gha,mode=max
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Src["Source + Dockerfile"] --> BX["docker buildx (docker-container driver)"]
    BX --> A["linux/amd64 image"]
    BX --> B["linux/arm64 image (Graviton3)"]
    A --> Idx["OCI image index (one tag)"]
    B --> Idx
    Idx --> Node["Node pulls the right arch automatically"]
    Node --> Cost["Up to about 20% better price/perf on Graviton"]
```

---

## Question 15: Spring Boot Actuator Probes: Liveness vs Readiness vs Startup
**Interviewer:** *"Many teams configure a Kubernetes liveness probe pointing to `/actuator/health`. When their downstream database or third-party payment gateway experiences a transient 10-second blip, their entire EKS microservice fleet enters a death spiral. Why did this happen, and how do you properly configure Liveness, Readiness, and Startup probes?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "I call this outage the Cascading Liveness Death Spiral, and it happens when teams treat liveness and readiness as the same signal. Readiness tells Kubernetes to pause traffic; liveness tells the kubelet to kill and restart the container. When you point a liveness probe at Spring Boot's default `/actuator/health`, it checks HikariCP, Redis, and brokers. So if Aurora experiences a routine 15-second failover, all 50 pods fail liveness simultaneously, get killed by the kubelet, and reboot in a stampede—hammering the newly promoted database primary with fresh connection handshakes until it crashes again. Since Spring Boot 2.3+, the fix is strict separation: point liveness to `/actuator/health/liveness` for internal JVM state only—never external dependencies; point readiness to `/actuator/health/readiness` to drain traffic safely during DB blips; and add a startup probe so heavy 45-second Spring boots aren't killed mid-initialization."

### Production Kubernetes Probe Configuration
```yaml
ports:
  - containerPort: 8080
startupProbe:
  httpGet:
    path: /actuator/health/liveness
    port: 8080
  initialDelaySeconds: 10
  periodSeconds: 5
  failureThreshold: 12 # Gives slow Java apps up to 60s to boot before liveness starts
readinessProbe:
  httpGet:
    path: /actuator/health/readiness
    port: 8080
  initialDelaySeconds: 5
  periodSeconds: 5
  successThreshold: 1
  failureThreshold: 3
livenessProbe:
  httpGet:
    path: /actuator/health/liveness
    port: 8080
  initialDelaySeconds: 0 # Handed off from startupProbe
  periodSeconds: 10
  timeoutSeconds: 2
  failureThreshold: 3
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Kub["kubelet"] --> L["Liveness: /health/liveness (process alive only)"]
    Kub --> R["Readiness: /health/readiness (DB, Redis OK?)"]
    Kub --> S["Startup probe: protects slow boot"]
    DBf["Aurora failover 15s"] --> R
    R -->|"Fail"| Pause["Remove from Service, no restart"]
    L -->|"Never checks dependencies"| Stay["No cascading restart spiral"]
```

---

## Question 16: Graceful Shutdown in Spring Boot on Docker & Kubernetes `SIGTERM`
**Interviewer:** *"During a Kubernetes rolling deployment, clients occasionally report receiving HTTP 502 Bad Gateway or connection reset errors. How do you implement zero-dropped-request graceful shutdown across Spring Boot, Docker, and the AWS ALB?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Those mysterious HTTP 502s during rolling deployments are actually a race condition between Kubernetes and your AWS Application Load Balancer. When a Pod terminates, Kubernetes sends `SIGTERM` to the container at the exact moment the AWS Load Balancer Controller begins removing that Pod IP from the ALB—a step that takes 5 to 15 seconds. If Tomcat shuts down immediately, requests arriving in that 10-second gap hit a closed port and return 502s. We eliminate this with a three-part choreography. First, we add a Kubernetes `preStop` hook running `sleep 15`, delaying `SIGTERM` until ALB deregistration completes. Second, we enable `server.shutdown=graceful` with `spring.lifecycle.timeout-per-shutdown-phase=30s` so in-flight requests finish cleanly. Third, we set `terminationGracePeriodSeconds: 45`, giving the 15-second drain and 30-second graceful shutdown full room to complete."

### Spring Boot `application.yml` & Kubernetes Pod Lifecycle
```yaml
# application.yml
server:
  port: 8080
  shutdown: graceful

spring:
  lifecycle:
    timeout-per-shutdown-phase: 30s
```

```yaml
# deployment.yaml
spec:
  terminationGracePeriodSeconds: 50 # 15s sleep + 30s graceful drain + 5s buffer
  containers:
    - name: core-api
      lifecycle:
        preStop:
          exec:
            command: ["/bin/sh", "-c", "sleep 15"] # Wait for ALB target group deregistration
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant K as Kubernetes
    participant LBC as LB Controller
    participant ALB as ALB
    participant P as Pod (Tomcat)
    K->>P: preStop: sleep 15s
    K->>LBC: Pod terminating
    LBC->>ALB: Deregister target (5-15s)
    Note over P: Still serving in-flight traffic
    K->>P: SIGTERM
    P->>P: server.shutdown=graceful, drain requests
    P-->>K: Exit 0 before terminationGracePeriodSeconds
```

---

## Question 17: Java Class Data Sharing (AppCDS) and AOT vs GraalVM Native Image
**Interviewer:** *"In serverless (AWS Lambda) or rapid Kubernetes scale-up events, traditional Java microservices suffer from a 15-30 second cold start. Would you recommend migrating our enterprise banking services to GraalVM Native Images or using AppCDS with CRaC (Coordinated Restore at Checkpoint)?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is how I frame GraalVM Native Image for executive stakeholders: it trades marathon speed for a sprint start. Compiling Java ahead-of-time into a native binary delivers sub-50 millisecond startups at roughly 30MB RSS, which shines for ephemeral CLIs or short-lived Lambdas. Yet in long-running EKS microservices, removing the HotSpot C2 JIT compiler sacrifices runtime profiling optimizations, leaving peak sustained throughput 15% to 25% slower while forcing brittle reflection configs for dynamic proxies and XML libraries. For EKS, our sweet spot is Application Class Data Sharing, or AppCDS: during the Docker build, we dump class metadata into a `.jsa` archive that the JVM memory-maps at startup, cutting boot time 40% to 50% while keeping full JIT horsepower. And for AWS Lambda, we use AWS SnapStart—Firecracker and CRaC micro-snapshots—for sub-second cold starts with zero code rewrites."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    JIT["Standard JVM + AppCDS"] --> J1["Startup about 2-4 s, peak throughput via C2 JIT"]
    NI["GraalVM Native Image"] --> N1["Startup < 50 ms, ~30 MB RSS, lower peak throughput"]
    J1 --> Use1["Long-running EKS services"]
    N1 --> Use2["Lambda, CLIs, scale-to-zero"]
    CDS["AppCDS / AOT cache"] -.->|"Cuts JVM startup 30-40%"| J1
```

---

## Question 18: Container Security Hardening: Read-Only Filesystems & Dropping Capabilities
**Interviewer:** *"In a regulated financial environment subject to PCI-DSS, container security cannot rely on default Docker settings. How do you construct a hardened Kubernetes security context for our Java workloads, and what permissions must be explicitly dropped?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Under PCI-DSS 4.0 and CIS Kubernetes Benchmarks, assuming your application code is bulletproof is a losing strategy—we lock down the Linux kernel around it. Every Deployment manifest enforces five non-negotiable guardrails. First, `runAsNonRoot: true` with `runAsUser: 10001` and `runAsGroup: 10001` prevents even an RCE like Log4Shell from touching root-owned directories. Second, `capabilities: drop: ["ALL"]` strips default privileges like `CHOWN`, `DAC_OVERRIDE`, `FOWNER`, and `SETUID`, binding on port 8080 or granting `NET_BIND_SERVICE` only when unavoidable. Third, `readOnlyRootFilesystem: true` blocks malware or crypto-miners from writing to `/tmp`, while Tomcat scratch space uses a tightly capped, in-memory `emptyDir` volume. Fourth, `allowPrivilegeEscalation: false` sets `no_new_privs` so SUID binaries cannot elevate access. Finally, `seccompProfile: type: RuntimeDefault` trims unnecessary kernel syscalls, turning potential breakouts into dead ends."

### Hardened Kubernetes Pod SecurityContext Manifest
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: secured-banking-api
  namespace: payment-cde
spec:
  replicas: 3
  template:
    spec:
      securityContext:
        runAsNonRoot: true
        runAsUser: 10001
        runAsGroup: 10001
        fsGroup: 10001
        seccompProfile:
          type: RuntimeDefault
      containers:
        - name: app
          image: 123456789012.dkr.ecr.ap-south-1.amazonaws.com/banking/api:v1.0
          securityContext:
            allowPrivilegeEscalation: false
            readOnlyRootFilesystem: true
            capabilities:
              drop:
                - ALL
          volumeMounts:
            - mountPath: /tmp
              name: temp-volume
      volumes:
        - name: temp-volume
          emptyDir:
            medium: Memory
            sizeLimit: 128Mi
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Pod["Pod securityContext"] --> A["runAsNonRoot, UID 10001"]
    Pod --> B["capabilities: drop ALL"]
    Pod --> C["readOnlyRootFilesystem + emptyDir /tmp"]
    Pod --> D["allowPrivilegeEscalation: false"]
    Pod --> E["seccomp RuntimeDefault"]
    A --> Out["RCE (e.g. Log4Shell) cannot write or escalate -> PCI-DSS 4.0 / CIS pass"]
    B --> Out
    C --> Out
    D --> Out
    E --> Out
```

---

## Question 19: JVM DNS Caching & DNS TTL in Cloud Environments
**Interviewer:** *"We observed a production incident where AWS RDS Aurora failed over from the primary instance to the replica in an alternate Availability Zone. While other services reconnected within 15 seconds, our Java microservices continued throwing connection timeouts for over 2 hours until pods were manually restarted. What caused this?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Picture a fire station whose GPS caches every road forever—even after a bridge collapses. That is the JVM's default DNS behavior. When running with a security manager or without explicit tuning, Java sets `networkaddress.cache.ttl = -1`, caching resolved IPs indefinitely inside `InetAddress`. So when AWS Aurora fails over to a replica in AZ-b and updates its `*.rds.amazonaws.com` CNAME with a 5-second TTL, your HikariCP pool completely ignores the change and keeps hammering the old, rebooting instance. Our production baseline mandates `-Dnetworkaddress.cache.ttl=30` and `-Dnetworkaddress.cache.negative.ttl=10`. Within 30 seconds of any RDS, ElastiCache, or ALB IP rotation, the JVM invalidates stale entries and reconnects cleanly."

### Java DNS TTL Configuration (`java.security` or JVM Options)
```bash
# In Dockerfile or JAVA_TOOL_OPTIONS
-Dnetworkaddress.cache.ttl=30 \
-Dnetworkaddress.cache.negative.ttl=10
```
```java
// Or programmatically during application bootstrap
java.security.Security.setProperty("networkaddress.cache.ttl", "30");
java.security.Security.setProperty("networkaddress.cache.negative.ttl", "10");
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant App as Hikari pool (JVM)
    participant DNS as DNS (CNAME TTL 5s)
    participant A as Aurora writer AZ-a
    participant B as Aurora new writer AZ-b
    App->>DNS: Resolve cluster endpoint
    DNS-->>App: IP of AZ-a (JVM caches forever)
    A--xApp: Failover, AZ-a is now reader
    Note over App: networkaddress.cache.ttl=-1 keeps dead IP
    App->>App: Fix: cache.ttl=5, maxLifetime < DNS TTL
    App->>DNS: Re-resolve
    DNS-->>App: IP of AZ-b
    App->>B: Writes succeed
```

---

## Question 20: Glibc vs Musl (Alpine) Gotchas for Enterprise Java
**Interviewer:** *"Many teams use Alpine Linux as their base image because it produces tiny 50MB images. Why do major enterprise cloud platforms and high-throughput Java shops steer away from Alpine in favor of Debian/Ubuntu-slim or Distroless?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Chasing the smallest Docker image on Alpine Linux can quietly tax your enterprise Java latency and stability in three ways. First, memory allocation: GNU `glibc` uses `ptmalloc` with per-thread arenas to prevent lock contention, whereas Alpine's `musl libc` serializes key allocations, creating CPU stalls above 5,000 requests per second. Second, DNS resolution: `musl` handles Kubernetes search lists like `.default.svc.cluster.local` differently and fires A and AAAA UDP queries concurrently, triggering intermittent CoreDNS timeouts under heavy load. Third, native bindings: Netty Native Epoll, Kafka Snappy compression, Datadog APM tracing agents, and profilers ship `.so` binaries compiled strictly for `glibc`, forcing compatibility layers that defeat Alpine's size advantage. That is why our enterprise gold standard is Distroless Debian or Ubuntu Minimal Jammy: zero shell vulnerabilities, full `glibc` performance."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Alp["Alpine (musl libc)"] --> M1["Memory: serialized allocator, CPU stalls > 5k rps"]
    Alp --> M2["DNS: search-list and ndots quirks in K8s"]
    Alp --> M3["Native libs (Netty, RocksDB, Snappy) need glibc builds"]
    M1 --> Fix["Use Debian slim / distroless (glibc)"]
    M2 --> Fix
    M3 --> Fix
    Fix --> Win["Few MB larger, far fewer production surprises"]
```
