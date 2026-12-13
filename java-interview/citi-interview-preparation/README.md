# 🏆 Citi Lead Full Stack Java Engineer (VP) — Karat 21-Hour Intensive Bootcamp

- **Target Role:** Lead Full Stack Java Engineer – Vice President (Job Ref: `26994631`, Chennai)
- **Interview Platform:** **Karat** (60 minutes live: ~10 min rapid-fire + ~45 min coding/debugging)
- **Candidate:** Balasubramanian Shanmugham (`16.4` yrs experience — Enterprise Java, Spring Boot, ReactJS, Kafka, Oracle/PostgreSQL, K8s)
- **Interview Slot:** **December 14, 2026 — 11:00 AM–12:00 PM IST**
- **Bootcamp Window:** Dec 13, 2026 `12:00 PM IST` → Dec 14, 2026 `09:00 AM IST` (preserving strict sleep `12:30 AM–06:00 AM IST`)

---

## 🚦 Interactive Bootcamp Progress & Weak-Area Tracker

| Module | Topic Area | Priority | Build Status | Mastery Check |
| :--- | :--- | :---: | :---: | :--- |
| **[00](./00-EXECUTION-PLAN.md)** | 21-Hour Execution Plan & Timebox Rules | **CRITICAL** | ✅ Ready | Review before 12:00 PM |
| **[01](./01-CORE-JAVA.md)** | **Module A: Core Java Language & JVM (21 Q&As)** | **CRITICAL** | ✅ Complete | **Quiz + 2 Drills Pending Attempt** |
| **[02](./02-JAVA-COLLECTIONS-STREAMS.md)** | Module A+: Collections & 15 Stream Exercises | **CRITICAL** | ⏳ Next Unlock | Queued after Module 01 check |
| **[03](./03-DSA-CODING.md)** | Module B: Karat DSA Coding Workbook | **CRITICAL** | ⏳ Planned | Arrays, Maps, Sliding Window, Trees |
| **[04](./04-MULTITHREADING.md)** | Module D: Concurrency, JMM & Virtual Threads | **HIGH** | ⏳ Planned | Locks, `CompletableFuture`, Starvation |
| **[05](./05-OOP-SOLID-DESIGN-PATTERNS.md)** | Module E: OOP, SOLID & Spring Patterns | **HIGH** | ⏳ Planned | Strategy, Factory, Observer, Builder |
| **[06](./06-SPRING-BOOT.md)** | Module F: Spring Core, Boot 3.4 & REST API | **HIGH** | ⏳ Planned | IoC, AOP, Security, Complete API |
| **[07](./07-HIBERNATE-JPA.md)** | Module G: JPA Lifecycle, N+1 & `@Version` | **HIGH** | ⏳ Planned | Locking, Propagation, Projections |
| **[08](./08-DATABASE-SQL.md)** | Module H: PostgreSQL / Oracle SQL (15 Drills) | **MEDIUM** | ⏳ Planned | Window funcs, CTEs, Running Balance |
| **[09](./09-MICROSERVICES-KAFKA.md)** | Module I: Kafka, Outbox, Saga & Idempotency | **MEDIUM** | ⏳ Planned | Financial Event Deduplication |
| **[10](./10-SYSTEM-DESIGN.md)** | Module J: Banking Payments & Ledger Design | **MEDIUM** | ⏳ Planned | Double-Spend Prevention |
| **[11](./11-REACT-FRONTEND.md)** | Module K: ReactJS, Hooks & Browser Loop | **MEDIUM** | ⏳ Planned | Functional UI & Perf |
| **[12](./12-TESTING-DEVOPS.md)** | Module L: JUnit 5, Mockito, Docker, K8s, CI/CD | **MEDIUM** | ⏳ Planned | Probes, Testcontainers, Canary |
| **[13](./13-BANKING-SCENARIOS.md)** | Module M: 10 Real Citi/Banking Incidents | **HIGH** | ⏳ Planned | Concurrency, Deadlocks, Timeouts |
| **[14](./14-INTERVIEW-ANSWERS.md)** | Module N: 16.4-Yr VP Leadership Scripts | **HIGH** | ⏳ Planned | Truthful STAR-M Narratives |
| **[15](./15-KARAT-MOCK-INTERVIEW.md)** | Module O: 60-Min Karat Simulator Script | **CRITICAL** | ⏳ Planned | 06:00 AM–07:30 AM Mock |
| **[16](./16-LAST-MINUTE-REVISION.md)** | Final Cheat Sheet (07:30 AM–09:00 AM) | **CRITICAL** | ⏳ Planned | Rapid-fire formulas & edge cases |

### 🔴 Weak-Area Log *(Updated Automatically After Each Quiz)*
* *(No recorded weak areas yet — submit your Module 01 Knowledge Test & Debugging attempt in chat to log calibration!)*

---

## 🛠️ How to Compile & Run All Exercises Locally

Even without Maven installed globally, you can compile and run every exercise with **Java 21 `--release 21`** right from your terminal:

```bash
cd java-interview/citi-interview-preparation
chmod +x run-exercises.sh
./run-exercises.sh
```

Or using Maven in an IDE / CI environment with `mvn` installed:
```bash
mvn test
```

## 📁 Folder Layout
```text
citi-interview-preparation/
├── README.md
├── pom.xml
├── run-exercises.sh
├── 00-EXECUTION-PLAN.md
├── 01-CORE-JAVA.md  (through 16-LAST-MINUTE-REVISION.md)
├── coding-exercises/
│   ├── arrays/       ├── strings/      ├── hashmap/      ├── streams/
│   ├── concurrency/  ├── debugging/    ├── collections/  └── sql/
├── mermaid-diagrams/
└── references/
    └── citi-karat-research.md
```
