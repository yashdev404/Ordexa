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

## 2. Technology Selection & Architectural Trade-offs

Every technology choice was selected based on enterprise supply chain requirements: deterministic concurrency, zero inventory drift, and high offline-resilient responsiveness.

| Component | Selected Technology | Alternative Evaluated | Why Selected Over Alternative (Advantages & Trade-Offs) |
| :--- | :--- | :--- | :--- |
| **Backend Runtime** | **Java 21 LTS** | Node.js / Python | **Virtual Threads (Project Loom)** provide lightweight concurrency capable of handling 10,000+ concurrent blocking I/O calls without complex reactive syntax. Strong compile-time typing prevents subtle runtime domain failures. Python's GIL and Node's single-threaded event loop struggle under compute-heavy batch tax allocations. |
| **Backend Framework** | **Spring Boot 3.4** | Go (Gin/Fiber) / FastAPI | Spring Boot offers the industry's most mature declarative transaction boundary (`@Transactional`), battle-tested JPA/Hibernate ORM, and integrated connection management (HikariCP). Go offers faster cold starts but lacks built-in enterprise ecosystem features (auditing, validation, security filters). |
| **Database Engine** | **PostgreSQL 16** | MongoDB / MySQL | Manufacturing inventory requires strict **ACID transactional consistency** and row-level pessimistic locking (`SELECT FOR UPDATE`) to prevent race conditions during concurrent stock reservations. MongoDB's document model invites data redundancy and eventual consistency risks. PostgreSQL also outperforms MySQL in advanced concurrent indexing (B-Tree, GIN, BRIN) and JSONB handling. |
| **Database Migrations** | **Flyway 10** | Hibernate auto-ddl / Liquibase | Flyway uses plain, immutable version-controlled SQL (`V1__...`, `V2__...`), allowing DBAs to inspect raw execution plans. Hibernate `hbm2ddl.auto` causes catastrophic non-deterministic schema mutations in production. Liquibase XML/YAML adds unnecessary abstraction over SQL. |
| **Architecture Pattern** | **Modular Monolith** | Microservices | Eliminates distributed systems overhead (network latency, distributed 2PC transactions, network partitions, Kafka choreographies). Provides clean modular domain boundaries in code that can easily be extracted into independent microservices if organizational scale demands it. |
| **Mobile UI Toolkit** | **Jetpack Compose + Material 3** | XML Views / Flutter / React Native | Compose provides declarative, reactive UI with fine-grained recomposition and zero XML inflation overhead. Native Android eliminates cross-platform bridge bottlenecks, ensuring instant response times on rugged warehouse scanner devices (Zebra/Honeywell). |
| **Mobile Networking** | **Retrofit 2 + OkHttp 4** | Ktor Client / Volley | Retrofit provides compile-safe declarative HTTP interfaces. OkHttp handles connection pooling, transparent Gzip, and powerful interceptors for dynamic base URL switching, Bearer token injection, and structured network logging. |
| **State Management** | **Kotlin Coroutine StateFlow** | LiveData / RxJava | StateFlow is Kotlin Multiplatform compatible, lifecycle-aware, and avoids the heavy boilerplate and steep learning curve of RxJava, while improving on LiveData's main-thread dispatching limitations. |

---

## 3. Project Directory & File Structure

The project is structured as a multi-module Gradle project separating the mobile client and containerized backend:

