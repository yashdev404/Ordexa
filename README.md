# Ordexa — Factory Operations, Inventory & Dispatch Platform

[![Spring Boot 3.4](https://img.shields.io/badge/Spring%20Boot-3.4.0-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Java 21 LTS](https://img.shields.io/badge/Java-21%20LTS-orange.svg)](https://www.oracle.com/java/)
[![Kotlin 2.2](https://img.shields.io/badge/Kotlin-2.2.10-purple.svg)](https://kotlinlang.org/)
[![Android SDK 37](https://img.shields.io/badge/Android%20SDK-API%2037-blue.svg)](https://developer.android.com)
[![PostgreSQL 16](https://img.shields.io/badge/Database-PostgreSQL%2016-blue.svg)](https://www.postgresql.org/)
[![Docker Compose](https://img.shields.io/badge/Deployment-Docker%20Compose-2496ED.svg)](https://www.docker.com/)

Ordexa is a multi-warehouse factory operations platform made up of two parts:
- **Frontend (`:app`)** — A native Android app built with Kotlin and Jetpack Compose for factory managers, warehouse staff, and dispatch teams.
- **Backend (`:backend`)** — A Spring Boot REST API and PostgreSQL database that handles business rules, stock locking, audit logs, and Gemini AI queries.

---

## 1. System Architecture

The Android frontend communicates with the Spring Boot backend over JSON REST APIs (`/api/v1`).

```mermaid
flowchart TD
    subgraph Frontend["Frontend: Android App (Kotlin + Jetpack Compose)"]
        UI["Material 3 Screens\n(Dashboard, Orders, Inventory, Dispatch, Approvals, AI, EOD)"]
        Scan["CameraX + ML Kit\nBarcode Scanner"]
        Repo["Repositories & Local Cache\n(StateFlow + Room Entities)"]
        Net["Retrofit 2 + OkHttp 4\n(Auth Header & Dynamic Base URL)"]

        UI --> Scan
        UI --> Repo
        Repo --> Net
    end

    subgraph Backend["Backend: Spring Boot 3.4 Modular Monolith (Java 21)"]
        GW["REST API (/api/v1)\nCORS, Validation & Actuator Health"]
        Sec["Spring Security & Auth"]

        subgraph Modules["Domain Modules"]
            AuthMod["Auth & Roles"]
            ProdMod["Product / SKU Catalog"]
            OrderMod["Order Management\n(PO Ingest & 18% GST)"]
            InvMod["Inventory & Ledger\n(GRN, Damage & Row Locks)"]
            DispMod["Dispatch & Exceptions\n(Trucks, Barcode Check & Sign-off)"]
            AiMod["AI Assistant\n(Gemini API + DB Grounding)"]
            EodMod["End-of-Day Summary"]
        end

        GW --> Sec
        Sec --> AuthMod
        Sec --> ProdMod
        Sec --> OrderMod
        Sec --> InvMod
        Sec --> DispMod
        Sec --> AiMod
        Sec --> EodMod
    end

    subgraph Persistence["Database & Tools"]
        Flyway["Flyway Migrations (V1–V3)"]
        Postgres[("PostgreSQL 16")]
        Adminer["Adminer DB UI (Port 8081)"]

        Modules --> Flyway
        Flyway --> Postgres
        Adminer -.-> Postgres
    end

    Net -- "JSON over HTTP/HTTPS" --> GW
    AiMod -. "Optional REST Call" .-> Gemini["Google Gemini API"]
```

---

## 2. Frontend (Android Application — `:app`)

The frontend is a native Android app written in **Kotlin** using **Jetpack Compose** and **Material 3**. It connects to the backend via **Retrofit 2 + OkHttp 4** and keeps an in-memory `StateFlow` / local cache so screens stay responsive even if the server is temporarily unreachable.

### What the Frontend Handles

- **Authentication (`AuthScreen.kt`):** Sign-in flow with factory role context (`Factory Manager`, `Warehouse Staff`).
- **Operations Dashboard (`DashboardScreen.kt`):** Live overview of orders, stock health, pending approvals, and quick navigation.
- **Purchase Order Management (`OrderListScreen.kt`, `OrderDetailScreen.kt`):**
  - Browse orders, filter by status, and view line-item breakdowns with automatic 18% GST totals.
  - Create orders manually or pick a PO text/PDF file (`OpenDocument` + `PdfParserUseCase.kt`) to auto-fill and ingest orders.
- **Inventory & SKU Catalog (`InventoryScreen.kt`):**
  - Check warehouse stock levels, record inbound Goods Receipt Notes (GRN), and log damaged stock.
  - Browse and create SKUs in the Product Catalog tab.
- **Dispatch & Barcode Verification (`DispatchScreen.kt`, `BarcodeScannerDialog.kt`):**
  - Assign trucks/drivers to shipments and view gate-pass approvals.
  - Open the device camera (`CameraX` + `ML Kit Barcode Scanning`) to scan product barcodes and verify them against the backend.
- **Discrepancy Approvals (`ApprovalHubScreen.kt`):** Review flagged route or SKU-mismatch exceptions and record manager sign-off.
- **AI Operations Chat (`AiAssistantScreen.kt`):** Ask plain-English questions about orders, stock levels, and shipments. Falls back to the offline local cache when disconnected from the backend.
- **End-of-Day Summary (`EodSummaryScreen.kt`):** Daily operational wrap-up for factory managers.

### Frontend Tech Stack

| Component | Tool Used | Why We Chose It |
| :--- | :--- | :--- |
| **UI Toolkit** | **Jetpack Compose + Material 3** | Declarative Kotlin UI with less boilerplate and predictable state updates compared to XML Views. |
| **State & Async** | **Kotlin Coroutines + StateFlow** | Clean background networking without blocking the UI thread. |
| **Networking** | **Retrofit 2 + OkHttp 4** | Type-safe REST endpoints with interceptors for auth headers, logging, and runtime URL switching (`NetworkConfig.kt`). |
| **Barcode Scanning** | **CameraX + ML Kit** | Official Jetpack camera lifecycle handling with fast on-device barcode recognition—no external scanner needed. |
| **Local Storage** | **Room + In-Memory StateFlow** | Keeps offline fallback data available when connectivity drops. |

---

## 3. Backend (Spring Boot API — `:backend`)

The backend is a **Java 21 + Spring Boot 3.4** application structured as a **modular monolith** backed by **PostgreSQL 16** and **Flyway**. All business modules live in one deployable service with clear package boundaries (`controller`, `service`, `repository`, `entity`, `dto`).

### Backend Modules & Responsibilities

- **Auth Module (`AuthController`, `AuthService`):** Validates credentials and issues user session details (`POST /api/v1/auth/login`).
- **Product / SKU Module (`ProductController`, `ProductService`):** Manages the master SKU catalog (`GET/POST /api/v1/products`).
- **Order Module (`OrderController`, `OrderService`):** Ingests purchase orders, blocks duplicate PO numbers, computes 18% GST and totals, and manages order statuses (`GET /api/v1/orders`, `POST /api/v1/orders/ingest`, `PUT /api/v1/orders/{id}/status`).
- **Inventory & Audit Ledger Module (`InventoryController`, `InventoryService`):**
  - Processes GRN receipts (`POST /api/v1/inventory/grn`) and damaged-stock write-offs (`POST /api/v1/inventory/damage`).
  - Uses PostgreSQL row-level locking (`SELECT FOR UPDATE`) inside `@Transactional` methods so concurrent updates never cause stock drift.
  - Writes an append-only audit entry to `inventory_ledger` for every stock change.
- **Dispatch & Exception Module (`DispatchController`, `DispatchService`):**
  - Lists shipments and fleet trucks, assigns trucks to shipments (`POST /api/v1/dispatch/assign-truck`), and records manager gate-pass approval (`POST /api/v1/dispatch/shipments/{id}/approve`).
  - Verifies scanned barcodes (`POST /api/v1/dispatch/verify-barcode`); if a SKU mismatches or is unknown, it logs a `WRONG_SKU` discrepancy and moves the shipment to `EXCEPTION_REVIEW` until resolved (`GET /api/v1/dispatch/discrepancies`, `POST /api/v1/dispatch/resolve-discrepancy/{id}`).
- **AI Assistant Module (`AiController`, `AiAssistantService`):** Builds a live snapshot from PostgreSQL (orders, low stock, shipments, open discrepancies) and calls the **Google Gemini API** (`POST /api/v1/ai/query`), with an automatic DB summary fallback if `GEMINI_API_KEY` is not set.
- **End-of-Day Module (`EodController`, `EodService`):** Aggregates daily operational metrics (`GET /api/v1/eod/summary`).

### Backend Tech Stack

| Component | Tool Used | Why We Chose It |
| :--- | :--- | :--- |
| **Language** | **Java 21 LTS** | Strong compile-time typing and virtual threads for clean concurrent I/O handling. |
| **Framework** | **Spring Boot 3.4** | Reliable `@Transactional` boundaries, Spring Data JPA, `@Valid` request validation, and Actuator health checks. |
| **Database** | **PostgreSQL 16** | Strict ACID transactions and pessimistic row locking (`SELECT FOR UPDATE`) to keep inventory counts accurate under concurrent requests. |
| **DB Migrations** | **Flyway** | Version-controlled SQL migrations (`V1__...`, `V2__...`, `V3__...`) ensure consistent schema and seed data across environments. |
| **Architecture** | **Modular Monolith** | Keeps Auth, Products, Orders, Inventory, Dispatch, and AI cleanly separated in code without microservice network or distributed-transaction overhead. |
| **AI Integration** | **Google Gemini API (Server Proxy)** | Keeping Gemini calls on the backend protects the API key and lets the server ground every answer in live PostgreSQL data. |

---

## 4. Project Structure

```text
Ordexa/
├── app/                                            # FRONTEND: Android Application (Kotlin + Compose)
│   ├── src/main/
│   │   ├── AndroidManifest.xml                     # INTERNET, ACCESS_NETWORK_STATE, CAMERA permissions
│   │   └── java/com/example/ordexa/
│   │       ├── data/
│   │       │   ├── local/entities/                 # Local Room entity definitions
│   │       │   ├── mock/MockData.kt                # Sample data fallback for offline/preview use
│   │       │   ├── remote/
│   │       │   │   ├── ApiClient.kt                # Retrofit & OkHttp setup
│   │       │   │   ├── NetworkConfig.kt            # Runtime base URL switching (local/cloud)
│   │       │   │   ├── OrdexaApiService.kt         # REST API endpoint definitions
│   │       │   │   └── dto/RemoteDtos.kt           # Request & response data classes
│   │       │   └── repository/
│   │       │       ├── OrderRepository.kt          # Purchase orders sync & ingestion
│   │       │       ├── InventoryRepository.kt      # Stock levels, GRN, damage & SKU catalog
│   │       │       ├── DispatchRepository.kt       # Shipments, trucks, barcode check & discrepancies
│   │       │       └── ApprovalRepository.kt       # Manager approvals & discrepancy resolution
│   │       ├── domain/
│   │       │   ├── model/                          # Core models (Order, Inventory, Dispatch, Eod, User)
│   │       │   └── usecase/PdfParserUseCase.kt     # Purchase order text/file parsing
│   │       ├── ui/
│   │       │   ├── components/
│   │       │   │   ├── BarcodeScannerDialog.kt     # Live CameraX + ML Kit barcode scanner dialog
│   │       │   │   └── OrdexaTopAppBar.kt          # Shared app bar and status UI components
│   │       │   ├── navigation/                     # Compose Navigation graph & routes
│   │       │   ├── screens/
│   │       │   │   ├── AuthScreen.kt               # Sign-in screen
│   │       │   │   ├── DashboardScreen.kt          # Factory KPIs & quick navigation
│   │       │   │   ├── OrderListScreen.kt          # PO list, manual ingest & document picker
│   │       │   │   ├── OrderDetailScreen.kt        # Order line items, GST & status updates
│   │       │   │   ├── InventoryScreen.kt          # Stock levels, GRN/damage forms & SKU catalog
│   │       │   │   ├── DispatchScreen.kt           # Shipments, truck assignment & barcode scan
│   │       │   │   ├── ApprovalHubScreen.kt        # Pending discrepancies & manager resolution
│   │       │   │   ├── AiAssistantScreen.kt        # Natural-language factory ops chat
│   │       │   │   └── EodSummaryScreen.kt         # End-of-Day operations summary
│   │       │   └── theme/                          # Material 3 colors, typography & shapes
│   │       └── MainActivity.kt
│   ├── src/test/java/com/example/ordexa/           # Android unit tests (Order, Inventory, Dispatch)
│   └── build.gradle.kts
│
├── backend/                                        # BACKEND: Spring Boot 3.4 API (Java 21)
│   ├── src/main/
│   │   ├── java/com/ordexa/backend/
│   │   │   ├── config/SecurityConfig.java          # Security rules, CORS & Actuator access
│   │   │   ├── controller/
│   │   │   │   ├── AuthController.java             # /api/v1/auth/login
│   │   │   │   ├── OrderController.java            # /api/v1/orders
│   │   │   │   ├── InventoryController.java        # /api/v1/inventory
│   │   │   │   ├── DispatchController.java         # /api/v1/dispatch
│   │   │   │   ├── ProductController.java          # /api/v1/products
│   │   │   │   ├── AiController.java               # /api/v1/ai/query
│   │   │   │   └── EodController.java              # /api/v1/eod/summary
│   │   │   ├── dto/                                # Request/response DTOs & ApiErrorResponse
│   │   │   ├── entity/                             # JPA entities (Orders, Stock, Ledger, Trucks, etc.)
│   │   │   ├── exception/GlobalExceptionHandler.java
│   │   │   ├── repository/                         # Spring Data JPA repositories
│   │   │   ├── service/                            # Business logic & @Transactional services
│   │   │   └── OrdexaApplication.java
│   │   └── resources/
│   │       ├── application.yml                     # Server, DB, Flyway, JWT & Gemini config
│   │       └── db/migration/
│   │           ├── V1__init_ordexa_schema.sql      # Core schema (11 tables)
│   │           ├── V2__seed_ordexa_data.sql        # Default manager account
│   │           └── V3__seed_operational_entities.sql # Sample factory, warehouse, SKUs & trucks
│   ├── src/test/java/com/ordexa/backend/service/   # Backend unit tests (AiAssistant, Dispatch)
│   ├── Dockerfile                                  # Multi-stage Java 21 Alpine image
│   ├── test_workflow.ps1                           # End-to-end API workflow test script
│   └── build.gradle.kts
│
├── docker-compose.yml                              # PostgreSQL 16, Backend API & Adminer
└── README.md
```

---

## 5. How Frontend & Backend Work Together (Example Flow)

Here is what happens end-to-end when a warehouse operator records an inbound stock receipt (GRN):

```mermaid
sequenceDiagram
    autonumber
    actor User as Warehouse Operator
    participant UI as Frontend: InventoryScreen
    participant Repo as Frontend: InventoryRepository
    participant API as HTTP: Retrofit / OkHttp
    participant Ctrl as Backend: InventoryController
    participant Svc as Backend: InventoryService
    participant DB as Database: PostgreSQL 16

    User->>UI: Tap "Record GRN" (SKU-BRK-001, +200)
    UI->>Repo: recordGrn(...)
    Repo->>API: POST /api/v1/inventory/grn
    API->>Ctrl: JSON payload + Auth header
    Ctrl->>Svc: recordGrnReceipt(request)
    Note over Svc,DB: Transaction starts
    Svc->>DB: SELECT ... FROM inventory_stock FOR UPDATE
    DB-->>Svc: Locked row (current qty: 1,500)
    Svc->>DB: UPDATE inventory_stock (new qty: 1,700)
    Svc->>DB: INSERT INTO inventory_ledger (GRN_RECEIPT)
    Note over Svc,DB: Transaction commits
    Svc-->>Ctrl: Updated stock record
    Ctrl-->>API: 200 OK (JSON)
    API-->>Repo: Parsed response
    Repo-->>UI: Update StateFlow -> screen refreshes to 1,700 PCS
```

---

## 6. Pre-Configured Demo Account & Sample Data

Flyway automatically seeds a ready-to-use environment on first startup:

| Role | Name | Email | Password | Assigned Factory |
| :--- | :--- | :--- | :--- | :--- |
| **Factory Manager** | Neha Sharma | `neha.sharma@ordexa.com` | `password123` | Factory A — Baddi Plant (`FACT-A`) |

### Seeded IDs for API Testing

- **Company ID:** `00000000-0000-0000-0000-000000000001` (Northstar Components Pvt Ltd)
- **Factory ID:** `00000000-0000-0000-0000-000000000010` (Factory A — Baddi Plant)
- **Warehouse ID:** `00000000-0000-0000-0000-000000000100` (Main Warehouse A1)
- **Customer ID:** `00000000-0000-0000-0000-000000000200` (Apex Automotive Ltd)
- **Product ID / SKU:** `00000000-0000-0000-0000-000000000300` / `SKU-BRK-001` (Brembo Brake Rotor Disc 320mm, ₹4,200)
- **Truck ID:** `00000000-0000-0000-0000-000000000400` (`HR-55-AN-4821`, Route: Delhi NCR)
- **Shipment ID:** `00000000-0000-0000-0000-000000000500` (`SHP-2026-001`, Dest: Delhi NCR)

---

## 7. Core API Walkthrough

```text
[1. Ingest PO] ──> [2. Record GRN] ──> [3. Assign Truck & Scan SKU] ──> [4. Approve Dispatch]
```

### 1. Ingest a Purchase Order
`POST /api/v1/orders/ingest`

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
*Creates the order with status `APPROVED` and calculates subtotal (₹2,10,000), 18% GST (₹37,800), and grand total (₹2,47,800). Duplicate PO numbers return `400 Bad Request`.*

### 2. Record Goods Receipt (GRN)
`POST /api/v1/inventory/grn`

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
*Safely increments stock using row locking and logs a `GRN_RECEIPT` entry in `inventory_ledger`.*

### 3. Assign Truck & Verify SKU Barcode
`POST /api/v1/dispatch/assign-truck` & `POST /api/v1/dispatch/verify-barcode`

```bash
curl -X POST http://localhost:8080/api/v1/dispatch/assign-truck \
  -H "Content-Type: application/json" \
  -d '{
    "shipmentId": "00000000-0000-0000-0000-000000000500",
    "truckId": "00000000-0000-0000-0000-000000000400"
  }'

curl -X POST http://localhost:8080/api/v1/dispatch/verify-barcode \
  -H "Content-Type: application/json" \
  -d '{
    "shipmentId": "00000000-0000-0000-0000-000000000500",
    "scannedSku": "SKU-BRK-001"
  }'
```
*If the scanned SKU is not in the catalog or mismatches, the backend logs a `WRONG_SKU` discrepancy and moves the shipment to `EXCEPTION_REVIEW` for manager resolution (`/api/v1/dispatch/resolve-discrepancy/{id}`).*

### 4. Approve Dispatch
`POST /api/v1/dispatch/shipments/{id}/approve`

```bash
curl -X POST http://localhost:8080/api/v1/dispatch/shipments/00000000-0000-0000-0000-000000000500/approve \
  -H "Content-Type: application/json"
```
*Records manager sign-off and marks the shipment `DISPATCH_APPROVED`.*

### 5. Ask the Operations AI Assistant
`POST /api/v1/ai/query`

```bash
curl -X POST http://localhost:8080/api/v1/ai/query \
  -H "Content-Type: application/json" \
  -d '{
    "query": "Which SKUs are low on stock and what shipments need attention?",
    "factoryId": "00000000-0000-0000-0000-000000000010",
    "warehouseId": "00000000-0000-0000-0000-000000000100"
  }'
```

---

## 8. Setup & Running Locally

### Option A: Start the Backend with Docker Compose (Recommended)

Runs PostgreSQL 16, the Spring Boot API, and Adminer together:

1. *(Optional)* Create a `.env` file in the project root to enable live Gemini AI responses (without it, the AI assistant falls back to a live database summary):
   ```env
   GEMINI_API_KEY=your_gemini_api_key_here
   GEMINI_MODEL=gemini-2.5-flash
   ```
2. Start the backend services:
   ```powershell
   docker compose up -d --build
   ```
3. Verify the API is running:
   ```powershell
   curl http://localhost:8080/api/v1/actuator/health
   ```
4. **Useful Local URLs:**
   - **Backend API:** `http://localhost:8080/api/v1`
   - **Health Check:** `http://localhost:8080/api/v1/actuator/health`
   - **Adminer DB UI:** `http://localhost:8081` (System: `PostgreSQL`, Server: `postgres`, User: `ordexa_user`, Password: `ordexa_password`, Database: `ordexa_db`)

### Option B: Run the Android Frontend

1. Open the project in **Android Studio** and run the `:app` configuration on an emulator or physical device.
   - By default, `NetworkConfig.kt` points the Android emulator to `http://10.0.2.2:8080/api/v1/`.
   - If testing on a physical device over USB, forward the local backend port using:
     ```powershell
     adb reverse tcp:8080 tcp:8080
     ```
     and set the URL in `NetworkConfig.kt` to `http://localhost:8080/api/v1/` (or your hosted backend URL).

### Option C: Running Tests

```powershell
# Backend unit tests
./gradlew :backend:test

# Android unit tests
./gradlew :app:testDebugUnitTest
```

### Option D: Cloud Hosting

For cloud hosting (Render / Railway / Neon), configure these environment variables on your backend host:
- `PORT=8080`
- `SPRING_DATASOURCE_URL=jdbc:postgresql://<host>:5432/<database>?sslmode=require`
- `SPRING_DATASOURCE_USERNAME=<username>`
- `SPRING_DATASOURCE_PASSWORD=<password>`
- `CORS_ALLOWED_ORIGINS=*`
- `GEMINI_API_KEY=<optional_key>`

Then update `app/src/main/java/com/example/ordexa/data/remote/NetworkConfig.kt` to point the Android frontend to your deployed backend:
```kotlin
NetworkConfig.updateBaseUrl("https://<your-service>.onrender.com/api/v1/")
```

---

## 9. License

Proprietary & Confidential — Ordexa Factory Operations Platform.
