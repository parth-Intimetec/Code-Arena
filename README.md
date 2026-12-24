# CodeArena

**CodeArena** is a local-first, industry-grade **Java 25 Competitive Coding & Intelligent Guided Learning Platform** built with strict hexagonal boundaries, hardened sandbox execution, JavaParser AST static code analysis, a Socratic Gemini AI coach with deterministic fallback, reproducible `ELO_V1` ratings, a modular static Web IDE (`codearena-web`), and a hybrid Picocli + JLine 3 terminal CLI (`arena>`).

## Core Capabilities
- **Local-First Competitive Judge:** Compiles and runs `class Solution` / `public class Solution` against ordered `SAMPLE`, `PUBLIC`, `HIDDEN`, and `EDGE` test cases with wall-clock timeouts, memory limits, 64 KB output caps, and guaranteed temp-workspace cleanup.
- **JavaParser AST Code Quality Engine:** Evaluates 9 configurable static rules across 7 categories (`UNUSED_CODE`, `NAMING_CONVENTION`, `STYLE_VIOLATION`, `CODE_DUPLICATION`, `COMPLEXITY_WARNING`, `PERFORMANCE_WARNING`, `MAINTAINABILITY_WARNING`) producing a deterministic `0–100` score independent of functional test verdicts.
- **Guided Socratic AI Coach:** Integrates Google Gemini (`GEMINI_API_KEY` via `.env`), optional OpenAI-compatible providers (Groq, OpenRouter, Ollama), and a Resilience4j circuit breaker with seamless fallback to curated DB hints and deterministic review summaries.
- **Reproducible `ELO_V1` Rating Engine:** Awards Elo strictly once per first `ACCEPTED` solve under pessimistic row locking, applying hint dampening (`L0–L4`) and clean-code quality bonuses (`+0%`, `+5%`, `+10%`), plus failure-streak topic recommendations and a ranked leaderboard.
- **Browser Web IDE (`codearena-web`):** Dependency-free ES6+, CSS3, and Monaco Editor UI packaged directly inside `codearena-backend` with hash routing, Studio authoring/admin tooling, and `HttpOnly; SameSite=Strict` cookie authentication.
- **Hybrid Terminal CLI (`arena>`):** Instant one-shot commands and an interactive JLine 3 REPL with tab completion, persistent history, masked password prompts, UTF-8 BOM stripping, automatic `401` token refresh, `X-Client-Type: cli` Bearer auth, and pure ASCII tables.
- **Curated Original Problem Catalog:** 30 completely original LeetCode-style DSA engineering scenarios (`class Solution` + hidden `Main.java` driver harness) across all 10 topic categories and all 3 difficulties (`10 EASY`, `14 MEDIUM`, `6 HARD`), idempotently seeded on startup.

## Architecture (9-Module Hexagonal Maven Reactor)
| Module | Role | Internal Dependencies |
| :--- | :--- | :--- |
| `codearena-parent` | Parent POM, Spring Boot 4.2.0 BOM, Enforcer, Spotless, Checkstyle, JaCoCo `0.8.16` | — |
| `codearena-contracts` | Immutable Java `record` DTOs, shared enums, `ApiRoutes` constants | None |
| `codearena-domain` | Pure domain models, ports, `ELO_V1`, validation & leak-guard policies | `contracts` ONLY (zero Spring/JPA/Jackson) |
| `codearena-execution` | AST forbidden-API scanner, dual-mode `LocalProcessSandboxAdapter`, Strategy output comparators | `domain`, `contracts` |
| `codearena-analysis` | JavaParser AST engine and 9 pluggable `JavaQualityRule` strategies | `domain`, `contracts` |
| `codearena-ai` | `GeminiAiAdapter`, `OpenAiCompatibleAiAdapter`, `RuleBasedFallbackCoach`, Resilience4j breaker, prompt sanitizer | `domain`, `contracts` |
| `codearena-web` | Modular Vanilla ES6+, CSS3, and Monaco Editor static Web IDE assets | None (zero Java/Spring code) |
| `codearena-backend` | Spring Boot 4.2.0 REST API, cookie/Bearer JWT auth, RBAC, Flyway `V1–V6`, MySQL 8.4 JPA (`H2` test-only), Bucket4j, audit logs, OpenAPI | All 6 above |
| `codearena-cli` | Shaded `codearena-cli.jar` (`Picocli 4.7.7` + `JLine 3.28.0`) talking solely via REST APIs | `contracts` ONLY |

Code quality gates (`Spotless` Google Java Format AOSP, `Checkstyle` Clean Code limits, `Maven Enforcer` module isolation, and `JaCoCo` `>= 0.75` line coverage) run automatically during `verify` / `install`.

