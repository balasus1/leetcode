# Volume 10: Big Data, Apache Spark, Cloud Infrastructure & Principal System Design (Q91 - Q100)
*Targeting Staff / Principal Full-Stack Interviews (Mercor, micro1, FAANG)*
*Candidate Context: Balasubramanian Shanmugham (Apache Spark ELT, Kafka Lakehouse, OpenShift/Kubernetes, AWS Cloud Architecture)*

---

## Question 91: Tuning Spark Streaming Micro-Batches Consuming from Kafka
**Interviewer:** *"On your resume, you designed Apache Spark ELT pipelines streaming Kafka data into a Hadoop lakehouse (HBase, Hive), later on AWS. How do you tune Spark Streaming micro-batch intervals, prevent driver out-of-memory errors from excessive partition metadata, and handle backpressure during traffic spikes?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The real bottleneck in Spark Streaming is ingestion outpacing processing: if your micro-batch interval is 10 seconds but HBase or Hive writes take 14 seconds, uncommitted batches stack up inside the Spark Driver until it crashes with an `OutOfMemoryError`. We stabilized our Kafka-to-Spark ELT pipelines with four tunings. First, enabling `spark.streaming.backpressure.enabled=true` activates a PID controller that measures prior batch delays and throttles Kafka fetch rates automatically. Second, `spark.streaming.kafka.maxRatePerPartition=5000` sets a hard ceiling so sudden 10x traffic spikes never overwhelm executor RAM. Third, `KafkaUtils.createDirectStream` creates a 1:1 mapping from Kafka partitions to Spark RDD partitions, eliminating legacy receiver threads and checkpointing offsets cleanly to HDFS or S3. Finally, calling `.coalesce(numPartitions)` before writing to Hive or S3 Parquet avoids generating thousands of tiny files that degrade Lakehouse query performance."

### Working PySpark Streaming Pipeline
```python
from pyspark.sql import SparkSession
from pyspark.sql.functions import from_json, col
from pyspark.sql.types import StructType, StringType, LongType

def start_kafka_spark_streaming():
    spark = SparkSession.builder \
        .appName("KafkaToLakehouseStreaming") \
        .config("spark.streaming.backpressure.enabled", "true") \
        .config("spark.streaming.kafka.maxRatePerPartition", "5000") \
        .config("spark.sql.shuffle.partitions", "200") \
        .getOrCreate()

    schema = StructType() \
        .add("interaction_id", StringType()) \
        .add("customer_id", StringType()) \
        .add("channel", StringType()) \
        .add("timestamp", LongType())

    # Direct Kafka Stream Ingestion
    df = spark.readStream \
        .format("kafka") \
        .option("kafka.bootstrap.servers", "kafka-broker.internal:9092") \
        .option("subscribe", "customer-interactions") \
        .option("startingOffsets", "latest") \
        .load()

    parsed_df = df.selectExpr("CAST(value AS STRING) as json_payload") \
        .select(from_json(col("json_payload"), schema).alias("data")) \
        .select("data.*")

    # Write Micro-batch into Lakehouse Parquet
    query = parsed_df.writeStream \
        .format("parquet") \
        .option("path", "s3a://production-lakehouse/customer_interactions/") \
        .option("checkpointLocation", "s3a://production-lakehouse/checkpoints/interactions/") \
        .trigger(processingTime="10 seconds") \
        .start()

    query.awaitTermination()
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    K["Kafka"] --> MB["Micro-batch every 10 s"]
    MB --> Proc["Process + write HBase / Hive (14 s)"]
    Proc -->|"processing > interval"| Back["Batches queue up"]
    Fix["maxOffsetsPerTrigger, backpressure, bigger interval, faster sink"] --> Stable["Stable: processing < interval"]
```

---

