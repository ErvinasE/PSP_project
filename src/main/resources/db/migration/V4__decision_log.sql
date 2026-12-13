-- The decision log: one row for every checked order, also a blocked one.
-- instrument has no foreign key on purpose: an unknown instrument is blocked AND logged.
CREATE TABLE decisions (
    decision_id   BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id     TEXT        NOT NULL,
    portfolio_id  TEXT        NOT NULL,
    submitted_by  TEXT        NOT NULL,
    instrument    TEXT        NOT NULL,
    trade_type    TEXT        NOT NULL,
    quantity      BIGINT      NOT NULL,
    decision      TEXT        NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    FOREIGN KEY (tenant_id, portfolio_id) REFERENCES portfolios (tenant_id, portfolio_id),
    FOREIGN KEY (tenant_id, submitted_by) REFERENCES users (tenant_id, user_id)
);

-- The application may add and read records, never change or remove them.
REVOKE UPDATE, DELETE ON decisions FROM psp_app;
