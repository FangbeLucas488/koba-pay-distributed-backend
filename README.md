# KobaPay — Microservices Architecture (v2.0) 💳⚡

[![Java](https://shields.io)](https://oracle.com)
[![Spring Boot](https://shields.io)](https://spring.io)
[![Spring Cloud](https://shields.io)](https://spring.io)
[![Keycloak](https://shields.io)](https://keycloak.org)
[![Docker](https://shields.io)](https://docker.com)

**KobaPay** is an enterprise-grade, cloud-native payment gateway and digital wallet platform designed for high availability and scalability across West Africa.

This repository showcases the **Microservices Edition** of KobaPay, leveraging **Spring Cloud Gateway** for centralized routing and **Keycloak** for distributed Identity and Access Management (IAM).

---

## 🏗️ System Architecture

The platform is decoupled into independent, domain-driven microservices communicating asynchronously via an event broker and synchronously through a unified API Gateway.

```text
                        ┌──────────────────────┐
                        │   Client Apps / Web  │
                        └──────────┬───────────┘
                                   │ HTTPS / JWT
                                   ▼
                        ┌──────────────────────┐
                        │ Spring Cloud Gateway │ ◄───► ┌──────────────┐
                        │  (Routing, RateLimit)│       │   Keycloak   │
                        └──────────┬───────────┘       │ (OAuth2/OIDC)│
                                   │                   └──────────────┘
            ┌──────────────────────┼──────────────────────┐
            ▼                      ▼                      ▼
┌───────────────────────┐ ┌─────────────────┐ ┌───────────────────────┐
│   Payment Service     │ │  Wallet/Ledger  │ │ Notification/Webhook  │
│ (Mobile Money & Card) │ │     Service     │ │        Service        │
└───────────┬───────────┘ └────────┬────────┘ └───────────▲───────────┘
            │                      │                      │
            └──────────────► [ Kafka / RabbitMQ ] ────────┘
```

### Core Components & Microservices
* **API Gateway (`spring-cloud-gateway`):** Single entry point handling dynamic routing, rate limiting (Redis), circuit breaking (Resilience4j), and JWT token relay.
* **Identity & Access Management (`Keycloak`):** Centralized OAuth2 / OpenID Connect (OIDC) provider managing realm roles (`MERCHANT`, `ADMIN`, `SYSTEM`), SSO, and client credentials for B2B API access.
* **Service Discovery (`Eureka` / `Consul`):** Dynamic service registration and client-side load balancing.
* **Payment Orchestrator Service:** Handles payment initialization, idempotency checks, and external provider integrations (Orange Money, MTN MoMo, Wave, Cards).
* **Wallet & Ledger Service:** Double-entry accounting engine ensuring ACID compliance and real-time balance tracking.
* **Notification & Webhook Service:** Event-driven worker dispatching asynchronous HMAC-signed webhooks to merchant endpoints and email/SMS alerts.

---

## 🛠️ Tech Stack

* **Backend Framework:** Java 17+, Spring Boot 3.x, Spring Cloud (Gateway, Config, OpenFeign)
* **Security & IAM:** Keycloak, Spring Security (OAuth2 Resource Server, JWT)
* **Messaging & Event Streaming:** `[Apache Kafka / RabbitMQ]`
* **Databases:** PostgreSQL (Database-per-service pattern), Redis (Rate limiting & distributed caching)
* **Observability:** `[Spring Boot Actuator, Prometheus, Grafana, Zipkin/Micrometer Tracing]`
* **Containerization:** Docker & Docker Compose

---

## 🚀 Getting Started

### Prerequisites
* **Docker & Docker Compose** (Recommended for spinning up Keycloak, databases, and brokers)
* **JDK 17+** & **Maven / Gradle**

### Local Deployment (Docker Compose)

1. **Clone the repository**
   ```bash
   git clone https://github.com[your-org-or-username]/kobapay-microservices.git
   cd kobapay-microservices
   ```

2. **Configure environment variables**
   ```bash
   cp .env.example .env
   ```

3. **Start infrastructure services (Keycloak, PostgreSQL, Redis, Broker)**
   ```bash
   docker-compose up -d keycloak postgres redis broker
   ```
   *Note: Keycloak comes pre-configured with the `kobapay-realm.json` import for instant local testing.*

4. **Build and launch the microservices**
   ```bash
   ./mvnw clean package -DskipTests
   docker-compose up -d --build
   ```

### Service Endpoints (Local)

| Service | URL | Description |
| :--- | :--- | :--- |
| **API Gateway** | `http://localhost:8080` | Main entry point for all API requests |
| **Keycloak Console** | `http://localhost:8180` | IAM & Realm management (`admin` / `admin`) |
| **Service Registry** | `http://localhost:8761` | Eureka dashboard showing active instances |

---

## 🔐 Authentication Flow (Keycloak + Gateway)

1. **Obtain an Access Token** from Keycloak using Merchant `client_id` and `client_secret`:
   ```bash
   curl -X POST http://localhost:8180/realms/kobapay/protocol/openid-connect/token \
     -H "Content-Type: application/x-www-form-urlencoded" \
     -d "grant_type=client_credentials" \
     -d "client_id=merchant-app" \
     -d "client_secret=your-client-secret"
   ```

2. **Call the Payment API via Spring Cloud Gateway** using the Bearer JWT:
   ```bash
   curl -X POST http://localhost:8080/api/v1/payments/initialize \
     -H "Authorization: Bearer <ACCESS_TOKEN>" \
     -H "X-Idempotency-Key: 550e8400-e29b-41d4-a716-446655440000" \
     -H "Content-Type: application/json" \
     -d '{
       "amount": 15000,
       "currency": "XOF",
       "payment_method": "ORANGE_MONEY",
       "customer_phone": "+2250700000000"
     }'
   ```

---

## 🤝 About the Engineering Team

Architected and developed in **Abidjan, Côte d'Ivoire** by **[Nom de votre future agence]**.  
We specialize in cloud-native backend architectures, Spring Boot ecosystems, fintech integrations, and secure distributed systems.

*Looking for experienced backend engineers or a dedicated team for your microservices architecture? Check out our repositories or reach out to discuss your project.*