```
Ordexa/
├── app/                                            # Android Native Client (Jetpack Compose)
│   ├── src/main/
│   │   ├── AndroidManifest.xml                     # Permissions (INTERNET, ACCESS_NETWORK_STATE)
│   │   └── java/com/example/ordexa/
│   │       ├── data/
│   │       │   ├── local/entities/                 # Room SQLite Database Entities
│   │       │   ├── mock/                           # MockData fallback for preview & offline cache
│   │       │   ├── remote/                         # Networking Layer
│   │       │   │   ├── ApiClient.kt                # Retrofit & OkHttp client configuration
│   │       │   │   ├── NetworkConfig.kt            # Dynamic Base URL management (Local/Cloud)
│   │       │   │   ├── OrdexaApiService.kt         # Declarative Retrofit endpoint definitions
│   │       │   │   └── dto/RemoteDtos.kt           # JSON Data Transfer Objects
│   │       │   └── repository/                     # Offline-First Repositories
│   │       │       ├── OrderRepository.kt          # PO sync, tax caching & state stream
│   │       │       ├── InventoryRepository.kt      # GRN sync, stock levels & ledger stream
│   │       │       ├── DispatchRepository.kt       # Shipment & truck assignment stream
│   │       │       └── ApprovalRepository.kt       # Discrepancy & manager sign-off
│   │       ├── domain/
│   │       │   ├── model/                          # Clean Domain Models (Order, Stock, Truck, User)
│   │       │   └── usecase/                        # Business Use Cases (PDF Parsing, GST calculation)
│   │       ├── ui/
│   │       │   ├── components/                     # OrdexaTopAppBar, StatusBadges, MetricCards
│   │       │   ├── navigation/                     # Screen routes & OrdexaNavGraph
│   │       │   ├── screens/                        # Feature Screens
│   │       │   │   ├── AuthScreen.kt               # Factory Manager authentication
│   │       │   │   ├── DashboardScreen.kt          # Real-time KPIs & quick actions
│   │       │   │   ├── OrderListScreen.kt          # Purchase orders with status badges
│   │       │   │   ├── OrderDetailScreen.kt        # Line-item taxes and supplier info
│   │       │   │   ├── InventoryScreen.kt          # Stock levels, GRN modal & ledger audit
│   │       │   │   ├── DispatchScreen.kt           # Shipments, vehicle selector & gate pass
│   │       │   │   ├── ApprovalHubScreen.kt        # Discrepancy approval management
│   │       │   │   ├── AiAssistantScreen.kt        # Industrial operations chat copilot
│   │       │   │   └── EodSummaryScreen.kt         # End-of-Day manager sign-off
│   │       │   └── theme/                          # Material 3 Color palette, Typography, Shapes
│   │       └── MainActivity.kt                     # Single Activity entry point
│   └── build.gradle.kts                            # Android build configuration & dependencies
│
├── backend/                                        # Spring Boot 3.4 Modular Monolith (Java 21)
│   ├── src/main/
│   │   ├── java/com/ordexa/backend/
│   │   │   ├── config/
│   │   │   │   └── SecurityConfig.java             # Spring Security, CORS & Actuator policies
│   │   │   ├── controller/                         # REST Controllers
│   │   │   │   ├── AuthController.java             # /api/v1/auth/login
│   │   │   │   ├── OrderController.java            # /api/v1/orders (ingest, list, status)
│   │   │   │   ├── InventoryController.java        # /api/v1/inventory (grn, stock)
│   │   │   │   ├── DispatchController.java         # /api/v1/dispatch (trucks, assign, approve)
│   │   │   │   ├── ProductController.java          # /api/v1/products (SKU catalog)
│   │   │   │   └── EodController.java              # /api/v1/eod (summary & report)
│   │   │   ├── dto/                                # API Data Transfer Objects
│   │   │   │   ├── AuthDto.java                    # LoginRequest, LoginResponse
│   │   │   │   ├── OrderDto.java                   # OrderIngestRequest, OrderResponse
│   │   │   │   ├── InventoryDto.java               # GrnReceiptRequest, StockResponse
│   │   │   │   ├── DispatchDto.java                # TruckAssignRequest, DispatchResponse
│   │   │   │   ├── ProductDto.java                 # ProductCreateRequest, ProductResponse
│   │   │   │   └── ApiErrorResponse.java           # Standardized error payload (400, 401, 500)
│   │   │   ├── entity/                             # JPA / Hibernate Database Entities
│   │   │   │   ├── CompanyEntity.java              # Multi-tenant corporate structure
│   │   │   │   ├── FactoryEntity.java              # Physical factory facilities
│   │   │   │   ├── WarehouseEntity.java            # Warehouse storage units
│   │   │   │   ├── UserEntity.java                 # Role-based system users
│   │   │   │   ├── ProductEntity.java              # Catalog SKUs & standard costs
│   │   │   │   ├── OrderEntity.java                # Header order record with 18% GST
│   │   │   │   ├── OrderItemEntity.java            # Line-item items with @JsonIgnore backlink
│   │   │   │   ├── InventoryStockEntity.java       # Physical & reserved quantities with @Version
│   │   │   │   ├── InventoryLedgerEntity.java      # Immutable double-entry transaction record
│   │   │   │   ├── TruckEntity.java                # Logistics fleet vehicles & routes
│   │   │   │   ├── ShipmentEntity.java             # Dispatch container & approval status
│   │   │   │   └── DiscrepancyEntity.java          # Route & count mismatch exceptions
│   │   │   ├── exception/
│   │   │   │   └── GlobalExceptionHandler.java     # Centralized @ControllerAdvice
│   │   │   ├── repository/                         # Spring Data JPA Repositories
│   │   │   │   ├── UserRepository.java
│   │   │   │   ├── OrderRepository.java
│   │   │   │   ├── InventoryStockRepository.java   # Pessimistic locking queries (SELECT FOR UPDATE)
│   │   │   │   ├── InventoryLedgerRepository.java
│   │   │   │   ├── TruckRepository.java
│   │   │   │   ├── ShipmentRepository.java
│   │   │   │   └── ProductRepository.java
│   │   │   ├── service/                            # Transactional Domain Services
│   │   │   │   ├── AuthService.java                # Auth verification & demo fallback
│   │   │   │   ├── OrderService.java               # PO ingestion, duplicate check & GST computation
│   │   │   │   ├── InventoryService.java           # Atomic GRN receipt & ledger creation
│   │   │   │   ├── DispatchService.java            # Route matching & shipment sign-off
│   │   │   │   ├── ProductService.java             # SKU catalog queries
│   │   │   │   └── EodService.java                 # Daily operational reconciliations
│   │   │   └── OrdexaApplication.java              # Spring Boot Application Main
│   │   └── resources/
│   │       ├── application.yml                     # Environment variable binding & HikariCP
│   │       └── db/migration/
│   │           ├── V1__init_ordexa_schema.sql      # 11 normalized relational tables
│   │           ├── V2__seed_ordexa_data.sql        # Plant Manager user account
│   │           └── V3__seed_operational_entities.sql # Factories, warehouses, SKUs, trucks, stock
│   ├── Dockerfile                                  # Multi-stage Alpine JRE 21 production image
│   ├── test_workflow.ps1                           # Automated end-to-end integration test
│   └── build.gradle.kts                            # Spring Boot dependencies & Actuator
│
├── docker-compose.yml                              # PostgreSQL 16, Adminer & Backend stack
└── README.md                                       # Comprehensive project manual
```

