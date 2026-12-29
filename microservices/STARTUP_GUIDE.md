# EBank - Guide de lancement complet

## 1. Prerequis

- Java 21
- Node.js 22 ou supérieur
- npm
- Docker et Docker Compose

## 2. Infrastructure

Ouvrir un terminal :

    cd ~/Desktop/EBank-GitHub-Original/microservices
    docker compose up -d

Services :
- Kafka : localhost:9092
- Keycloak : http://localhost:8180

## 3. Lancement du backend

Chaque service doit être lancé dans un terminal séparé.
Depuis le dossier microservices :

    bash ../mvnw -pl config-service spring-boot:run

Puis, dans des terminaux séparés :

    bash ../mvnw -pl discovery-service spring-boot:run

    bash ../mvnw -pl customer-service spring-boot:run

    bash ../mvnw -pl ebank-service spring-boot:run

    bash ../mvnw -pl gateway-service spring-boot:run

Après le démarrage de Kafka et Keycloak, lancer également :

    bash ../mvnw -pl credit-service spring-boot:run

    bash ../mvnw -pl notification-service spring-boot:run

## 4. Lancement du bot Telegram

Le bot nécessite la variable TELEGRAM_BOT_TOKEN.

Dans un nouveau terminal :

    cd ~/Desktop/EBank-GitHub-Original/microservices

    export TELEGRAM_BOT_TOKEN="YOUR_TELEGRAM_BOT_TOKEN"

    bash ../mvnw -pl telegram-bot-service spring-boot:run

Ne jamais publier le token sur GitHub.

Variables facultatives :
- OPENAI_API_KEY : active les fonctionnalités IA.
- AI_ALLOWED_CHAT_IDS : identifiants Telegram autorisés à utiliser l'assistant IA.
- BOT_CLIENT_SECRET : secret du client Keycloak ebank-bot.

## 5. Lancement du frontend Angular

Dans un autre terminal :

    cd ~/Desktop/EBank-GitHub-Original/microservices/angular-front

    npm install

    npm start

Frontend : http://localhost:4200

## 6. Comptes de démonstration

Utilisateurs de démonstration documentés dans le README :
- client1
- client2
- advisor

Mot de passe local de démonstration : 1234.

## 7. Commandes du bot Telegram

- /id : afficher l'identifiant du chat.
- /link CODE : associer le compte bancaire.
- /credit : commencer une demande de crédit.
- /status : consulter ses demandes.
- /cancel : annuler une demande en cours.

Pour utiliser l'assistant IA, le chat doit être autorisé dans AI_ALLOWED_CHAT_IDS et OPENAI_API_KEY doit être configurée.

## 8. Adresses utiles

- Angular : http://localhost:4200
- API Gateway : http://localhost:9999
- Eureka : http://localhost:8761
- Keycloak : http://localhost:8180
- Assistant REST : http://localhost:8070/chat?question=List%20the%20customers

## 9. Ordre de démarrage

1. Docker : Kafka et Keycloak.
2. Config Service.
3. Discovery Service.
4. Customer Service et EBank Service.
5. Gateway Service.
6. Credit Service et Notification Service.
7. Telegram Bot Service.
8. Frontend Angular.
