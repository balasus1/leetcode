# Part 6: Performance Optimization, Profiling & Memory (Q126 - Q150)

---

### Q126: How do you read and interpret a React DevTools Profiler Flamegraph and Ranked Chart?
**Answer:**

```javascript
// Programmatic Profiling Callback:
function onProfileRender(id, phase, actualDuration, baseDuration) {
  console.log(`[Profiler] ${id} - ${phase}: ${actualDuration.toFixed(2)}ms (Base: ${baseDuration.toFixed(2)}ms)`);
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Input Stream / Array"] -->|"Choose Optimal Strategy"| Algo["Track Invariant / Window / Heap / Visited Set"]
    Algo -->|"Maintain Optimal Bounds"| Res["Target Answer in O(n) or O(n log n)"]
```

---

### Q127: What is the difference between Component Render Time (Self Duration) and Subtree Duration (Base Duration)?
**Answer:**

```javascript
// Profiler duration breakdown:
// Self Duration: Pure computation inside this component alone
// Base Duration: Estimated worst-case time to render all children without memoization
<Profiler id="UserFeed" onRender={(id, phase, actualDuration, baseDuration) => {
  if (actualDuration > 16) console.warn('Frame dropped: took > 16ms');
}}>
  <UserFeed />
</Profiler>
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Hook["Render #N"] --> Slots["Fiber MemoizedState List (Fixed Call Order)"]
    RC["React Compiler"] -->|"Auto-Cache References"| Skip["Skip Redundant Child Re-Renders"]
    Clean["useEffect Cleanup -> abort / clearTimer"] -->|"Prevents Leaks"| Slots
```

---

### Q128: What are the primary causes of Unnecessary Re-Renders in React applications?
**Answer:**

```javascript
// ❌ Re-render Trap: Inline object reference constructed every render:
<UserProfile config={{ theme: 'dark', role: 'admin' }} />

// ✅ Fix: Move static objects outside component or use React Compiler:
const STATIC_CONFIG = { theme: 'dark', role: 'admin' };
<UserProfile config={STATIC_CONFIG} />
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    State["setState / Input"] --> Sched["Scheduler (Sync vs Transition Lane)"]
    Sched --> Render["Render Phase (Interruptible)
Build workInProgress Tree"]
    Render --> Commit["Commit Phase (Sync)
Swap current <-> workInProgress + DOM"]
```

---

### Q129: How do you implement List Virtualization using `@tanstack/react-virtual` for 100,000 items?
**Answer:**

```javascript
import { useVirtualizer } from '@tanstack/react-virtual';
import { useRef } from 'react';

export function VirtualizedList({ items }) {
  const parentRef = useRef(null);

  const virtualizer = useVirtualizer({
    count: items.length,
    getScrollElement: () => parentRef.current,
    estimateSize: () => 50,
    overscan: 5
  });

  return (
    <div ref={parentRef} style={{ height: '400px', overflow: 'auto' }}>
      <div style={{ height: `${virtualizer.getTotalSize()}px`, position: 'relative' }}>
        {virtualizer.getVirtualItems().map(virtualRow => (
          <div key={virtualRow.index} style={{ position: 'absolute', top: 0, transform: `translateY(${virtualRow.start}px)` }}>
            {items[virtualRow.index].name}
          </div>
        ))}
      </div>
    </div>
  );
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    In["Input Stream / Array"] -->|"Choose Optimal Strategy"| Algo["Track Invariant / Window / Heap / Visited Set"]
    Algo -->|"Maintain Optimal Bounds"| Res["Target Answer in O(n) or O(n log n)"]
```

---

### Q130: How do you offload heavy CPU computation (e.g. Data Parsing, Image Processing) to Web Workers in React?
**Answer:**

```javascript
// Web Worker Bridge:
const worker = new Worker(new URL('./filterWorker.js', import.meta.url));
worker.postMessage({ dataset: raw100kRows, query: 'searchTerm' });
worker.onmessage = (e) => setFilteredResults(e.data);
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Act["User Interaction"] --> State["Colocated State / Server Cache"]
    State --> Fiber["React Fiber Render + Diff"]
    Fiber --> DOM["Minimal DOM Commit (60fps)"]
```

---

### Q131: What are the most common Memory Leaks in React and how do you diagnose them?
**Answer:**

