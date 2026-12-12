-- Stage III: users with roles, per-firm issuer limit, and a record of refused actions.

-- A user belongs to exactly one firm and has one role. Only the SHA-256 hash of the key is stored.
CREATE TABLE users (
    tenant_id     TEXT NOT NULL REFERENCES firms (tenant_id),
    user_id       TEXT NOT NULL,
    role          TEXT NOT NULL CHECK (role IN ('PORTFOLIO_MANAGER', 'COMPLIANCE_OFFICER', 'AUDITOR')),
    api_key_hash  TEXT NOT NULL UNIQUE,
    PRIMARY KEY (tenant_id, user_id)
);

-- Demo keys, public on purpose (see README).
INSERT INTO users (tenant_id, user_id, role, api_key_hash) VALUES
    ('firm-a', 'a-manager', 'PORTFOLIO_MANAGER',  encode(sha256('demo-key-a-manager'::bytea), 'hex')),
    ('firm-a', 'a-officer', 'COMPLIANCE_OFFICER', encode(sha256('demo-key-a-officer'::bytea), 'hex')),
    ('firm-a', 'a-auditor', 'AUDITOR',            encode(sha256('demo-key-a-auditor'::bytea), 'hex')),
    ('firm-b', 'b-manager', 'PORTFOLIO_MANAGER',  encode(sha256('demo-key-b-manager'::bytea), 'hex')),
    ('firm-b', 'b-officer', 'COMPLIANCE_OFFICER', encode(sha256('demo-key-b-officer'::bytea), 'hex')),
    ('firm-b', 'b-auditor', 'AUDITOR',            encode(sha256('demo-key-b-auditor'::bytea), 'hex'));

-- The keys now belong to users, so the firm-wide key of stage II is removed.
ALTER TABLE firms DROP COLUMN api_key_hash;

-- One row per firm: its own issuer limit and warning level, in basis points (1000 = 10%).
CREATE TABLE firm_settings (
    tenant_id          TEXT    PRIMARY KEY REFERENCES firms (tenant_id),
    issuer_limit_bp    INTEGER NOT NULL CHECK (issuer_limit_bp BETWEEN 1 AND 10000),
    issuer_warning_bp  INTEGER NOT NULL CHECK (issuer_warning_bp BETWEEN 0 AND issuer_limit_bp)
);

INSERT INTO firm_settings (tenant_id, issuer_limit_bp, issuer_warning_bp) VALUES
    ('firm-a', 1000, 900),
    ('firm-b', 1000, 900);

-- Refused actions (a role tried something it may not do).
CREATE TABLE access_denials (
    denial_id    BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id    TEXT        NOT NULL,
    user_id      TEXT        NOT NULL,
    action       TEXT        NOT NULL,
    occurred_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    FOREIGN KEY (tenant_id, user_id) REFERENCES users (tenant_id, user_id)
);

-- Least privilege: the application may add and read these records, never change or remove them.
REVOKE UPDATE, DELETE ON access_denials FROM psp_app;

-- A firm B portfolio with the same totals as firm A's P1 (NAV EUR 100,000,000, issuer X 8.50%),
-- so the same order can be compared between the two firms. Firm B's X-EQ costs EUR 120.
INSERT INTO instruments (tenant_id, code, issuer, price_cents) VALUES
    ('firm-b', 'X-BOND', 'X', 100000),
    ('firm-b', 'O-EQ',   'O', 10000);

INSERT INTO portfolios (tenant_id, portfolio_id, cash_cents) VALUES
    ('firm-b', 'B2', 1000000000);

INSERT INTO holdings (tenant_id, portfolio_id, instrument, quantity) VALUES
    ('firm-b', 'B2', 'X-EQ',   50000),
    ('firm-b', 'B2', 'X-BOND', 2500),
    ('firm-b', 'B2', 'O-EQ',   815000);