## Question 92: Eliminating Data Skew in Spark: Salting & Broadcast Joins
**Interviewer:** *"During a distributed join between a 100GB table of customer interactions and a 20MB lookup table of channel configurations, 199 tasks finish in 5 seconds, but 1 task hangs for 45 minutes on 99% progress. What is happening, and how do you fix it using Broadcast Hash Joins and Key Salting?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Every Spark engineer has stared at a job where 199 tasks finish instantly and one final task hangs for 45 minutes—that is classic Data Skew. In a standard Shuffle Hash Join, Spark hashes the join key, so if one enterprise customer or null value represents 50% of the dataset, millions of rows land on one partition of one executor, spilling gigabytes to disk while 199 executors sit idle. We eliminate skew two ways. When one table is small—like a 20MB channel configuration table under 100MB—we force a map-side Broadcast Hash Join with `broadcast(channelDf)`, copying the 20MB table to every executor JVM and completing in seconds with zero network shuffle. When joining two multi-gigabyte tables, we apply Key Salting: we append a random integer salt from 0 to 9 to the skewed left key and explode the right table across all 10 salt values, spreading the bottleneck across 10 parallel executors."

### Working PySpark Broadcast & Salting Code
```python
from pyspark.sql.functions import broadcast, concat, lit, rand, floor, explode, array

# Technique 1: Broadcast Join (Eliminates Shuffle)
def broadcast_join_example(large_interactions_df, small_channels_df):
    return large_interactions_df.join(
        broadcast(small_channels_df), 
        on="channel_id", 
        how="inner"
    )

# Technique 2: Key Salting for Skewed Keys
def salted_join_example(large_df_a, large_df_b, salt_factor=10):
    # Salt Left Table
    salted_a = large_df_a.withColumn("salt", floor(rand() * salt_factor)) \
                         .withColumn("salted_key", concat(lit("customer_id"), lit("_"), "salt"))

    # Replicate Right Table with array of all possible salts
    salts_array = array([lit(i) for i in range(salt_factor)])
    salted_b = large_df_b.withColumn("salt", explode(salts_array)) \
                         .withColumn("salted_key", concat(lit("customer_id"), lit("_"), "salt"))

    # Join on salted_key: perfectly distributed across executors
    return salted_a.join(salted_b, on="salted_key", how="inner")
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Skew["Hot key: one task gets 90% of rows"] --> S["Salting: key + rand(0..N)"]
    Skew --> B["Broadcast join for small side"]
    Skew --> AQE["Adaptive Query Execution splits skewed partitions"]
    S --> Even["Even tasks, no 45-minute straggler"]
    B --> Even
    AQE --> Even
```

---

## Question 93: Spark Executor Memory Tuning & Off-Heap Memory Overhead
**Interviewer:** *"A PySpark job crashes with `Container killed by YARN/Kubernetes for exceeding memory limits. 16.5GB of 16.0GB used.` You allocated `--executor-memory 16G`. Why did the executor exceed its memory limit, and how do you tune `spark.executor.memoryOverhead`?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most engineers assume a Spark OOM-Killed container means the JVM heap, `-Xmx`, was too small—in reality, Kubernetes and YARN police the entire OS process. Your container's physical footprint equals `spark.executor.memory` plus `spark.executor.memoryOverhead`, which defaults to the larger of 384 megabytes or 10 percent of executor memory. That off-heap slice holds Spark's shuffle buffers, direct network buffers, and native snappy or zstd decompression libraries. In PySpark, Py4J also spawns a separate native CPython process outside the JVM for custom Python UDFs, Pandas DataFrames, and NumPy arrays. If native allocations hit 3 gigabytes alongside a 16-gigabyte heap, your default 1.6-gigabyte overhead blows past the cap to 19 gigabytes, triggering exit code `137 OOM-Killed`. The architectural fix is explicit budgeting via `--conf spark.executor.memoryOverhead=4096m` for 4 gigabytes, or replacing Python UDFs with PySpark Vectorized Pandas UDFs backed by Apache Arrow to stream data natively without memory bloat."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Cont["Container limit"] --> Heap["spark.executor.memory (heap)"]
    Cont --> OH["memoryOverhead: off-heap, Netty, Python"]
    Cont --> Off["offHeap.size if enabled"]
    OOM["Killed by YARN / K8s when total RSS exceeds limit"] -.-> Cont
    Fix["Raise overhead (10-20%), tune cores per executor"] -.-> OH
