# Volume 7: Streaming Media, Audio/Video & Large File Pipelines (Q61 - Q70)
*Targeting Staff / Principal Full-Stack Interviews (Mercor, micro1, FAANG)*
*Candidate Context: Balasubramanian Shanmugham (AWS S3, Presigned Multipart, SQS, Media Streaming, RAG PDF Document Ingestion)*

---

## Question 61: Zero-Server-Memory 2GB Media Uploads via S3 Presigned Multipart
**Interviewer:** *"If 500 users upload 2GB video/audio files simultaneously through a Spring Boot or Node.js server, the server crashes with OutOfMemoryError and saturates network bandwidth. How do you design an asynchronous, resilient media upload pipeline on AWS with zero server memory footprint?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "If your application servers are proxying two-gigabyte video uploads, you are paying twice for bandwidth and holding HTTP threads hostage for minutes until memory buffers collapse.
>
> The production pattern is Direct-to-S3 Multipart Upload with AWS Presigned URLs. First, the client sends file metadata—size, MIME type, and checksum—to our API. After verifying auth and tenant quotas, the backend initiates an S3 Multipart Upload ID and returns presigned URLs for 10MB chunks. Next, the client uploads chunks in parallel directly to S3, so zero bytes of that 2GB file ever touch our servers.
>
> Once finished, the client calls CompleteMultipartUpload; S3 stitches the object and emits an s3:ObjectCreated:* event to AWS SQS. Autoscaling ECS or Kubernetes workers pull the message and run FFmpeg to build adaptive bitrate HLS (.m3u8) streams or extract audio. Finally, an S3 Lifecycle Rule aborts incomplete uploads after 7 days to eliminate orphaned storage waste."

