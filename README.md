# Ordexa — Intelligent Factory Operations, Inventory & Dispatch Platform

[![Spring Boot 3.4](https://img.shields.io/badge/Spring%20Boot-3.4.0-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Java 21 LTS](https://img.shields.io/badge/Java-21%20LTS-orange.svg)](https://www.oracle.com/java/)
[![Kotlin 2.2](https://img.shields.io/badge/Kotlin-2.2.10-purple.svg)](https://kotlinlang.org/)
[![Android API 37](https://img.shields.io/badge/Android%20SDK-API%2037-blue.svg)](https://developer.android.com)
[![PostgreSQL 16](https://img.shields.io/badge/Database-PostgreSQL%2016-blue.svg)](https://www.postgresql.org/)
[![Docker Compose](https://img.shields.io/badge/Deployment-Docker%20Compose-2496ED.svg)](https://www.docker.com/)

Ordexa is an enterprise-grade factory operations, multi-warehouse inventory, and dispatch management platform. Built as a high-performance modular monolith with a modern Android client (Jetpack Compose) and a robust Spring Boot 3 backend, Ordexa guarantees:

1. **Every order is traceable** — Ingestion, line-item tax calculations, duplicate PO prevention, and status progression.
2. **Every stock movement is accountable** — Double-entry style immutable ledger entries for GRN receipts, damage write-offs, and stock reservations.
3. **Every shipment is verifiable** — Physical vs. manifest verification, vehicle route mismatch exception review, and manager digital sign-off.

---

## 1. System Architecture

Ordexa follows Clean Architecture on the Android client and a Modular Monolith architecture on the Spring Boot backend, communicating over REST APIs with JSON payloads.

```mermaid
flowchart TD
    subgraph Client["Android Native Client (Kotlin + Jetpack Compose)"]
        UI["Compose Material 3 UI\n(Dashboard, Orders, Inventory, Dispatch)"]
        VM["Jetpack ViewModel & StateFlow"]
        Repo["Repository Layer\n(Offline Cache + Remote Sync)"]
        Net["Retrofit 2 + OkHttp 4\n(JWT Interceptor, Dynamic Base URL)"]
        Room["Local Room SQLite DB"]
        
        UI --> VM
        VM --> Repo
        Repo --> Room
        Repo --> Net
    end

    subgraph Backend["Ordexa Backend (Spring Boot 3.4 / Java 21)"]
        GW["REST API Gateway (/api/v1)\nCORS & Actuator Health Checks"]
        Sec["Security & JWT Auth Filter"]
        
        subgraph Modules["Domain Service Modules"]
            AuthMod["Auth & RBAC Module"]
            ProdMod["Product Management Module"]
            OrderMod["Order Management Module\n(PO Ingestion & Tax Calculation)"]
            InvMod["Inventory & Ledger Module\n(Pessimistic Locking & GRN)"]
            DispMod["Dispatch & Logistics Module\n(Route Rule Engine & Gate Pass)"]
            EodMod["End-of-Day Operations Summary"]
        end
        
        GW --> Sec
        Sec --> AuthMod
        Sec --> ProdMod
        Sec --> OrderMod
        Sec --> InvMod
        Sec --> DispMod
        Sec --> EodMod
    end

    subgraph Persistence["Database & Infrastructure"]
        Flyway["Flyway Migration Engine\n(V1 Schema, V2 Seed, V3 Test Entities)"]
        Postgres[("PostgreSQL 16 Database\n(ACID Isolation, Foreign Keys, Indexes)")]
        Adminer["Adminer Database Web GUI (Port 8081)"]
        
        Modules --> Flyway
        Flyway --> Postgres
        Adminer -.-> Postgres
    end

    Net -- "HTTPS / JSON REST" --> GW
```

---

## 2. Technology Stack & Key Decisions

| Layer | Technologies | Key Architectural Decisions |
| :--- | :--- | :--- |
| **Android Client** | Kotlin 2.2, Jetpack Compose, Material 3, Navigation Compose | Declarative UI, MVVM with Unidirectional Data Flow (UDF), Kotlin Coroutines & StateFlow |
| **Mobile Networking** | Retrofit 2.11, OkHttp 4.12, Gson, Logging Interceptor | Dynamic Base URL toggle (Local Emulator `10.0.2.2:8080` vs. Deployed Cloud URL), Bearer token injection |
| **Backend Runtime** | Java 21 LTS, Gradle 9.6 | Virtual Threads (Project Loom) readiness, high throughput |
| **Backend Framework** | Spring Boot 3.4.0, Spring Data JPA, Spring Security 6 | Modular monolith with strict module boundaries, declarative `@Transactional` management |
| **Database** | PostgreSQL 16 (Alpine), Flyway 10 | Immutable transaction ledger (`inventory_ledger`), pessimistic row locking (`SELECT FOR UPDATE`), UUID keys |
| **DevOps & Containers** | Docker, Docker Compose, Multi-stage JRE Alpine | Reproducible container orchestration, healthchecks, zero-dependency environment |

---

## 3. Recruiter Demonstration Credentials

The platform is pre-seeded with ground-truth production data for live demonstration:

| Role | Name | Email | Password | Assigned Factory |
| :--- | :--- | :--- | :--- | :--- |
| **Factory Manager** | Neha Sharma | `neha.sharma@ordexa.com` | `password123` | Factory A — Baddi Plant (`FACT-A`) |

### Key Pre-Configured Entities for Demo

- **Company ID:** `00000000-0000-0000-0000-000000000001` (Northstar Components Pvt Ltd)
- **Factory ID:** `00000000-0000-0000-0000-000000000010` (Factory A — Baddi Plant)
- **Warehouse ID:** `00000000-0000-0000-0000-000000000100` (Main Warehouse A1)
- **Customer ID:** `00000000-0000-0000-0000-000000000200` (Apex Automotive Ltd)
- **Product SKU:** `SKU-BRK-001` (Brembo Brake Rotor Disc 320mm, Unit Price: ₹4,200)
- **Logistics Truck:** `00000000-0000-0000-0000-000000000400` (`HR-55-AN-4821`, Route: Delhi NCR)
- **Demo Shipment:** `00000000-0000-0000-0000-000000000500` (`SHP-2026-001`, Dest: Delhi NCR)

---

## 4. Complete End-to-End Workflow Demonstration

The system enforces a complete, auditable operational pipeline:

```
[1. Ingest PO] ──> [2. Receive Stock (GRN)] ──> [3. Assign Fleet Truck] ──> [4. Approve & Dispatch]
     │                       │                             │                          │
(Tax & Line Items)   (Ledger Audit Entry)          (Route Verification)       (Gate Pass Created)
```

### Step 1: Ingest Purchase Order
**Endpoint:** `POST /api/v1/orders/ingest`
```bash
curl -X POST http://localhost:8080/api/v1/orders/ingest \
  -H "Content-Type: application/json" \
  -d '{
    "companyId": "00000000-0000-0000-0000-000000000001",
    "factoryId": "00000000-0000-0000-0000-000000000010",
    "customerId": "00000000-0000-0000-0000-000000000200",
    "externalPoNumber": "PO-DEMO-2026-901",
    "orderDate": "2026-11-30",
    "requestedDeliveryDate": "2026-12-05",
    "priority": "High",
    "supplierName": "Apex Automotive Ltd",
    "shipToAddress": "Plot 12, Sector 18, Gurugram, HR",
    "billToAddress": "Plot 12, Sector 18, Gurugram, HR",
    "deliveryInstructions": "Deliver before 17:00 IST via gate 3",
    "lineItems": [{
      "productId": "00000000-0000-0000-0000-000000000300",
      "sku": "SKU-BRK-001",
      "description": "Brembo Brake Rotor Disc 320mm",
      "uom": "PCS",
      "quantity": 50,
      "unitPrice": 4200.00
    }]
  }'
```
* **Result:** Order created with status `APPROVED`, Subtotal: ₹2,10,000, 18% GST: ₹37,800, Total: ₹2,47,800. Duplicate PO submissions with the same PO number are automatically rejected with 400 Bad Request.

### Step 2: Record Goods Receipt Note (GRN) Inbound Stock
**Endpoint:** `POST /api/v1/inventory/grn`
```bash
curl -X POST http://localhost:8080/api/v1/inventory/grn \
  -H "Content-Type: application/json" \
  -d '{
    "warehouseId": "00000000-0000-0000-0000-000000000100",
    "productId": "00000000-0000-0000-0000-000000000300",
    "sku": "SKU-BRK-001",
    "quantity": 200,
    "grnReference": "GRN-2026-1130",
    "performedBy": "00000000-0000-0000-0000-000000001000",
    "approvedBy": "00000000-0000-0000-0000-000000001000"
  }'
```
* **Result:** Physical stock incremented from 1500 to 1700 using database pessimistic row lock (`SELECT FOR UPDATE`). An immutable ledger record (`inventory_ledger`) is permanently written with balance after receipt.

### Step 3: Assign Truck to Shipment
**Endpoint:** `POST /api/v1/dispatch/assign-truck`
```bash
curl -X POST http://localhost:8080/api/v1/dispatch/assign-truck \
  -H "Content-Type: application/json" \
  -d '{
    "shipmentId": "00000000-0000-0000-0000-000000000500",
    "truckId": "00000000-0000-0000-0000-000000000400"
  }'
```
* **Result:** Truck `HR-55-AN-4821` (serving Delhi NCR) assigned to shipment `SHP-2026-001`. Status updated to `ASSIGNED`.

### Step 4: Dispatch Sign-Off & Approval
**Endpoint:** `POST /api/v1/dispatch/shipments/00000000-0000-0000-0000-000000000500/approve`
```bash
curl -X POST http://localhost:8080/api/v1/dispatch/shipments/00000000-0000-0000-0000-000000000500/approve \
  -H "Content-Type: application/json"
```
* **Result:** Manager sign-off recorded, status elevated to `DISPATCH_APPROVED`. Gate pass finalized.

---

## 5. Quickstart & Deployment Guide

### Option A: Complete Docker Compose Deployment (Recommended)

Starts PostgreSQL 16, Adminer Web GUI, and the Spring Boot Backend in unified containers:

```powershell
# 1. Build and launch all services in background
docker compose up -d --build

# 2. Verify all containers are healthy
docker ps

# 3. Test backend health endpoint
curl http://localhost:8080/api/v1/actuator/health
```

- **Spring Boot API:** `http://localhost:8080/api/v1`
- **Actuator Health:** `http://localhost:8080/api/v1/actuator/health`
- **Adminer DB GUI:** `http://localhost:8081` (System: `PostgreSQL`, Server: `postgres`, User: `ordexa_user`, DB: `ordexa_db`)

### Option B: Cloud Deployment (Render / Railway / Neon)

1. **Deploy Hosted PostgreSQL Database (Neon / Supabase / Aiven / Render):**
   - Create a free PostgreSQL 16 instance.
   - Obtain the connection URL: `jdbc:postgresql://<host>:5432/<database>?sslmode=require`.
2. **Deploy Spring Boot Backend (Render / Railway / Docker):**
   - Connect GitHub repository.
   - Set Environment Variables:
     - `PORT`: `8080`
     - `SPRING_DATASOURCE_URL`: `jdbc:postgresql://<host>:5432/<database>?sslmode=require`
     - `SPRING_DATASOURCE_USERNAME`: `<username>`
     - `SPRING_DATASOURCE_PASSWORD`: `<password>`
     - `CORS_ALLOWED_ORIGINS`: `*`
   - Flyway runs automatically on startup to apply migrations V1, V2, and V3.
3. **Connect Android Client:**
   - In `app/src/main/java/com/example/ordexa/data/remote/NetworkConfig.kt`:
     ```kotlin
     NetworkConfig.updateBaseUrl("https://<your-service>.onrender.com/api/v1/")
     ```

---

## 6. Recruiter Video Demonstration Script & Storyboard

A concise 2-to-3 minute presentation script for product demos and recruiter interviews:

```
[0:00 - 0:30] Introduction & Value Proposition
"Hello! This is Ordexa, an enterprise operations platform built to solve the most critical
pain point in factory supply chains: discrepancy between physical stock and digital records.
The platform operates on three non-negotiable rules: Every order is traceable, every stock
movement is accountable, and every shipment is verifiable."

[0:30 - 1:00] Architecture & Tech Stack Highlights
"On the backend, I built a high-throughput Spring Boot 3.4 modular monolith running on Java 21 LTS
with PostgreSQL 16. We use Flyway for version-controlled migrations, pessimistic locking on
inventory stock to eliminate race conditions under concurrent workloads, and an immutable
double-entry ledger. On Android, I engineered a native client using Jetpack Compose, Material 3,
Retrofit, and Coroutine StateFlow with seamless offline-first capability."

[1:00 - 2:00] Live End-to-End Workflow Demonstration
"Let me demonstrate the complete factory lifecycle:
1. First, Neha Sharma, our Factory Manager, logs in and ingests a high-priority purchase order from
   Apex Automotive for 50 brake rotors. The system validates uniqueness and auto-calculates GST.
2. Next, our warehouse receives an inbound GRN shipment of 200 units. Watch how the physical stock
   instantly updates to 1,700 and generates an immutable ledger audit trail.
3. Third, in logistics, we assign vehicle HR-55-AN-4821. Notice that if an operator attempts to assign
   a truck from the wrong route, Ordexa's route-validation rule engine halts the process and routes
   it to the Exception Review Hub.
4. Finally, the manager digitally signs off on the shipment, producing the verified dispatch pass."

[2:00 - 2:30] Production Readiness & Wrap-Up
"All services run in containerized Docker environments with container healthchecks, configurable
CORS, and global exception handling. Thank you for watching!"
```

---

## 7. License
Proprietary & Confidential — Developed for the Ordexa Supply Chain Operations Platform.
