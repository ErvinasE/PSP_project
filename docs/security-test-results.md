# Security test results

Quality attribute: **security** (stage I, section 4.1): tenant isolation and separation of duties.

## Goal

| | Stage I goal | Stage III goal | Result |
|---|---|---|---|
| SEC-1 tenant isolation | All cross-firm requests rejected, no data returned; 5 portfolios, 1,000 stored decisions | All cross-firm requests rejected, no data returned; 3 portfolios, every existing endpoint | Met |
| SEC-2 separation of duties | Forbidden rule-set, override, log and order actions rejected and recorded | Forbidden order, settings and decision log actions rejected and recorded | Met |
| SEC-3 log integrity | 1,000 manipulations of the decision log all detected | Not in the goal | Not built |

The decision log is plain: the application cannot change it, but there is no verification, so an edit made directly in the database is not detected. The tests run against PostgreSQL in Testcontainers (stage I said Docker Compose), so that one command creates a fresh database each time.

## Conditions

| Item | Value |
|---|---|
| Date | 2026-12-14 |
| Hardware | AMD Ryzen 5 2600X (6 cores), 32 GB RAM |
| Software | Windows 10, Docker 29.9.3, Java 21 (Temurin), PostgreSQL 17 |
| Data | 2 firms, 1 user per role in each (6 users with BCrypt-hashed passwords), 3 portfolios (P1, B1, B2) |
| Endpoints | `GET /me`, `POST /orders/check`, `GET /settings/issuer-limit`, `PUT /settings/issuer-limit`, `GET /decisions`, `GET /decisions/{id}` |

## How to repeat

With Docker running:

```
./mvnw verify
```

Only the security tests:

```
./mvnw test "-Dtest=*SecurityTest,EndpointCoverageTest,DecisionLogIntegrationTest"
```

The tests are in `src/test/java/lt/vilniustech/psp/compliance_checker/security/`; `DecisionLogIntegrationTest` is in `api/`. Each run starts a fresh PostgreSQL.

## Success criteria

- **SEC-1:** 100% of requests with another firm's identifiers are rejected (404) and return no data of that firm.
- **SEC-2:** 100% of forbidden actions are rejected (403) and recorded, and the allowed roles succeed.

## Results

| Test | What was tried | Attempts | Expected | Actual | Met |
|---|---|---|---|---|---|
| SEC-1 `TenantIsolationSecurityTest` | A portfolio of the other firm | 3 | 404, empty body | 3 of 3 | Yes |
| SEC-1 | Another `tenant_id` in the body or the address | 2 | only the caller's firm is touched | 2 of 2 | Yes |
| SEC-1 `DecisionLogIntegrationTest` | Another firm's decision record and list | 2 | 404, empty list | 2 of 2 | Yes |
| SEC-2 `RoleSecurityTest` | Forbidden role on an endpoint | 16 | 403 | 16 of 16 | Yes |
| SEC-2 | The same 16 refusals are stored in `access_denials` | 16 | 16 rows | 16 rows | Yes |
| SEC-2 | Allowed role on an endpoint | 20 | 200 | 20 of 20 | Yes |
| Authentication | No login, or a wrong password, on each endpoint | 12 | 401 | 12 of 12 | Yes |
| Authentication `LoginSecurityTest` | Another user's password, the stored hash as a password, 3 malformed headers | 5 | 401 | 5 of 5 | Yes |
| Coverage `EndpointCoverageTest` | Every endpoint Spring knows is in the security tests | 6 endpoints | equal lists | equal | Yes |

The whole build: 82 tests, 0 failures, 0 Checkstyle violations, 0 SpotBugs warnings.

## Do the tests catch a broken system?

Security was broken on purpose twice and the tests were run again (on 2026-12-12, before the password login replaced the API keys):

| Change | Result |
|---|---|
| `AccessPolicy` lets an auditor check orders | `RoleSecurityTest` and `AccessPolicyTest` failed |
| The portfolio query no longer filters by tenant | `TenantIsolationSecurityTest` and 2 other test classes failed. The database foreign key also refused to save the cross-firm order |

## Details of the difference from stage I

| Stage I | Now | Why |
|---|---|---|
| SEC-1 over 5 portfolios and 1,000 stored decisions | 3 portfolios and only the few decisions the tests create | Scope |
| SEC-2 also covers override approval and reading the log | Covers order check, settings and reading the log | Override approval and rule-sets do not exist |
| SEC-3: detect tampering with the decision log | Not built, not tested | The log is plain: no hash chain or verification |

So the stage III goal is met. Measured against the stage I goal, SEC-3 is **not** met and SEC-1 and SEC-2 cover less.
