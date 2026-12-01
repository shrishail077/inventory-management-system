# Inventory Management & Stock Tracking System

A clean, layered monolithic Spring Boot REST API for managing products, categories, suppliers, real-time inventory quantities, stock-in/stock-out operations, purchase orders, stock movement audit history, and automated low-stock alerts.

## Technology Stack

- **Java 17**
- **Spring Boot 3.3.5** (Spring Web / MVC, Spring Data JPA, Hibernate, Bean Validation, Actuator)
- **PostgreSQL 16** (production/local runtime) & **H2** (in PostgreSQL compatibility mode for integration tests)
- **Maven**
- **JUnit 5 & Mockito** (unit & `@SpringBootTest` MockMvc integration tests)
- **Springdoc OpenAPI / Swagger UI**

## Architecture & Module Overview

The application follows a standard layered monolithic architecture under `com.inventory`:

```text
src/main/java/com/inventory
├── config          # OpenAPI/Swagger and JPA Auditing configuration
├── controller      # REST controllers and pagination utility
├── dto             # Request/response DTOs with Jakarta Bean Validation
├── entity          # JPA entities, base audit fields, and domain enums
├── exception       # Custom domain exceptions & GlobalExceptionHandler
├── mapper          # Explicit entity-to-DTO mappers
├── repository      # Spring Data JPA repositories, pessimistic locking & Specifications
└── service         # Service interfaces and @Transactional business implementations
```

### Core Entity Relationships

- **Category** `1 : N` **Product**
- **Supplier** `1 : N` **Product** (preferred supplier)
- **Supplier** `1 : N` **PurchaseOrder**
- **Product** `1 : 1` **Inventory** (tracks `quantity`, `reorderLevel`, `maxStockLevel`, `warehouseLocation`, optimistic `@Version`, plus pessimistic row locking `PESSIMISTIC_WRITE` during stock updates)
- **Product** `1 : N` **StockMovement** (immutable audit trail for `STOCK_IN`, `STOCK_OUT`, `ADJUSTMENT`, `PURCHASE_ORDER_RECEIPT`)
- **PurchaseOrder** `1 : N` **PurchaseOrderItem** `N : 1` **Product**
- **Product** `1 : N` **LowStockAlert** (automatically created/updated when `quantity <= reorderLevel` and automatically resolved when stock rises above `reorderLevel`)

## Key Business Rules

- **Negative Inventory Prevention**: `stock-out` and `adjust` operations reject requests that would result in negative stock (`422 Unprocessable Entity` / `400 Bad Request`).
- **Concurrency Safety**: Stock mutations acquire a pessimistic write lock (`SELECT ... FOR UPDATE`) alongside JPA `@Version` optimistic locking inside `@Transactional` boundaries.
- **Purchase Order Workflow**: `DRAFT` -> `SUBMITTED` -> `APPROVED` -> (`PARTIALLY_RECEIVED` ->) `RECEIVED` (or `CANCELLED` prior to receipt). Receiving a purchase order atomically updates inventory, creates `StockMovement` audit records, and resolves applicable `LowStockAlert` entries.
- **Automated Low-Stock Notifications**: Triggered automatically when stock drops to or below `reorderLevel` for active products; alerts can be acknowledged and auto-resolve upon replenishment.

## Getting Started

### Prerequisites

- Java 17+
- Maven 3.9+
- PostgreSQL 16 (or Docker Desktop to run the included `docker-compose.yml`)

### 1. Start PostgreSQL

Using Docker Compose:

```bash
docker compose up -d
```

Or configure an existing PostgreSQL instance with database `inventory_db` and override credentials using environment variables:

- `DB_URL` (default: `jdbc:postgresql://localhost:5432/inventory_db`)
- `DB_USERNAME` (default: `inventory_user`)
- `DB_PASSWORD` (default: `inventory_password`)
- `SERVER_PORT` (default: `8080`)

### 2. Build and Run Tests

```bash
mvn clean test
```

### 3. Run the Application

```bash
mvn spring-boot:run
```

### 4. Explore Swagger / OpenAPI Documentation

- **Swagger UI**: `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON**: `http://localhost:8080/v3/api-docs`
- **Health Check**: `http://localhost:8080/actuator/health`

## REST API Endpoints

| Module | Base Path | Key Endpoints |
| :--- | :--- | :--- |
| **Categories** | `/api/v1/categories` | `POST`, `GET` (search/page), `GET /{id}`, `PUT /{id}`, `DELETE /{id}` |
| **Suppliers** | `/api/v1/suppliers` | `POST`, `GET` (search/page), `GET /{id}`, `PUT /{id}`, `DELETE /{id}` |
| **Products** | `/api/v1/products` | `POST`, `GET` (search/filter/sort/page), `GET /{id}`, `PUT /{id}`, `DELETE /{id}` |
| **Inventory** | `/api/v1/inventory` | `GET`, `GET /product/{productId}`, `GET /low-stock`, `PUT /product/{productId}/settings`, `POST /stock-in`, `POST /stock-out`, `POST /adjust` |
| **Stock Movements** | `/api/v1/stock-movements` | `GET` (filter by product, type, reference, date range), `GET /product/{productId}` |
| **Purchase Orders** | `/api/v1/purchase-orders` | `POST`, `GET`, `GET /{id}`, `POST /{id}/submit`, `POST /{id}/approve`, `POST /{id}/receive`, `POST /{id}/cancel` |
| **Low-Stock Alerts** | `/api/v1/alerts` | `GET` (filter by status), `GET /{id}`, `POST /{id}/acknowledge` |
