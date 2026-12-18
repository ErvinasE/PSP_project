# Stage III design document

Pre-Trade Compliance Checker. This document describes what stage III adds to the stage II prototype. The overall structure is in the [architecture document](architecture.md).

## 1. What stage III adds

| Addition | What it gives |
|---|---|
| A user per person, with a username, password and role | The system knows who is calling, not only which firm |
| Role checks | Each role can do only its own actions; refusals are recorded |
| A limit per firm | Each firm sets its own issuer limit, which changes only its own results |
| A decision log | Every checked order is saved; the firm's auditor can read it |
| Security tests | Repeatable proof that roles and firm isolation hold |

The compliance logic is the same as in stage II: a data check, the issuer concentration rule, and pending orders counted toward the limit.

## 2. Users and roles

Every user belongs to one firm (tenant) and has one role. A user signs in with a username and password, which every request carries in the `Authorization` header (HTTP Basic). The server keeps no session. The database stores only the BCrypt hash of the password: BCrypt adds a random salt and is deliberately slow, so a stolen table is expensive to guess from.

| Action | Portfolio manager | Compliance officer | Auditor |
|---|---|---|---|
| See own name, firm and role | yes | yes | yes |
| Check an order | yes | no | no |
| Read the firm's limit | yes | yes | yes |
| Change the firm's limit | no | yes | no |
| Read the decision log | no | no | yes |

The table is in one class, `security/AccessPolicy`. Anything not listed is refused (deny by default). The officer and the manager are separate, so the person placing orders cannot raise the limit that stops them.

## 3. How a request is checked

`security/AccessGuard` is called by every endpoint.

1. The username is looked up and the password is checked against its hash. No such user or wrong password: **401**.
2. The role is compared with the action. Not allowed: the attempt is saved in `access_denials` and the answer is **403**.
3. The firm is taken from the user, never from the request. Every query filters by it, so another firm's portfolio is **404**, the same as one that does not exist.

## 4. The limit per firm

The table `firm_settings` holds one row per firm: the limit and the warning level, in basis points (1000 = 10%). Both firms start at 10% and 9%.

| Endpoint | Body |
|---|---|
| `GET /settings/issuer-limit` | none |
| `PUT /settings/issuer-limit` | `{"limit_bp":900,"warning_bp":800}` |

Neither takes a firm identifier: a user can only reach their own firm's row. Bad values are refused in three places: request validation, the `RuleSettings` class, and a database `CHECK`.

The settings are read on every order check. `config/ComplianceEngineFactory` then builds the engine with that firm's numbers:

```java
ComplianceRule issuerRule =
    new IssuerConcentrationRule(settings.issuerLimit(), settings.issuerWarning());
return new ComplianceEngine(new DataCompletenessCheck(), List.of(issuerRule), new DecisionCombiner());
```

The engine and the rule did not change for this, because the rule already received its numbers through its constructor (dependency injection) and the engine depends on the `ComplianceRule` interface (Strategy, open/closed principle).

## 5. Decision log

Every checked order is saved in the table `decisions`, also a blocked one: number, portfolio, user, instrument, buy or sell, quantity, decision and time. The record and the pending order are saved in one transaction.

| Endpoint | Answer |
|---|---|
| `GET /decisions` | All records of the caller's firm, oldest first |
| `GET /decisions/{id}` | One record by its number; another firm's number gives 404 |

The demo web page (`/index.html`) starts with a sign-in form and shows the log in a table to a signed-in auditor. Only the auditor may read the log. The application's database role can add records but cannot change or delete them.

## 6. Example

Both portfolios are worth EUR 100,000,000 with 8.50% in issuer X. Firm B's officer lowers firm B's limit to 9% (warning 8%). Then each firm's manager buys EUR 1,000,000 of X-BOND:

| Firm | Exposure after the order | Limit | Answer |
|---|---|---|---|
| A (`P1`) | 9.50% | 10% | WARN |
| B (`B2`) | 9.50% | 9% | BLOCK |

## 7. Stateless API and deployment

The user, the portfolio, the pending orders and the settings are read from PostgreSQL inside each request. Nothing is kept in the application's memory between requests.

`docker compose up --build` starts the database and the API. Addresses, users and passwords come from environment variables. The application's database role is not a superuser, does not own the tables, and cannot change or delete the refusal records or the decision log.

## 8. Security: goal and proof

| Test | What is tried | Success |
|---|---|---|
| Firm isolation (SEC-1) | Another firm's portfolio; another `tenant_id` in the body or address | Refused, or only the caller's firm is touched |
| Roles (SEC-2) | Every endpoint, by every role of both firms (36 attempts) | 20 allowed, 16 refused with 403 and recorded |
| Authentication | No login or a wrong password on each endpoint; another user's password, the stored hash as a password, a malformed header | 401 |
| Coverage | The list of endpoints Spring knows | Every one is in the security tests |

Run them with `./mvnw test "-Dtest=*SecurityTest,EndpointCoverageTest,DecisionLogIntegrationTest"`. Results and the comparison with the stage I goal are in [security test results](security-test-results.md).

## 9. What this version does not include

- Tamper detection and replay of the decision log (stage I scenario SEC-3). The application cannot change records, but a change made by a database administrator would not be noticed.
- Override approval, rule-set versions, restricted list, cash floor, batch check.
- Row-level security: the tenant filter in the queries is the barrier between firms.
- Orders for one portfolio take turns through a row lock (`SELECT ... FOR UPDATE` on the portfolio), tested with 100 simultaneous orders (`OrderCheckConcurrencyTest`). Throughput and response time under load were not measured.
- A change of the limit is not recorded.
- No TLS, so the password can be read on the network. No limit on password guesses, and no way to change a password or add a user.
