# ⏱️ 00-EXECUTION-PLAN: Citi VP Full Stack Java – 21-Hour Karat Battle Plan

- **Start:** December 13, 2026 — `12:00 PM IST`
- **Hard Sleep Lock:** December 14, 2026 — `12:30 AM – 06:00 AM IST` *(5.5 hours mandatory recovery — NEVER skip before live coding!)*
- **Final Revision Cutoff:** December 14, 2026 — `09:00 AM IST` *(2-hour buffer before `11:00 AM IST` Karat room)*

---

## 📅 Strict Hour-by-Hour Timetable

| Block Time (IST) | Duration | Module / Focus | Primary Deliverables & Local Cross-References | Checkpoint Metric (Before Moving On) |
| :--- | :---: | :--- | :--- | :--- |
| **12:00 PM – 01:00 PM** | 1h | **Core Java & JVM** | [01-CORE-JAVA.md](./01-CORE-JAVA.md) (Q1–Q21) · [Java Module 22](../22_failed_interview_recovery_core_java_high_throughput_cache/README.md) | Deliver 10/10 rapid-fire answers in < 90s each |
| **01:00 PM – 03:00 PM** | 2h | **Collections, Streams & DSA** | `02-JAVA-COLLECTIONS-STREAMS.md`, `03-DSA-CODING.md`, `coding-exercises/{arrays,strings,hashmap,streams}` | Solve `TwoSum`, `Subarray`, `GroupAnagrams`, `ValidPalindrome` + 15 Streams blind |
| **03:00 PM – 05:00 PM** | 2h | **Concurrency, OOP & Patterns** | `04-MULTITHREADING.md`, `05-OOP-SOLID-DESIGN-PATTERNS.md`, `coding-exercises/concurrency/` | Write deadlock-free lock order + Strategy/Factory + Virtual Threads vs Platform decision |
| **05:00 PM – 07:00 PM** | 2h | **Spring Boot, Hibernate & REST** | `06-SPRING-BOOT.md`, `07-HIBERNATE-JPA.md` | Spot N+1, `@Transactional` self-invocation trap, `@Version` optimistic locking |
| **07:00 PM – 08:00 PM** | 1h | **SQL, Kafka & Microservices** | `08-DATABASE-SQL.md`, `09-MICROSERVICES-KAFKA.md`, `coding-exercises/sql/` | Write window-function running balance SQL + Kafka idempotent consumer |
| **08:00 PM – 09:00 PM** | 1h | **ReactJS, Testing & CI/CD** | `11-REACT-FRONTEND.md`, `12-TESTING-DEVOPS.md` | Hooks/re-renders pitch + JUnit 5/Mockito `@Mock` vs `@InjectMocks` + K8s probes |
| **09:00 PM – 11:30 PM** | 2.5h | **Practical Coding & Debugging** | `coding-exercises/debugging/` (10 Multi-File Banking Bugs + Feature Extensions) | Fix 8+/10 practice bugs using Karat narration protocol |
| **11:30 PM – 12:30 AM** | 1h | **System Design & Banking Scenarios** | `10-SYSTEM-DESIGN.md`, `13-BANKING-SCENARIOS.md` | Whiteboard Idempotent Payment + Double-Withdrawal protection |
| **12:30 AM – 06:00 AM** | 5.5h | **😴 MANDATORY SLEEP** | Zero screens. Consolidate memory & reflex speed. | Wake hydrated at 06:00 AM IST |
| **06:00 AM – 07:30 AM** | 1.5h | **Full 60-Min Karat Mock + Eval** | `15-KARAT-MOCK-INTERVIEW.md` + `14-INTERVIEW-ANSWERS.md` | Complete 5m intro + 10m rapid-fire + 40m live debug/code + review score |
| **07:30 AM – 09:00 AM** | 1.5h | **Final Revision & Weak-Area Fix** | `16-LAST-MINUTE-REVISION.md` + Weak-Area Log in `README.md` | Re-run failed drills from Mock + final mental warmup |
| **09:00 AM – 11:00 AM** | 2h | **Pre-Interview Buffer** | Breakfast, IDE/mic/camera/internet check, calm focus | Enter Karat link 10 min early (`10:50 AM IST`) |

---

## 🚨 Karat Emergency Triage & Pacing Rules

```mermaid
flowchart LR
    T0["0-5m Intro + Setup"] --> T1["5-15m Rapid-Fire Concept Check\n(Keep Answers 60-90s MAX!)"]
    T1 --> T2["15-35m Multi-File Debug / Part 1\n(Run Tests -> Hypothesize -> Fix)"]
    T2 --> T3["35-55m Feature Extension / Part 2\n(State Big-O -> Edge Cases -> Code)"]
    T3 --> T4["55-60m Wrap-up + Smart Questions"]
```

### Auto-Throttle Trigger (If Falling Behind)
- **Rule 1:** If you spend **> 12 minutes** in the Rapid-Fire Q&A, you eat directly into coding time. Keep every conceptual answer crisp (`Definition -> How it works -> Production implication -> Short example`).
- **Rule 2:** In Debugging, **read failing test + trace first**, NEVER refactor healthy helpers, and narrate *every* observation aloud.
- **Rule 3:** If our bootcamp schedule slips > 30 min behind today, we automatically skip passive theory tables and jump straight to live debugging & coding drills inside `coding-exercises/`.
