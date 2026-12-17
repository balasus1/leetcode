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
    U1["User A"] -->|"WSS"| GW1["WS Gateway 1"]
    GW1 -->|"WSS"| U1
    U2["User B"] -->|"WSS"| GW2["WS Gateway 2"]
    GW2 -->|"WSS"| U2
    GW1 -->|"Publish"| Pub["Redis Pub/Sub / Kafka"]
    Pub -->|"Deliver"| GW2
    GW1 --> MsgDB[("Cassandra Message History")]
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
    Post["New Post"] --> Check{"Followers < 10K?"}
    Check -->|"Yes: Fan-out-on-Write"| Async["Push to Follower Redis Lists"]
    Check -->|"Celebrity: Fan-out-on-Read"| DB[("Author Timeline DB")]
    Read["Read Feed"] --> Merge["Merge Redis List + Celebrity Posts"]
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
sequenceDiagram
    participant Client as Browser / Mobile
    participant API as Upload API
    participant S3 as Private S3 Bucket
    participant CDN as CloudFront + OAC
    Client->>API: Request Multipart Presigned URLs
    API-->>Client: Signed Part URLs 15m TTL
    Client->>S3: Parallel Direct PUT Parts
    Client->>API: Complete Multipart with ETags
    CDN->>S3: Stream HLS Segments via OAC
```

---

## 5. Design a Distributed Unique ID Generator (Twitter Snowflake)
The moment you scale writes across multiple nodes, a single database sequence becomes your worst bottleneck. Twitter Snowflake solves this by generating compact, roughly time-ordered unique IDs independently on every worker without cross-node coordination. As an architect, you pick this pattern to unlock lock-free horizontal write scale while keeping database index inserts fast, trading strict global ordering for availability. Walk through the full design and complete TypeScript code in [Module 05: Distributed Systems, Consensus & Transactions](file:///Volumes/Workspace/dev/github/personal/balasus1/leetcode/system-design/05_distributed_systems_cap_pacelc_consensus_and_transactions.md).

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Python Object / Expression"] --> DS{"Data Model?"}
    DS -->|"Tuple / List"| Seq["Tuple Immutable Compact vs List Dynamic Over-Allocated Array"]
    DS -->|"Dict / Set"| HT["Open-Addressing Hash Table O(1) Lookup"]
    DS -->|"Generator (yield)"| Gen["Lazy State Machine O(1) Memory"]
```

---

## 6. Design a Distributed Rate Limiter
One misbehaving client retry loop can take down an entire platform faster than a hardware failure. A Distributed Rate Limiter sits at your edge to enforce fair usage and protect downstream databases before traffic spikes cascade into outages. By executing atomic Redis Lua scripts, every API gateway evaluates and updates request quotas in a single round-trip without race conditions—trading a small dependency on Redis for rock-solid global enforcement. Explore the full implementation and complete Redis Lua scripts in [Module 03: Reliability, Fault Tolerance & Resilience Patterns](file:///Volumes/Workspace/dev/github/personal/balasus1/leetcode/system-design/03_reliability_fault_tolerance_and_resilience_patterns.md).

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Tenant API Request"] --> Lua["Atomic Redis Lua Script
Refill Tokens + Check >= 1"]
    Lua -->|"Allowed"| Up["Upstream + X-RateLimit-Remaining"]
    Lua -->|"Empty"| R429["429 Too Many Requests + Retry-After"]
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
