# EBank Service API

The EBank Service manages bank accounts and their operations. It reads customers from the
Customer Service through OpenFeign, with the caller's token.

- Direct: http://localhost:8057
- Through the gateway: http://localhost:9999/accounts or http://localhost:9999/EBANK-SERVICE/accounts
- Swagger UI: http://localhost:8057/swagger-ui.html

Every request needs a Keycloak token: `Authorization: Bearer <access_token>`.

## Endpoints

| Method | Path | Role | Success | Errors |
|---|---|---|---|---|
| GET | `/accounts` | ADVISOR, BOT | 200 | |
| GET | `/accounts/{id}` | ADVISOR, BOT | 200 | 404 |
| GET | `/accounts/{id}/operations` | ADVISOR, BOT | 200 | 404 |
| POST | `/accounts` | ADVISOR | 201 | 400, 404 unknown customer, 503 |
| POST | `/accounts/{id}/deposit` | ADVISOR | 201 | 400, 404 |
| POST | `/accounts/{id}/withdraw` | ADVISOR | 201 | 400, 404, 409 insufficient balance |
| POST | `/accounts/transfer` | ADVISOR | 204 | 400, 404, 409 insufficient balance |
| GET | `/accounts/mine` | CLIENT | 200 | 503 |
| GET | `/accounts/mine/{id}/operations` | CLIENT | 200 | 404, 503 |

A missing or invalid token gives 401, a missing role gives 403.

## Bodies

    POST /accounts                 {"type":"SAVING-ACCOUNT","initialBalance":100.00,"customerId":1}
    POST /accounts/{id}/deposit    {"amount":50.00,"description":"Cash"}
    POST /accounts/transfer        {"from":"<id>","to":"<id>","amount":25.00,"description":"Rent"}

`type` is `SAVING-ACCOUNT` or `CURRENT-ACCOUNT`. Amounts are positive with at most two decimals.

## Behaviour

- Balances are `BigDecimal`. Rows are locked during an operation, so concurrent
  withdrawals cannot overdraw an account, and a transfer is all or nothing.
- If the Customer Service is unreachable, accounts are still listed with the customer
  "Not available" (circuit breaker), but opening an account is refused with 503.

## MCP tools (role BOT, `POST /mcp`)

`listAccounts`, `getAccount`, `listAccountsByCustomer`, `listOperations`. They are read-only.

## Tests

From the `microservices` directory:

    ./mvnw -pl ebank-service test
