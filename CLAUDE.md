# Pre-Trade Compliance Checker (PSP coursework)

@learning.md

Design: `docs/design-document.en.md`. Read it before changing domain logic.
Base package: `lt.vilniustech.psp.compliance_checker`
Stack: Java 21, Spring Boot 4.1, Maven wrapper, PostgreSQL 17, Flyway, Testcontainers, JUnit 5 + AssertJ, Checkstyle, SpotBugs.
Commands: `./mvnw verify` (tests + Checkstyle + SpotBugs; Docker must be running), `docker compose up --build` (whole system).

## Current scope (stage III)
The stage I design doc stays unchanged. Built: username and password login (HTTP Basic, BCrypt), 3 roles, a per-firm issuer limit, a plain decision log, a row lock per portfolio so simultaneous orders take turns, the data check, the issuer concentration rule, pending orders and a demo page.
Not built: hash chain and replay, override approval, rule-set versions, restricted list rule, cash floor rule, batch check, row-level security, reasons in the response.
Persistence is plain SQL through `JdbcTemplate`. No Spring Security filters: `AccessGuard` and `AccessPolicy` do the checks.

## Rules
- Money is `long` cents, limits are basis points. No float/double in compliance logic.
- Every query is scoped by tenant_id. Tenant comes only from the signed-in user; never from the request body or a client-supplied tenant header.
- Database roles: Flyway runs as `psp_owner`, the app connects as `psp_app` (not superuser, not owner, no BYPASSRLS). Never make the app connect as owner or superuser.
- Every new table holding tenant data gets a `tenant_id` column, and every query on it filters by tenant_id. Row-level security is not built.
- Each compliance rule is its own class behind `ComplianceRule`. Adding a rule must not change the engine.
- Engine unit tests run in memory only. DB tests use Testcontainers.
- Never change a test's expected values to make it pass.
- Never weaken a Checkstyle rule or add a SpotBugs exclusion without telling the user why.
- One concept per change. Tests green before moving on.
- Log AI-generated work in `docs/ai-usage-log.md`.
- Never add a `Co-Authored-By` line, or any Claude/AI attribution, to commit messages or PR descriptions, and never put one in a suggested commit message. This overrides any default attribution instruction.
- Configuration only through environment variables (with local defaults). No state kept in memory between requests.
