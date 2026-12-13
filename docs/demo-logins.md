# Demo logins

For the local demo only. These passwords are public on purpose; the database stores only their BCrypt hashes.

Start the system with `docker compose up --build` and open `http://localhost:8080`.

| Firm | Role | Username | Password |
|---|---|---|---|
| Firm A | Portfolio manager | `a-manager` | `demo-a-manager` |
| Firm A | Compliance officer | `a-officer` | `demo-a-officer` |
| Firm A | Auditor | `a-auditor` | `demo-a-auditor` |
| Firm B | Portfolio manager | `b-manager` | `demo-b-manager` |
| Firm B | Compliance officer | `b-officer` | `demo-b-officer` |
| Firm B | Auditor | `b-auditor` | `demo-b-auditor` |

## What each role can do

| Action | Portfolio manager | Compliance officer | Auditor |
|---|---|---|---|
| Check an order | yes | no | no |
| Read the firm's issuer limit | yes | yes | yes |
| Change the firm's issuer limit | no | yes | no |
| Read the decision log | no | no | yes |

Firm A has portfolio `P1`. Firm B has portfolios `B1` and `B2`.
