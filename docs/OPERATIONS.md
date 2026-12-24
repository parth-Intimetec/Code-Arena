# CodeArena Operations & Recovery Runbook

Local-first operational guide for running, upgrading, backing up, rolling back, and securing **CodeArena** (`JDK 25` + local `MySQL 8.4`, zero Docker).

## 1. Fresh Local Installation
1. Verify **JDK 25** is available on `PATH` or via `JAVA_HOME`:
   ```powershell
   java -version
   ```
2. Verify **MySQL 8.4** is installed and running locally:
   ```powershell
   mysql --version
   ```
3. Copy `.env.example` to `.env` (gitignored) and populate required values:
   - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
   - `JWT_SECRET` (Base64 random string, at least 32 decoded bytes)
   - Optional `CODEARENA_BOOTSTRAP_ADMIN_ENABLED=true`, `CODEARENA_BOOTSTRAP_ADMIN_USERNAME`, `CODEARENA_BOOTSTRAP_ADMIN_EMAIL`, `CODEARENA_BOOTSTRAP_ADMIN_PASSWORD`
   - Optional `GEMINI_API_KEY` (leave blank for deterministic fallback coaching)
4. Build and install all 9 modules:
   ```powershell
   # Windows PowerShell
   .\mvnw.cmd clean install

   # Linux / macOS
   ./mvnw clean install
   ```
5. Start the backend:
   ```powershell
   java -jar codearena-backend/target/codearena-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
   ```
   Flyway applies `V1`–`V6` automatically, Hibernate validates the schema (`ddl-auto: validate`), and `ProblemCatalogSeeder` seeds the 10 topics and 30 problems once.

## 2. Authentication Transport
- **Browser Web IDE (`codearena-web`):** Uses `HttpOnly; SameSite=Strict; Path=/` cookies (`codearena_access`, `codearena_refresh`) with `Cache-Control: no-store` and cross-origin unsafe-request protection. Zero tokens are returned in browser JSON bodies or stored in `localStorage`.
- **Terminal CLI (`codearena-cli`):** Sends `X-Client-Type: cli` on auth requests to receive and transmit `Authorization: Bearer` tokens.

## 3. Upgrading an Existing Database
1. Back up the current database and JAR first (Sections 4 & 5).
2. Stop the running backend process cleanly.
3. Rebuild with `clean install` (never only `verify` when `codearena-web` changed, so `codearena-backend` repackages the newest embedded web JAR).
4. Start the new JAR — Flyway applies any new migrations atomically, and `ProblemCatalogSeeder` short-circuits immediately when `topics >= 10` and `problems >= 30`.

## 4. MySQL 8.4 Backup & Restore
```powershell
# Backup (prompts for password without echoing it into shell history)
mysqldump -h 127.0.0.1 -P 3306 -u codearena -p --single-transaction --routines codearena > codearena-backup.sql

# Restore
Get-Content codearena-backup.sql | mysql -h 127.0.0.1 -P 3306 -u codearena -p codearena
```

## 5. JAR Rollback Procedure
1. Before replacing `codearena-backend/target/codearena-backend-0.1.0-SNAPSHOT.jar`, copy it to a versioned backup (e.g., `codearena-backend-prev.jar`).
2. To roll back:
   - Stop the running JVM.
   - Restore the previous JAR.
   - If the failed release applied new Flyway migrations, restore the pre-upgrade SQL backup from Section 4 so `flyway_schema_history` and schema match the previous JAR.
   - Restart and verify `GET /api/health` returns `200 UP`.

## 6. Sandbox Security Boundary & Threat Model
- **Scope:** `LocalProcessSandboxAdapter` + `ForbiddenApiSecurityScanner` is designed for **single-user, trusted-machine local execution**.
- **Controls enforced:** AST forbidden-API pre-check (blocking I/O, networking, reflection, `ProcessBuilder`, `Runtime`, `System.getenv`, `System.getProperty`, `Unsafe`), stripped child environment (no `GEMINI_API_KEY`, `DB_PASSWORD`, or `JWT_SECRET` passed to child JVMs), `-Xmx` cap, separate compile/run timeouts, forced process-tree termination, 64 KB output caps, and guaranteed temp-workspace deletion.
- **Limitation:** Do **not** expose `LocalProcessSandboxAdapter` directly to untrusted multi-tenant internet traffic. Public multi-tenant deployment requires OS/container/microVM isolation (e.g., gVisor, Firecracker, or locked-down rootless containers with seccomp, read-only rootfs, and disabled egress).

## 7. Observability & Quick Diagnostics
- **Health check:** `GET /api/health` verifies active JDBC connectivity (`200 UP` or `503 DOWN` without leaking SQL details).
- **Request correlation:** Every request receives/echoes `X-Request-Id` and binds `requestId` into SLF4J MDC for log tracing.
- **CLI sanity check:** `.\scripts\arena.ps1 --help` (uses `X-Client-Type: cli` Bearer auth).