## Security & Reliability Highlights
- **AST Pre-Execution Scanner:** Blocks imports, types, fully-qualified `java.lang.Runtime`/`java.io.File`/`java.lang.System.exit`, `System.getenv`/`System.getProperty`, reflection (`Class.forName`, `getDeclaredMethod`), networking, file I/O, threads, and `CompletableFuture` before `javac` runs.
- **Isolated Sandbox Execution:** Runs submitted code in isolated UUID workspaces with stripped child environment variables, `-Xmx`, wall-clock kill, process-tree termination, 64 KB output caps, orphan sweeping, and dual-mode execution (hidden `Main.java` driver harness for method-only `class Solution` submissions, plus backwards-compatible `main()` execution).
- **4-Tier RBAC, BOLA & Auth Hardening:** `GUEST`, `LEARNER`, `PROBLEM_AUTHOR`, and `ADMIN` enforcement, strict `HIDDEN`/`EDGE` redaction, BCrypt strength 12, HS256 JWTs, SHA-256 hashed refresh rotation with reuse revocation, Bucket4j `429` rate limiting, cross-origin unsafe cookie protection, and RFC 7807 `ProblemDetail` responses with zero stack-trace leakage.
- **Auth Transport:** Web UI uses `HttpOnly; SameSite=Strict; Path=/` cookies with zero tokens in JSON responses or `localStorage`. Non-browser clients (`codearena-cli`) send `X-Client-Type: cli` to use `Authorization: Bearer` headers.
- **AI Safety:** XML-delimited `<untrusted_learner_message>` / `<untrusted_java_code>` isolation, deterministic L1–L3 code-leak guard (blocking fenced/unclosed code blocks and `Solution` class snippets), admin kill-switch, and bounded transient `503` retry.
- **Concurrency Safety:** Pessimistic `SELECT ... FOR UPDATE` row locking prevents double-awarding Elo on simultaneous duplicate `ACCEPTED` submissions.
- **Sandbox Threat Model:** `LocalProcessSandboxAdapter` clears child environments (zero inherited `GEMINI_API_KEY`/`DB_PASSWORD`/`JWT_SECRET`) and pairs with AST scanning for **single-user local execution**. Public multi-tenant deployment requires OS/container/microVM sandboxing (e.g., gVisor, Firecracker, or rootless containers with seccomp and disabled egress). See [Operations & Recovery Runbook](docs/OPERATIONS.md).

## Quick Start

### 1. Prerequisites
- **JDK 25** (`java -version`)
- **MySQL 8.4** running locally (`mysql --version`) — H2 is strictly test-scoped; zero Docker required

### 2. Configure Environment (`.env`)
Copy [`.env.example`](.env.example) to `.env` (gitignored) and replace every placeholder with strong local values:
```dotenv
DB_URL=jdbc:mysql://127.0.0.1:3306/codearena?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC
DB_USERNAME=codearena
DB_PASSWORD=replace-with-local-db-password
JWT_SECRET=replace-with-generated-256-bit-base64-secret
GEMINI_API_KEY=
```
Without `GEMINI_API_KEY`, CodeArena runs smoothly in `FALLBACK_DETERMINISTIC` mode using curated DB hints.

### 3. Build & Install All Modules
```powershell
# Windows PowerShell
.\mvnw.cmd clean install

# Linux / macOS
./mvnw clean install
```

### 4. Start the Backend (Auto-Opens Browser Locally)
```powershell
java -jar codearena-backend/target/codearena-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
```
- **Web IDE:** [http://localhost:8080](http://localhost:8080) (pass `--codearena.ui.auto-open-browser=false` to disable auto-open)
- **Health Check:** [http://localhost:8080/api/health](http://localhost:8080/api/health)
- **Swagger UI:** [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`
- Local profile uses MySQL 8.4 configured strictly via `.env` with Flyway migrations `V1–V6` and idempotent seeding of all 30 problems. Zero hardcoded credentials exist in tracked files.

### 5. Launch the `arena>` CLI
```powershell
# Interactive JLine 3 REPL with tab completion & history
.\scripts\arena.ps1

# Or direct one-shot commands
.\scripts\arena.ps1 register --username dev --email dev@codearena.local
.\scripts\arena.ps1 login --identifier dev
.\scripts\arena.ps1 topics
.\scripts\arena.ps1 problems --difficulty EASY
.\scripts\arena.ps1 starter 1 --out .\Solution.java
.\scripts\arena.ps1 submit 1 .\Solution.java
.\scripts\arena.ps1 coach 1 --level 1 --message "How should I approach the tie-breaker?"
.\scripts\arena.ps1 progress
.\scripts\arena.ps1 leaderboard
```

## Documentation
- [Operations & Recovery Runbook](docs/OPERATIONS.md)
- [Clean Code Conventions](CONVENTIONS.md)
