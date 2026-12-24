# PulsePay — Event-Driven Banking Platform

> A production-grade, cloud-native digital banking platform built with microservices, Event-Driven Architecture (EDA), and Domain-Driven Design (DDD) principles.

![Java](https://img.shields.io/badge/Java-21-007396?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1.0-6DB33F?logo=springboot)
![Spring Cloud](https://img.shields.io/badge/Spring_Cloud-2025.1.2-6DB33F)
![React](https://img.shields.io/badge/React-19-61DAFB?logo=react)
![Kafka](https://img.shields.io/badge/Confluent_Kafka-7.8.0-231F20?logo=apachekafka)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-336791?logo=postgresql)
![Redis](https://img.shields.io/badge/Redis-7.4-DC382D?logo=redis)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker)

---

## Table of Contents

1. [Executive Summary](#1-executive-summary)
2. [Architecture Diagrams](#2-architecture-diagrams)
3. [Project Structure](#3-project-structure)
4. [Technology Stack](#4-technology-stack)
5. [Setup Guide](#5-setup-guide)
6. [Local Development Guide](#6-local-development-guide)
7. [Docker Guide](#7-docker-guide)
8. [Kubernetes Guide](#8-kubernetes-guide)
9. [CI/CD Guide](#9-cicd-guide)
10. [Testing Guide](#10-testing-guide)
11. [Security Guide](#11-security-guide)
12. [Monitoring Guide](#12-monitoring-guide)
13. [API Documentation](#13-api-documentation)
14. [Troubleshooting](#14-troubleshooting)

---

## 1. Executive Summary

PulsePay is a **10-service event-driven banking platform** designed for real-world digital banking operations. It handles the complete customer lifecycle — registration, KYC verification, account opening, transactions, fraud detection, audit trail, notifications, and analytics — all orchestrated through Apache Kafka.

### Key Metrics

| Metric | Value |
|---|---|
| Microservices | 10 (+ 1 shared library) |
| REST Endpoints | 55 (via API Gateway) |
| Kafka Topics | 64 active (32 primary + 32 DLT), plus 2 temporary user-event migration topics |
| Databases | 8 isolated PostgreSQL schemas |
| Test Classes | 57 |
| JaCoCo Coverage Gate | 80% line / 75% branch |

### Core Capabilities

- **Full banking lifecycle** — registration → KYC → account opening → transactions
- **Real-time fraud detection** — Kafka-driven risk scoring with configurable rules
- **Immutable audit trail** — SHA-256 integrity-verified audit logs
- **Outbox pattern** — guaranteed at-least-once event delivery
- **Saga orchestration** — distributed account-opening workflow with compensation
- **PDF receipt generation** — RBI-compliant transaction receipts
- **Multi-channel notifications** — Email (SMTP) + SMS (Twilio) + Push
- **Distributed tracing** — Micrometer + Zipkin across all services

---

## 2. Architecture Diagrams

### 2.1 Microservices Architecture

```mermaid
graph TB
    subgraph Client["Client Layer"]
        UI[React 19 Frontend\nport 3000]
        POSTMAN[Postman / External API]
    end

    subgraph Gateway["API Gateway Layer"]
        GW[Spring Cloud Gateway\nport 8080\nJWT · Rate Limit · Circuit Breaker]
    end

    subgraph Discovery["Service Discovery"]
        EUR[Eureka Server\nport 8761\nBasic Auth]
    end

    subgraph Services["Business Services"]
        US[User Service\nport 8088\nAuth · JWT · OTP]
        AS[Account Service\nport 8081\nSaga · Outbox]
        TS[Transaction Service\nport 8087\nIdempotency · PDF]
        KS[KYC Service\nport 8082\nDocument Verification]
        FS[Fraud Service\nport 8084\nRule Engine]
        AUD[Audit Service\nport 8085\nSHA-256 Integrity]
        NS[Notification Service\nport 8083\nEmail · SMS · Push]
        ANS[Analytics Service\nport 8086\nDashboard · Journey]
    end

    subgraph Infra["Infrastructure"]
        KAFKA[Confluent Kafka\nAzure East US\n64 Active Topics · JSON/Avro]
        PG[(PostgreSQL\n8 Databases\nFlyway Migrations)]
        REDIS[(Redis 7.4\nSession · Cache · Idempotency)]
    end

    UI --> GW
    POSTMAN --> GW
    GW --> EUR
    GW --> US & AS & TS & KS & FS & AUD & NS & ANS
    US & AS & TS & KS & FS & AUD & NS & ANS --> EUR
    US & AS & TS & KS --> PG
    FS & AUD & NS & ANS --> PG
    AS & TS & US & GW --> REDIS
    AS & TS & US & KS & FS --> KAFKA
    KAFKA --> AUD & NS & ANS & FS
```

### 2.2 Kafka Event Flow

```mermaid
flowchart LR
    subgraph Producers["Event Producers"]
        P_US[User Service]
        P_AS[Account Service]
        P_TS[Transaction Service]
        P_KS[KYC Service]
    end

    subgraph Topics["Kafka Topics\nConfluent Cloud · Service event contracts"]
        direction TB
        T1[pulsepay.user.registered]
        T2[pulsepay.user.updated]
        T3[pulsepay.user.login.success]
        T4[pulsepay.user.login.failed]
        T5[pulsepay.user.suspicious.activity]
        T6[pulsepay.user.logout]
        T7[pulsepay.user.password.reset.requested]
        T8[pulsepay.account.opened]
        T9[pulsepay.account.kyc.completed]
        T10[pulsepay.account.fraud.checked]
        T11[pulsepay.transaction.initiated]
        T12[pulsepay.transaction.completed]
        T13[pulsepay.notification.requested]
        T14[pulsepay.fraud.alert.raised]
        T15[pulsepay.saga.account.opening.*]
        DLT[*.DLT — Dead-Letter Topics\n32 active DLTs · 30-day retention]
    end

    subgraph Consumers["Event Consumers"]
        C_NS[Notification Service]
        C_AUD[Audit Service]
        C_ANS[Analytics Service]
        C_FS[Fraud Service]
        C_AS[Account Service\nSaga Listener]
    end

    P_US --> T1 --> C_NS & C_AUD & C_ANS
    P_AS --> T2 --> C_KS[KYC Service] & C_FS & C_AUD
    P_KS --> T3 --> C_AS & C_AUD
    P_FS --> T4 --> C_AS & C_AUD
    P_TS --> T5 & T6 --> C_FS & C_AUD & C_NS & C_ANS
    C_NS --> T7
    C_FS --> T8 --> C_AUD & C_NS
    P_AS --> T9 --> C_AS
    Topics --> DLT
```

### 2.3 Account Opening Saga

```mermaid
sequenceDiagram
    participant UI as Frontend
    participant GW as API Gateway
    participant AS as Account Service
    participant K as Kafka
    participant KS as KYC Service
    participant FS as Fraud Service
    participant NS as Notification Service
    participant AUD as Audit Service

    UI->>GW: POST /api/v1/accounts
    GW->>AS: Create Account Request
    AS->>AS: Save account (PENDING_KYC)
    AS->>AS: Write to Outbox table
    AS-->>GW: 202 Accepted + accountId
    AS->>K: pulsepay.account.opened
    K->>KS: Consume → Run KYC checks
    KS->>K: pulsepay.account.kyc.completed
    K->>FS: Consume → Run fraud assessment
    FS->>K: pulsepay.account.fraud.checked
    K->>AS: Consume → Activate account
    AS->>K: pulsepay.notification.requested
    K->>NS: Send welcome email + SMS
    K->>AUD: Persist all events (SHA-256)
```

### 2.4 CI/CD Pipeline

```mermaid
flowchart LR
    DEV[Developer\nPush to Feature Branch]
    PR[Pull Request\nCode Review]
    CI_BUILD[CI — Build\nmvn clean package]
    CI_TEST[CI — Test\nUnit + Integration\nJaCoCo 80% gate]
    CI_SCAN[Security Scan\nDependency Check\nSAST]
    CI_IMAGE[Build Docker Images\npulsepay/service:tag]
    CI_PUSH[Push to Registry\nGHCR / ECR / DockerHub]
    DEPLOY_DEV[Deploy to Dev\ndocker compose up]
    DEPLOY_STAGING[Deploy to Staging\nK8s Helm Chart]
    DEPLOY_PROD[Deploy to Production\nK8s Rolling Update]
    MONITOR[Prometheus + Grafana\nZipkin Tracing\nAlerts]

    DEV --> PR --> CI_BUILD --> CI_TEST --> CI_SCAN
    CI_SCAN --> CI_IMAGE --> CI_PUSH
    CI_PUSH --> DEPLOY_DEV --> DEPLOY_STAGING --> DEPLOY_PROD --> MONITOR
```

### 2.5 Kubernetes Deployment Architecture

```mermaid
graph TB
    subgraph Cluster["Kubernetes Cluster"]
        subgraph NS_INFRA["Namespace: pulsepay-infra"]
            EUR_D[Eureka\nDeployment 1 replica]
            REDIS_S[Redis\nStatefulSet + PVC]
        end

        subgraph NS_GW["Namespace: pulsepay-gateway"]
            GW_D[API Gateway\nDeployment 2 replicas\nHPA min=2 max=5]
            GW_SVC[Service: LoadBalancer\nport 8080]
            INGRESS[Ingress\nNGINX / ALB\nTLS termination]
        end

        subgraph NS_SVC["Namespace: pulsepay-services"]
            SVC1[user-service\nDeployment 2r · HPA]
            SVC2[account-service\nDeployment 2r · HPA]
            SVC3[transaction-service\nDeployment 3r · HPA]
            SVC4[kyc-service\nDeployment 1r]
            SVC5[fraud-service\nDeployment 2r · HPA]
            SVC6[audit-service\nDeployment 1r]
            SVC7[notification-service\nDeployment 1r]
            SVC8[analytics-service\nDeployment 1r]
        end

        subgraph NS_OBS["Namespace: pulsepay-observability"]
            PROM[Prometheus]
            GRAF[Grafana]
            ZIP[Zipkin]
        end

        CM[ConfigMap\nper-service config]
        SEC[Secrets\nDB · Kafka · JWT creds]
    end

    INTERNET((Internet)) --> INGRESS --> GW_SVC --> GW_D
    GW_D --> SVC1 & SVC2 & SVC3 & SVC4 & SVC5 & SVC6 & SVC7 & SVC8
    SVC1 & SVC2 & SVC3 & SVC4 & SVC5 & SVC6 & SVC7 & SVC8 --> EUR_D
    CM & SEC --> SVC1 & SVC2 & SVC3 & SVC4 & SVC5
```

### 2.6 Database Relationships

```mermaid
erDiagram
    USER_DB["pulsepay_user_db"] {
        uuid id PK
        string email UK
        string phone UK
        string password_hash
        enum status
        timestamp created_at
    }
    ACCOUNT_DB["pulsepay_account_db"] {
        uuid account_id PK
        uuid customer_id FK
        string account_number UK
        enum account_type
        decimal balance
        enum status
        string currency
    }
    TRANSACTION_DB["pulsepay_transaction_db"] {
        uuid transaction_id PK
        uuid from_account_id FK
        uuid to_account_id FK
        decimal amount
        string reference_number UK
        enum status
        string idempotency_key UK
    }
    KYC_DB["pulsepay_kyc_db"] {
        uuid kyc_id PK
        uuid account_id FK
        enum status
        jsonb documents
        timestamp verified_at
    }
    FRAUD_DB["pulsepay_fraud_db"] {
        uuid id PK
        uuid account_id FK
        int risk_score
        enum verdict
        jsonb rule_matches
    }
    AUDIT_DB["pulsepay_audit_db"] {
        uuid id PK
        string aggregate_id
        string event_type
        jsonb payload
        string checksum
    }
    NOTIFICATION_DB["pulsepay_notification_db"] {
        uuid id PK
        string notification_id UK
        uuid account_id FK
        enum type
        enum status
        int retry_count
    }
    ANALYTICS_DB["pulsepay_analytics_db"] {
        uuid id PK
        uuid account_id FK
        date analytics_date
        jsonb metrics
        jsonb journey_data
    }

    USER_DB ||--o{ ACCOUNT_DB : "1 user → N accounts"
    ACCOUNT_DB ||--o{ TRANSACTION_DB : "account → transactions"
    ACCOUNT_DB ||--|| KYC_DB : "account → KYC record"
    ACCOUNT_DB ||--o{ FRAUD_DB : "account → fraud checks"
    ACCOUNT_DB ||--o{ NOTIFICATION_DB : "account → notifications"
    ACCOUNT_DB ||--o{ ANALYTICS_DB : "account → analytics"
```

---

## 3. Project Structure

```
pulsepay-eda/
├── pom.xml                          # Root Maven multi-module POM (Java 21, Spring Boot 4.1.0)
├── Dockerfile                       # Generic Spring Boot multi-service Dockerfile
├── docker-compose.yml               # Production-grade Compose (all services + Redis)
├── .env.example                     # Environment variable template (commit this)
├── .gitignore                       # Excludes .env, target/, secrets
├── start-pulsepay.ps1               # Windows: start all services + frontend
├── stop-pulsepay.ps1                # Windows: stop all services
│
├── pulsepay-shared-events/          # Avro schema library (shared by all services)
│   └── src/main/avro/
│       └── AccountEvents.avsc       # Avro schemas: AccountOpenedEvent, etc.
│
├── pulsepay-service-discovery/      # Eureka Server (port 8761)
├── pulsepay-api-gateway/            # Spring Cloud Gateway (port 8080)
│                                    #   Circuit breakers, JWT validation, rate limiting
│
├── pulsepay-user-service/           # User auth (port 8088)
│   ├── src/main/java/               #   Register, Login, OTP, JWT, refresh tokens
│   └── src/main/resources/db/migration/
│
├── pulsepay-account-service/        # Accounts (port 8081)
│   ├── src/main/java/               #   Hexagonal arch, Saga, Outbox pattern
│   └── src/main/resources/db/migration/
│
├── pulsepay-transaction-service/    # Transactions (port 8087)
│   ├── src/main/java/               #   Idempotency, bulk transfers, PDF receipts
│   └── src/main/resources/db/migration/
│
├── pulsepay-kyc-service/            # KYC (port 8082)
├── pulsepay-fraud-service/          # Fraud detection (port 8084)
├── pulsepay-audit-service/          # Audit trail (port 8085, SHA-256 integrity)
├── pulsepay-notification-service/   # Notifications (port 8083, Email + SMS)
├── pulsepay-analytics-service/      # Analytics (port 8086, dashboard + journey)
│
├── frontend/                        # React 19 + TypeScript + Vite (port 3000)
│   ├── src/
│   │   ├── store/                   # Redux Toolkit slices (auth, etc.)
│   │   ├── api/                     # Axios client with JWT interceptor
│   │   ├── pages/                   # Route-level page components
│   │   └── components/              # Shared UI components (MUI)
│   └── package.json
│
├── infrastructure/
│   ├── kafka/create-topics.sh       # Provisions active topics and temporary migration topics
│   ├── prometheus/prometheus.yml    # Scrape config for all services
│   ├── grafana/                     # Dashboard JSON + datasource config
│   └── postgres/init/               # DB initialisation scripts
│
└── postman/
    └── PulsePay_API_Gateway.postman_collection.json   # 55 endpoints
```

Each business service follows **Hexagonal Architecture**:
```
src/main/java/com/pulsepay/<service>/
├── domain/
│   ├── model/          # Entities, value objects
│   ├── port/in/        # Use-case interfaces (driving ports)
│   └── port/out/       # Repository + messaging interfaces (driven ports)
├── application/
│   └── service/        # Use-case implementations
└── infrastructure/
    ├── adapter/in/rest/ # REST controllers
    ├── adapter/out/persistence/  # JPA repositories
    ├── adapter/out/messaging/    # Kafka producers/consumers
    └── adapter/out/cache/        # Redis adapters
```

---

## 4. Technology Stack

### Backend

| Component | Technology | Version |
|---|---|---|
| Language | Java | 21 (LTS) |
| Framework | Spring Boot | 4.1.0 |
| Cloud | Spring Cloud | 2025.1.2 |
| Service Discovery | Netflix Eureka | Spring Cloud Netflix |
| API Gateway | Spring Cloud Gateway | Reactive / Netty |
| Message Broker | Apache Kafka (Confluent Cloud) | 7.8.0 |
| Event Serialization | Apache Avro | 1.12.0 |
| Schema Registry | Confluent Schema Registry | 7.8.0 |
| Database | PostgreSQL | 15 |
| DB Migrations | Flyway | 12.4.0 |
| Cache / Session | Redis | 7.4 |
| Redis Client | Lettuce | Spring-managed |
| Security | Spring Security + JJWT | 0.12.6 |
| ORM | Spring Data JPA / Hibernate | Spring-managed |
| Mapping | MapStruct | 1.6.3 |
| Boilerplate | Lombok | 1.18.46 |
| Resilience | Resilience4j | 2.4.0 |
| API Docs | SpringDoc OpenAPI (Swagger UI) | 3.2.1 |
| Observability | Micrometer + Zipkin | 1.7.0 / 3.5.3 |
| Metrics | Prometheus | Micrometer export |
| PDF Generation | iText / Flying Saucer | PdfReceiptService |
| SMS | Twilio Verify | REST API |
| Email | SMTP (SendGrid / AWS SES) | JavaMailSender |
| Build Tool | Apache Maven | 3.9+ |

### Frontend

| Component | Technology | Version |
|---|---|---|
| Framework | React | 19 |
| Language | TypeScript | 5.6 |
| Bundler | Vite | 5.4 |
| State Management | Redux Toolkit | 2.3 |
| Data Fetching | TanStack React Query | 5.59 |
| UI Components | Material UI (MUI) | 6.1 |
| Charts | Recharts | 2.13 |
| Forms | React Hook Form + Zod | 7.53 / 3.23 |
| HTTP Client | Axios | 1.7 |
| Routing | React Router DOM | 6.27 |
| PDF Client | jsPDF + jsPDF-AutoTable | 4.2 / 5.0 |

### Infrastructure

| Component | Technology |
|---|---|
| Containerization | Docker + Docker Compose |
| Container Registry | Docker Hub / GHCR |
| Monitoring | Prometheus + Grafana |
| Tracing | Zipkin |
| Kafka Provisioning | Dedicated one-shot topic-provisioner + shell script |
| Code Coverage | JaCoCo (80% line gate) |

---

## 5. Setup Guide

### Prerequisites

| Tool | Minimum Version | Installation |
|---|---|---|
| Java JDK | 21 | [Eclipse Temurin](https://adoptium.net/) |
| Maven | 3.9+ | [maven.apache.org](https://maven.apache.org/) |
| Node.js | 20+ | [nodejs.org](https://nodejs.org/) |
| Docker Desktop | 4.x | [docker.com](https://www.docker.com/) |
| Git | 2.x | [git-scm.com](https://git-scm.com/) |

### External Services Required

| Service | Purpose | Free Tier Available |
|---|---|---|
| Confluent Cloud | Kafka broker (Azure East US) | Yes (Basic cluster) |
| PostgreSQL (cloud or local) | 8 databases | Yes (local or cloud) |
| Twilio | OTP SMS verification | Yes (trial) |
| SendGrid / SMTP | Email notifications | Yes |

### Environment Configuration

Copy the template and fill in your values:

```bash
cp .env.example .env
```

Required variables:

```bash
# Service Discovery
EUREKA_USER=eurekauser
EUREKA_PASSWORD=<strong-password>

# PostgreSQL
DB_HOST=<your-postgres-host>
DB_PORT=5432
DB_USERNAME=<your-db-user>
DB_PASSWORD=<your-db-password>

# Redis
REDIS_PASSWORD=<strong-redis-password>

# Confluent Kafka
KAFKA_BOOTSTRAP_SERVERS=<cluster>.confluent.cloud:9092
KAFKA_API_KEY=<api-key>
KAFKA_API_SECRET=<api-secret>
KAFKA_ADMIN_API_KEY=<topic-provisioner-api-key>
KAFKA_ADMIN_API_SECRET=<topic-provisioner-api-secret>
KAFKA_REPLICATION_FACTOR=3

# JWT — generate with: openssl rand -base64 64
JWT_SECRET=<min-256-bit-base64-encoded-secret>

# Twilio OTP
TWILIO_ACCOUNT_SID=AC...
TWILIO_AUTH_TOKEN=<token>
TWILIO_MESSAGING_SERVICE_SID=MG... # Preferred; alternatively set TWILIO_FROM_NUMBER
TWILIO_FROM_NUMBER=+1...

# Mail
MAIL_HOST=smtp.sendgrid.net
MAIL_PORT=587
MAIL_USERNAME=apikey
MAIL_PASSWORD=<sendgrid-api-key>
```

> **Never commit `.env`** — it is in `.gitignore`. Commit only `.env.example`.

### User-Service Configuration

The User Service reads database, Redis, Kafka, JWT, and Twilio settings from
environment variables. `JWT_SECRET` is required and must be a strong Base64
secret; no development secret is bundled in the service. The `local` profile
defaults to localhost PostgreSQL/Redis/Kafka. Provide `DB_PASSWORD` and Twilio
credentials when starting the service directly, or set `TWILIO_MOCK_ENABLED=true`
to exercise OTP flows without sending SMS.

Operational overrides are available through `JWT_ACCESS_TOKEN_EXPIRATION_MS`,
`JWT_REFRESH_TOKEN_EXPIRATION_MS`, `JWT_BLACKLIST_GRACE_SECONDS`, `OTP_TTL_SECONDS`,
`OTP_VERIFIED_SESSION_TTL_SECONDS`, `OTP_RATE_LIMIT_WINDOW_SECONDS`,
`OTP_MAX_ATTEMPTS`, `PASSWORD_RESET_TOKEN_EXPIRY_MINUTES`, and `BCRYPT_STRENGTH`.
Kafka producer/admin retries, timeouts, batching, topic partitions, replication,
and connection tuning can also be overridden with the corresponding
`KAFKA_PRODUCER_*`, `KAFKA_ADMIN_*`, `KAFKA_TOPIC_*`, and `KAFKA_*` variables.
Set `PULSEPAY_USER_SERVICE_URL` and `PULSEPAY_API_GATEWAY_URL` to publish the
appropriate OpenAPI server URLs for a deployment.

### Database Initialisation

Create the 8 PostgreSQL databases before first run:

```sql
CREATE DATABASE pulsepay_user_db;
CREATE DATABASE pulsepay_account_db;
CREATE DATABASE pulsepay_transaction_db;
CREATE DATABASE pulsepay_kyc_db;
CREATE DATABASE pulsepay_fraud_db;
CREATE DATABASE pulsepay_audit_db;
CREATE DATABASE pulsepay_notification_db;
CREATE DATABASE pulsepay_analytics_db;
```

Flyway runs migrations automatically on service startup.

### Kafka Topic Provisioning

The Compose stack runs a one-shot `kafka-topic-provisioner` before Kafka-enabled
services. Its dedicated `KAFKA_ADMIN_API_KEY` / `KAFKA_ADMIN_API_SECRET` must have
topic create/describe permissions. Runtime `KAFKA_API_KEY` credentials should
have only the read/write permissions required by each service.

For self-hosted Kafka, provision topics explicitly before starting consumers:

```bash
KAFKA_BOOTSTRAP=localhost:9092 \
REPLICATION_FACTOR=1 MIN_INSYNC_REPLICAS=1 \
bash infrastructure/kafka/create-topics.sh
```

The script creates 32 active primary topics and 32 DLTs; user-domain topics use
three partitions and their DLTs use one partition. Primary retention defaults to
7 days and DLT retention to 30 days. Confluent Cloud provisioning uses replication
factor 3 by default. Topic names for user events can be overridden with the
`KAFKA_TOPIC_USER_*` variables, which must be set consistently for the producer,
Audit/Analytics consumers, and provisioner.

The script also retains `user.events` and its DLT temporarily so Audit can drain
pre-migration records using the existing `audit-svc-auth-group`. It does not
delete legacy topics, including `pulsepay.auth.*`; delete none until consumer
lag, DLT contents, and historical audit coverage have been reviewed.

The shared Avro file also contains legacy login schema definitions. Current
User-Service login publishing uses JSON event records, not those Avro schemas.
Their generated record names now use the `User` prefix; downstream consumers
that generated Avro classes from the previous names must coordinate a compatible
schema/client migration before upgrading.

---

## 6. Local Development Guide

### Build All Services

```bash
# Build all modules (skips tests for speed)
mvn clean package -DskipTests

# Build with tests
mvn clean verify
```

### Start All Services (Windows — PowerShell)

```powershell
# Rebuild changed services, provision Kafka topics, then start Eureka → Gateway → services
.\start-pulsepay.ps1

# Use only if all required topics were already provisioned on the configured cluster
.\start-pulsepay.ps1 -SkipKafkaProvisioning

# Stop everything
.\stop-pulsepay.ps1
```

The startup script loads `.env` when present, stops prior PulsePay service JVMs,
runs the one-shot Kafka provisioner, removes the admin credentials from its
environment, rebuilds User-Service, Audit-Service, Analytics-Service, and Gateway,
then launches Java processes. Docker Compose and separate Kafka admin credentials
are required unless topics were provisioned independently and
`-SkipKafkaProvisioning` is supplied. Admin credentials are not inherited by the
runtime service JVMs.

Startup order enforced by the script:
1. `pulsepay-service-discovery` (Eureka) — temporarily disabled
2. `pulsepay-api-gateway` — waits 5 s
3. All 8 business services + React frontend (parallel)

Log files are written to `logs/<service-name>.log`.

**Temporary standalone mode:** Eureka server/client dependencies, annotations, and
configuration are commented out. Gateway routes and the Transaction-to-Account
Feign client use direct URLs; override them with `PULSEPAY_SERVICES_<SERVICE>_URL`
environment variables when services are not running on the default local ports.

### Start Individual Service (Linux/Mac)

```bash
cd pulsepay-user-service
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### Frontend Development

```bash
cd frontend
npm install
npm run dev        # Vite dev server on http://localhost:3000
npm run build      # Production build
npm run lint       # ESLint check
```

Vite proxies `/api` → `http://localhost:8080` (gateway).

### Service URLs (Local)

| Service | URL | Swagger UI |
|---|---|---|
| Eureka Dashboard (temporarily disabled) | — | — |
| API Gateway | http://localhost:8080 | http://localhost:8080/swagger-ui.html |
| User Service | http://localhost:8088 | http://localhost:8088/swagger-ui.html |
| Account Service | http://localhost:8081 | http://localhost:8081/swagger-ui.html |
| Transaction Service | http://localhost:8087 | http://localhost:8087/swagger-ui.html |
| KYC Service | http://localhost:8082 | http://localhost:8082/swagger-ui.html |
| Fraud Service | http://localhost:8084 | http://localhost:8084/swagger-ui.html |
| Audit Service | http://localhost:8085 | http://localhost:8085/swagger-ui.html |
| Notification Service | http://localhost:8083 | http://localhost:8083/swagger-ui.html |
| Analytics Service | http://localhost:8086 | http://localhost:8086/swagger-ui.html |
| React Frontend | http://localhost:3000 | — |
| Prometheus | http://localhost:9090 | — |
| Grafana | http://localhost:3001 | — |
| Zipkin | http://localhost:9411 | — |

---

## 7. Docker Guide

### Build & Run All Services

```bash
# 1. Build all JARs first
mvn clean package -DskipTests

# 2. Start entire stack (loads .env automatically)
docker compose --env-file .env up -d

# 3. View logs
docker compose logs -f user-service

# 4. Stop everything
docker compose down

# 5. Stop and remove volumes (data wipe)
docker compose down -v
```

### Build Individual Service Image

```bash
docker build \
  --build-arg SERVICE_NAME=pulsepay-user-service \
  --build-arg SERVICE_VERSION=1.0.0 \
  -t pulsepay/user-service:1.0.0 .
```

### Docker Compose Service Map

| Container | Image | Port | Memory |
|---|---|---|---|
| pulsepay-redis | redis:7.4-alpine | 6379 | 320 MB |
| pulsepay-service-discovery | pulsepay/service-discovery | 8761 | 384 MB |
| pulsepay-api-gateway | pulsepay/api-gateway | 8080 | 512 MB |
| pulsepay-user-service | pulsepay/user-service | 8088 | 512 MB |
| pulsepay-account-service | pulsepay/account-service | 8081 | 512 MB |
| pulsepay-transaction-service | pulsepay/transaction-service | 8087 | 512 MB |
| pulsepay-kyc-service | pulsepay/kyc-service | 8082 | 512 MB |
| pulsepay-fraud-service | pulsepay/fraud-service | 8084 | 512 MB |
| pulsepay-audit-service | pulsepay/audit-service | 8085 | 512 MB |
| pulsepay-notification-service | pulsepay/notification-service | 8083 | 512 MB |
| pulsepay-analytics-service | pulsepay/analytics-service | 8086 | 512 MB |
| pulsepay-frontend | pulsepay/frontend (nginx) | 80 | 128 MB |

### Docker Architecture

- **Non-root user** — all services run as `pulsepay` user (UID 1001)
- **JVM tuning** — `UseContainerSupport`, `MaxRAMPercentage=75`, G1GC
- **Layered JARs** — Spring Boot layered build for optimal Docker layer caching
- **Healthchecks** — `/actuator/health` for Spring Boot, `/health` for Nginx
- **Log rotation** — `max-size: 50m`, `max-file: 5`
- **Networks** — `backend` (all services, 172.20.0.0/16) + `frontend` (gateway ↔ nginx only)

### Useful Docker Commands

```bash
# Check container health
docker compose ps

# Scale a service
docker compose up -d --scale transaction-service=3

# Inspect logs since last hour
docker compose logs --since 1h fraud-service

# Execute shell in a running container
docker exec -it pulsepay-user-service sh

# View resource usage
docker stats
```

---

## 8. Kubernetes Guide

### Prerequisites

```bash
kubectl version --client   # >= 1.28
helm version               # >= 3.14
```

### Namespace Setup

```bash
kubectl create namespace pulsepay-infra
kubectl create namespace pulsepay-gateway
kubectl create namespace pulsepay-services
kubectl create namespace pulsepay-observability
```

### Secrets

Create Kubernetes secrets from your `.env` file:

```bash
kubectl create secret generic pulsepay-secrets \
  --namespace pulsepay-services \
  --from-literal=DB_PASSWORD=<value> \
  --from-literal=REDIS_PASSWORD=<value> \
  --from-literal=KAFKA_API_KEY=<value> \
  --from-literal=KAFKA_API_SECRET=<value> \
  --from-literal=JWT_SECRET=<value> \
  --from-literal=TWILIO_AUTH_TOKEN=<value>
```

### Example Service Deployment (user-service)

```yaml
# k8s/user-service-deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: user-service
  namespace: pulsepay-services
spec:
  replicas: 2
  selector:
    matchLabels:
      app: user-service
  template:
    metadata:
      labels:
        app: user-service
    spec:
      containers:
        - name: user-service
          image: pulsepay/user-service:1.0.0
          ports:
            - containerPort: 8088
          env:
            - name: SPRING_PROFILES_ACTIVE
              value: "prod"
            - name: DB_PASSWORD
              valueFrom:
                secretKeyRef:
                  name: pulsepay-secrets
                  key: DB_PASSWORD
          resources:
            requests:
              memory: "256Mi"
              cpu: "250m"
            limits:
              memory: "512Mi"
              cpu: "1000m"
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: 8088
            initialDelaySeconds: 90
            periodSeconds: 30
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8088
            initialDelaySeconds: 60
            periodSeconds: 15
---
apiVersion: v1
kind: Service
metadata:
  name: user-service
  namespace: pulsepay-services
spec:
  selector:
    app: user-service
  ports:
    - port: 8088
      targetPort: 8088
---
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: user-service-hpa
  namespace: pulsepay-services
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: user-service
  minReplicas: 2
  maxReplicas: 10
  metrics:
    - type: Resource
      resource:
        name: cpu
        target:
          type: Utilization
          averageUtilization: 70
```

```bash
kubectl apply -f k8s/user-service-deployment.yaml
kubectl rollout status deployment/user-service -n pulsepay-services
```

### Ingress (NGINX)

```yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: pulsepay-ingress
  namespace: pulsepay-gateway
  annotations:
    nginx.ingress.kubernetes.io/ssl-redirect: "true"
    nginx.ingress.kubernetes.io/proxy-read-timeout: "300"
spec:
  ingressClassName: nginx
  tls:
    - hosts:
        - api.pulsepay.com
      secretName: pulsepay-tls
  rules:
    - host: api.pulsepay.com
      http:
        paths:
          - path: /
            pathType: Prefix
            backend:
              service:
                name: api-gateway
                port:
                  number: 8080
```

---

## 9. CI/CD Guide

The pipeline follows a **build → test → scan → package → deploy** flow.

### Recommended GitHub Actions Workflow

```yaml
# .github/workflows/ci.yml
name: PulsePay CI/CD

on:
  push:
    branches: [ main, develop ]
  pull_request:
    branches: [ main ]

jobs:
  build-and-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - name: Set up Java 21
        uses: actions/setup-java@v4
        with:
          java-version: '21'
          distribution: 'temurin'
          cache: maven

      - name: Build & Test
        run: mvn clean verify --batch-mode
        env:
          DB_PASSWORD: ${{ secrets.DB_PASSWORD }}
          KAFKA_API_KEY: ${{ secrets.KAFKA_API_KEY }}
          KAFKA_API_SECRET: ${{ secrets.KAFKA_API_SECRET }}

      - name: Upload JaCoCo Coverage Report
        uses: codecov/codecov-action@v4
        with:
          files: '**/target/site/jacoco/jacoco.xml'

  security-scan:
    needs: build-and-test
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: OWASP Dependency Check
        uses: dependency-check/Dependency-Check_Action@main
        with:
          project: 'pulsepay'
          path: '.'
          format: 'HTML'

  build-images:
    needs: security-scan
    runs-on: ubuntu-latest
    if: github.ref == 'refs/heads/main'
    strategy:
      matrix:
        service:
          - pulsepay-user-service
          - pulsepay-account-service
          - pulsepay-transaction-service
          - pulsepay-kyc-service
          - pulsepay-fraud-service
          - pulsepay-audit-service
          - pulsepay-notification-service
          - pulsepay-analytics-service
          - pulsepay-api-gateway
          - pulsepay-service-discovery
    steps:
      - uses: actions/checkout@v4
      - name: Build Maven
        run: mvn clean package -DskipTests --batch-mode

      - name: Login to GHCR
        uses: docker/login-action@v3
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}

      - name: Build & Push Docker Image
        uses: docker/build-push-action@v5
        with:
          context: .
          push: true
          build-args: SERVICE_NAME=${{ matrix.service }}
          tags: ghcr.io/${{ github.repository }}/${{ matrix.service }}:${{ github.sha }}

  deploy-staging:
    needs: build-images
    runs-on: ubuntu-latest
    environment: staging
    steps:
      - name: Deploy to Staging
        run: |
          kubectl set image deployment/user-service \
            user-service=ghcr.io/${{ github.repository }}/pulsepay-user-service:${{ github.sha }} \
            -n pulsepay-services
```

### Coverage Gates

Maven enforces coverage at `mvn verify`:
- **Line coverage**: minimum 80%
- **Branch coverage**: minimum 75%
- Exclusions: DTOs, enums, mappers, `*Application.class`

---

## 10. Testing Guide

### Test Structure

```
src/test/java/com/pulsepay/<service>/
├── application/
│   ├── service/           # Unit tests for use-case services
│   └── saga/              # Saga orchestration tests
└── infrastructure/
    ├── adapter/in/rest/   # @WebMvcTest controller tests
    ├── adapter/out/persistence/  # @DataJpaTest repository tests
    ├── adapter/out/messaging/    # Kafka producer/consumer tests
    └── adapter/out/cache/        # Redis adapter tests
```

### Run Tests

```bash
# All unit tests
mvn test

# All tests including integration
mvn verify

# Single service
mvn test -pl pulsepay-user-service

# Single test class
mvn test -pl pulsepay-account-service \
  -Dtest=AccountApplicationServiceTest

# Generate coverage report
mvn verify
# Report: target/site/jacoco/index.html
```

### Test Technologies

| Tool | Purpose |
|---|---|
| JUnit 5 | Test framework |
| Mockito | Mocking |
| Spring Boot Test | Context loading + test slices |
| `@WebMvcTest` | Controller-layer isolation |
| `@DataJpaTest` | Repository-layer isolation |
| Testcontainers 2.0.5 | Real PostgreSQL + Redis in tests |
| Awaitility 4.2.2 | Async assertion (Kafka consumers) |
| JaCoCo 0.8.12 | Coverage measurement |

### Writing Integration Tests

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class AccountServiceIT {

    @Container
    static PostgreSQLContainer<?> postgres =
        new PostgreSQLContainer<>("postgres:15-alpine");

    @Container
    static GenericContainer<?> redis =
        new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }
    // ...
}
```

---

## 11. Security Guide

### Authentication Flow

```
Client → POST /api/v1/user/login
       ← { accessToken (15 min), refreshToken (7 days) }

Client → GET /api/v1/accounts  (Authorization: Bearer <accessToken>)
       ← 200 OK / 401 Unauthorized

Client → POST /api/v1/user/refresh-token  (when access token expires)
       ← { new accessToken }
```

### JWT Configuration

| Property | Value |
|---|---|
| Algorithm | HMAC-SHA256 (HS256) |
| Access token TTL | 15 minutes (900,000 ms) |
| Refresh token TTL | 7 days (604,800,000 ms) |
| Issuer claim | `pulsepay-user-service` |

### Role-Based Access Control (RBAC)

| Role | Capabilities |
|---|---|
| `CUSTOMER` | Own account / transaction read-write |
| `ADMIN` | Account status changes, fraud rules, KYC records |
| `KYC_OFFICER` | KYC manual review, KYC records |
| `FRAUD_ANALYST` | Fraud records read |

### Security Best Practices Implemented

- **Secrets never committed** — `.env` in `.gitignore`; all credentials via environment variables
- **Non-root Docker containers** — `pulsepay` user (UID 1001)
- **Input validation** — Bean Validation (`@Valid`) on all request bodies
- **Error response sanitization** — `server.error.include-message: never` in production
- **Redis idempotency keys** — prevent duplicate transactions
- **HTTPS required** — configure TLS termination at load balancer / Ingress
- **Kafka SASL/SSL** — `security.protocol: SASL_SSL`, `sasl.mechanism: PLAIN`
- **OTP rate limiting** — max 3 attempts per 60-second window, 5-minute TTL

### Secret Rotation

```bash
# Rotate JWT secret (requires all running instances to restart)
openssl rand -base64 64

# Update in .env / Kubernetes Secret
kubectl patch secret pulsepay-secrets -n pulsepay-services \
  --patch '{"stringData":{"JWT_SECRET":"<new-value>"}}'

# Rolling restart to pick up new secret
kubectl rollout restart deployment -n pulsepay-services
```

---

## 12. Monitoring Guide

### Metrics Stack

| Component | Purpose | Default Port |
|---|---|---|
| Micrometer | Instrumentation (JVM, HTTP, Kafka) | embedded |
| Prometheus | Metrics scraping + storage | 9090 |
| Grafana | Dashboards + alerting | 3001 |
| Zipkin | Distributed request tracing | 9411 |

### Starting the Observability Stack

```bash
# From the infrastructure directory (requires Docker)
docker compose -f infrastructure/docker-compose-observability.yml up -d
```

### Key Metrics to Monitor

| Metric | Alert Threshold |
|---|---|
| `http_server_requests_seconds_max` | > 2s |
| `jvm_memory_used_bytes` | > 80% of limit |
| `kafka_consumer_lag` | > 1000 messages |
| `spring_data_repository_invocations_seconds_max` | > 500ms |
| `resilience4j_circuitbreaker_state` | OPEN state |
| `jvm_gc_pause_seconds_max` | > 500ms |

### Prometheus Scrape Targets

All Spring Boot services expose `/actuator/prometheus`. Prometheus is pre-configured in `infrastructure/prometheus/prometheus.yml` to scrape all 10 services every 15 seconds.

```bash
# Check scrape targets
curl http://localhost:9090/targets
```

### Distributed Tracing with Zipkin

Configure trace sampling in `application.yml`:

```yaml
management:
  tracing:
    sampling:
      probability: 1.0   # 100% in dev; use 0.1 (10%) in prod
  zipkin:
    tracing:
      endpoint: http://localhost:9411/api/v2/spans
```

```bash
# View traces
open http://localhost:9411
```

### Actuator Endpoints

```bash
# Service health
curl http://localhost:8088/actuator/health

# Application info
curl http://localhost:8088/actuator/info

# JVM metrics
curl http://localhost:8088/actuator/metrics/jvm.memory.used
```

---

## 13. API Documentation

All endpoints route through the **API Gateway at port 8080**.

### Authentication

```bash
# Register
curl -X POST http://localhost:8080/api/v1/user/register \
  -H "Content-Type: application/json" \
  -d '{"email":"user@example.com","password":"Pass@123","firstName":"John","lastName":"Doe","phone":"+919876543210"}'

# Login → get token
curl -X POST http://localhost:8080/api/v1/user/login \
  -H "Content-Type: application/json" \
  -d '{"email":"user@example.com","password":"Pass@123"}'
# Response: { "accessToken": "eyJ...", "refreshToken": "..." }

export TOKEN="eyJ..."
```

### Endpoint Reference

| Method | Path | Auth | Description |
|---|---|---|---|
| **User Service** |
| POST | `/api/v1/user/register` | None | Register new user |
| POST | `/api/v1/user/send-otp` | None | Send OTP to phone |
| POST | `/api/v1/user/verify-otp` | None | Verify OTP |
| POST | `/api/v1/user/login` | None | Login → JWT |
| POST | `/api/v1/user/refresh-token` | None | Refresh access token |
| POST | `/api/v1/user/forgot-password` | None | Send reset email |
| POST | `/api/v1/user/reset-password` | None | Reset password |
| GET | `/api/v1/user/profile` | Bearer | Get own profile |
| PUT | `/api/v1/user/profile` | Bearer | Update profile |
| POST | `/api/v1/user/change-password` | Bearer | Change password |
| POST | `/api/v1/user/logout` | Bearer | Logout (revoke token) |
| POST | `/api/v1/user/logout-all` | Bearer | Logout all devices |
| **Account Service** |
| POST | `/api/v1/accounts` | Bearer | Open new account |
| GET | `/api/v1/accounts/{accountId}` | Bearer | Get account |
| GET | `/api/v1/accounts/customer/{customerId}` | Bearer | List accounts |
| GET | `/api/v1/accounts/{accountId}/balance` | Bearer | Get balance |
| PUT | `/api/v1/accounts/{accountId}/status` | ADMIN | Update status |
| **Transaction Service** |
| POST | `/api/v1/transactions` | Bearer | Initiate transfer |
| GET | `/api/v1/transactions/{id}` | Bearer | Get transaction |
| GET | `/api/v1/transactions/reference/{ref}` | Bearer | Get by reference |
| GET | `/api/v1/transactions/account/{accountId}` | Bearer | List transactions |
| POST | `/api/v1/transactions/{id}/reverse` | Bearer | Reverse transaction |
| POST | `/api/v1/transactions/bulk` | Bearer | Bulk transfer |
| GET | `/api/v1/transactions/{id}/receipt` | Bearer | Download PDF |
| GET | `/api/v1/transactions/{id}/receipt/inline` | Bearer | View PDF inline |
| GET | `/api/v1/transactions/{id}/receipt/preview` | Bearer | HTML preview |
| **KYC Service** |
| GET | `/api/v1/kyc/status/{accountId}` | Bearer | KYC status |
| POST | `/api/v1/kyc/{kycId}/documents` | Bearer | Upload documents |
| POST | `/api/v1/kyc/manual-review/{kycId}` | KYC_OFFICER | Manual review |
| GET | `/api/v1/kyc/records` | ADMIN | All KYC records |
| **Fraud Service** |
| GET | `/api/v1/fraud/assessment/{accountId}` | Bearer | Risk assessment |
| GET | `/api/v1/fraud/records` | FRAUD_ANALYST | All records |
| POST | `/api/v1/fraud/rules` | ADMIN | Create rule |
| **Audit Service** |
| GET | `/api/v1/audit/{aggregateId}` | Bearer | Audit trail |
| GET | `/api/v1/audit/range` | Bearer | Audit by date range |
| GET | `/api/v1/audit/verify/{auditId}` | Bearer | Verify integrity |
| GET | `/api/v1/audit/event/{auditId}` | Bearer | Get single event |
| **Notification Service** |
| GET | `/api/v1/notifications/{accountId}` | Bearer | Notification history |
| GET | `/api/v1/notifications/status/{notificationId}` | Bearer | Delivery status |
| POST | `/api/v1/notifications/retry/{notificationId}` | Bearer | Retry failed |
| **Analytics Service** |
| GET | `/api/v1/analytics/daily/{date}` | Bearer | Daily metrics |
| GET | `/api/v1/analytics/range` | Bearer | Date range metrics |
| GET | `/api/v1/analytics/dashboard` | Bearer | Dashboard summary |
| GET | `/api/v1/analytics/journey/{accountId}` | Bearer | Customer journey |

### Postman Collection

Import `postman/PulsePay_API_Gateway.postman_collection.json` for a ready-to-use collection with:
- Pre-request scripts that auto-save the JWT token after login
- Variables: `baseUrl`, `token`, `accountId`, `transactionId`, etc.
- All 55 requests organised in 9 folders

### Swagger UI

Each service exposes Swagger UI at `/swagger-ui.html` and OpenAPI spec at `/v3/api-docs`.

---

## 14. Troubleshooting

### Legacy Eureka Registration Troubleshooting

Eureka is temporarily disabled. This section applies only after restoring the
commented Eureka dependencies and configuration.

**Symptom:** Gateway returns `503` or `no instances available`.

```bash
# Check Eureka registry
curl http://eurekauser:eurekapass@localhost:8761/eureka/apps

# Ensure dev profile has Eureka config (not commented out)
grep -A5 "eureka" pulsepay-user-service/src/main/resources/application-dev.yml
```

**Fix:** Verify `eureka.client.service-url.defaultZone` includes credentials:
```yaml
eureka:
  client:
    service-url:
      defaultZone: http://eurekauser:eurekapass@localhost:8761/eureka/
```

---

### Kafka Consumer Slow to Start (Fraud / Notification / Analytics)

**Symptom:** These services take 3–5 minutes to fully start.

**Cause:** Confluent Cloud Kafka TLS handshake on first connection over Azure network.

**Action:** This is expected behaviour. Wait for `/actuator/health` to return `UP` before testing.

---

### Session Expired Banner on Every Page Load

**Symptom:** `Your session has expired` shown immediately after login.

**Cause:** Stale JWT in `localStorage` with no expiry check.

**Fix:** Already implemented in `frontend/src/store/authSlice.ts` — the `jwtExpiry()` function decodes the `exp` claim and clears expired tokens silently on app load.

---

### Maven Build Fails: "Unable to rename JAR"

**Symptom:** `mvn package` fails with file-lock error on Windows.

**Cause:** Services are still running and holding the JAR open.

**Fix:**
```powershell
.\stop-pulsepay.ps1
mvn clean package -DskipTests
```

---

### PowerShell Script: Services Don't Start

**Symptom:** `start-pulsepay.ps1` runs but no Java processes appear in Task Manager.

**Cause:** `$args` is a PowerShell reserved variable and cannot be used as a custom variable name.

**Fix:** Already resolved in `start-pulsepay.ps1` — variable renamed to `$pargs` throughout.

---

### Redis Connection Refused

```bash
# Check Redis is running
docker ps | grep redis

# Test connection with password
redis-cli -h localhost -p 6379 -a <REDIS_PASSWORD> ping
# Expected: PONG
```

---

### Circuit Breaker OPEN State

**Symptom:** Gateway returns fallback response for a downstream service.

```bash
# Check circuit breaker state via actuator
curl http://localhost:8080/actuator/metrics/resilience4j.circuitbreaker.state

# Force reset (requires actuator endpoint enabled)
curl -X POST http://localhost:8080/actuator/circuitbreakers/reset
```

---

### JaCoCo Coverage Check Fails

**Symptom:** `mvn verify` fails with `Coverage checks have not been met`.

```bash
# Run tests and check report
mvn verify
# Open: target/site/jacoco/index.html

# Skip coverage check (temporary)
mvn verify -Djacoco.skip=true
```

---

### Database Migration Failed (Flyway)

```bash
# Check migration status
curl http://localhost:8081/actuator/flyway

# Common fix: baseline if DB already has tables from manual setup
spring.flyway.baseline-on-migrate=true
```

---

*Built with Spring Boot 4.1.0 · Java 21 · Confluent Kafka · React 19*