```

---

## Question 94: Spark Execution Engines: Catalyst Optimizer & Tungsten
**Interviewer:** *"Explain what happens between writing a Spark SQL query and physical execution on hardware. What is the Catalyst Optimizer, how does Whole-Stage Code Generation work, and why does Project Tungsten bypass Java object allocation?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is how I frame Spark's DataFrame speed for leadership: Catalyst designs the smartest route before a single byte moves, and Project Tungsten strips away Java's memory tax at runtime. Every SQL query passes through Catalyst's four-stage pipeline: an Unresolved Logical Plan checks table and column names against the catalog; a Resolved Logical Plan verifies schema types; an Optimized Logical Plan applies Predicate Pushdown into Parquet readers and Projection Pruning to read only needed columns; and Physical Planning uses cost-based optimization to pick a Broadcast Join over a Shuffle Hash Join. Then Tungsten tackles bare-metal hardware. Legacy RDDs wrap a 4-byte integer in a 24-byte `java.lang.Integer` object with 64-bit headers and alignment padding, thrashing CPU L1 and L2 caches and garbage collection. Tungsten packs rows off-heap in C-struct-like binary unsafe memory and uses Whole-Stage Code Generation to compile physical plans into a tight JVM bytecode `for` loop fitting L1 instruction cache without virtual method calls."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    SQL["SQL / DataFrame"] --> Cat["Catalyst: logical plan"]
    Cat --> Opt["Rules: predicate pushdown, column pruning, join reorder"]
    Opt --> Phys["Best physical plan (cost-based)"]
    Phys --> Tun["Tungsten: off-heap binary rows + whole-stage codegen"]
    Tun --> Fast["Less GC, tight loops"]
```

---

## Question 95: Lakehouse Compaction & The Small File Problem
**Interviewer:** *"In a streaming lakehouse consuming Kafka data into S3 every 10 seconds, after 3 months you have 500,000 microscopic 50KB Parquet files. Queries that took 2 seconds now take 15 minutes. Explain the Small File Problem and how you automate bin-packing compaction."*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "The silent performance killer in any S3, HDFS, Delta Lake, or Apache Iceberg lakehouse isn't compute—it is death by a hundred thousand tiny files. When streaming micro-batches flush every 10 seconds, each batch drops 50-kilobyte to 200-kilobyte files. Months later, a single table stalls for three reasons: Spark or Trino drowns in thousands of S3 `ListObjectsV2` and `GET` calls; the Spark Driver exhausts RAM scheduling 500,000 individual task splits; and Parquet snappy or zstd compression plus min/max dictionaries fail on 50-kilobyte fragments. Our trade-off is moving compaction off the critical write path into an automated nightly Scheduled Bin-Packing Compaction Job. During off-peak hours, Spark reads each partition, calculates target file counts by dividing `total_bytes` by 256 megabytes, and calls `repartition` to rewrite clean 128-megabyte to 512-megabyte Parquet files. That cuts file counts by 99 percent and drops query times from 15 minutes to under 3 seconds."

```python
df = spark.read.parquet('s3://lakehouse/table/date=2025-01-01/')
target_files = max(1, int(total_bytes / (256 * 1024 * 1024)))
df.repartition(target_files).write.mode('overwrite').parquet('...')
```


#### Visual Architecture / Flow

```mermaid
flowchart LR
    Stream["Micro-batches every 10 s"] --> Tiny["100,000 tiny files"]
    Tiny --> Slow["Slow listing + reads, metadata bloat"]
    Comp["Compaction: OPTIMIZE / rewrite_data_files to 128-512 MB"] --> Good["Fewer, larger files"]
    Vac["Expire snapshots + vacuum"] -.-> Good
```

---

