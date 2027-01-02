# EBank – Application bancaire en microservices

Gestion de clients, de comptes et de crédits : Java 21, Spring Boot, Spring Cloud, Angular 21, Kafka, Keycloak et Docker Compose.

## Architecture

```mermaid
flowchart LR
  A[Angular :4200] --> G[Gateway :9999]
  A --> K[Keycloak :8180]
  G --> B[Assistant IA :8070]
  G --> C[customer-service :8056]
  G --> E[ebank-service :8057]
  G --> R[credit-service :8068]
  G --> N[notification-service :8071]
  E -->|OpenFeign| C
  R -->|Kafka| N
  B -->|MCP| C
  B -->|MCP| E
  B -->|HTTP| R
```

`config-service` (:8888) fournit la configuration et `discovery-service` (:8761, Eureka) l’enregistrement des services.

| Service | Rôle |
|---|---|
| customer-service | Clients (H2 en mémoire) |
| ebank-service | Comptes, dépôts, retraits, virements, historique (H2 en mémoire) |
| credit-service | Demandes, décisions et statistiques de crédit (H2 fichier) |
| notification-service | Notifications reçues via Kafka (H2 fichier) |
| telegram-bot-service | Bot Telegram, Discord et assistant IA |
| gateway-service | Point d’entrée et CORS |

## Structure

- `microservices/` : services Spring, front Angular, Docker Compose, realm Keycloak
- `src/` : premier prototype monolithique
- `docs/screenshots/` : captures

## Lancement

Prérequis : JDK 21, Node 22, Docker.

```bash
cd microservices
docker compose up -d          # Kafka (9092) et Keycloak (8180)
```

Puis, chacun dans son terminal et dans cet ordre (`mvnw.cmd` sous Windows) :

```bash
./mvnw -pl config-service spring-boot:run
./mvnw -pl discovery-service spring-boot:run
./mvnw -pl customer-service spring-boot:run
./mvnw -pl ebank-service spring-boot:run
./mvnw -pl gateway-service spring-boot:run
./mvnw -pl credit-service spring-boot:run
./mvnw -pl notification-service spring-boot:run
./mvnw -pl telegram-bot-service spring-boot:run   # facultatif
```

```bash
cd angular-front && npm ci && npm start     # http://localhost:4200
```

Docker Compose ne démarre que Kafka et Keycloak, pas les services Java.

## Configuration

- **Keycloak** : realm `ebank`, importé depuis `microservices/keycloak/`. Comptes de démonstration locale `client1`, `client2`, `advisor` (mot de passe `1234`). Rôles `CLIENT`, `ADVISOR`, `BOT`.
- **Kafka** : `localhost:9092`, modifiable avec `KAFKA_BOOTSTRAP_SERVERS`. Le service de crédit publie sur `credit-events`.
- **Variables** : voir `microservices/.env.example`. Le bot utilise `OPENAI_API_KEY`, `TELEGRAM_BOT_TOKEN`, `AI_ALLOWED_CHAT_IDS`. Ne committez jamais ces valeurs.

Détails du bot Telegram : [microservices/README.md](microservices/README.md).

## API

Via `http://localhost:9999`, avec un jeton `Authorization: Bearer`.

| Méthode et chemin | Rôle |
|---|---|
| GET `/customers/me` | CLIENT |
| GET `/customers`, `/customers/{id}` | ADVISOR |
| POST, PUT, DELETE `/customers` | ADVISOR |
| GET `/accounts/mine`, `/accounts/mine/{id}/operations` | CLIENT |
| GET `/accounts`, `/accounts/{id}/operations` | ADVISOR |
| POST `/accounts`, `/accounts/{id}/deposit`, `/accounts/{id}/withdraw`, `/accounts/transfer` | ADVISOR |
| POST `/credits`, GET `/credits/mine` | CLIENT |
| GET `/credits`, `/credits/stats`, PUT `/credits/{reference}/decision` | ADVISOR |
| GET `/notifications`, PUT `/notifications/{eventId}/read` | CLIENT |

## Tests

La collection `postman/ebank.postman_collection.json` couvre l’API : lancez d’abord les deux requêtes de connexion.

`scripts/smoke-test.sh`, exécuté par l’intégration continue, démarre tous les services et vérifie Eureka, la Gateway, les rôles et le Circuit Breaker. Il ne teste pas les réponses du modèle IA, Telegram ni Discord.


```bash
cd microservices && ./mvnw verify
cd angular-front && npm test -- --watch=false
```

## Captures

Ces captures montrent l’interface Angular réelle avec des **données de démonstration simulées**, sans backend démarré.

### Connexion
![Connexion](docs/screenshots/login.png)

### Comptes et opérations (conseiller)
![Comptes](docs/screenshots/accounts.png)

### Clients (conseiller)
![Clients](docs/screenshots/customers.png)

### Demandes de crédit (conseiller)
![Demandes de crédit](docs/screenshots/advisor.png)

### Mes crédits et notifications (client)
![Mes crédits](docs/screenshots/credits.png)

### Assistant
![Assistant](docs/screenshots/chat.png)
