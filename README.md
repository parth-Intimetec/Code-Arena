# CodeArena

A local-first coding practice platform, automated Java judge, AST code-quality analyzer, and Socratic AI coach built with **Java 25**, **Spring Boot 3**, **MySQL 8.4**, **Monaco Editor**, and a **Picocli/JLine CLI**.

---

## Key Features

* **30 Original LeetCode-Style Problems:** Balanced across `EASY` (10), `MEDIUM` (14), and `HARD` (6) covering 10 DSA topics, seeded once via an $O(1)$ idempotent startup seeder.
* **Clean Method-Only Submissions:** Dual-mode Java 25 judge executes clean `class Solution` method stubs via a hidden `Main.java` driver harness (while retaining Standard I/O `main()` compatibility).
* **JavaParser AST Quality Engine:** Evaluates accepted solutions against 9 configurable AST rules, scoring code quality and rendering inline squiggles with click-to-line navigation in Monaco.
* **Socratic AI Coach & Review:** Progressive Levels 1–4 coaching and post-submission code review powered by Gemini, guarded by a Resilience4j circuit breaker, global Admin kill-switch, and deterministic database fallback.
* **Elo Rating & Recommendations:** Concurrency-safe first-solve Elo rating (`SELECT ... FOR UPDATE`), anti-inflation protection, leaderboard, and weak-topic practice recommendations.
* **Browser IDE & Terminal CLI:** Segregated zero-Java web IDE (`codearena-web`) featuring Obsidian Dark / Studio Light themes, hash-based SPA routing, local `.java` file sync, accessible modals, and a matching terminal REPL (`codearena-cli`).

---

## Architecture (9-Module Maven Reactor)

CodeArena enforces **Hexagonal Architecture (Ports & Adapters)** via Maven Enforcer—`codearena-domain` contains zero Spring, JPA, or external SDK dependencies.

| Module | Responsibility |
| :--- | :--- |
| `codearena-contracts` | Immutable API request/response records, enums, and route constants |
| `codearena-domain` | Framework-free domain models, ports, Elo engine, and core services |
| `codearena-execution` | Local Java 25 sandbox, AST pre-execution security scanner, hidden driver runner |
| `codearena-analysis` | JavaParser AST analyzer and 9 configurable code-quality rules |
| `codearena-ai` | Gemini Socratic coach, code reviewer, and Resilience4j circuit-breaker fallback |
| `codearena-backend` | Spring Boot REST API, Flyway MySQL 8.4 persistence, cookie/JWT security, rate limiting |
| `codearena-web` | Static ES6 + CSS Monaco 0.58.0 web IDE embedded into `codearena-backend` |
| `codearena-cli` | Picocli + JLine interactive terminal client (`X-Client-Type: cli`) |
| `codearena-parent` | Root reactor POM enforcing Spotless, Checkstyle, Enforcer, and JaCoCo (`>= 75%`) |

---

## Roles & Capabilities

| Role | Access & Capabilities |
| :--- | :--- |
| **`GUEST`** | Public Auth Gate only (`Sign In` / `Create Account`); all API endpoints locked |
| **`LEARNER`** | Browse/filter catalog, solve in Monaco IDE or CLI, view verdicts (`HIDDEN`/`EDGE` redacted), AST diagnostics, AI Coach/Hints/Review, Elo insights, Leaderboard |
| **`PROBLEM_AUTHOR`** | All Learner features + **Studio → Problem Authoring** (create/edit with `driverCode`, deactivate/reactivate problems) |
| **`ADMIN`** | All Author features + **Studio → Users & Roles** (with self-demotion guard), live **AST Quality Rules** tuning, global **AI Kill-Switch**, and **Audit Logs** |

---

## Security & Sandbox Threat Model

* **Browser Authentication:** Uses `HttpOnly; SameSite=Strict; Path=/` cookies (`codearena_access` and `codearena_refresh`) with `Cache-Control: no-store`. Zero tokens are returned in browser JSON responses or stored in `localStorage`. Refresh-token replay triggers full token-family revocation.
* **CLI Authentication:** Non-browser clients explicitly send `X-Client-Type: cli` to authenticate via Bearer tokens.
* **Defense in Depth:** Cross-origin unsafe cookie write protection (`Origin`/`Referer` check), Bucket4j rate limiting on auth/submission/AI routes, RBAC + BOLA ownership checks, and `X-Request-Id` SLF4J MDC correlation.
* **Sandbox Isolation Boundary:** Submitted Java code is scanned via `ForbiddenApiSecurityScanner` (blocking file/network I/O, reflection, `Runtime`, `ProcessBuilder`, `System.getenv`/`getProperty`, and `Unsafe`) before combining with the hidden driver. Child `javac`/`java` processes run with scrubbed parent environment variables, isolated `TEMP`/`TMP`, separate compile/run timeouts, `-Xmx` heap caps, 64 KB output caps, and full process-tree cleanup.
  > **Deployment Note:** Local `ProcessBuilder` + AST scanning is designed for **single-user local execution**. Multi-tenant internet hosting requires OS/container-level isolation (e.g., gVisor, Firecracker, or locked-down containers).

---

## Quick Start

### Prerequisites
* **JDK 25** (`java -version`)
* **MySQL 8.4** running locally (`mysql --version`) with a `codearena` database created
* *(Optional)* **Gemini API key** for live AI coaching (falls back cleanly to curated DB hints when unset)

### 1. Configure Environment
Copy `.env.example` to `.env` and fill in your local values (never commit `.env`):
```bash
cp .env.example .env
```
Required variables: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_BOOTSTRAP_PASSWORD`, and optional `GEMINI_API_KEY`.

### 2. Build & Verify All Modules
```bash
# Linux / macOS
./mvnw clean spotless:check checkstyle:check install

# Windows PowerShell
.\mvnw.cmd clean spotless:check checkstyle:check install
```
*(H2 is restricted strictly to `test` scope so `mvnw install` runs all 186 tests without requiring Docker.)*

### 3. Run the Backend & Web IDE
```bash
java -jar codearena-backend/target/codearena-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
```
* **Web IDE:** `http://localhost:8080`
* **Health Check (DB-backed):** `http://localhost:8080/api/health`
* **OpenAPI / Swagger UI:** `http://localhost:8080/swagger-ui.html`

### 4. Run the Terminal CLI
```bash
# Cross-platform
java -jar codearena-cli/target/codearena-cli.jar

# Windows PowerShell launcher
.\scripts\arena.ps1
```

---

## Quality Gates & Operations

* **Automated Gates:** 186/186 tests passing across unit, security, concurrency, and 30-problem `javac` compilation suites; 0 Spotless, Checkstyle, or Enforcer violations; **87.99%–94.92%** JaCoCo line coverage on every tested module (`>= 75%` enforced).
* **Engineering Standards:** See [`CONVENTIONS.md`](CONVENTIONS.md).
* **Backup, Restore & Rollback Runbook:** See [`docs/OPERATIONS.md`](docs/OPERATIONS.md).