## Question 96: OpenShift / Kubernetes HPA Driven by Custom Prometheus Metrics
**Interviewer:** *"By default, Kubernetes Horizontal Pod Autoscaler (HPA) scales pods based on CPU and Memory. Why is CPU-based scaling ineffective for asynchronous Kafka and SQS worker pods, and how do you configure KEDA or Prometheus Adapter to autoscale on queue lag?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Scaling background workers on CPU or memory is an architectural trap—your dashboards stay green while customer SLAs quietly burn. A worker pod can sit comfortably at 40 percent CPU, well under a standard 80 percent Kubernetes HPA threshold, while messages pile up in Kafka or SQS and consumer lag explodes. Worse, idle workers drop CPU and scale down until processing stops completely. On OpenShift and Kubernetes, we solve this with Event-Driven Autoscaling through KEDA or the Prometheus Adapter, scaling directly on external queue depth: `kafka_consumergroup_lag` for Kafka and `ApproximateNumberOfMessagesVisible` for SQS. By setting a `lagThreshold` of 500—one worker pod per 500 queued messages—a sudden spike to 4,000 messages scales our deployment from 2 pods to 8 before CPU ever moves. Just as important, when overnight queue lag hits zero, KEDA scales workers cleanly down to zero pods, saving thousands of dollars in cloud compute."

### Working Kubernetes KEDA ScaledObject Manifest
```yaml
apiVersion: keda.sh/v1alpha1
kind: ScaledObject
metadata:
  name: ticketing-worker-scaler
  namespace: production
spec:
  scaleTargetRef:
    name: ticketing-consumer-deployment
  minReplicaCount: 2
  maxReplicaCount: 20
  cooldownPeriod: 300
  triggers:
  - type: kafka
    metadata:
      bootstrapServers: kafka-broker.internal:9092
      consumerGroup: ticketing-passenger-consumer-group
      topic: passenger-reservations
      lagThreshold: "500" # Add 1 pod for every 500 messages of lag
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prom["Prometheus: queue depth / job lag"] --> Adapter["Prometheus adapter -> custom metric"]
    Adapter --> HPA["HPA on backlog per pod"]
    HPA --> Pods["Worker pods scale out"]
    CPU["CPU 40% looks healthy while SLA burns"] -.->|"Wrong signal"| HPA
```

---

## Question 97: Zero-Downtime Deployment Strategies: Rolling vs Blue-Green vs Canary
**Interviewer:** *"Compare Rolling Update, Blue-Green Deployment, and Canary Deployment. When deploying a breaking database schema migration or a high-throughput WebSocket service, which deployment strategy do you choose, and why?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Picking a zero-downtime deployment pattern comes down to one architectural question: can your system survive two versions running side by side, or live connections snapping mid-flight? Kubernetes' default Rolling Update (`maxUnavailable: 1, maxSurge: 1`) needs zero spare capacity, making it cheapest. Yet during a 10-minute rollout, v1 and v2 share production—if v2 introduces a breaking database schema or incompatible Kafka message format, v1 pods crash immediately. Blue-Green keeps identical Blue and Green environments for instant load-balancer cutover and instant rollback, at the cost of 2x infrastructure and abruptly severed stateful connections like WebSockets. Canary deployments via Istio or Envoy service mesh route 2 percent of real traffic to v2 and 98 percent to v1, proving error rates, latency percentiles, and memory health on live users first. For our high-throughput WebSocket train movement services, we pair Canary with sticky sessions: new riders join Canary pods while existing WebSockets drain gracefully on old pods for 100 percent zero-downtime."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Roll["Rolling: gradual, two versions co-exist"] --> R["Needs backward-compatible schema + API"]
    BG["Blue-green: full second env, instant switch + rollback"] --> B["2x capacity, DB compatibility"]
    Can["Canary: 5% -> 100% with metrics"] --> C["Safest, needs telemetry"]
```

---

## Question 98: AWS Multi-Region VPC Network Topology: Transit Gateway vs PrivateLink
**Interviewer:** *"When connecting microservices across multiple AWS accounts and regions (e.g. us-east-1 and eu-central-1), how do you design secure, low-latency networking using AWS Transit Gateway and VPC PrivateLink without routing sensitive traffic over the public internet?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Routing enterprise microservices over the public internet with Elastic IPs and VPNs doesn't just invite security risk—it burns money on NAT egress and unpredictable latency. Instead, we anchor our multi-region AWS network on Transit Gateway and PrivateLink. Inside `us-east-1`, a hub-and-spoke AWS Transit Gateway connects our Ticketing, Payment, and Analytics VPCs as a central cloud router supporting 50 gigabits per second per attachment, eliminating brittle point-to-point peering meshes. To reach `eu-central-1`, we peer regional Transit Gateways across AWS's private global fiber backbone so traffic never touches the public internet. For sensitive shared services like our `getConsenso` API Governance engine or payment gateways, we avoid full bidirectional peering altogether. We front them with a Network Load Balancer and an AWS PrivateLink Interface VPC Endpoint, letting consumer VPCs connect strictly over private IPs with zero-trust isolation between autonomous squads."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    R53["Route 53 + Shield + WAF"] --> ALB["Public ALB (DMZ Subnets)"]
    ALB -->|"Private Subnet"| EKS["EKS App Pods (Prod Spoke VPC)"]
    EKS -->|"Transit Gateway / PrivateLink"| Shared["Shared VPC (Aurora / Kafka / KMS)"]
    EKS -->|"Gateway Endpoint (Zero NAT Cost)"| AWS["S3 / DynamoDB"]
```