```javascript
// ❌ Memory Leak: Uncleared global listener retaining component scope:
useEffect(() => {
  window.addEventListener('resize', onResize);
  // Missing return () => window.removeEventListener('resize', onResize);
}, []);
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Hook["Render #N"] --> Slots["Fiber MemoizedState List (Fixed Call Order)"]
    RC["React Compiler"] -->|"Auto-Cache References"| Skip["Skip Redundant Child Re-Renders"]
    Clean["useEffect Cleanup -> abort / clearTimer"] -->|"Prevents Leaks"| Slots
```

---

### Q132: What is the "Children as Props" / Element Lifting optimization and why does it prevent child re-renders without `memo`?
**Answer:**

```javascript
// ✅ HeavyChild NEVER re-renders on count state updates:
function CounterWrapper({ children }) {
  const [count, setCount] = useState(0);
  return (
    <div onClick={() => setCount(c => c + 1)}>
      <span>{count}</span>
      {children} {/* Element reference is identical! */}
    </div>
  );
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    State["setState / Input"] --> Sched["Scheduler (Sync vs Transition Lane)"]
    Sched --> Render["Render Phase (Interruptible)
Build workInProgress Tree"]
    Render --> Commit["Commit Phase (Sync)
Swap current <-> workInProgress + DOM"]
```

---

### Q133: How does React Batching work in React 18 & 19 and how does it optimize network rendering?
**Answer:**

```javascript
// Automatic Batching across all async callbacks:
setTimeout(() => {
  setCount(1);
  setUser('Alice');
  setTheme('dark');
  // Exactly 1 re-render pass!
}, 100);
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    State["setState / Input"] --> Sched["Scheduler (Sync vs Transition Lane)"]
    Sched --> Render["Render Phase (Interruptible)
Build workInProgress Tree"]
    Render --> Commit["Commit Phase (Sync)
Swap current <-> workInProgress + DOM"]
```

---

### Q134: What is CSS `content-visibility: auto` and how does it supercharge large React page rendering?
**Answer:**

```css
/* Skips layout & painting for offscreen React DOM nodes: */
.react-virtual-card {
  content-visibility: auto;
  contain-intrinsic-size: 0 400px;
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Act["User Interaction"] --> State["Colocated State / Server Cache"]
    State --> Fiber["React Fiber Render + Diff"]
    Fiber --> DOM["Minimal DOM Commit (60fps)"]
```

---

### Q135: What is the Core Web Vitals (INP, LCP, CLS) metric impact of React components?
**Answer:**

```javascript
// Optimize INP with startTransition:
function onSearchTyping(text) {
  setImmediateInput(text); // Fast SyncLane
  startTransition(() => {
    setFilteredResults(filterDataset(text)); // Low priority TransitionLane
  });
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Biz["Business Goals & NFRs"] -->|"Back-of-Envelope + Trade-Offs"| ADR["Signed ADR & Thin-Slice PoC"]
    ADR -->|"Paved Road CI/CD Guardrails"| Teams["Squads Build & Ship"]
    Teams -->|"OTel + Blameless Postmortems"| SLO["Verified SLO Outcomes"]
```

---

### Q136: How do you use the `<Profiler>` component in React for programmatic performance telemetry?
**Answer:**

```javascript
<Profiler id="CheckoutFlow" onRender={(id, phase, duration) => {
  datadogRum.addDurationMetric(id, duration);
}}>
  <CheckoutForm />
</Profiler>
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctrl["Controlled: React State Owns Value -> Instant Validation + Re-Render"]
    Unctrl["Uncontrolled: DOM + ref Owns Value -> Zero Keystroke Re-Render (Submit Read)"]
```

---

### Q137: What is the cost of Anonymous Functions in JSX and when does it actually matter?
**Answer:**

```javascript
// When passing to memoized children in a list:
// ❌ Inlined arrow creates new reference on every tick:
<MemoizedListItem onClick={() => handleSelect(item.id)} />

// ✅ Pass ID and stable handler:
<MemoizedListItem onSelect={handleSelect} itemId={item.id} />
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Act["User Interaction"] --> State["Colocated State / Server Cache"]
    State --> Fiber["React Fiber Render + Diff"]
    Fiber --> DOM["Minimal DOM Commit (60fps)"]
```

---

