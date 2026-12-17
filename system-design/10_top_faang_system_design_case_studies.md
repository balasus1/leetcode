# Top FAANG System Design Case Studies & Production Architectures
### Master Case Study Blueprints for Senior & Principal Interviews

---

## 1. Design a Global Real-Time Chat System (WhatsApp / Slack)

### Capacity & Scale Estimation
- **Users**: $2\text{ Billion Total}$, $500\text{M Daily Active Users (DAU)}$.
- **Traffic**: $500\text{M DAU} \times 40\text{ msgs/day} = 20\text{ Billion msgs/day} \approx 230,000\text{ msgs/sec (Average)}$, Peak $= 700,000\text{ msgs/sec}$.
- **Storage**: $20\text{B msgs} \times 200\text{ Bytes} = 4\text{TB/day} \times 365 = 1.46\text{PB/year}$.

```
+---------------------------------------------------------------------------------------------------+
| REAL-TIME CHAT SERVICE ARCHITECTURE (WHATSAPP / SLACK)                                            |
|                                                                                                   |
|  [ User A (Sender) ]                                             [ User B (Receiver) ]            |
|         │                                                                  ▲                      |
|         ▼ Persistent WebSocket (TLS)                                       │ Persistent WebSocket |
|  ┌──────────────────────────────┐                       ┌──────────────────────────────┐          |
|  │  WebSocket Gateway Node 1    │                       │  WebSocket Gateway Node 4    │          |
|  └──────────────┬───────────────┘                       └──────────────▲───────────────┘          |
|                 │                                                      │                          |
|                 │ 1. Forward Message                                   │ 5. Push Message          |
|                 ▼                                                      │    over open socket      |
|  ┌──────────────────────────────┐                       ┌──────────────┴───────────────┐          |
|  │      Chat Routing Service    │ ──── 4. Fanout ─────► │  Message Delivery Worker     │          |
|  └──────────────┬───────────────┘                       └──────────────────────────────┘          |
|                 │                                                      ▲                          |
|                 │ 2. Query Recipient Gateway Node                      │                          |
|                 ▼                                                      │                          |
|  ┌──────────────────────────────┐                       ┌──────────────┴───────────────┐          |
|  │  Redis User Session Registry │                       │ Push Notification Svc (APNs) │          |
|  │  (User_B -> "gateway_node_4")│                       │ (If User B is OFFLINE)       │          |
|  └──────────────────────────────┘                       └──────────────────────────────┘          |
|                 │                                                                                 |
|                 │ 3. Asynchronous Persist Stream                                                  |
|                 ▼                                                                                 |
|  ┌──────────────────────────────┐                                                                 |
|  │   Apache Kafka Cluster       │ ──► [ Cassandra / ScyllaDB Message Store ]                      |
|  │   (Partition by Chat_ID)     │     (Partition: chat_id, Cluster Key: message_id DESC)          |
|  └──────────────────────────────┘                                                                 |
+---------------------------------------------------------------------------------------------------+
```

### Data Model (Apache Cassandra / ScyllaDB)
```sql
CREATE TABLE chat_messages (
    chat_id uuid,
    message_id bigint, -- Snowflake ID (Time-sortable)
    sender_id uuid,
    content text,
    media_url text,
    status text, -- SENT, DELIVERED, READ
    created_at timestamp,
    PRIMARY KEY ((chat_id), message_id)
) WITH CLUSTERING ORDER BY (message_id DESC);
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Msg["Message"] --> PK["Partition key: conversation_id"]
    PK --> CK["Clustering key: timestamp DESC"]
    CK --> Node["Cassandra / ScyllaDB node (ordered, replicated)"]
    Note["Query = one partition read, time-ordered"] -.-> PK
```

---

## 2. Design Social Newsfeed Architecture (Twitter / Instagram)

### The Core Architectural Dilemma: Fan-out on Write vs Fan-out on Read

