# Part 5: Rendering Architectures, SSR, RSC, Streaming & PPR (Q101 - Q125)

---

### Q101: What are the fundamental Rendering Architectures in modern React and how do they compare?
**Answer:**

```javascript
// Architecture Matrix in Next.js / React 19:
// 1. Static (SSG): export const dynamic = 'force-static';
// 2. Dynamic (SSR): export const dynamic = 'force-dynamic';
// 3. ISR: export const revalidate = 60; // 60s cache
// 4. Client Island (CSR): 'use client';
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    CSR["CSR: empty HTML, JS renders"] --> A["Slow first paint, SEO risk"]
    SSR["SSR: HTML per request"] --> B["Fast first paint, TTFB cost"]
    SSG["SSG / ISR: prebuilt HTML"] --> C["Fastest, static"]
    RSC["RSC + streaming + PPR"] --> D["Mix per component"]
```

---

### Q102: How does React Streaming SSR with HTML Suspense (`renderToPipeableStream`) work in Node.js?
**Answer:**

```javascript
import { renderToPipeableStream } from 'react-dom/server';
import App from './App';

app.get('/', (req, res) => {
  const stream = renderToPipeableStream(<App />, {
    bootstrapScripts: ['/bundle.js'],
    onShellReady() {
      res.setHeader('Content-type', 'text/html');
      stream.pipe(res); // Stream HTML shell immediately!
    }
  });
});
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant B as Browser
    participant S as Node (renderToPipeableStream)
    B->>S: GET /page
    S-->>B: Shell HTML immediately
    S-->>B: Suspense chunks as data resolves + inline script swaps
    Note over B: Progressive paint, selective hydration
```

---

### Q103: What is the RSC Wire Format (Flight Protocol) and how are Server Components serialized?
**Answer:**

```javascript
// RSC Flight Wire Format Stream:
// M1:{"id":"./components/Button.js","chunks":["client-1"],"name":"Button"}
// J0:["$","div",null,{"className":"card","children":["$L1",{"label":"Buy Now"}]]
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    SC["Server Components tree"] --> Flight["Flight payload: row-based serialized tree"]
    Flight --> Refs["Client component references + props + promises"]
    Refs --> Client["Client reconstructs React tree"]
```

---

### Q104: What is the "Poisoning" problem in Server Components and how does the `server-only` package prevent it?
**Answer:**

```javascript
// lib/secrets.js
import 'server-only'; // Throws compile error if imported in 'use client' bundle!

export const PRIVATE_API_KEY = process.env.STRIPE_SECRET_KEY;
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Secret["Server-only code (DB, secrets)"] --> Leak["Imported by a client module"]
    Leak --> Bad["Leaked into bundle"]
    Guard["import 'server-only'"] --> Err["Build fails if reached from client"]
```

---

### Q105: How does Hydration work and what are the primary causes of Hydration Mismatches?
**Answer:**

```javascript
// ❌ Hydration Mismatch (Server renders one date, client renders another):
// <div>{new Date().toLocaleTimeString()}</div>

// ✅ Fix: Render on client only after mount:
export function SafeClientTime() {
  const [mounted, setMounted] = useState(false);
  useEffect(() => setMounted(true), []);
  if (!mounted) return null;
  return <span>{new Date().toLocaleTimeString()}</span>;
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    HTML["Server HTML"] --> Hyd["Hydrate: attach events + compare"]
    Hyd --> Mis{"Matches client render?"}
    Mis -->|"No: Date, Math.random, window, extension injected nodes"| Err["Hydration mismatch"]
```

---

### Q106: How do you suppress Hydration Mismatch warnings safely when differences are intentional?
**Answer:**

```javascript
export function DynamicTimestamp() {
  return (
    <time dateTime="2026-09-05" suppressHydrationWarning>
      {new Date().toLocaleDateString()}
    </time>
  );
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Intent["Intentional difference (timestamp, theme)"] --> Sup["suppressHydrationWarning on that element only"]
    Sup --> Safe["One level deep, text/attribute only"]
    Better["Or render after mount (useEffect)"] -.-> Intent
```

---

### Q107: What is the Island Architecture (Astro / Fresh) and how does it compare to React Server Components?
**Answer:**

```html
<!-- Astro Island Architecture: HTML static page + isolated interactive island -->
<header>Static Company Header (0KB JS)</header>
<main>
  <ReactInteractiveCart client:visible /> <!-- Hydrates ONLY when scrolled into view -->
</main>
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Island["Astro / Fresh islands: static HTML + small interactive islands"] --> A["Hydrate only islands"]
    RSC["React Server Components: component-level server/client split"] --> B["Single React tree, streaming"]
```

---

### Q108: How can a Server Component pass data to a Client Component, and what are the serialization rules?
**Answer:**

```javascript
// Server Component (app/page.js)
import { ClientCard } from './ClientCard';

export default async function Page() {
  const user = await db.user.findFirst();
  // Safe: Passing JSON-serializable plain object across network boundary:
  return <ClientCard user={{ id: user.id, name: user.name }} />;
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    SC["Server Component"] -->|"props"| CC["Client Component"]
    Props["Must be serializable: JSON-ish, Date, Map, Set, Promise, Server Actions"] --> OK["Allowed"]
    No["Functions, class instances, symbols"] --> Err["Not allowed"]
```

