# Pre-Trade Compliance Checker

A multi-tenant web service that checks a proposed securities order against an investment firm's limits before the order is sent to a broker, and answers ALLOW, WARN or BLOCK.

Coursework for "Programų sistemų projektavimas", VILNIUS TECH.

| Document | Content |
|---|---|
| [docs/architekturos-dokumentas.md](docs/architekturos-dokumentas.md) | Stage III architecture document, following the course template (Lithuanian) |
| [docs/III_stage_design_doc.md](docs/III_stage_design_doc.md) | What stage III adds, explained |
| [docs/architecture.md](docs/architecture.md) | Architecture, one request end to end, changes since stage I, AI usage |
| [docs/security-test-results.md](docs/security-test-results.md) | The quality attribute test, how to repeat it, results |
| [docs/design-document.en.md](docs/design-document.en.md) | The stage I design (the full plan; not all of it is built) |

## Run

Needs Docker Desktop.

```
docker compose up --build
```

`http://localhost:8080/actuator/health` then reports `"status":"UP"`. To go back to the seed data: `docker compose down -v`.

## Web page

`http://localhost:8080` shows a small page for trying the API: sign in as a demo user, check an order, read or change the limit. It only sends the requests listed under [API](#api); all rules are enforced by the server.

## Test

Needs Docker and Java 21.

```
./mvnw verify
```

Runs the unit tests, the integration and security tests (against PostgreSQL started by Testcontainers), Checkstyle and SpotBugs.

Only the security tests ([results](docs/security-test-results.md)):

```
./mvnw test "-Dtest=*SecurityTest,EndpointCoverageTest,DecisionLogIntegrationTest"
```

## API

Every request needs a username and password, sent with HTTP Basic authentication (`curl -u username:password`).

| Endpoint | Who may use it | Body |
|---|---|---|
| `GET /me` | every role | none |
| `POST /orders/check` | portfolio manager | `{"portfolio_id":"P1","instrument":"X-EQ","trade_type":"BUY","quantity":10000}` |
| `GET /settings/issuer-limit` | every role | none |
| `PUT /settings/issuer-limit` | compliance officer | `{"limit_bp":900,"warning_bp":800}` |
| `GET /decisions` | auditor | none |
| `GET /decisions/{id}` | auditor | none |

Limits are in basis points: 900 = 9%. A firm only ever reads or changes its own limit.

| Status | Meaning |
|---|---|
| 200 | Done. A BLOCK decision is also 200 |
| 400 | Invalid body |
| 401 | No login, unknown username or wrong password |
| 403 | The role may not do this; the attempt is recorded |
| 404 | This firm has no such portfolio (also when another firm has it) |

## Demo users

| Firm | Manager | Officer | Auditor | Portfolios |
|---|---|---|---|---|
| Firm A | `a-manager` | `a-officer` | `a-auditor` | `P1` |
| Firm B | `b-manager` | `b-officer` | `b-auditor` | `B1`, `B2` |

The password of each demo user is `demo-` followed by the username, for example `demo-a-manager`. These passwords are public on purpose. Only their BCrypt hashes are stored.

## Demo

Run on a fresh database, in a Bash shell (Git Bash on Windows). `P1` and `B2` are both worth EUR 100,000,000 with 8.50% in issuer X.

```
call() { curl -s -w " [%{http_code}]\n" -X "$1" "localhost:8080$2" -u "$3:demo-$3" -H "Content-Type: application/json" ${4:+-d "$4"}; }
A='{"portfolio_id":"P1","instrument":"X-BOND","trade_type":"BUY","quantity":1000}'
B='{"portfolio_id":"B2","instrument":"X-BOND","trade_type":"BUY","quantity":1000}'

# 1. A manager may not change the limit: 403
call PUT /settings/issuer-limit a-manager '{"limit_bp":900,"warning_bp":800}'
# 2. Firm B's officer lowers firm B's limit to 9%: 200
call PUT /settings/issuer-limit b-officer '{"limit_bp":900,"warning_bp":800}'
# 3. The same EUR 1,000,000 order (9.50%) at each firm: WARN at A, BLOCK at B
call POST /orders/check a-manager "$A"
call POST /orders/check b-manager "$B"
# 4. An auditor may not submit orders: 403
call POST /orders/check a-auditor "$A"
# 5. Firm B asks for firm A's portfolio: 404
call POST /orders/check b-manager "$A"
# 6. Unknown user: 401
call POST /orders/check nobody "$A"
# 7. The refused attempts were recorded
docker compose exec -T db psql -U psp_admin -d psp -c "select tenant_id, user_id, action from psp.access_denials"
# 8. Firm A's auditor reads the decision log; firm B's auditor cannot see that record
call GET /decisions a-auditor
call GET /decisions/1 a-auditor
call GET /decisions/1 b-auditor
```

An accepted order stays pending and counts toward the next one, so sending step 3 again for firm A gives BLOCK (10.50%).

## Database roles

| Role | Used by | Rights |
|---|---|---|
| `psp_admin` | container setup and manual administration | superuser |
| `psp_owner` | Flyway migrations | owns the tables; not superuser |
| `psp_app` | the running application | read and write rows only; cannot change or delete `access_denials` or `decisions` |

## Known limitations

See [section 7 of the architecture document](docs/architecture.md#7-known-limitations). The main ones: the decision log does not detect tampering, and two orders sent at the same instant can both be accepted.
