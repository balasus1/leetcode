# Part 8: Design Patterns, Architecture, A11y & Security (Q176 - Q200)

---

### Q176: What is the Compound Component Pattern and how do you implement an Accessible Accordion / Tabs component in React 19?
**Answer:**

```javascript
import { createContext, useContext, useState } from 'react';

const TabsContext = createContext(null);

export function Tabs({ defaultValue, children }) {
  const [activeTab, setActiveTab] = useState(defaultValue);
  return (
    <TabsContext value={{ activeTab, setActiveTab }}>
      <div className="tabs-root">{children}</div>
    </TabsContext>
  );
}

Tabs.Trigger = function TabTrigger({ value, children }) {
  const { activeTab, setActiveTab } = useContext(TabsContext);
  return (
    <button
      role="tab"
      aria-selected={activeTab === value}
      onClick={() => setActiveTab(value)}
    >
      {children}
    </button>
  );
};

Tabs.Content = function TabContent({ value, children }) {
  const { activeTab } = useContext(TabsContext);
  if (activeTab !== value) return null;
  return <div role="tabpanel">{children}</div>;
};
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Tenant["Tenant Theme Manifest (Tokens + Flags)"] --> Root[":root CSS Variables"]
    Headless["Headless Hook (Keyboard Nav + ARIA)"] --> Table["Reusable DataTable (Virtual Scroll)"]
    Root --> Table
    CI["CI Gate: axe-core + Playwright a11y"] --> Table
```

---

### Q177: What is the Headless Component / Hook Pattern (Radix UI / TanStack Table / React Aria)?
**Answer:**

```javascript
// Headless Table Hook (100% logic, 0% forced styles):
import { useReactTable, getCoreRowModel } from '@tanstack/react-table';

export function HeadlessGrid({ data, columns }) {
  const table = useReactTable({ data, columns, getCoreRowModel: getCoreRowModel() });
  return (
    <table>
      <tbody>
        {table.getRowModel().rows.map(row => (
          <tr key={row.id}>
            {row.getVisibleCells().map(cell => (
              <td key={cell.id}>{cell.renderValue()}</td>
            ))}
          </tr>
        ))}
      </tbody>
    </table>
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

### Q178: How do you build a Polymorphic Component in React with TypeScript (`as` prop)?
**Answer:**

```typescript
import React from 'react';

type PolymorphicProps<C extends React.ElementType, Props = {}> = React.PropsWithChildren<Props & { as?: C }> &
  Omit<React.ComponentPropsWithoutRef<C>, keyof (Props & { as?: C })>;

export function Button<C extends React.ElementType = 'button'>({ as, children, ...props }: PolymorphicProps<C>) {
  const Component = as || 'button';
  return <Component {...props}>{children}</Component>;
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Poly["<Button as=\"a\" href=\"...\">"] --> Gen["Generic C extends ElementType"]
    Gen --> Props["ComponentPropsWithoutRef<C> + own props"]
    Props --> Safe["Type-safe per element"]
```

---

### Q179: How do XSS (Cross-Site Scripting) vulnerabilities happen in React and how do you prevent them?
**Answer:**

```javascript
import DOMPurify from 'dompurify';

// 🛡️ XSS Prevention:
export function SafeHtmlViewer({ userSuppliedHtml }) {
  return (
    <div dangerouslySetInnerHTML={{ __html: DOMPurify.sanitize(userSuppliedHtml) }} />
  );
}
```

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

---

### Q180: What is Focus Management and how do you implement a Focus Trap for Accessible Modal Dialogs?
**Answer:**

```javascript
export function useFocusTrap(modalRef, isOpen) {
  useEffect(() => {
    if (!isOpen || !modalRef.current) return;
    const focusable = modalRef.current.querySelectorAll('button, [href], input, [tabindex="0"]');
    focusable[0]?.focus();

    const handleKey = (e) => {
      if (e.key === 'Tab') {
        if (e.shiftKey && document.activeElement === focusable[0]) {
          focusable[focusable.length - 1].focus();
          e.preventDefault();
        } else if (!e.shiftKey && document.activeElement === focusable[focusable.length - 1]) {
          focusable[0].focus();
          e.preventDefault();
        }
      }
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [isOpen, modalRef]);
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Bill["AWS CUR / FOCUS Schema"] --> Attr["Namespace + Cost Per Request Telemetry"]
    Attr --> Act1["Karpenter Spot + Graviton (40-60% Save)"]
    Attr --> Act2["S3 Intelligent-Tiering + Pool Right-Sizing"]
    Act1 --> SLO["Hold P99 SLO + Budget Alert"]
    Act2 --> SLO
```

---

### Q181: What is the Render Props Pattern and when is it still useful in modern React?
**Answer:**

```javascript
export function MouseTracker({ render }) {
  const [pos, setPos] = useState({ x: 0, y: 0 });
  return (
    <div onMouseMove={e => setPos({ x: e.clientX, y: e.clientY })}>
      {render(pos)}
    </div>
  );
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

### Q182: What is Prop Drilling and what are the best techniques to eliminate it?
**Answer:**

```javascript
// ✅ Component Composition (Slot Pattern) completely eliminates prop drilling:
function Layout({ header, content, sidebar }) {
  return (
    <div className="layout">
      <header>{header}</header>
      <aside>{sidebar}</aside>
      <main>{content}</main>
    </div>
  );
}
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Drill["Prop passed through many layers"] --> Fix1["Composition: pass elements as children"]
    Drill --> Fix2["Context for rarely-changing data"]
    Drill --> Fix3["Store + selectors for hot state"]
```

---

### Q183: What is the Controlled vs. Uncontrolled Component pattern in React forms?
**Answer:**

```javascript
// 1. Controlled (State driven):
<input value={text} onChange={e => setText(e.target.value)} />

// 2. Uncontrolled (DOM driven - 0 re-renders):
<input ref={inputRef} defaultValue="Initial" />
```

#### Visual Architecture / Flow

```mermaid
flowchart LR
    Ctrl["Controlled: React State Owns Value -> Instant Validation + Re-Render"]
    Unctrl["Uncontrolled: DOM + ref Owns Value -> Zero Keystroke Re-Render (Submit Read)"]
```

---

### Q184: How do you build an Accessible Live Region (`aria-live`) for dynamic screen reader announcements?
**Answer:**

```javascript
export function LiveAnnouncer({ message }) {
  return (
    <div role="status" aria-live="polite" aria-atomic="true" style={{ position: 'absolute', clip: 'rect(0 0 0 0)' }}>
      {message}
    </div>
  );
}
```

#### Visual Architecture / Flow

```mermaid
flowchart TD
    JMM["Java Memory Model (Happens-Before)"] --> Vol["volatile: Visibility Barrier (No Compound Atomicity)"]
    JMM --> CAS["Atomic / VarHandle: Hardware CMPXCHG Loop"]
    JMM --> Locks["ReentrantLock / StampedLock: Optimistic Read + Fair Lock"]
```

---

### Q185: What is the Higher-Order Component (HOC) Pattern and what are its drawbacks?
**Answer:**

```javascript
// Higher-Order Component with Authentication Guard:
export function withAuth(Component) {
  return function AuthenticatedWrapper(props) {
    const { isAuthenticated } = useAuth();
    if (!isAuthenticated) return <Navigate to="/login" />;
    return <Component {...props} />;
  };
}
```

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
