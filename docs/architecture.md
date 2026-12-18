# Architecture document (stage III)

Pre-Trade Compliance Checker. Compare with the stage I [design document](design-document.en.md).

## 1. What the system does

An investment firm asks, before sending an order to a broker, whether the order keeps the fund within the firm's limits. The answer is ALLOW, WARN or BLOCK. Several firms (tenants) use the same system and each sets its own limit.

## 2. Structure

```mermaid
flowchart TB
    users["Users: portfolio manager, compliance officer, auditor"]
    subgraph app["Spring Boot API (stateless)"]
        api["api<br/>controllers, request and response"]
        security["security<br/>AccessGuard, AccessPolicy, Role"]
        service["service<br/>OrderCheckService"]
        config["config<br/>ComplianceEngineFactory"]
        domain["domain<br/>ComplianceEngine, rules, Money, RuleSettings"]
        persistence["persistence<br/>repositories, plain SQL"]
        api --> security
        api --> service
        api --> persistence
        service --> config
        service --> persistence
        service --> domain
        config --> domain
        api --> domain
        persistence --> domain
        persistence --> security
    end
    db[("PostgreSQL 17")]
    users -->|"HTTP + JSON, username and password"| api
    persistence -->|"SQL filtered by tenant_id"| db
```

A static page (`src/main/resources/static/index.html`), served by the same application, is a demo client. It calls the same endpoints with the signed-in user's username and password and holds no rules.

| Component | Responsibility | Code (`src/main/java/lt/vilniustech/psp/compliance_checker/`) |
|---|---|---|
| Controllers | HTTP shapes and status codes. No business rules | `api/OrderCheckController`, `api/SettingsController`, `api/MeController` |
| Access guard | Who is calling (401) and may they do this (403), records refusals | `security/AccessGuard` |
| Access policy | The one table of role against action | `security/AccessPolicy` |
| Order check service | One check from start to finish | `service/OrderCheckService` |
| Engine factory | Builds the engine with one firm's limits | `config/ComplianceEngineFactory` |
| Engine and rules | The compliance logic. No Spring, no SQL | `domain/` |
| Decision log | Saved by the order check; read by the auditor | `api/DecisionController`, `persistence/DecisionRepository` |
| Repositories | SQL through `JdbcTemplate` | `persistence/` |
| Database | All state, constraints, database roles | `src/main/resources/db/migration/`, `docker/db/init/` |

## 3. One request from input to result

`b-manager` sends `{"portfolio_id":"B2","instrument":"X-BOND","trade_type":"BUY","quantity":1000}` after firm B's officer set the limit to 9%.

| Step | What happens | Where |
|---|---|---|
| 1 | The body is read and validated | `api/request/CheckOrderRequest` |
| 2 | The username is looked up and the password checked against its BCrypt hash: user `b-manager`, firm B, role manager | `security/AccessGuard`, `persistence/UserRepository.findByLogin` |
| 3 | A manager may check orders | `security/AccessPolicy.isAllowed` |
| 4 | Portfolio B2 is loaded with `tenant_id = 'firm-b'` | `persistence/PortfolioRepository.loadSnapshot` |
| 5 | Pending orders and firm B's limits are loaded | `PendingOrderRepository`, `SettingsRepository.load` |
| 6 | An engine is built with limit 900 and warning 800 basis points | `ComplianceEngineFactory.create` |
| 7 | Data check, then issuer exposure EUR 8.5M + 1M = 9.50% | `domain/ComplianceEngine.check` |
| 8 | 9.50% is above 9%: BLOCK. A blocked order is not stored | `IssuerConcentrationRule`, `OrderCheckService` |
| 9 | Response `{"decision":"BLOCK"}` | `OrderCheckController` |

The same order at firm A, with its 10% limit, gives WARN.

## 4. Design choices

