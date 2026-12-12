# Security test results

Quality attribute: **security** (stage I, section 4.1): tenant isolation and separation of duties.

## Goal

| | Stage I goal | Stage III goal | Result |
|---|---|---|---|
| SEC-1 tenant isolation | All cross-firm requests rejected, no data returned; 5 portfolios, 1,000 stored decisions | All cross-firm requests rejected, no data returned; 3 portfolios, every existing endpoint | Met |
| SEC-2 separation of duties | Forbidden rule-set, override, log and order actions rejected and recorded | Forbidden order and settings actions rejected and recorded | Met |
| SEC-3 log integrity | 1,000 manipulations of the decision log all detected | Not in the goal | Not built |

There is no decision log, so the system gives no protection against editing past decisions. The tests run against PostgreSQL in Testcontainers (stage I said Docker Compose), so that one command creates a fresh database each time.

## Conditions

| Item | Value |
|---|---|
| Date | 2026-12-12 |
| Hardware | AMD Ryzen 5 2600X (6 cores), 32 GB RAM |
| Software | Windows 10, Docker 29.9.3, Java 21 (Temurin), PostgreSQL 17 |
| Data | 2 firms, 1 user per role in each (6 users), 3 portfolios (P1, B1, B2) |
| Endpoints | `POST /orders/check`, `GET /settings/issuer-limit`, `PUT /settings/issuer-limit` |

## How to repeat

With Docker running:

```
./mvnw verify
```

Only the security tests:

```
./mvnw test "-Dtest=*SecurityTest,EndpointCoverageTest"
```

The tests are in `src/test/java/lt/vilniustech/psp/compliance_checker/security/`. Each run starts a fresh PostgreSQL.

## Success criteria

- **SEC-1:** 100% of requests with another firm's identifiers are rejected (404) and return no data of that firm.
- **SEC-2:** 100% of forbidden actions are rejected (403) and recorded, and the allowed roles succeed.

## Results

| Test | What was tried | Attempts | Expected | Actual | Met |
|---|---|---|---|---|---|
| SEC-1 `TenantIsolationSecurityTest` | A portfolio of the other firm | 3 | 404, empty body | 3 of 3 | Yes |
| SEC-1 | Another `tenant_id` in the body or the address | 2 | only the caller's firm is touched | 2 of 2 | Yes |
| SEC-2 `RoleSecurityTest` | Forbidden role on an endpoint | 8 | 403 | 8 of 8 | Yes |
| SEC-2 | The same 8 refusals are stored in `access_denials` | 8 | 8 rows | 8 rows | Yes |
| SEC-2 | Allowed role on an endpoint | 10 | 200 | 10 of 10 | Yes |
| Authentication | No key, or a wrong key, on each endpoint | 6 | 401 | 6 of 6 | Yes |
| Coverage `EndpointCoverageTest` | Every endpoint Spring knows is in the security tests | 3 endpoints | equal lists | equal | Yes |

The whole build: 75 tests, 0 failures, 0 Checkstyle violations, 0 SpotBugs warnings.

## Do the tests catch a broken system?

Security was broken on purpose twice and the tests were run again:

| Change | Result |
|---|---|
| `AccessPolicy` lets an auditor check orders | `RoleSecurityTest` and `AccessPolicyTest` failed |
| The portfolio query no longer filters by tenant | `TenantIsolationSecurityTest` and 2 other test classes failed. The database foreign key also refused to save the cross-firm order |

## Details of the difference from stage I

| Stage I | Now | Why |
|---|---|---|
| SEC-1 over 5 portfolios and 1,000 stored decisions | 3 portfolios, no stored decisions | The decision log was not built |
| SEC-2 also covers override approval and reading the log | Covers order check and settings only | Those features do not exist |
| SEC-3: detect tampering with the decision log | Not built, not tested | The decision log and hash chain were not built |

So the stage III goal is met. Measured against the stage I goal, SEC-3 is **not** met and SEC-1 and SEC-2 cover less.