### Q138: How do you optimize React SVGs: Inline SVG vs. Icon Fonts vs. Sprite Sheets?
**Answer:**

```html
<!-- SVG Sprite Sheet (0KB JS bundle overhead): -->
<svg className="icon-star"><use href="/icons.svg#star" /></svg>
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Shell["Host App Shell (Auth + Router)"] -->|"Dynamic import()"| Chunk1["Lazy Route Chunk"]
    Shell -->|"remoteEntry.js"| MFE["Independent Remote MFE"]
    Shared["Shared React + UI Singleton"] --> Shell
    Shared --> MFE
```

---

### Q139: What is Tree-Shaking in modern bundlers (Rollup / Webpack / ESBuild) and why do Barrel Files (`index.js`) harm React performance?
**Answer:**

```javascript
// ❌ Heavy Barrel File Import (Pulls all 100 icons into bundle):
// import { StarIcon } from '@/icons';

// ✅ Direct Path Import (Pulls ONLY StarIcon):
import { StarIcon } from '@/icons/StarIcon';
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctrl["Controlled: React State Owns Value -> Instant Validation + Re-Render"]
    Unctrl["Uncontrolled: DOM + ref Owns Value -> Zero Keystroke Re-Render (Submit Read)"]
```

---

### Q140: How do you measure and prevent Memory Leaks with Detached DOM Nodes?
**Answer:**

```javascript
// Ensure refs are cleaned up on unmount:
useEffect(() => {
  return () => {
    cachedDOMElementRef.current = null; // Release pointer for V8 Garbage Collector!
  };
}, []);
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Hook["Render #N"] --> Slots["Fiber MemoizedState List (Fixed Call Order)"]
    RC["React Compiler"] -->|"Auto-Cache References"| Skip["Skip Redundant Child Re-Renders"]
    Clean["useEffect Cleanup -> abort / clearTimer"] -->|"Prevents Leaks"| Slots
```

---

### Q141: What is the Performance Cost of Deep Context Nesting (`<Theme><Auth><Locale><Cart>...`)?
**Answer:**

```javascript
// Combine multiple flat contexts into a single composition root:
export function AppProviders({ children }) {
  return (
    <ThemeProvider>
      <AuthProvider>
        <CartProvider>{children}</CartProvider>
      </AuthProvider>
    </ThemeProvider>
  );
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctrl["Controlled: React State Owns Value -> Instant Validation + Re-Render"]
    Unctrl["Uncontrolled: DOM + ref Owns Value -> Zero Keystroke Re-Render (Submit Read)"]
```

---

### Q142: How do you optimize React State Updates during rapid drag-and-drop or scroll events?
**Answer:**

```javascript
// Direct DOM transformation for 60fps animations:
function onDrag(e) {
  elementRef.current.style.transform = `translate3d(${e.clientX}px, ${e.clientY}px, 0)`;
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctrl["Controlled: React State Owns Value -> Instant Validation + Re-Render"]
    Unctrl["Uncontrolled: DOM + ref Owns Value -> Zero Keystroke Re-Render (Submit Read)"]
```

---

### Q143: What is the difference between `React.memo` custom comparator and standard shallow comparison?
**Answer:**

```javascript
export const MemoUserRow = React.memo(UserRow, (prev, next) => {
  return prev.user.id === next.user.id && prev.user.version === next.user.version;
});
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Src["Collection Source"] -->|"Lazy Intermediate: filter / map / flatMap"| Pipe["Pipeline Fusion (No Output Yet)"]
    Pipe -->|"Terminal Op: collect / reduce / findFirst"| Out["Materialized Result / Optional"]
```

---

### Q144: How does `useCallback` sometimes degrade performance instead of improving it?
**Answer:**

```javascript
// ❌ Wasteful: Child is not memoized, so useCallback adds pure array/closure allocation overhead:
const handleClick = useCallback(() => console.log('clicked'), []);
<StandardUnmemoizedButton onClick={handleClick} />
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctrl["Controlled: React State Owns Value -> Instant Validation + Re-Render"]
    Unctrl["Uncontrolled: DOM + ref Owns Value -> Zero Keystroke Re-Render (Submit Read)"]
```

---

### Q145: How do you build an FPS (Frames Per Second) Monitor in React?
**Answer:**