| Choice | Problem it solves | Cost |
|---|---|---|
| Rules behind the `ComplianceRule` interface (Strategy, open/closed) | A rule can be added without editing the engine | One more type to follow |
| The engine is built per request by a factory | Each firm has its own limits; the engine and rules did not change for that | Settings are read on every check |
| One `AccessPolicy`, deny by default | Permissions can be read and tested in one place | A new endpoint needs a new action or an existing one |
| Tenant only from the signed-in user | A client cannot choose another firm by editing the request | Every query must carry the tenant |
| Money in integer cents, limits in basis points | Exactly 10.00% and 10.0001% are told apart | Conversions at the edges |
| No state in the API process | Any request can be served by any instance | Database round trips on every request |

**Statelessness:** the user, the portfolio, the pending orders and the settings are all read from PostgreSQL inside the request. Restarting the API loses nothing.

**Configuration:** database address, users and passwords come from environment variables (`docker-compose.yml`, `application.properties`).

## 5. Deployment

`docker compose up --build` starts two containers: `db` (PostgreSQL 17) and `api` (the application, run as a non-root user). Flyway creates the schema when the API starts. The API connects as `psp_app`, which is not a superuser and does not own the tables.

## 6. What changed since stage I, and why

| Change | Reason | Consequence |
|---|---|---|
| Username and password with HTTP Basic instead of signed tokens | Simpler, and the API keeps no session | The password travels with every request, the BCrypt check costs time on each one, and a login does not expire |
| Plain SQL (`JdbcTemplate`) instead of JPA | Every query shows its tenant filter | More hand-written mapping |
| No Spring Security filters (only its BCrypt library); `AccessGuard` instead | A small guard that can be read in full | An endpoint that forgets the guard is open; `EndpointCoverageTest` and `RoleSecurityTest` are the safety net |
| No row-level security | Not part of this version | One barrier between firms (the query filter) instead of two |
| A firm's limit is a row that is changed, not an immutable rule-set version | Not part of this version | No history of who changed a limit or what it was before |
| A plain decision log: no hash chain, no replay | Not part of this version | Decisions can be read, but tampering is not detected; SEC-3 is not met |
| No restricted list, cash floor, override approval, batch check | Not part of this version | Two of the four rules exist |
| The response holds the decision only, not the reasons | The engine returns one decision | A user sees BLOCK but not which rule caused it |
| Plain HTTP and no OpenAPI description | Local demo only | Passwords travel unencrypted; the API is described only in the README |
| Spring Boot 4.1 instead of 3 | The current version when the project started | None for the design |
| No per-portfolio lock and no load tests | Scalability is the second attribute | See limitations |

What the implementation confirmed: keeping the engine free of Spring and SQL paid off. Per-firm limits needed no change in the engine or the rules.

## 7. Known limitations

- Orders for one portfolio take turns through a row lock in the database. The automated test uses one application instance; two instances were tried once by hand with the same result. Only correctness was tested, not throughput under load.
- A compliance officer can change the limit alone, and the change is not logged.
- The body is validated before the login is checked, so an invalid body gets 400 even without a login.
- Pending orders never expire.
- HTTP without TLS; demo passwords are public on purpose.
- No limit on password guesses, and no way to change a password or add a user.

## 8. AI usage

| Stage | Tool | Used for | Rejected or rewritten by me, and why | How it was checked |
|---|---|---|---|---|
| I | Claude | Idea and domain explanation (design document, section 6) | See section 6 of the design document | Public sources, recalculated examples |
| II | Claude Code | Part of the domain code, the persistence, service and HTTP layers, tests | Replaced lambdas with loops, a record with a normal class and a ternary with `if`, so that I can explain the code | Tests, Checkstyle, SpotBugs, manual mutation checks, requests with curl |
| III | Claude Code | **All stage III code and tests** (users, roles, password login, access guard, per-firm limit, security tests), the portfolio lock with its concurrency test (written last, on 2026-12-18) and drafts of this document, the README and the test results, at my request | I had the generated hash chain, override approval and rule-set versions removed, to keep a scope I can explain; a plain decision log was added back. I rejected the AI suggestion to keep API keys behind a sign-in form, because I wanted a real login | 83 tests, Checkstyle, SpotBugs, two deliberate security breaks that the tests caught, the concurrency test failing without the lock and passing with it, a run of the containers with real requests (also with two API instances) |

The dated log is in [ai-usage-log.md](ai-usage-log.md). The system itself contains no AI.
