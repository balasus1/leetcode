# Citi Lead Full Stack Java Engineer (VP) & Karat Research Brief

> **Integrity Rule:** This brief separates **confirmed platform formats / official documentation** from **inferred practice topics derived from public 2025–2026 reports and JD Job Ref `26994631`**. Nothing here claims to leak exact proprietary Citi questions.

---

## 1. Confirmed Karat Format & Evaluation Rubric
* **Source Scope:** Official Karat candidate guidance ([karat.com](https://karat.com), [interviewcake.com](https://www.interviewcake.com), [interviewdb.io](https://www.interviewdb.io)) — Web search verified Dec 13, 2026.
* **Status:** **Confirmed Platform Format** (Standard 60-minute Karat Live Technical Assessment).
* **Timeline Structure (60 Minutes):**
  1. **0–5 min:** Setup, introductions, language selection (Java 21).
  2. **5–15 min:** **Rapid-Fire Technical Discussion** (concise 60–90s verbal explanations of Java, OOP, JVM, REST/Spring, DB concepts).
  3. **15–55 min:** **Live Coding & Debugging / Code Extension** inside a shared collaborative IDE.
  4. **55–60 min:** Candidate closing questions.
* **Two Karat Track Flavors Seen Across Senior Java Roles:**
  * **Flavor A (Debugging + Extension):** Multi-file pre-existing repository with failing unit tests or logical/concurrency/null/type bugs → isolate, narrate hypothesis, minimal fix, pass tests, then implement Feature Extension B.
  * **Flavor B (Incremental Practical Problem-Solving):** Structured financial/log/timeline data processing (Part 1 baseline HashMap/String parsing → Part 2 optimization/constraints/graphs).
* **Weighted Rubric Criteria:**
  1. **Communication & Think-Aloud Narration** (do NOT read/code silently for minutes at a time).
  2. **Systematic Debugging Methodology** (read trace/run test → state hypothesis → minimal localized edit → verify).
  3. **Optimal Data Structures & Complexity Analysis** (state Time/Space before coding).
  4. **Edge Cases & Production Judgment** (`null`/empty, overflow/BigDecimal money, thread safety, clean decomposition).
* **Rules:** External AI assistants are banned unless explicitly stated in a "NextGen" booking invite; brief syntax lookups only after asking the Interview Engineer. Eligible candidates may request a Karat Redo within 24 hours if company policy permits.

---

## 2. Public Citi Java Lead / VP Signals & Career JD Alignment (2025–2026)
* **Source Scope:** Citi Careers (`jobs.citi.com`) Chennai VP Full Stack / Java postings & public engineering candidate round summaries (`prachub.com`, `techprep.app`, `interviewquery.com`, `medium.com`) — Web search verified Dec 13, 2026.
* **Target JD (`26994631` — Chennai, Lead Full Stack Java Engineer – VP):**
  * **Core Backend (Highest Karat Weight):** Java 21 (with 8/17 awareness), Spring Boot 3.4+/4.x, REST/SOAP, Multithreading & Concurrency, OOP/SOLID, Data Structures, Kafka, Oracle/MSSQL/PostgreSQL/NoSQL.
  * **Full-Stack & Quality:** ReactJS/HTML/CSS, JUnit 5, Cucumber, Jasmine, Mocha, Docker, Kubernetes, CI/CD, Leadership.
* **Observed vs. Inferred Question Categories (Practice Signals Only):**

| Topic Signal | Origin Classification | Source Reference | How We Practice |
| :--- | :--- | :--- | :--- |
| Multi-file debugging (NPE, off-by-one, timestamp parsing, sync bugs) | **Reported Format Pattern** (Senior Karat tracks) | Karat Candidate Guide (`karat.com`, `interviewdb.io`) | `08` + `coding-exercises/debugging/` (10 exercises) |
| Account ledger / transaction aggregation / timeline log parsing | **Reported Format Pattern** (Banking Karat domain mapping) | `techprep.app`, `prachub.com` (2025–2026) | `coding-exercises/hashmap/`, `streams/`, `sql/` |
| Java Memory, GC (G1/ZGC), `HashMap`, `ConcurrentHashMap`, Virtual Threads | **JD + Public Citi VP Signals** | `jobs.citi.com`, `medium.com` | `01-CORE-JAVA.md`, `02`, `04` |
| Spring `@Transactional`, Hibernate N+1, Optimistic Locking (`@Version`) | **JD + Citi VP Technical Signals** | `jobs.citi.com`, Spring/JPA official docs | `06-SPRING-BOOT.md`, `07-HIBERNATE-JPA.md` |
| Idempotent Kafka financial consumers & double-withdrawal protection | **Inferred Banking Scenario Practice** | Citi Job Ref `26994631` | `09-MICROSERVICES-KAFKA.md`, `13-BANKING-SCENARIOS.md` |

---

## 3. Verified Target Versions
* **Java Baseline:** **Java 21 LTS** (verified via local `javac --release 21` on installed OpenJDK 27.0.1.1).
* **Spring Boot Baseline:** **Spring Boot 3.4.5** (Java 17+ baseline, full Java 21 LTS + `spring.threads.virtual.enabled=true` support verified via `spring.io` docs; also compatible with Spring Boot 3.5 / 4.x).