---

## Question 99: Disaster Recovery (DR) Architectures: RTO and RPO for PostgreSQL
**Interviewer:** *"Explain the difference between Recovery Time Objective (RTO) and Recovery Point Objective (RPO). How do you design an active-standby multi-region PostgreSQL disaster recovery architecture that guarantees an RTO < 5 minutes and RPO < 10 seconds?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "When executives ask about disaster recovery, I separate two clocks: RTO is how long the business can stay dark, and RPO is how many seconds of committed data you can afford to lose. To guarantee an RTO under 5 minutes and an RPO under 10 seconds for PostgreSQL between `us-east-1` Primary and `us-west-2` Standby, we avoid synchronous cross-continent writes that would penalize every transaction. Instead, asynchronous streaming WAL replication over ~60-millisecond fiber keeps normal replication lag below 1 second, well inside our 10-second RPO budget. Meanwhile, Route 53 and Consul run continuous synthetic health checks against the primary region. If `us-east-1` goes down completely, our failover orchestrator runs `pg_ctl promote`—or AWS RDS Multi-Region Automated Promotion—turning the standby read-write in 45 seconds. Route 53 latency-based DNS failover shifts traffic to `us-west-2`, application pods warm their connection pools, and customers are back online in under 3 minutes."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Prim[("Primary region")] -->|"WAL streaming replication"| Stby[("Standby region")]
    Prim --> Arch["WAL archive + base backups in S3"]
    Arch --> PITR["Point-in-time recovery"]
    Stby --> Prom["Promote on failover: RTO minutes"]
    Sync["RPO near 0 with sync replica, seconds with async"] -.-> Stby
```

---

## Question 100: Executive Staff-Level System Design Defense
**Interviewer:** *"You have 45 minutes to design a system for 100 million active users. Junior engineers start drawing microservice boxes immediately. As a Principal / Staff Architect with 16+ years of experience, walk me through your opening 5 minutes, how you drive trade-offs, and how you steer the interview."*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Drawing boxes labeled Kafka and Redis in the first two minutes of a design review signals a lack of architectural discipline—you are solving before sizing. As a Principal Architect, I drive the room through five deliberate phases. First, in the opening 3 to 5 minutes, I lock down business scope, read/write ratios, peak multipliers, P99 latency under 50 milliseconds, 99.99 percent availability, and what is explicitly out of scope. Second, I run back-of-the-envelope capacity math—Read QPS, Write QPS, 5-year storage, and active RAM cache via the 80/20 Pareto rule—so numbers justify every design choice. Third, I map the high-level flow with idempotent REST or gRPC contracts and core schemas. Fourth, during the core 20-minute deep dive, I proactively confront data partitioning, cache stampedes, Kafka rebalancing storms, and database lock contention. Finally, I state every trade-off aloud: RocksDB LSM-Trees buy write throughput with read amplification and compaction overhead; Raft chooses consistency over partition availability (CP)."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    S1["1. Clarify requirements + scale (sizing first)"] --> S2["2. Back-of-envelope: QPS, storage, bandwidth"]
    S2 --> S3["3. API + data model"]
    S3 --> S4["4. High-level design + trade-offs"]
    S4 --> S5["5. Deep dive: bottlenecks, failures, consistency"]
    S5 --> S6["6. Operate: SLOs, cost, evolution"]
```