### Working TypeScript / AWS SDK Code
```typescript
import { S3Client, CreateMultipartUploadCommand, UploadPartCommand } from '@aws-sdk/client-s3';
import { getSignedUrl } from '@aws-sdk/s3-request-presigner';

const s3 = new S3Client({ region: 'us-east-1' });

export async function generateMultipartUploadUrls(bucket: string, key: string, partsCount: number) {
  const createRes = await s3.send(new CreateMultipartUploadCommand({
    Bucket: bucket,
    Key: key,
    ContentType: 'video/mp4'
  }));

  const uploadId = createRes.UploadId;
  const presignedUrls: { partNumber: number; url: string }[] = [];

  for (let i = 1; i <= partsCount; i++) {
    const command = new UploadPartCommand({
      Bucket: bucket,
      Key: key,
      UploadId: uploadId,
      PartNumber: i,
    });

    const url = await getSignedUrl(s3, command, { expiresIn: 3600 });
    presignedUrls.push({ partNumber: i, url });
  }

  return { uploadId, presignedUrls };
}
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

## Question 62: Resumable Chunked Uploads: Managing Part ETags & Retries
**Interviewer:** *"During a 2GB file upload from a mobile browser on a cellular connection, the network drops at Part 85 of 100. How does the client manage part ETags, resume without re-uploading the first 84 parts, and assemble the final file?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Picture a mobile user losing signal at chunk 85 of a two-gigabyte upload—forcing them to restart from chunk 1 wastes massive bandwidth and guarantees abandonment.
>
> We make uploads resumable through client-side chunking paired with persistent state tracking. The browser slices the File via file.slice(start, end) into 10MB parts. As each part succeeds, AWS S3 returns an ETag header containing its MD5 checksum, which the client stores in IndexedDB alongside uploadId and partNumber.
>
> When connectivity returns, the client queries GET /api/media/parts?uploadId=xyz. Our backend calls S3 ListPartsCommand to report every part already persisted, and the client diffs the list to upload only the missing pieces—Parts 86 through 100. Once complete, the client sends the sorted PartNumber and ETag array to CompleteMultipartUploadCommand, letting S3 verify every checksum and assemble the file internally on disk."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

---

## Question 63: Asynchronous Video Transcoding with S3 Events, SQS & FFmpeg
**Interviewer:** *"Once a 2GB video is uploaded to S3, how do you design an event-driven worker pipeline using S3 Event Notifications, SQS, and containerized FFmpeg workers to transcode the video into 1080p, 720p, and 480p without server bottlenecks?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Never let a thirty-minute video transcode share CPU with a fifty-millisecond API call. Video encoding is intensely CPU- and GPU-bound, so running it inside web API pods quickly starves request threads and destabilizes the cluster.
>
> We isolate that heavy lifting in an asynchronous, S3 event-driven worker pipeline. When a multipart upload finishes, S3 sends an s3:ObjectCreated:CompleteMultipartUpload event into an encrypted AWS SQS queue. Autoscaling containerized workers on ECS or Kubernetes—running Node.js or Python with native FFmpeg—poll the queue, claim a job with a 10-minute initial visibility timeout, and encode adaptive tiers like 1080p at 5M and 720p at 2.5M.
>
> To prevent duplicate processing on long videos, a background heartbeat calls ChangeMessageVisibility every 2 minutes to extend the lease. Finished renditions and thumbnails upload to a public CDN S3 bucket, a VideoTranscodedEvent publishes to Kafka, and the SQS message is deleted."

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

## Question 64: Generating Adaptive Bitrate Video Streaming Manifests (HLS)
**Interviewer:** *"Explain how HTTP Live Streaming (HLS) works. What is the role of the master `.m3u8` playlist, media playlist, and `.ts` chunk files? How does the video player dynamically switch between 480p and 1080p when bandwidth changes?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Traditional progressive MP4 streaming is an all-or-nothing bet: the moment a commuter's mobile bandwidth dips, playback freezes because the player cannot downgrade quality mid-file.
>
> HTTP Live Streaming, or HLS, solves this by breaking video into independent 2-to-6 second .ts or .m4s segments across multiple bitrate tiers. The player first fetches a Master Playlist, master.m3u8, which advertises each rendition—for example, 1080p at BANDWIDTH=5000000 (1920x1080) and 480p at BANDWIDTH=1500000 (854x480)—alongside individual Media Playlists listing sequential chunks like segment_001.ts and segment_002.ts.
>
> While rendering segment_001.ts, the player's Adaptive Bitrate engine measures live download throughput. If speed drops below 2 Mbps, it seamlessly pulls 480p/segment_002.ts next. Because every rendition aligns strictly on identical keyframe GOP boundaries, quality shifts happen without stuttering or rebuffering."

   ```
   #EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=1920x1080
   1080p/index.m3u8
   #EXT-X-STREAM-INF:BANDWIDTH=1500000,RESOLUTION=854x480
   480p/index.m3u8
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

## Question 65: Audio Chunking & Distributed Speech Transcription Pipelines
**Interviewer:** *"You have 10,000 recorded phone calls from Morgan Stanley CRM that need speech-to-text transcription. Passing a 1-hour audio file directly to AI APIs fails due to payload limits and rate limits. How do you chunk audio files and manage distributed worker rate limiting?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Transcribing thousands of long calls through AI APIs like OpenAI Whisper or AWS Transcribe isn't just a speech problem—it is a payload-limit and rate-limit problem, constrained by 25MB upload caps and strict limits like 50 requests per minute.
>
> We solve both with Silence-Aware Audio Chunking and a Distributed Redis Token Bucket. Instead of blindly cutting every 10 minutes mid-syllable, FFmpeg's silencedetect=noise=-30dB:d=0.5 filter locates natural conversational pauses and splits audio cleanly at sentence boundaries.
>
> Before calling the transcription API, each worker must pop a rate-limit permit from Redis via redis.rpop('whisper_tokens'), preventing HTTP 429 storms across the fleet. Every chunk transcribes in parallel carrying its temporal offset, and once all chunks for Call 101 complete, a Map-Reduce reducer merges the text chronologically, recalculates timestamps, and writes the final transcript to PostgreSQL."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Commit["Git Commit / PR"] -->|"SAST + Unit + Build Container"| Scan["Trivy / SBOM + Sign (Cosign)"]
    Scan -->|"Deploy Staging + Integration Tests"| Stage["Staging Verified"]
    Stage -->|"Canary Rollout (Argo / CodeDeploy)"| Prod["Prod (Auto-Rollback on Error Spike)"]