---

## 4. End-to-End API Call Flow & Execution Trace

Every client-initiated action traverses a rigorous, layered pipeline ensuring data integrity, security, and offline resilience. The following sequence traces the execution of an **Inbound Goods Receipt Note (GRN)**:

```mermaid
sequenceDiagram
    autonumber
    actor User as Warehouse Operator
    participant UI as Compose UI (InventoryScreen)
    participant VM as ViewModel (InventoryViewModel)
    participant Repo as InventoryRepository
    participant Net as Retrofit (OrdexaApiService)
    participant OkHttp as OkHttp Client (JWT Interceptor)
    participant Ctrl as Spring RestController (InventoryController)
    participant Svc as Domain Service (InventoryService)
    participant JPA as Spring Data JPA (StockRepository)
    participant DB as PostgreSQL 16 (Pessimistic Lock)

    User->>UI: Tap "Record GRN" (SKU-BRK-001, 200 Units)
    UI->>VM: recordGrn(productId, warehouseId, 200)
    VM->>Repo: recordGrn(...)
    Repo->>Net: postGrn(GrnRequestDto)
    Net->>OkHttp: Serialize JSON payload
    OkHttp->>Ctrl: POST /api/v1/inventory/grn (Bearer Token)
    Ctrl->>Svc: recordGrnReceipt(dto)
    Note over Svc,DB: @Transactional Boundary Starts
    Svc->>JPA: findByWarehouseIdAndProductIdWithLock(...)
    JPA->>DB: SELECT * FROM inventory_stock WHERE ... FOR UPDATE
    DB-->>JPA: Locked InventoryStockEntity (Balance: 1,500)
    Svc->>Svc: Calculate New Balance (1,500 + 200 = 1,700)
    Svc->>JPA: save(InventoryStockEntity)
    Svc->>JPA: save(InventoryLedgerEntity) [Double-Entry Audit Record]
    JPA->>DB: UPDATE inventory_stock & INSERT INTO inventory_ledger
    Note over Svc,DB: @Transactional Boundary Commits
    Svc-->>Ctrl: Updated Stock Record
    Ctrl-->>OkHttp: 200 OK (StockResponse JSON)
    OkHttp-->>Net: Deserialized StockResponse
    Net-->>Repo: GrnResponseDto
    Repo->>Repo: Update Local StateFlow Cache
    Repo-->>VM: Emit Updated Stock Flow
    VM-->>UI: Update StateFlow<InventoryUiState>
    UI-->>User: Instant UI Recomposition (Stock Level: 1,700 PCS)
```

