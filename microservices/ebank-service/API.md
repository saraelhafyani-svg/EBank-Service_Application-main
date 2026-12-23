# EBank Service API

## Overview
The EBank Service manages bank accounts and retrieves customer information through OpenFeign.

## Base URL
http://localhost:8057

## REST Endpoints

### Get all accounts
- Method: GET
- Endpoint: /accounts
- Success: 200 OK

### Get account by ID
- Method: GET
- Endpoint: /accounts/{id}
- Success: 200 OK
- Error: 404 NOT FOUND when the account does not exist.

## Account information
- id
- createdAt
- balance
- type
- customerId
- customer

## Customer Service communication
The EBank Service uses OpenFeign to communicate with Customer Service.
The fallback implementation returns placeholder customer information when the Customer Service is unavailable.

## Technology Stack
- Java 21
- Spring Boot
- Spring Data JPA
- Spring Cloud OpenFeign
- Spring Cloud Circuit Breaker
- H2 Database
- Maven

## Testing
Run from the microservices directory:
bash ../mvnw -pl ebank-service -am clean test
