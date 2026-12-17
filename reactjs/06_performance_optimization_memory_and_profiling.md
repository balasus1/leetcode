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
    Prof["React DevTools Profiler record"] --> Flame["Flamegraph: width = render time"]
    Prof --> Rank["Ranked chart: slowest components first"]
    Rank --> Why["Why did this render?"]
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
flowchart LR
    Self["Self duration: component own work"] --> A["Optimize its logic"]
    Sub["Subtree duration: component + descendants"] --> B["Find expensive subtree to split / defer"]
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
flowchart TD
    Re["Unnecessary re-render"] --> A["Parent state change"]
    Re --> B["New object / function props each render"]
    Re --> C["Context value changes"]
    Re --> D["State too high in tree"]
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
    Scroll["scroll"] --> Virt["useVirtualizer: visible range + overscan"]
    Virt --> DOM["Mount ~30 rows"]
    DOM --> Spacer["Total height spacer"]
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
    UI["Main thread: UI"] -->|"postMessage"| W["Web Worker: parse / image processing"]
    W -->|"result (transferable)"| UI
    Free["Main thread stays responsive"] -.-> UI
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
flowchart LR
    Leak["Common leaks"] --> L1["Unremoved listeners / intervals"]
    Leak --> L2["Subscriptions without cleanup"]
    Leak --> L3["Stale closures holding big data"]
    Dx["Heap snapshots in Chrome: detached nodes"] -.-> Leak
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
    Parent["Parent with changing state"] --> Kids["children prop element created above"]
    Kids --> Same["Same element reference"]
    Same --> Skip["React skips re-render of heavy child"]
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
    S1["setA()"] --> Batch["Batch in same tick (React 18+)"]
    S2["setB() (even in promises, timeouts)"] --> Batch
    Batch --> One["One render + commit"]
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
    Off["Offscreen sections"] --> CV["content-visibility: auto"]
    CV --> Skip["Browser skips layout + paint until near viewport"]
    Hint["contain-intrinsic-size avoids scroll jumps"] -.-> CV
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
    LCP["LCP: preload, SSR, image priority"] --> A["Load"]
    INP["INP: short handlers, transitions"] --> B["Interactivity"]
    CLS["CLS: reserve space for media"] --> C["Stability"]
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
    Wrap["<Profiler id onRender>"] --> Cb["onRender: phase, actualDuration"]
    Cb --> Send["Send to telemetry"]
    Send --> Dash["Regressions on dashboard"]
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
    Inline["onClick={() => ...} new function each render"] --> Cost["Tiny cost"]
    Matters["Matters only with memoized children or huge lists"] --> Fix["useCallback or lifted handler"]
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
    Inline["Inline SVG: stylable, bigger HTML"] --> A["Few icons"]
    Sprite["Sprite sheet <use>: cached once"] --> B["Many repeated icons"]
    Font["Icon font: legacy, a11y + FOIT issues"] --> C["Avoid"]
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
    Barrel["index.ts re-exports everything"] --> Pull["Bundler may pull all modules"]
    Pull --> Big["Bigger bundle"]
    Fix["Direct imports + sideEffects: false + ESM"] --> Shake["Tree-shaking works"]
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
flowchart LR
    Rem["Component removed from DOM"] --> Ref["JS still holds reference"]
    Ref --> Det["Detached DOM node kept alive"]
    Fix["Clear refs / listeners in cleanup"] -.-> Ref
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
flowchart TD
    Nest["Theme > Auth > Locale > Cart > ..."] --> Change["One provider value changes"]
    Change --> All["All consumers below re-render"]
    Fix["Split contexts, memoize value, use selectors / external store"] -.-> Change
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
    Ev["pointermove / scroll"] --> Ref["Keep position in ref / CSS variable"]
    Ref --> RAF["requestAnimationFrame update"]
    RAF --> Cheap["Avoid setState per event"]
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
    UC["useCallback(fn, deps)"] --> Cost["Allocates closure + compares deps every render"]
    Cost --> Worse["No gain if child not memoized"]
    Rule["Use only for memoized children or effect deps"] -.-> UC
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
flowchart LR
    RAF["requestAnimationFrame loop"] --> Count["Count frames per second"]
    Count --> State["Update display ~1/s"]
    State --> UI["FPS badge in dev"]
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
    Dep["Missing / unstable deps"] --> Loop["Effect runs every render"]
    Loop --> CPU["CPU churn + duplicate subscriptions"]
    Fix["Stable deps, useEffectEvent, lint rule"] -.-> Dep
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
    Bad["Write style, read offsetHeight, repeat"] --> Thrash["Forced synchronous layout each loop"]
    Good["Batch all reads, then all writes"] --> One["One layout pass"]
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
    FM["Animate transform / opacity (compositor)"] --> GPU["GPU layers, no layout"]
    WAAPI["Web Animations API: browser-driven"] --> Off["Off main thread"]
    Avoid["Avoid animating width / top"] -.-> FM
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
flowchart LR
    Compiler["React Compiler memoizes automatically"] --> Fewer["Fewer re-renders"]
    Fewer --> Prof["Profiler: shorter commits, Memo ✨ badge"]
    Remove["Manual memo mostly unnecessary"] -.-> Compiler
```
