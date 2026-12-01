# Ordexa — Factory Operations, Inventory & Dispatch Platform

[![Spring Boot 3.4](https://img.shields.io/badge/Spring%20Boot-3.4.0-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Java 21 LTS](https://img.shields.io/badge/Java-21%20LTS-orange.svg)](https://www.oracle.com/java/)
[![Kotlin 2.2](https://img.shields.io/badge/Kotlin-2.2.10-purple.svg)](https://kotlinlang.org/)
[![Android SDK 37](https://img.shields.io/badge/Android%20SDK-API%2037-blue.svg)](https://developer.android.com)
[![PostgreSQL 16](https://img.shields.io/badge/Database-PostgreSQL%2016-blue.svg)](https://www.postgresql.org/)
[![Docker Compose](https://img.shields.io/badge/Deployment-Docker%20Compose-2496ED.svg)](https://www.docker.com/)

Ordexa is a multi-warehouse factory operations platform built with a native **Android app (Jetpack Compose)** and a **Spring Boot backend** backed by **PostgreSQL**. It brings order tracking, warehouse stock control, shipment verification, and operations reporting together in one place.

### Key Problems Solved

1. **Order Tracking:** Imports purchase orders (including text/PDF upload on Android), prevents duplicate PO numbers, and calculates line-item totals with 18% GST.
2. **Inventory Accuracy:** Records Goods Receipt Notes (GRN), damaged-stock write-offs, and SKU catalog updates while keeping an append-only audit ledger (`inventory_ledger`) for every stock movement.
3. **Dispatch Verification:** Assigns trucks and drivers to shipments, verifies loaded SKUs using live camera barcode scanning (CameraX + ML Kit), flags mismatches for manager review, and records digital sign-offs.
4. **Operations Assistant:** Answers plain-English questions about orders, low stock, and shipments through a Gemini-powered backend endpoint grounded on live database records.

---

## 1. System Architecture

Ordexa uses a clean repository pattern on Android and a **modular monolith** on the Spring Boot backend, communicating over JSON REST APIs.

```mermaid
flowchart TD
    subgraph Client["Android App (Kotlin + Jetpack Compose)"]
        UI["Material 3 Screens\n(Dashboard, Orders, Inventory, Dispatch, Approvals, AI, EOD)"]
        Scan["CameraX + ML Kit\nBarcode Scanner"]
        Repo["Repositories & Local Cache"]
        Net["Retrofit 2 + OkHttp 4\n(JWT Header & Dynamic Base URL)"]

        UI --> Scan
        UI --> Repo
        Repo --> Net
    end

    subgraph Backend["Ordexa Backend (Spring Boot 3.4 / Java 21)"]
        GW["REST API (/api/v1)\nCORS, Validation & Actuator Health"]
        Sec["Spring Security & Auth"]

        subgraph Modules["Backend Modules"]
            AuthMod["Auth & Roles"]
            ProdMod["Product / SKU Catalog"]
            OrderMod["Order Management\n(PO Ingest & GST)"]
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

## 2. Tech Stack & Why Each Tool Was Chosen

| Area | Chosen Tool | Other Option Considered | Why We Chose It |
| :--- | :--- | :--- | :--- |
| **Backend Language** | **Java 21 LTS** | Node.js / Python | Strong typing catches business-logic bugs at compile time, and Java 21 virtual threads handle high concurrent I/O cleanly without complex async callbacks. |
| **Backend Framework** | **Spring Boot 3.4** | FastAPI / Express | Provides reliable `@Transactional` database boundaries, Spring Data JPA, request validation, and health monitoring out of the box. |
| **Database** | **PostgreSQL 16** | MongoDB / MySQL | Factory stock requires strict ACID transactions and row-level locking (`SELECT FOR UPDATE`) so two workers updating the same SKU at once never overwrite each other's counts. |
| **DB Migrations** | **Flyway** | Hibernate `auto-ddl` | Stores schema changes in plain, versioned SQL files (`V1__...`, `V2__...`) so every environment gets the exact same tables and seed data. |
| **Backend Design** | **Modular Monolith** | Microservices | Separates Auth, Orders, Inventory, Dispatch, Products, and AI into clear packages inside one deployable service—avoiding network overhead and distributed transaction complexity while staying easy to split later. |
| **Android UI** | **Jetpack Compose + Material 3** | XML Views / Flutter | Declarative Kotlin UI reduces boilerplate and keeps screen state updates fast and predictable. |
| **Networking** | **Retrofit 2 + OkHttp 4** | Volley / Ktor | Type-safe REST interfaces with OkHttp interceptors for adding auth headers, logging requests, and switching between local and cloud server URLs. |
| **Barcode Scanning** | **CameraX + ML Kit** | ZXing | Official Android Jetpack camera lifecycle support paired with fast on-device barcode detection, requiring no external scanner hardware. |
| **AI Assistant** | **Gemini API (via Backend)** | Client-side API calls | Calling Gemini from Spring Boot keeps the API key off the mobile app and lets the server attach real-time database context to every prompt (with a built-in DB summary fallback if no key is set). |

---

## 3. Project Structure

```text
Ordexa/
├── app/                                            # Android Application (Kotlin + Compose)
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
│   ├── src/test/java/com/example/ordexa/           # Unit tests (Order, Inventory, Dispatch repositories)
│   └── build.gradle.kts
│
├── backend/                                        # Spring Boot 3.4 Backend (Java 21)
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
│   ├── src/test/java/com/ordexa/backend/service/   # Service unit tests (AiAssistant, Dispatch)
│   ├── Dockerfile                                  # Multi-stage Java 21 Alpine image
│   ├── test_workflow.ps1                           # End-to-end API workflow test script
│   └── build.gradle.kts
│
├── docker-compose.yml                              # PostgreSQL 16, Backend API & Adminer
└── README.md
```

---

## 4. How a Request Flows End-to-End

Here is what happens behind the scenes when a warehouse operator records an inbound stock receipt (GRN):

```mermaid
sequenceDiagram
    autonumber
    actor User as Warehouse Operator
    participant UI as InventoryScreen (Compose)
    participant Repo as InventoryRepository
    participant API as Retrofit / OkHttp
    participant Ctrl as InventoryController
    participant Svc as InventoryService
    participant DB as PostgreSQL 16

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

1. **Android UI & Repository:** `InventoryScreen.kt` triggers `InventoryRepository.kt`, which sends the request asynchronously using Kotlin Coroutines while keeping `StateFlow` caches up to date.
2. **HTTP Layer:** `OrdexaApiService.kt` and `ApiClient.kt` serialize the JSON request and attach headers via OkHttp.
3. **Spring Controller & Service:** `InventoryController.java` validates input with `@Valid` and forwards it to `InventoryService.java`.
4. **Safe Concurrent Update:** Inside a `@Transactional` block, the database row is locked using `SELECT FOR UPDATE` so concurrent updates cannot cause stock drift.
5. **Audit Trail:** Both the updated stock balance and a permanent entry in `inventory_ledger` are saved together before returning `200 OK` to the app.

---

## 5. Pre-Configured Demo Account & Sample Data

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

## 6. Core API Walkthrough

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

## 7. Setup & Running Locally

### Option A: Docker Compose (Recommended)

Runs PostgreSQL 16, the Spring Boot API, and Adminer together:

1. *(Optional)* Create a `.env` file in the project root to enable live Gemini AI responses (without it, the AI assistant falls back to a live database summary):
   ```env
   GEMINI_API_KEY=your_gemini_api_key_here
   GEMINI_MODEL=gemini-2.5-flash
   ```
2. Start the services:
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

### Option B: Running Tests

```powershell
# Backend unit tests
./gradlew :backend:test

# Android unit tests
./gradlew :app:testDebugUnitTest
```

### Option C: Android App & Cloud Deployment

1. Open the project in **Android Studio** and run the `:app` configuration on an emulator or physical device.
   - By default, `NetworkConfig.kt` points the Android emulator to `http://10.0.2.2:8080/api/v1/`.
2. For cloud hosting (Render / Railway / Neon), configure these environment variables on your backend host:
   - `PORT=8080`
   - `SPRING_DATASOURCE_URL=jdbc:postgresql://<host>:5432/<database>?sslmode=require`
   - `SPRING_DATASOURCE_USERNAME=<username>`
   - `SPRING_DATASOURCE_PASSWORD=<password>`
   - `CORS_ALLOWED_ORIGINS=*`
   - `GEMINI_API_KEY=<optional_key>`
3. Point the Android client to your deployed backend in `app/src/main/java/com/example/ordexa/data/remote/NetworkConfig.kt`:
   ```kotlin
   NetworkConfig.updateBaseUrl("https://<your-service>.onrender.com/api/v1/")
   ```

---

## 8. License

Proprietary & Confidential — Ordexa Factory Operations Platform.