```

---

## Question 66: Handling SQS Dead-Letter Queues (DLQ) & Visibility Timeouts
**Interviewer:** *"In your media processing queue, a corrupted video file causes FFmpeg to segfault, crashing the worker immediately. SQS retries the message indefinitely, crashing every worker in the fleet. How do you configure visibility timeouts, redrive policies, and Dead-Letter Queues?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "One corrupted upload in an autoscaling queue never fails quietly—left unguarded, a single Poison-Pill Message can crash your entire worker fleet in a loop.
>
> When a malformed video triggers an unhandled worker crash or segfault, the process dies without deleting the SQS message. Once the Visibility Timeout expires, SQS hands that same toxic message to another worker, which crashes too—repeating endlessly.
>
> We break that cycle with an SQS Redrive Policy and Dead-Letter Queue. First, we tune VisibilityTimeout = 600 seconds to match our maximum expected 10-minute transcode duration. Second, we set maxReceiveCount = 3 so after three failures, SQS isolates the message into media-transcoding-dlq. A CloudWatch Alarm watches ApproximateNumberOfMessagesVisible and pages on-call via PagerDuty the moment DLQ depth exceeds zero. Engineers quarantine the bad file, patch any parser bugs, and use AWS SQS Redrive to safely replay clean jobs."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Main["orders.v1 Partition"] --> Cons["Consumer"]
    Cons -->|"Transient 503"| R1["orders.retry-5s"]
    R1 -->|"Still Failing"| R2["orders.retry-1m"]
    Cons -->|"Deserialization Error"| DLQ["orders.dlq"]
    R2 -->|"Max Retries Exhausted"| DLQ
    DLQ --> Ops["Alert + Replay Tooling"]
```

---

## Question 67: Protecting S3 Media Assets with CloudFront Signed Cookies
**Interviewer:** *"A customer purchases access to a premium train route documentary video. If you serve media via public S3 URLs, users share the link on forums. Signed URLs require re-signing every individual HLS chunk (`.ts`). How do CloudFront Signed Cookies protect multi-chunk HLS streams?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Securing HLS video is fundamentally different from gating a single PDF—a one-hour stream spans a master playlist, multiple media playlists, and hundreds of .ts chunk files. Using CloudFront Signed URLs fails at scale because every single .ts entry inside an .m3u8 playlist would require unique query-string signatures, shattering player caching and complicating manifest generation.
>
> The production standard is CloudFront Signed Cookies. Once the user's entitlement is verified, our auth service issues three RSA-signed cookies marked HttpOnly, Secure, and SameSite=None: CloudFront-Policy scoping access to /videos/premium_101/* with an expiration timestamp, CloudFront-Signature, and CloudFront-Key-Pair-Id.
>
> From there, the browser automatically attaches those cookies to master.m3u8 and every segment_01.ts and segment_02.ts request. CloudFront Edge nodes validate the signature locally in microseconds—so anyone pasting a leaked .ts link into an incognito window gets an immediate HTTP 403 Forbidden."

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