```javascript
export function useFPSMonitor() {
  const [fps, setFps] = useState(60);
  useEffect(() => {
    let frame = 0, last = performance.now(), anim;
    const loop = () => {
      frame++;
      const now = performance.now();
      if (now - last >= 1000) {
        setFps(Math.round((frame * 1000) / (now - last)));
        frame = 0;
        last = now;
      }
      anim = requestAnimationFrame(loop);
    };
    anim = requestAnimationFrame(loop);
    return () => cancelAnimationFrame(anim);
  }, []);
  return fps;
}
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Hook["Render #N"] --> Slots["Fiber MemoizedState List (Fixed Call Order)"]
    RC["React Compiler"] -->|"Auto-Cache References"| Skip["Skip Redundant Child Re-Renders"]
    Clean["useEffect Cleanup -> abort / clearTimer"] -->|"Prevents Leaks"| Slots
```

---

### Q146: What is the impact of Unchecked Dependency Arrays on CPU and Memory?
**Answer:**

```javascript
// ❌ Missing empty array causes infinite fetch on every single re-render:
useEffect(() => {
  fetchData(); // Runs on EVERY render cycle!
}); // Missing [] !
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    State["setState / Input"] --> Sched["Scheduler (Sync vs Transition Lane)"]
    Sched --> Render["Render Phase (Interruptible)
Build workInProgress Tree"]
    Render --> Commit["Commit Phase (Sync)
Swap current <-> workInProgress + DOM"]
```

---

### Q147: How do you profile React Component Memory Footprints with Chrome DevTools Heap Snapshots?
**Answer:**

```javascript
// Identify retained Fiber instances in Chrome Memory Profiler by constructor:
// Filter by 'FiberNode' and inspect 'Retained Size'
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    JVM["JVM Process (cgroups v2 Limit)"] --> Heap["Heap: Young + Old (-XX:MaxRAMPercentage=75%)"]
    JVM --> NonHeap["Metaspace + CodeCache + DirectBuffers"]
    G1["G1GC: Regional STW (~10-50ms pauses)"]
    ZGC["Generational ZGC: Load Barriers (< 1ms pauses)"]
```

---

### Q148: What is the difference between Synchronous Layout Thrashing and Batched DOM Reads/Writes?
**Answer:**

```javascript
// ❌ Layout Thrashing (Interleaving reads and writes):
const w1 = el1.offsetWidth; // Read
el1.style.width = w1 + 'px'; // Write (Invalidates layout!)
const w2 = el2.offsetWidth; // Read (Forces layout recalculation!)

// ✅ Batched (All reads first, then all writes):
const w1 = el1.offsetWidth;
const w2 = el2.offsetWidth;
el1.style.width = w1 + 'px';
el2.style.width = w2 + 'px';
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    UI["React Component"] -->|"Batch / GraphQL / Aggregated BFF"| Net["Deduplicated Network Call (-80% Requests)"]
    Net --> Cache["TanStack Query Server Cache (TTL + Tag Invalidate)"]
    Local["Zustand Minimal UI Store"] --> UI
```

---

### Q149: How do you optimize React Animations using Framer Motion / Web Animations API (WAAPI)?
**Answer:**

```javascript
// GPU Accelerated CSS Transforms (Zero layout recalcs):
<motion.div animate={{ x: 100, opacity: 1 }} transition={{ duration: 0.3 }} />
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctrl["Controlled: React State Owns Value -> Instant Validation + Re-Render"]
    Unctrl["Uncontrolled: DOM + ref Owns Value -> Zero Keystroke Re-Render (Submit Read)"]
```

---

### Q150: What is the React Compiler's impact on Runtime Profiling metrics?
**Answer:**

```javascript
// React Compiler inlines auto-memoization cache check:
function CompiledComponent(props) {
  const $ = _c(2); // Memo cache slot
  let formatted;
  if ($[0] !== props.text) {
    formatted = heavyFormat(props.text);
    $[0] = props.text;
    $[1] = formatted;
  } else {
    formatted = $[1];
  }
  return <div>{formatted}</div>;
}
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    Hook["Render #N"] --> Slots["Fiber MemoizedState List (Fixed Call Order)"]
    RC["React Compiler"] -->|"Auto-Cache References"| Skip["Skip Redundant Child Re-Renders"]
    Clean["useEffect Cleanup -> abort / clearTimer"] -->|"Prevents Leaks"| Slots
```