```
+---------------------------------------------------------------------------------------------------+
| HYBRID FAN-OUT NEWSFEED ARCHITECTURE                                                              |
|                                                                                                   |
| [ Regular User Posts Tweet ] ────────► [ Fan-out on WRITE Worker ]                                |
|                                                    │                                              |
|                                                    ▼ Pushes Tweet ID to In-Memory Timelines       |
|                                        [ Redis Timeline Cache of all 200 Followers ]              |
|                                        (O(1) Instant Home Feed Read for Followers)                |
|                                                                                                   |
| [ Celebrity (Elon Musk, 150M Followers) Posts Tweet ]:                                            |
| * Fan-out on write would require 150 MILLION Redis writes, crashing the cache cluster!           |
|                                                                                                   |
| SOLUTION: Fan-out on READ (Pull Model for Celebrities):                                           |
| 1. Celebrity tweet saved ONLY in celebrity's own user timeline.                                   |
| 2. When a user opens feed: Fetch user's pre-computed Redis timeline + Merge & Sort live tweets    |
|    from all followed celebrities on-the-fly.                                                      |
+---------------------------------------------------------------------------------------------------+
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Post["User posts"] --> Fan{"Followers count?"}
    Fan -->|"Normal user: fan-out on write"| Push["Push to followers' timelines (Redis)"]
    Fan -->|"Celebrity: fan-out on read"| Pull["Merge at read time"]
    Push --> Feed["Feed = precomputed + celebrity merge"]
    Pull --> Feed
```

---

## 3. Design Ride-Sharing Geospatial Dispatch (Uber / Lyft)

### Spatial Indexing: Geohash vs Google S2 vs Uber H3 Hexagonal Grid

```
+---------------------------------------------------------------------------------------------------+
| UBER H3 HEXAGONAL SPATIAL INDEXING                                                                |
|                                                                                                   |
| Why Hexagons (H3) beat Squares (Geohash):                                                         |
|  - In a square grid, diagonal neighbors are dist = sqrt(2) * side, while adjacent are dist = side.|
|  - In a HEXAGONAL grid (H3), all 6 neighboring cells are AT THE EXACT SAME EQUIDISTANT DISTANCE!  |
|                                                                                                   |
|                                  ┌───────┐                                                        |
|                                 /         \                                                       |
|                         ┌───────   Hex 2   ───────┐                                               |
|                        /         \       /         \                                              |
|                       │   Hex 1   │─────│   Hex 3   │                                             |
|                        \         /       \         /                                              |
|                         └───────   Hex 0   ───────┘                                               |
|                                 \ (Driver)/                                                       |
|                                  └───────┘                                                        |
|                                                                                                   |
| Driver Location Ingestion:                                                                        |
|  - Drivers emit GPS coords every 4 seconds.                                                       |
|  - Coords mapped to H3 Index Integer (e.g. Resolution 8, ~460m radius).                           |
|  - Stored in Redis Sorted Set: Key = "h3:8828308281fffff", Score = Timestamp, Member = Driver_ID  |
|                                                                                                   |
| Matchmaking Query (k-Ring Search):                                                                |
|  - Rider requests pickup at H3 cell H0.                                                           |
|  - Query H0 + ring of 6 immediate adjacent hexagon cells (O(1) in-memory lookup).                 |
+---------------------------------------------------------------------------------------------------+
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Client["Clients"] --> Edge["DNS / CDN / L7 LB + Rate Limit"]
    Edge --> Svc["Stateless Services"]
    Svc --> Cache["Distributed Cache (Redis)"]
    Svc --> Store["Sharded DB + Async Kafka"]
```

---

## 4. Design Video Transcoding & Streaming (YouTube / Netflix)

