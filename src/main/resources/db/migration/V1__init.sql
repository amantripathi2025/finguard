CREATE TABLE users (
                       id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
                       email         text NOT NULL UNIQUE,
                       password_hash text NOT NULL,
                       created_at    timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE accounts (
                          id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
                          user_id    uuid REFERENCES users(id),
                          type       text NOT NULL CHECK (type IN ('USER_WALLET','SYSTEM_CASH_IN','SYSTEM_FEE')),
                          currency   char(3) NOT NULL DEFAULT 'INR',
                          status     text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','FROZEN')),
                          created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE journal_entries (
                                 id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
                                 type       text NOT NULL CHECK (type IN ('TRANSFER','DEPOSIT','FEE')),
                                 status     text NOT NULL DEFAULT 'POSTED' CHECK (status IN ('POSTED','REVERSED')),
                                 reference  text,
                                 created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE postings (
                          id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
                          journal_entry_id uuid NOT NULL REFERENCES journal_entries(id),
                          account_id       uuid NOT NULL REFERENCES accounts(id),
                          amount           numeric(19,4) NOT NULL CHECK (amount <> 0),
                          created_at       timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE idempotency_keys (
                                  user_id             uuid NOT NULL REFERENCES users(id),
                                  key                 text NOT NULL,
                                  request_fingerprint text NOT NULL,
                                  status              text NOT NULL CHECK (status IN ('IN_PROGRESS','COMPLETED')),
                                  response_status     int,
                                  response_body       jsonb,
                                  journal_entry_id    uuid REFERENCES journal_entries(id),
                                  created_at          timestamptz NOT NULL DEFAULT now(),
                                  PRIMARY KEY (user_id, key)
);

CREATE INDEX idx_accounts_user    ON accounts(user_id);
CREATE INDEX idx_postings_account ON postings(account_id);
CREATE INDEX idx_postings_entry   ON postings(journal_entry_id);