## Question 68: HTML5 Video Player Buffering & Bandwidth Telemetry in React
**Interviewer:** *"In a Next.js video portal, how do you build an instrumented video player that tracks user buffer starvation, video stalls, and playback bitrate to emit Quality of Experience (QoE) telemetry to PostHog or Datadog?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "If you wait for customer support tickets to discover regional playback stuttering, your subscribers have already churned. Tracking Quality of Experience directly inside the browser lets us spot CDN latency spikes and player starvation in real time.
>
> In React, we instrument the HTML5 video element using native Media Events. First, we monitor buffer health by computing BufferAhead as buffered.end(current) minus video.currentTime, flagging imminent starvation whenever headroom drops below 2 seconds. Second, we measure stalls precisely: we record a start timestamp on waiting and stalled events, then calculate now minus stallStart the instant playing resumes.
>
> Every 10 seconds—or immediately upon any stall—we emit a lightweight telemetry beacon carrying videoId, currentBitrate, stallCount, totalStallDurationMs, bufferLengthSec, and droppedFrames from videoElement.getVideoPlaybackQuality().droppedVideoFrames. Streaming these beacons into PostHog and Prometheus exposes regional CDN degradation long before users complain."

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

## Question 69: High-Volume PDF Document Ingestion (RAG Q&A Pipeline)
**Interviewer:** *"On your resume, you built a production RAG document Q&A agent for PDFs with event-driven orchestration, step-level observability, and per-user rate limiting. When a user uploads a 500-page scanned PDF, text extraction locks CPU threads for 30 seconds. How do you design an asynchronous, chunked document ingestion pipeline?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Most engineers try to parse a 500-page PDF inside a synchronous API request—in reality, that triggers an HTTP 504 gateway timeout and pins the pod at 100% CPU, starving every other user. We solve this with an asynchronous, event-driven ingestion pipeline built for step-level observability. First, the client uploads the PDF directly to S3, while our API creates a `document_job` record marked `PROCESSING` and returns a job ID immediately. Next, an SQS worker uses Apache PDFBox or PyMuPDF to slice the 500-page file into 25-page chunks, fanning those 20 tasks out across parallel background worker threads. Each worker extracts text, generates embeddings via OpenAI or HuggingFace models, and writes vectors into PostgreSQL `pgvector`. Throughout Parsing, Chunking, Embedding, and Indexing, workers update a Redis Hash at `job:progress:{jobId}` so the React frontend can poll a live progress bar via TanStack Query. Finally, a distributed Redis semaphore caps each user at 2 concurrent ingestion jobs so nobody uploading 50 PDFs can starve the cluster."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Q["Query + Tenant ACL"] --> Hyb["Hybrid Search: BM25 + HNSW Vector"]
    Hyb --> RRF["Reciprocal Rank Fusion (Top-50)"]
    RRF --> Rerank["Cross-Encoder Reranker (Top-5)"]
    Rerank --> LLM["Grounded Prompt + Citations"]
```

---

## Question 70: Eliminating S3 Cloud Storage Leaks from Incomplete Uploads
**Interviewer:** *"When clients initiate multipart uploads to AWS S3 but abandon them midway due to network failures or closing tabs, S3 permanently stores those uploaded chunks and charges for them every month. How do you automate the cleanup of incomplete multipart uploads?"*

### 🎙️ Spoken Verbal Response (1.5 - 2 Minutes)
> "Here is a cloud cost leak that hides in plain sight: incomplete S3 Multipart Uploads. Each part sits in S3 as an independent block until `CompleteMultipartUpload` runs. If a client uploads 90 of 100 parts of a 2GB file and crashes, 1.8GB stays behind forever—invisible to `s3 ls`, yet billed by AWS, wasting thousands of dollars across millions of uploads. Rather than maintaining custom cleanup cron jobs, we configure a declarative S3 Bucket Lifecycle rule, `AutoAbortIncompleteMultipartUploads`, setting `AbortIncompleteMultipartUpload` with `DaysAfterInitiation` to 7 days. S3 automatically deletes orphaned chunks after 7 days, ensuring 100% cost hygiene."

```xml
<Rule>
    <ID>AutoAbortIncompleteMultipartUploads</ID>
    <Status>Enabled</Status>
    <Filter><Prefix></Prefix></Filter>
    <AbortIncompleteMultipartUpload>
        <DaysAfterInitiation>7</DaysAfterInitiation>
    </AbortIncompleteMultipartUpload>
</Rule>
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