```
+---------------------------------------------------------------------------------------------------+
| YOUTUBE VIDEO INGESTION & ADAPTIVE BITRATE (HLS/DASH) STREAMING                                   |
|                                                                                                   |
| 1. Direct-to-S3 Multipart Upload (Raw 4K MP4 File)                                                |
|       │                                                                                           |
|       ▼ S3 ObjectCreated Notification                                                             |
| 2. [ AWS SQS Queue ] ──► [ Transcoding Orchestrator (DAG Engine) ]                                 |
|                                      │ Splits video into 5-second GOP chunks                      |
|                                      ▼                                                            |
|                      ┌───────────────┴───────────────┐                                            |
|                      ▼                               ▼                                            |
|          [ GPU Transcoder Worker 1 ]     [ GPU Transcoder Worker 2 ]                              |
|          - Encodes 1080p (4000 Kbps)     - Encodes 720p (2000 Kbps)                               |
|          - Encodes 480p  (1000 Kbps)     - Encodes 360p (500 Kbps)                                |
|                      │                               │                                            |
|                      └───────────────┬───────────────┘                                            |
|                                      ▼                                                            |
| 3. Output S3 Bucket:                                                                              |
|    - `master.m3u8` (Manifest listing available resolutions & bitrates)                            |
|    - `/1080p/chunk_001.ts`, `/720p/chunk_001.ts`, `/480p/chunk_001.ts`                            |
|                                      │                                                            |
|                                      ▼ Origin Pull                                                |
| 4. [ Global Anycast CDN (Cloudflare / Fastly) ]                                                   |
|                                      │                                                            |
|                                      ▼ HLS Video Player (ExoPlayer / HLS.js)                      |
| 5. Client Video Player continuously adapts video resolution based on current client bandwidth!   |
+---------------------------------------------------------------------------------------------------+
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Up["Upload"] --> S3["Raw in object store"]
    S3 --> Q["Queue"]
    Q --> T["Parallel transcoding workers (ladder, chunks)"]
    T --> Pack["HLS / DASH manifests"]
    Pack --> CDN["CDN edge delivery"]
    CDN --> Play["Adaptive bitrate player"]
```

---

## 5. Design a Distributed Unique ID Generator (Twitter Snowflake)
The moment you scale writes across multiple nodes, a single database sequence becomes your worst bottleneck. Twitter Snowflake solves this by generating compact, roughly time-ordered unique IDs independently on every worker without cross-node coordination. As an architect, you pick this pattern to unlock lock-free horizontal write scale while keeping database index inserts fast, trading strict global ordering for availability. Walk through the full design and complete TypeScript code in [Module 05: Distributed Systems, Consensus & Transactions](file:///Volumes/Workspace/dev/github/personal/balasus1/leetcode/system-design/05_distributed_systems_cap_pacelc_consensus_and_transactions.md).

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Bits["1 bit sign + 41 bits ms timestamp + 10 bits worker + 12 bits sequence"] --> Id["64-bit sortable id"]
    Id --> Cap["4096 ids per ms per worker"]
    Clock["Clock moves backward: refuse / wait"] -.-> Id
```

---

## 6. Design a Distributed Rate Limiter
One misbehaving client retry loop can take down an entire platform faster than a hardware failure. A Distributed Rate Limiter sits at your edge to enforce fair usage and protect downstream databases before traffic spikes cascade into outages. By executing atomic Redis Lua scripts, every API gateway evaluates and updates request quotas in a single round-trip without race conditions—trading a small dependency on Redis for rock-solid global enforcement. Explore the full implementation and complete Redis Lua scripts in [Module 03: Reliability, Fault Tolerance & Resilience Patterns](file:///Volumes/Workspace/dev/github/personal/balasus1/leetcode/system-design/03_reliability_fault_tolerance_and_resilience_patterns.md).

#### Visual Architecture / Flow

```mermaid
flowchart LR
    C["Client"] --> GW["Gateway filter"]
    GW --> Redis["Redis: token bucket Lua per key"]
    Redis -->|"Allowed"| Svc["Service"]
    Redis -->|"Denied"| R429["429 + headers"]
    Cfg["Rules service pushes limits"] -.-> GW
```

---

## 7. Design a Global URL Shortener Service (TinyURL)
Here is how I frame a global URL shortener like TinyURL for leadership: it looks simple on the surface, yet it exercises the exact read-heavy caching and encoding discipline behind web-scale infrastructure. By pairing base62 encoding with disciplined capacity planning, an architect turns massive redirect bursts into fast cache lookups while keeping storage predictable, trading a bit of write-path complexity for effortless read scalability. Dive into the complete base62 encoding and capacity planning in [Module 01: URL Shortener Service](file:///Volumes/Workspace/dev/github/personal/balasus1/leetcode/system-design/01_url_shortener_service.md).

#### Visual Architecture / Flow

```mermaid
flowchart LR
    W["POST /shorten"] --> Gen["Snowflake ID -> Base62"]
    Gen --> DB[("Sharded DB")]
    R["GET /code"] --> Cache{"Redis Cluster (Hot 20%)?"}
    Cache -->|"Hit"| R302["302 Redirect"]
    Cache -->|"Miss"| DB
```
