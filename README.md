# FinGuard

A double-entry ledger and wallet API with idempotent transfers.

## Stack

- Java 25, Spring Boot 4.2.1
- PostgreSQL 18, Flyway
- Spring Security, JWT (jjwt)
- Maven

## What it guarantees

- Double-entry: every transfer writes two postings whose amounts sum to zero
- Idempotent transfers: one `Idempotency-Key` per request — a retry cannot move money twice
- Concurrency-safe: accounts are locked in id order with `SELECT ... FOR UPDATE`
- Money is `numeric(19,4)` / `BigDecimal` — never a float

## Endpoints

| Method | Path | What it does |
|---|---|---|
| POST | /api/v1/auth/register | create a user |
| POST | /api/v1/auth/login | returns a JWT |
| GET | /api/v1/me | current user |
| POST | /api/v1/accounts | create a wallet |
| GET | /api/v1/accounts | my wallets |
| POST | /api/v1/accounts/{id}/deposit | deposit into a wallet |
| POST | /api/v1/transfers | transfer (needs `Idempotency-Key` header) |
| GET | /api/v1/accounts/{id}/transactions | paginated history (keyset cursor) |