---

### Q109: How does Interleaving Server Components inside Client Components work via the `children` prop pattern?
**Answer:**

```javascript
// Client Component ('use client')
'use client';
export function ClientAccordion({ children }) {
  const [open, setOpen] = useState(false);
  return (
    <div>
      <button onClick={() => setOpen(!open)}>Toggle</button>
      {open && children} {/* Server Component rendered inside Client Component! */}
    </div>
  );
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    CCwrap["Client Component (state, interaction)"] --> Slot["{children}"]
    SCin["Server Component passed as children"] --> Slot
    Slot --> Render["Server part stays server-rendered inside client wrapper"]
```

---

### Q110: What is Edge Rendering (Cloudflare Workers / Vercel Edge) and how does `renderToReadableStream` function?
**Answer:**

```javascript
import { renderToReadableStream } from 'react-dom/server';
import App from './App';

export default {
  async fetch(request) {
    const stream = await renderToReadableStream(<App />);
    return new Response(stream, { headers: { 'content-type': 'text/html' } });
  }
};
```

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant DNS as Route 53 Health / ARC
    participant RegA as Region A Primary Active
    participant RegB as Region B Active / Warm
    participant Data as Global DB + MSK MirrorMaker2
    RegA->>Data: Sync Cross-Region Replication (RPO=0/Near-0)
    Note over DNS,RegA: Region A Health Check Fails
    DNS->>RegB: Shift Traffic < 30s RTO
    RegB->>Data: Promote Local Leader + Serve Writes
```

---

### Q111: What is Incremental Static Regeneration (ISR) and On-Demand Revalidation (`revalidatePath` / `revalidateTag`)?
**Answer:**

```javascript
// Server Action triggering instant ISR Cache Purge:
'use server';
import { revalidateTag } from 'next/cache';

