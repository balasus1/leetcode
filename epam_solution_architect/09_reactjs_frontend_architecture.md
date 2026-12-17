# 09: React.js, Next.js & Frontend Architecture (Basic → Advanced)

> Resume: React.js, Next.js, TypeScript, TailwindCSS, SCSS, Jest; React admin console for the scheduler; getConsenso (Next.js); System Design Studio (Next.js, React Flow, Mermaid, PostHog); Lighthouse performance work.
> Existing material: [react-interview-showcase/](../react-interview-showcase), [reactjs/](../reactjs).

| Level | Questions |
|---|---|
| Basic | B1–B10 |
| Medium | M1–M12 |
| Advanced | A1–A7 |

---

## Basic

### B1. Virtual DOM and reconciliation?
🎤 "Think of the **Virtual DOM** like an architect's blueprint revision: instead of knocking down an entire building to move one door, you compare the new blueprint to the old one and patch only what changed. When state updates, React builds a lightweight new element tree, **diffs** it against the previous tree, and commits minimal DOM mutations. Two heuristics keep that diff fast: different element types replace the whole subtree, and **keys** track list items across renders. In React 18, the **Fiber architecture** breaks that work into interruptible chunks, unlocking smooth concurrent rendering."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    State["setState / Input"] --> Sched["Scheduler (Sync vs Transition Lane)"]
    Sched --> Render["Render Phase (Interruptible)
Build workInProgress Tree"]
    Render --> Commit["Commit Phase (Sync)
Swap current <-> workInProgress + DOM"]
```

### B2. Props vs state?
🎤 "Here is the cleanest mental model: **props** are the arguments handed into a function—external, read-only inputs owned by the parent. **State** is a component's private memory—data that evolves over time and triggers a re-render whenever it changes. The classic trap architects catch in code reviews is duplicating derived values into state, which creates sync bugs; always compute derived values directly during render instead. And whenever two sibling components need the same mutable truth, **lift that state up** to their closest common parent so data keeps flowing cleanly downward."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    State["setState / Input"] --> Sched["Scheduler (Sync vs Transition Lane)"]
    Sched --> Render["Render Phase (Interruptible)
Build workInProgress Tree"]
    Render --> Commit["Commit Phase (Sync)
Swap current <-> workInProgress + DOM"]
```

### B3. Rules of hooks?
🎤 "Imagine a row of numbered lockers where React knows which locker belongs to which variable purely by the order you walk down the hallway. That is why the **rules of hooks** are non-negotiable: call hooks only at the top level of a component or a custom hook—never inside conditionals, loops, or nested functions. Break that call order on a re-render, and React pairs the wrong state with the wrong hook. We enforce it automatically with the ESLint hooks plugin, and package reusable stateful logic cleanly into custom hooks like `useJobStatus`."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctx["Problem Context & NFRs"] --> Pattern["Architecture Pattern (ADR Trade-Offs)"]
    Pattern --> Impl["Production Guardrails (Resilience, Security, OTel)"]
```

### B4. `useEffect`: dependencies and cleanup?
🎤 "Think of `useEffect` not as a lifecycle hook, but as a bridge to **external systems**—subscriptions, timers, or imperative DOM APIs. Its dependency array must list every reactive value inside: omit one and you hit stale closures; pass an object recreated on every render and you trigger an infinite loop. Always return a **cleanup function** to close WebSockets or cancel fetches with `AbortController`. Most importantly, never abuse `useEffect` to derive state or react to user clicks—and for server data fetching, reach for **TanStack Query** instead."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Hook["Render #N"] --> Slots["Fiber MemoizedState List (Fixed Call Order)"]
    RC["React Compiler"] -->|"Auto-Cache References"| Skip["Skip Redundant Child Re-Renders"]
    Clean["useEffect Cleanup -> abort / clearTimer"] -->|"Prevents Leaks"| Slots
```

### B5. Why are keys important in lists?
🎤 "Keys act like permanent employee badges during React's **reconciliation**. Without them, React only sees positions in a line—so if someone steps out or cuts in, everyone shifts seats while keeping the previous person's clipboard. That is exactly what happens when you use **array indexes as keys** on lists that reorder, insert, or delete: component state, like a typed input value, silently sticks to the wrong row. Always bind lists to **stable, unique IDs** from your data so React tracks identity accurately across every update."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    State["setState / Input"] --> Sched["Scheduler (Sync vs Transition Lane)"]
    Sched --> Render["Render Phase (Interruptible)
Build workInProgress Tree"]
    Render --> Commit["Commit Phase (Sync)
Swap current <-> workInProgress + DOM"]
```

### B6. Controlled vs uncontrolled components?
🎤 "Choosing between controlled and uncontrolled inputs is deciding who holds the steering wheel. In a **controlled component**, React state is the single source of truth via `value` and `onChange`, giving you instant keystroke validation and dynamic UI feedback at the cost of re-rendering on every character. In an **uncontrolled component**, the DOM keeps the value and you read it through a ref—much lighter and faster on huge forms. That is why tools like **React Hook Form** favor uncontrolled inputs for speed, paired cleanly with **Zod** for schema validation."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctrl["Controlled: React State Owns Value -> Instant Validation + Re-Render"]
    Unctrl["Uncontrolled: DOM + ref Owns Value -> Zero Keystroke Re-Render (Submit Read)"]
```

### B7. Next.js rendering modes?
🎤 "Next.js lets you match rendering cost to how fast data changes, like printing a book versus broadcasting live news. **SSG** pre-renders at build time, **ISR** refreshes static pages in the background, **SSR** renders fresh HTML per request for SEO, and **CSR** runs in the browser. With App Router, **React Server Components** ship zero client JavaScript by default alongside **Suspense** streaming. On **getConsenso**, we blend both: static marketing pages drive SEO for 50k monthly visitors, while server and client components power the authenticated workspace."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant Browser
    participant Server as Next.js Node/Edge Server
    participant DB as Backend / DB
    Browser->>Server: GET /dashboard
    Server->>DB: Server Component Query 0KB Client Bundle
    Server-->>Browser: Stream Shell HTML + RSC Payload
    Server-->>Browser: Stream Suspense Widget Chunk
    Browser->>Browser: Selective Hydration on User Interaction
```

### B8. What is JSX?
🎤 "**JSX** isn't HTML inside JavaScript—it's expressive syntax sugar that compiles straight into `React.createElement` calls or the modern JSX runtime, letting components pair markup and rendering logic in one place. You embed JavaScript expressions inside `{}` and get a critical **security guardrail** for free: JSX automatically escapes values before rendering, blocking cross-site scripting by default. The moment someone reaches for `dangerouslySetInnerHTML` to bypass that escaping, I treat it as an immediate code-review red flag requiring strict sanitization."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Internet["Internet Traffic"] --> Shield["AWS Shield Edge DDoS"]
    Shield --> WAF["AWS WAF (SQLi, XSS, Bot Rules)"]
    WAF --> ALB["ALB + Rate Limiter"]
    ALB --> App["CSP + HttpOnly Cookie + Parameterized SQL"]
    App --> Out{"Outbound Call?"}
    Out -->|"SSRF Allowlist
Block 169.254.169.254"| SafeExt["Approved External API"]
    App -->|"BOLA Object Ownership Check"| DB[("Encrypted DB")]
```

### B9. Context API: when and when not?
🎤 "Think of React's **Context API** like a building's PA system—ideal for rare, global announcements, terrible for rapid-fire one-on-one chat. Context cleanly eliminates prop drilling for **low-frequency values** like theme, authenticated user, locale, or feature flags. It is *not* a general state manager for hot, fast-changing data, because every single consumer re-renders whenever the context value changes. To protect performance, split coarse contexts apart, memoize provider values, and hand high-frequency state to a dedicated store library instead."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    State["setState / Input"] --> Sched["Scheduler (Sync vs Transition Lane)"]
    Sched --> Render["Render Phase (Interruptible)
Build workInProgress Tree"]
    Render --> Commit["Commit Phase (Sync)
Swap current <-> workInProgress + DOM"]
```

### B10. Why TypeScript in React?
🎤 "Think of TypeScript as a pre-flight checklist: it catches mismatched expectations on the ground before users ever hit them in production. With **typed props and state**, the compiler catches bugs early, unlocks safe IDE refactoring, and enforces **explicit API contracts**. I generate those types directly from OpenAPI—just as getConsenso generates TypeScript stubs—so front end and back end cannot drift apart. Using **discriminated unions** for UI states like `loading | error | success` makes impossible screens unrepresentable. You pay a small upfront typing cost, and in return eliminate entire classes of runtime surprises."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ext["External Web/Mobile"] -->|"REST /v1 or GraphQL + DataLoader"| BFF["API Gateway / BFF"]
    BFF -->|"Internal gRPC (Protobuf HTTP/2)"| Core["Backend Microservices"]
    Core -->|"Cursor Seek WHERE (ts, id) < (:cur)"| DB[("Database")]
```

---

## Medium

### M1. State management choices: Context vs Redux Toolkit vs Zustand vs TanStack Query?
🎤 (~1.5 min) "Treating all application state the same way is like storing groceries, furniture, and passports in one giant closet. First, split state by type. **Server state**—remote data like jobs or bookings—belongs in **TanStack Query**, RTK Query, or SWR, which handle caching, deduplication, background refetches, retries, pagination, and optimistic updates. That alone eliminates most of what teams mistakenly stuff into Redux. Keep local client UI state in `useState` or `useReducer`, and put filters or pagination in **URL state** so views stay shareable. Reserve **global client state** for essentials like auth sessions or wizard progress across routes: Context for low-frequency updates, Zustand for lean selector-based stores, and Redux Toolkit when large teams need strict patterns, middleware, and time-travel devtools. In our scheduler admin console, job lists and run history lived in server state with polling or refetch, filters lived in the URL, and only the auth session was global."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    UI["React Component"] -->|"Batch / GraphQL / Aggregated BFF"| Net["Deduplicated Network Call (-80% Requests)"]
    Net --> Cache["TanStack Query Server Cache (TTL + Tag Invalidate)"]
    Local["Zustand Minimal UI Store"] --> UI
```

### M2. Memoization: `useMemo`, `useCallback`, `React.memo`: when?
🎤 (~1 min) "Premature memoization is like bubble-wrapping every dish before you even know which ones are fragile. I reach for memoization only when profiling proves a real bottleneck. `React.memo` skips re-rendering a child when its props remain shallow-equal, while `useCallback` and `useMemo` keep reference stability for memoized children or cache genuinely expensive computations. The trade-off is real: overusing them adds complexity and memory overhead for zero gain, and the **React Compiler** now automates much of this anyway. Before reaching for hooks, fix the **component structure** first—move state down closer to where it is used, split components, pass children as props so parents don't re-render subtrees, and **virtualize long lists**."

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Hook["Render #N"] --> Slots["Fiber MemoizedState List (Fixed Call Order)"]
    RC["React Compiler"] -->|"Auto-Cache References"| Skip["Skip Redundant Child Re-Renders"]
    Clean["useEffect Cleanup -> abort / clearTimer"] -->|"Prevents Leaks"| Slots
```

### M3. Code splitting and lazy loading? ✅
🎤 (~1 min) "Shipping your entire application on first load is like handing someone a thousand-page manual when they only asked for the index. **Code splitting** delivers only what the current screen needs. Start by splitting per route with `React.lazy` and `Suspense`—or automatically in Next.js—then use dynamic `import()` to **lazy-load heavy components** like charts, editors, Mermaid rendering, or the **React Flow** canvas in System Design Studio, while prefetching likely next routes. To keep bundles lean, inspect them with a bundle analyzer, swap heavy dependencies like Moment.js for `date-fns`, and use tree-shakable imports. The trade-off is managing loading boundaries cleanly, which is why route splits plus targeted heavy-widget lazy loading anchored our Lighthouse-driven fix in ticketing."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Shell["Host App Shell (Auth + Router)"] -->|"Dynamic import()"| Chunk1["Lazy Route Chunk"]
    Shell -->|"remoteEntry.js"| MFE["Independent Remote MFE"]
    Shared["Shared React + UI Singleton"] --> Shell
    Shared --> MFE
```

### M4. How do you improve Core Web Vitals? ✅
🎤 (~1.5 min) "Core Web Vitals are how users actually feel speed—when the page looks ready, reacts smoothly, and stops jumping around. For **LCP**, optimize the hero image with Next.js `<Image>`, preload hints, and modern formats, pair SSR or SSG with a CDN for fast first paint, and cut render-blocking CSS and JS. For **INP**, keep the main thread free: break up long tasks, defer non-critical scripts, wrap expensive updates in `useTransition`, avoid heavy synchronous work in handlers, and virtualize lists. For **CLS**, reserve dimensions for images and ads, never inject content above existing content, and use smart `font-display` strategies. Because lab and field data differ, I enforce **Lighthouse** budgets in CI to fail bloated builds alongside **real user monitoring** in production—pairing Lighthouse end-to-end diagnosis with JMeter on the back end."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant Browser
    participant Server as Next.js Node/Edge Server
    participant DB as Backend / DB
    Browser->>Server: GET /dashboard
    Server->>DB: Server Component Query 0KB Client Bundle
    Server-->>Browser: Stream Shell HTML + RSC Payload
    Server-->>Browser: Stream Suspense Widget Chunk
    Browser->>Browser: Selective Hydration on User Interaction
```

### M5. Error boundaries?
🎤 (~45 s) "Think of an **Error Boundary** as a circuit breaker in your home's electrical panel: if one room shorts out, the whole house doesn't go dark. Implemented as class components or with `react-error-boundary`, they catch render errors inside their React subtree and display a **fallback UI** instead of a blank white screen. As an architect, I place them per route or widget, report failures to monitoring like Sentry with the **trace ID** attached, and offer a clean retry action. The key trade-off to keep in mind is scope: Error Boundaries do not catch failures in event handlers or asynchronous code, so those must still be handled explicitly."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctx["Problem Context & NFRs"] --> Pattern["Architecture Pattern (ADR Trade-Offs)"]
    Pattern --> Impl["Production Guardrails (Resilience, Security, OTel)"]
```

### M6. Testing React apps? ✅
🎤 (~1 min) "Good front-end testing mirrors how a customer uses your app, not how a developer wired the internals. At the component layer, I pair **Jest or Vitest** with **React Testing Library**, testing behaviour through accessible roles and labels rather than implementation details. To cover error and streaming cases deterministically without hitting live backends, I mock HTTP at the network layer with **MSW**. For critical end-to-end journeys—like login, booking, or pausing a job with confirmation—I rely on **Playwright**, backed by axe accessibility checks and visual regression for the design system. To balance confidence with fast pipelines, I enforce **coverage thresholds** in CI quality gates as in OpenHands—and in getConsenso, where Vitest gave us full coverage on the circuit-breaker SDK module."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    autonumber
    actor User as Browser SPA
    participant BFF as API Gateway / BFF
    participant IdP as Okta / IdP
    participant API as Resource Service
    User->>BFF: GET /auth/login
    BFF->>IdP: Redirect with code_challenge S256 and state
    IdP-->>User: Login and MFA then return auth code
    User->>BFF: GET /callback with code and state
    BFF->>IdP: POST /token with code, code_verifier and client_secret
    IdP-->>BFF: ID Token, Access JWT and Refresh Token
    BFF-->>User: Set-Cookie __Host-sid HttpOnly Secure SameSite=Lax
    User->>BFF: API Request with HttpOnly Cookie
    BFF->>API: Forward with Authorization Bearer AccessJWT
    API->>API: Verify JWKS signature, iss, aud, exp and tenant_id
```

### M7. Forms at scale: validation and UX?
🎤 (~45 s) "Enterprise forms are where bad UX and subtle data bugs collide—like filling out a tax form that loses half your entries on submit. I standardize on **React Hook Form** paired with **Zod** schemas, reusing those exact schema types for API payloads—often generated straight from **OpenAPI** so client and server validation never drift. For async validation—like checking whether a cron expression is valid—debounce requests so typing stays responsive, and surface clear, accessible error messages. Finally, disable double-submits in the UI and attach an **idempotency key** on critical submissions like payments so a network retry never processes twice."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctrl["Controlled: React State Owns Value -> Instant Validation + Re-Render"]
    Unctrl["Uncontrolled: DOM + ref Owns Value -> Zero Keystroke Re-Render (Submit Read)"]
```

### M8. Data fetching patterns and caching with TanStack Query?
🎤 (~1 min) "Manually wiring server fetches is like building your own parcel tracking system for every request. **TanStack Query** models remote data as a cache keyed by resource shape—such as `['jobs', {status, page}]`—with a tuned `staleTime` per data type and background refetches on focus. For large datasets, it handles pagination via `keepPreviousData` or infinite queries and pairs with Suspense streaming in Next.js. After mutations, invalidate affected keys—or apply **optimistic updates**, like showing a job as PAUSED instantly and rolling back cleanly if the server returns a 409. For resilience, configure **retries with backoff** on transient errors while explicitly skipping retries on 4xx responses."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    UI["React Component"] -->|"Batch / GraphQL / Aggregated BFF"| Net["Deduplicated Network Call (-80% Requests)"]
    Net --> Cache["TanStack Query Server Cache (TTL + Tag Invalidate)"]
    Local["Zustand Minimal UI Store"] --> UI
```

### M9. Real-time updates in the UI: WebSocket vs SSE vs polling? ✅
🎤 (~1 min) "Choosing real-time transport is like deciding between checking your mailbox, tuning into a radio broadcast, or opening a two-way phone call. **Polling** is the simplest choice and fits low-frequency views like refreshing job status every 10 seconds. **SSE** gives you server-to-client streaming over HTTP with automatic reconnects and clean proxy traversal—ideal for status feeds and LLM token streaming. **WebSockets** deliver bidirectional, low-latency channels for chat, collaboration, or high-frequency live tracking. For live train movement, we used socket-based push backed by caching and a CDN; today I would put managed WebSockets or SSE behind a gateway. Whichever you choose, design for resilience: reconnect with backoff, resubscribe, catch up missed messages via a last event ID, and throttle UI updates with `requestAnimationFrame` or batching."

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

### M10. Accessibility as an architect's concern?
🎤 (~45 s) "Building an app without accessibility is like opening a flagship building with stairs and no ramps—it excludes users and creates immediate legal exposure. As an architect, I treat **WCAG 2.2 AA** as a core non-functional requirement, not a final polish task. That means semantic HTML, keyboard navigation, disciplined focus management in modals, strong colour contrast, clear input labels, and **ARIA** only when native semantics fall short—such as ARIA live regions announcing job status updates. To enforce it reliably, we combine automated **axe checks** in CI with manual screen-reader testing on key journeys, which is also a legal requirement for many EPAM clients."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Tenant["Tenant Theme Manifest (Tokens + Flags)"] --> Root[":root CSS Variables"]
    Headless["Headless Hook (Keyboard Nav + ARIA)"] --> Table["Reusable DataTable (Virtual Scroll)"]
    Root --> Table
    CI["CI Gate: axe-core + Playwright a11y"] --> Table
```

### M11. Styling approach: Tailwind vs SCSS vs CSS-in-JS? ✅
🎤 (~45 s) "Picking a styling strategy is really choosing how your team balances iteration speed and consistency against bespoke control. Having shipped production apps with both **Tailwind** and **SCSS**, Tailwind is my choice for getConsenso and System Design Studio: utility classes backed by a consistent **design-token system** produce tiny production CSS and fast iteration. **SCSS modules** fit teams with strong traditional CSS skills building complex, bespoke components. What I avoid in new Next.js apps is **runtime CSS-in-JS** like styled-components—its runtime overhead slows rendering and conflicts directly with React Server Components."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant Browser
    participant Server as Next.js Node/Edge Server
    participant DB as Backend / DB
    Browser->>Server: GET /dashboard
    Server->>DB: Server Component Query 0KB Client Bundle
    Server-->>Browser: Stream Shell HTML + RSC Payload
    Server-->>Browser: Stream Suspense Widget Chunk
    Browser->>Browser: Selective Hydration on User Interaction
```

### M12. Securing a React application?
🎤 (~1 min) "Front-end security starts with one humbling truth: everything in the browser runs on someone else's machine. Lean on React's escaping and never feed untrusted content to `dangerouslySetInnerHTML`—if unavoidable, sanitize with DOMPurify and enforce a **Content Security Policy**. Never store tokens in `localStorage`; prefer a **BFF with `httpOnly` cookies** and CSRF protection, or in-memory tokens with PKCE. Remember that client checks are UX only, so **validate and authorize on the server** every time—even when buttons are hidden by role. Finally, run dependency scanning, apply Subresource Integrity to third-party scripts, and keep secrets out of front-end env vars since anything `NEXT_PUBLIC_` is public."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    autonumber
    actor User as Browser SPA
    participant BFF as API Gateway / BFF
    participant IdP as Okta / IdP
    participant API as Resource Service
    User->>BFF: GET /auth/login
    BFF->>IdP: Redirect with code_challenge S256 and state
    IdP-->>User: Login and MFA then return auth code
    User->>BFF: GET /callback with code and state
    BFF->>IdP: POST /token with code, code_verifier and client_secret
    IdP-->>BFF: ID Token, Access JWT and Refresh Token
    BFF-->>User: Set-Cookie __Host-sid HttpOnly Secure SameSite=Lax
    User->>BFF: API Request with HttpOnly Cookie
    BFF->>API: Forward with Authorization Bearer AccessJWT
    API->>API: Verify JWKS signature, iss, aud, exp and tenant_id
```

---

## Advanced

### A1. Micro-frontends: when, and how?
🎤 (~1.5 min) "Micro-frontends are an organizational scaling tool, not a technical badge of honor—think of a mall where different brands remodel their own storefronts without shutting down the building. Adopt them only when **multiple teams** must ship parts of one large UI independently, on separate release cadences, or across mixed frameworks during a migration. Options range from build-time npm packages—simple, yet releases stay coupled—to runtime composition via **Module Federation** for independent deploys and shared dependencies, server or edge includes, or iframes when strict isolation outweighs clunky UX. The costs are real: duplicated dependencies, design and state drift, shared routing and auth friction, and performance hits. Mitigate with a **thin app shell** owning auth and routing, a shared design system, strict shared-dependency versions, and explicit event or prop contracts. For a single team, a modular monolith in an **Nx or Turborepo** monorepo wins every time."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctrl["Controlled: React State Owns Value -> Instant Validation + Re-Render"]
    Unctrl["Uncontrolled: DOM + ref Owns Value -> Zero Keystroke Re-Render (Submit Read)"]
```

### A2. Frontend architecture for the scheduler admin console ✅
🎤 (~1.5 min) "Think of the scheduler admin console like an air-traffic control tower: operators need instant clarity without ever triggering a dangerous move by accident. Built as a **React + TypeScript SPA**, it structures routes around Jobs, Job Detail—covering definition, chain view, and run history—Runs, Audit, and Admin. Server state flows through **TanStack Query** against an OpenAPI-generated client so types match the contract, using polling for lists and SSE for open job detail. Authorization uses **OIDC PKCE through a BFF**, hiding actions like pause, resume, stop, or delete by role while the API enforces access. Updates feel crisp via optimistic transitions that roll back on a 409 conflict, and destructive actions require a confirmation dialog showing downstream chained jobs. Large tables are virtualized with cursor-based server pagination, job chains render via **React Flow** as in System Design Studio, Sentry captures errors with trace IDs alongside Web Vitals, and RTL, MSW, and Playwright verify critical journeys like pausing a job."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    autonumber
    actor User as Browser SPA
    participant BFF as API Gateway / BFF
    participant IdP as Okta / IdP
    participant API as Resource Service
    User->>BFF: GET /auth/login
    BFF->>IdP: Redirect with code_challenge S256 and state
    IdP-->>User: Login and MFA then return auth code
    User->>BFF: GET /callback with code and state
    BFF->>IdP: POST /token with code, code_verifier and client_secret
    IdP-->>BFF: ID Token, Access JWT and Refresh Token
    BFF-->>User: Set-Cookie __Host-sid HttpOnly Secure SameSite=Lax
    User->>BFF: API Request with HttpOnly Cookie
    BFF->>API: Forward with Authorization Bearer AccessJWT
    API->>API: Verify JWKS signature, iss, aud, exp and tenant_id
```

### A3. React 18/19 concurrency features: practical use?
🎤 (~1 min) "Before React 18, every state update held the same VIP pass—so filtering a massive table could freeze a user's keystrokes. Concurrency lets you separate urgent interactions from expensive updates. With `useTransition` and `startTransition`, typing stays responsive while a large filtered list re-renders in the background, and `useDeferredValue` lets heavy derived views lag gracefully. Pairing **Suspense** with **streaming SSR** in Next.js displays the shell immediately while slower sections stream in. React 19 pushes this further with **Actions**, `useActionState`, `useOptimistic` for forms and mutations, `use()` for promises, and **Server Components** with Server Actions in Next.js. Architecturally, this cuts client JavaScript while making loading states declarative instead of hand-managed."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant Browser
    participant Server as Next.js Node/Edge Server
    participant DB as Backend / DB
    Browser->>Server: GET /dashboard
    Server->>DB: Server Component Query 0KB Client Bundle
    Server-->>Browser: Stream Shell HTML + RSC Payload
    Server-->>Browser: Stream Suspense Widget Chunk
    Browser->>Browser: Selective Hydration on User Interaction
```

### A4. Performance with very large interactive canvases (System Design Studio with React Flow) ✅
🎤 (~1 min) "Rendering hundreds of interactive nodes on one canvas is like staging a busy intersection—if every building repaints when one car moves, everything stalls. In **System Design Studio** with **React Flow**, we kept node components lightweight and memoized, and managed graph state with selector-based subscriptions—React Flow uses **Zustand** internally—so dragging one node never re-renders the whole canvas. To trim DOM work, we enabled **viewport culling** via `onlyRenderVisibleElements`, debounced expensive layout and cost-estimation recalculations, offloaded heavy math to a Web Worker, and lazy-loaded Mermaid diagram rendering. Crucially, we didn't guess where to tune: **PostHog analytics** showed which features users actually used, focusing optimization where it mattered most."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctrl["Controlled: React State Owns Value -> Instant Validation + Re-Render"]
    Unctrl["Uncontrolled: DOM + ref Owns Value -> Zero Keystroke Re-Render (Submit Read)"]
```

### A5. Monorepo and design system strategy?
🎤 (~1 min) "Without a shared foundation, multiple enterprise apps quickly drift into look-alike strangers with five competing button components. A **monorepo**—using **Nx or Turborepo** with `pnpm` workspaces—unites your apps, a shared UI library, OpenAPI-generated API clients, and unified lint and TypeScript configs. Inside the shared UI package, **design tokens** and accessible components live in **Storybook** with visual tests, using semantic versioning whenever shared packages are published. The architectural payoff is consistency without slowing teams down: **affected-only builds and tests** paired with remote caching keep CI fast as the codebase scales."

#### Visual Architecture / Flow

```mermaid
classDiagram
    class PaymentRouter {
        -Map strategies
        +route(type, order)
    }
    class PaymentStrategy {
        <<interface>>
        +execute(order)
    }
    class CardStrategy
    class AchStrategy
    PaymentRouter --> PaymentStrategy
    PaymentStrategy <|.. CardStrategy
    PaymentStrategy <|.. AchStrategy
```

### A6. SSR/RSC vs SPA for an enterprise app: decision criteria?
🎤 (~1 min) "Choosing between SSR, React Server Components, and an SPA is like deciding whether to print a newspaper or hand out a workshop toolkit—it depends on who arrives first and what they do next. I evaluate six criteria: **SEO and first-load performance**, data freshness, the **authentication model** (since cookies pair naturally with SSR), hosting constraints (a Node server versus static hosting on S3 and CloudFront), team skills, and interactivity depth. Internal admin consoles like our scheduler UI—behind login, highly interactive, zero SEO need—work cleanly as **SPAs on a CDN**. Public product pages like getConsenso's marketing site win with **Next.js static and server rendering**."

#### Visual Architecture / Flow

```mermaid
sequenceDiagram
    participant Browser
    participant Server as Next.js Node/Edge Server
    participant DB as Backend / DB
    Browser->>Server: GET /dashboard
    Server->>DB: Server Component Query 0KB Client Bundle
    Server-->>Browser: Stream Shell HTML + RSC Payload
    Server-->>Browser: Stream Suspense Widget Chunk
    Browser->>Browser: Selective Hydration on User Interaction
```

### A7. Frontend decisions that could be better ✅
🎤 (~45 s) "Every seasoned architect keeps a short list of past calls they would handle differently today. In early React projects, we stored server data inside **Redux** with hand-written fetching, caching, and loading flags—piles of boilerplate that **TanStack Query** now replaces cleanly. We also stored auth tokens in `localStorage` before migrating to a **BFF pattern** with safer cookie boundaries. Finally, we kept **performance budgets** out of CI, letting bundle bloat creep in silently until Lighthouse caught it. Today, those budgets fail the build before bloat ever reaches production."

#### Visual Architecture / Flow

```mermaid
flowchart LR
    UI["React Component"] -->|"Batch / GraphQL / Aggregated BFF"| Net["Deduplicated Network Call (-80% Requests)"]
    Net --> Cache["TanStack Query Server Cache (TTL + Tag Invalidate)"]
    Local["Zustand Minimal UI Store"] --> UI
```
