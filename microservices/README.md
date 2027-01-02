# E-Bank, Part 1

Requirements: JDK 21 and Docker. Run each command in its own terminal, in this order,
waiting for each service to start (Windows: use `mvnw.cmd`).

    docker compose up -d --wait
    ./mvnw -pl config-service spring-boot:run
    ./mvnw -pl discovery-service spring-boot:run
    ./mvnw -pl customer-service spring-boot:run
    ./mvnw -pl ebank-service spring-boot:run
    ./mvnw -pl gateway-service spring-boot:run

## Tests
Customers and accounts need an advisor Bearer token (see "Credit and notifications" below).

- Eureka: http://localhost:8761
- Customers: http://localhost:9999/CUSTOMER-SERVICE/customers
- Accounts: http://localhost:9999/EBANK-SERVICE/accounts
- Swagger: http://localhost:8056/swagger-ui.html and http://localhost:8057/swagger-ui.html
- Circuit breaker: stop customer-service, reload accounts: the customer shows "Not available".

## Credit and notifications
1. `docker compose up -d` (Kafka and Keycloak).
2. Restart config-service, then start credit-service and notification-service.

Demo users (password 1234, local demo only): client1, client2, advisor.

Get a token (POST, x-www-form-urlencoded) from
http://localhost:8180/realms/ebank/protocol/openid-connect/token
with grant_type=password, client_id=ebank-angular, username, password.

Send it as a Bearer token to http://localhost:9999/CREDIT-SERVICE:
- POST /credits {"amount":50000,"months":24} (client)
- GET /credits/mine (client), GET /credits (advisor)
- PUT /credits/{reference}/decision {"accepted":true,"reason":"Stable income"} (advisor)
- GET /credits/stats?from=2026-12-01&to=2026-12-31 (advisor)

Notifications (client): http://localhost:9999/NOTIFICATION-SERVICE/notifications

## Telegram bot (MCP)
1. Recreate Keycloak so the new realm settings load: `docker compose up -d --force-recreate keycloak`.
   Demo user IDs change, so also delete the `data` folders before restarting.
2. Set TELEGRAM_BOT_TOKEN (IntelliJ: Run configuration, Environment variables).
3. Start telegram-bot-service after credit-service.
4. As client1: POST http://localhost:9999/CREDIT-SERVICE/credits/telegram-code with the Bearer token.
5. In Telegram: /link CODE, then /credit, amount, months, YES. Use /status to follow it.

## AI agent (Telegram, Discord, REST)
Environment variables of TelegramBotApplication:
OPENAI_API_KEY, TELEGRAM_BOT_TOKEN, AI_ALLOWED_CHAT_IDS (send /id to the bot to get yours),
and optionally DISCORD_BOT_TOKEN (enable Message Content Intent) and DISCORD_ALLOWED_USER_IDS.

Start customer-service and ebank-service before the bot.
REST test: http://localhost:9999/chat?question=List%20the%20customers (advisor Bearer token)

## Angular front end
Requirements: Node 22 and the Angular CLI (installed by `npm install`).

    cd angular-front
    npm install
    npm start        # http://localhost:4200

Start everything else first (Keycloak, config, discovery, customer, ebank, gateway, credit, notification;
telegram-bot-service for the Assistant page). Log in with client1 / client2 / advisor (password 1234).
- client: request a credit, see own requests and notifications, get a Telegram link code
- client: see own accounts and their history
- advisor: see all requests, accept or reject with a reason, statistics by date range
- advisor: manage customers and accounts, deposit, withdraw, transfer, and question the AI assistant
- if customer-service is down, the advisor still sees the accounts, with the customer "Not available"

The gateway allows CORS for http://localhost:4200 (config-service, gateway-service.properties).
## Project Architecture

The EBank application is built using a microservices architecture.

### Backend Services
- Config Service: Centralized application configuration.
- Discovery Service: Service registration and discovery.
- Customer Service: Customer management.
- EBank Service: Bank account management.
- Gateway Service: Centralized API access.
- Credit Service: Credit request management.
- Notification Service: Notification management.
- Telegram Bot Service: Telegram and Discord integration.

### Frontend
The frontend is developed with Angular.

### Infrastructure
- Docker Compose
- Apache Kafka
- Keycloak
- Maven
- Spring Boot
