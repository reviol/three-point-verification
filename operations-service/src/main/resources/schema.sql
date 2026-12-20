CREATE TABLE IF NOT EXISTS accounts (
    account_id  VARCHAR(64)    PRIMARY KEY,
    currency    CHAR(3)        NOT NULL,
    balance     NUMERIC(19, 2) NOT NULL
);

CREATE TABLE IF NOT EXISTS postings (
    posting_id     BIGSERIAL      PRIMARY KEY,
    operation_id   VARCHAR(64)    NOT NULL,
    correlation_id VARCHAR(64),
    account_id     VARCHAR(64)    NOT NULL,
    amount         NUMERIC(19, 2) NOT NULL,
    currency       CHAR(3)        NOT NULL,
    status         VARCHAR(16)    NOT NULL,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS postings_operation_id ON postings (operation_id);

-- Deduplication record of the idempotent consumer: one row per operation identifier.
CREATE TABLE IF NOT EXISTS processed_operations (
    operation_id         VARCHAR(64) PRIMARY KEY,
    first_seen_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    duplicate_deliveries INT         NOT NULL DEFAULT 0
);