export async function updateArticle(id, data) {
  await db.article.update({ where: { id }, data });
  revalidateTag('articles'); // Purges cached static HTML instantly across Edge CDNs!
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Request after revalidate window"] --> Stale["Serve cached static page"]
    Stale --> BG["Regenerate in background"]
    OD["revalidatePath / revalidateTag: on-demand"] --> BG
```

---

### Q112: How do you prevent Waterfall Requests in React Server Component architectures?
**Answer:**

```javascript
// ✅ Parallel Data Fetching in Server Components:
export default async function DashboardPage() {
  const [userPromise, statsPromise] = [
    db.getUser(),
    db.getStats()
  ];
  const [user, stats] = await Promise.all([userPromise, statsPromise]);
  return <DashboardView user={user} stats={stats} />;
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Seq["await A, then await B (waterfall)"] --> Slow["Latency adds up"]
    Par["Promise.all or start promises early, pass down"] --> Fast["Parallel"]
    Pre["Preload pattern + React.cache"] -.-> Par
```

---

### Q113: What is the difference between `<Suspense>` on the Server vs. `<Suspense>` on the Client?
**Answer:**

```javascript
// Streaming Suspense on Server:
<Suspense fallback={<NavbarSkeleton />}>
  <AsyncServerNavbar /> {/* Streams HTML chunk as soon as DB finishes */}
</Suspense>
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Srv["Server Suspense: streams HTML chunk when ready"] --> A["Server data fallback"]
    Cli["Client Suspense: fallback while lazy code / use() pending"] --> B["Client-side loading"]
```

---

### Q114: How does React Server Component Caching (`React.cache`) work and what is its request lifecycle?
**Answer:**

```javascript
import { cache } from 'react';
import db from '@/lib/db';

export const getSiteConfig = cache(async () => {
  return await db.config.findFirst(); // Memoized for the lifetime of 1 server request
});
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Call1["getUser() in Header"] --> RC["React.cache (per request)"]
    Call2["getUser() in Sidebar"] --> RC
    RC --> One["One DB call per render pass"]
    Scope["Cache lives for one request only"] -.-> RC
```

---

### Q115: What is the impact of CSS Delivery on Streaming SSR (Critical CSS Inlining)?
**Answer:**

```html
<!-- React 19 Stylesheet Precedence: Inlined before streamed HTML chunk -->
<link rel="stylesheet" href="/styles/streamed-widget.css" precedence="high" />
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Stream["Streaming chunks"] --> CSS["Render-blocking CSS in <head> early"]
    CSS --> Crit["Inline critical CSS in shell"]
    Crit --> Paint["No FOUC as chunks arrive"]
```

---

### Q116: How do you handle Authentication and Cookies inside React Server Components?
**Answer:**

```javascript
import { cookies } from 'next/headers';

export default async function ProfileServerComponent() {
  const cookieStore = await cookies();
  const token = cookieStore.get('auth_token')?.value;
  const user = await verifyJwtAndGetUser(token);

  return <div>Welcome back, {user.name}</div>;
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Req["Request with cookie"] --> RSC["cookies() / headers() in Server Component"]
    RSC --> Verify["Verify session on server"]
    Verify --> Render["Render user-specific UI (makes route dynamic)"]
```

---

### Q117: What is Static Site Generation (SSG) with Dynamic Route Parameters (`generateStaticParams`)?
**Answer:**

```javascript
export async function generateStaticParams() {
  const products = await db.products.findMany({ select: { id: true } });
  return products.map(p => ({ id: String(p.id) }));
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    gsp["generateStaticParams()"] --> List["Param list: /blog/a, /blog/b"]
    List --> Build["Build static pages"]
    Miss["dynamicParams: unknown slugs on demand"] -.-> Build
```

---

### Q118: How does Server-Side Request Deduplication work across `fetch()` calls?
**Answer:**

```javascript
// Next.js automatic fetch deduplication:
// Calling fetch() with same URL in 5 separate server components fires 1 single HTTP request:
const res = await fetch('https://api.domain.com/user', { next: { revalidate: 3600 } });
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    f1["fetch(url) in component A"] --> Memo["Request memoization by URL + options"]
    f2["fetch(url) in component B"] --> Memo
    Memo --> One["Single network call per render"]
```

---

### Q119: What are Client-Side Navigations in an RSC Application and why is it faster than standard MPAs?
**Answer:**

```javascript
import Link from 'next/link';

// Navigates via fetch('/rsc-payload') without full browser page reload:
<Link href="/analytics" prefetch={true}>Analytics</Link>
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Link["Click link"] --> Fetch["Fetch RSC payload for new route"]
    Fetch --> Diff["Merge: keep layouts + client state"]
    Diff --> Fast["No full page reload, only changed segments"]
```

---

### Q120: How do you handle Flash of Layout Shift (CLS) when streaming with Suspense?
**Answer:**

```javascript
// Dimension-Locked Skeleton matching exact pixel height of final grid:
<Suspense fallback={<div style={{ height: '350px', width: '100%' }} className="skeleton-box" />}>
  <AsyncProductGrid />
</Suspense>
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Late["Streamed content pops in late"] --> Shift["Layout shift"]
    Fix["Skeleton with reserved dimensions + stable shell"] --> OK["CLS near 0"]
```

---

### Q121: What is the difference between Static Export (`output: 'export'`) and Server Runtimes?
**Answer:**

```javascript
// next.config.js - Static HTML export mode:
module.exports = {
  output: 'export', // Produces pure static HTML/JS/CSS files in /out directory
  images: { unoptimized: true }
};
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Export["output: export"] --> Static["Pure static files on CDN, no server features"]
    Server["Server runtime"] --> Dyn["SSR, ISR, middleware, actions, image optimization"]
```

---

### Q122: How do you build an SEO-optimized Dynamic Open Graph (OG) Image Generator in React?
**Answer:**

```javascript
import { ImageResponse } from 'next/og';

export async function GET(request) {
  const { searchParams } = new URL(request.url);
  const title = searchParams.get('title') || 'Default Title';

  return new ImageResponse(
    (
      <div style={{ fontSize: 48, background: '#111', color: '#fff', width: '100%', height: '100%', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
        {title}
      </div>
    ),
    { width: 1200, height: 630 }
  );
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Route["opengraph-image route"] --> Satori["ImageResponse (JSX -> PNG)"]
    Satori --> Meta["Dynamic og:image per page"]
    Meta --> Share["Rich previews on social"]
```

---

### Q123: What is the role of React Server Actions in Form Progressive Enhancement?
**Answer:**

```javascript
// Works with 0 JavaScript enabled in browser via standard HTTP POST:
<form action={myServerAction}>
  <input name="email" required />
  <button type="submit">Subscribe</button>
</form>
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Form["<form action={serverAction}>"] --> NoJS["Works before JS loads (POST)"]
    NoJS --> Hyd["After hydration: enhanced, no reload"]
```

---

### Q124: How do you handle Stale Search Crawlers and Social Media Bots with Streaming SSR?
**Answer:**

```javascript
const isBot = /bot|googlebot|crawler|spider/i.test(req.headers['user-agent'] || '');
const stream = renderToPipeableStream(<App />, {
  [isBot ? 'onAllReady' : 'onShellReady']() {
    stream.pipe(res); // Bots receive 100% complete HTML before status code is sent!
  }
});
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Bot["Crawler / social bot"] --> Detect["Detect via user-agent"]
    Detect --> All["Wait for allReady: full HTML, not partial stream"]
    All --> SEO["Complete metadata + content indexed"]
```

---

### Q125: What is the future roadmap of React Server Functions beyond HTTP (WebSockets / gRPC)?
**Answer:**

```javascript
// Protocol-agnostic Server Action Invocation:
'use server';
export async function executeDistributedAction(rpcPayload) {
  return await grpcClient.dispatch(rpcPayload);
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Today["Server Functions over HTTP"] --> Future["Pluggable transports: WebSocket, gRPC"]
    Future --> Stream["Bidirectional + streaming RPC"]
```