### Technical Step-by-Step Breakdown

1. **User Action (Compose UI):** The user triggers the action via `InventoryScreen.kt`. Compose evaluates the input state and invokes the ViewModel method asynchronously using Kotlin Coroutines (`viewModelScope.launch`).
2. **Repository Layer:** `InventoryRepository.kt` handles data coordination. It executes the network request while maintaining an in-memory `StateFlow<List<InventoryStock>>` so that local UI components remain reactive even in degraded network conditions.
3. **HTTP Transport & Security:** `ApiClient.kt` delegates the call to `OrdexaApiService.kt`. OkHttp applies an `Interceptor` that injects the active JWT Bearer token into the `Authorization` header and routes the request through the dynamic host configured in `NetworkConfig.kt`.
4. **API Gateway & Routing:** Spring Boot receives the request on `/api/v1/inventory/grn`. `SecurityConfig.java` validates CORS permissions and checks the authentication context.
5. **Controller Layer:** `InventoryController.java` validates request constraints using `@Valid` annotations and passes the typed `InventoryDto.GrnReceiptRequest` to `InventoryService.java`.
6. **Transaction & Pessimistic Concurrency:** `InventoryService.java` executes within a declarative `@Transactional` boundary. It executes a database pessimistic row lock (`SELECT FOR UPDATE`) via `InventoryStockRepository.java` to guarantee that concurrent workers processing simultaneous shipments cannot cause race conditions.
7. **Immutable Audit Ledger:** Alongside incrementing `physical_qty`, the service writes an immutable entry to `inventory_ledger` capturing the transaction type (`GRN_RECEIPT`), reference number, operator ID, and balance after receipt.
8. **Response Deserialization & Recomposition:** Upon commit, the updated entity is serialized to JSON. OkHttp and Retrofit deliver the response back to `InventoryRepository.kt`, which updates its `StateFlow`. Jetpack Compose observes the state emission and surgically recomposes only the impacted inventory metric cards.

---

## 5. Pre-Configured Test & Staging Accounts

The platform is pre-seeded with baseline operational master data for testing and evaluation:

| Role | Name | Email | Password | Assigned Factory |
| :--- | :--- | :--- | :--- | :--- |
| **Factory Manager** | Neha Sharma | `neha.sharma@ordexa.com` | `password123` | Factory A — Baddi Plant (`FACT-A`) |

### Reference Operational Entities

- **Company ID:** `00000000-0000-0000-0000-000000000001` (Northstar Components Pvt Ltd)
- **Factory ID:** `00000000-0000-0000-0000-000000000010` (Factory A — Baddi Plant)
- **Warehouse ID:** `00000000-0000-0000-0000-000000000100` (Main Warehouse A1)
- **Customer ID:** `00000000-0000-0000-0000-000000000200` (Apex Automotive Ltd)
- **Product SKU:** `SKU-BRK-001` (Brembo Brake Rotor Disc 320mm, Unit Price: ₹4,200)
- **Logistics Truck:** `00000000-0000-0000-0000-000000000400` (`HR-55-AN-4821`, Route: Delhi NCR)
- **Reference Shipment:** `00000000-0000-0000-0000-000000000500` (`SHP-2026-001`, Dest: Delhi NCR)

---

## 6. Operational Workflow & API Walkthrough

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
    "externalPoNumber": "PO-2026-901",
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
* **Result:** Physical stock incremented using database pessimistic row lock (`SELECT FOR UPDATE`). An immutable ledger record (`inventory_ledger`) is permanently written with balance after receipt.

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

## 7. Quickstart & Deployment Guide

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

## 8. License
Proprietary & Confidential — Developed for the Ordexa Supply Chain Operations Platform.
