# Architecture — E-Commerce Platform (Phase 0 Skeleton Implemented / Domain Services Proposed)

## Current system and constraints
- **Status:** Phase 0 complete (`2026-12-14`): 6 Spring Boot `4.0.10` / Spring Cloud `2025.1.5` Maven skeletons + Maven Wrapper passed `@SpringBootTest` smoke tests, and `docker-compose.yml` infrastructure (`user-db`, `product-db`, `inventory-db`, `order-db`, `rabbitmq`, `mailpit`) is verified running and healthy. Domain endpoints, Flyway DB schemas, `app`-profile container builds, and frontend code are not implemented yet.
- **Constraints:**
  - Single-vendor store; Java + Spring Boot + Spring Cloud Gateway + Spring Security/JWT + Spring Data JPA + Flyway + PostgreSQL (Database per Service: `user_db`, `product_db`, `inventory_db`, `order_db`, `email_db`) + RabbitMQ + React + Motion for React + Docker Compose + Maven.
  - Strictly no cross-service foreign keys or shared database queries.
  - Monorepo layout with independent `pom.xml` and `Dockerfile` per service so each service remains independently deployable.

## Proposed modules and owned paths (Monorepo)
```text
E-Commerce-Platform/
├── AGENTS.md / CLAUDE.md / README.md
├── docker-compose.yml                      # 5 isolated PostgreSQL DBs, RabbitMQ, Mailpit, plus optional `app` profile for services
├── .env.example                            # Local dev environment variable template
├── pom.xml                                 # Convenience root aggregator (each service keeps an independent parent POM)
├── mvnw / mvnw.cmd                         # Maven Wrapper (3.9.x)
├── docs/                                   # Project memory (SPEC, ARCHITECTURE, tasks.csv, WORKLOG, STATUS, QUALITY, evidence/)
├── tools/check_readiness.py
├── services/
│   ├── api-gateway/                        # Spring Cloud Gateway (routing, CORS, correlation ID, JWT check)
│   ├── user-service/                       # Auth, JWT/JWKS, profile, email verification tokens -> user_db
│   ├── product-service/                    # Categories, catalog, admin CRUD, bulk read -> product_db
│   ├── inventory-service/                  # Stock items, atomic reserve/release, oversell guard -> inventory_db
│   ├── order-service/                      # Cart, checkout, idempotency, orders, snapshots, cancel -> order_db
│   └── email-service/                      # RabbitMQ consumer, SMTP templates, retry/DLQ (Mailpit in dev) -> email_db
└── frontend/                               # React + CSS/Tailwind + Motion for React (prefers-reduced-motion aware)
```

## Request flow, data ownership and failure recovery
1. **Gateway & Trust Boundary:** All client requests enter through `api-gateway` (`/api/v1/**`). Backend services are isolated inside the Docker network and verify JWT (plus user `emailVerified` claim at checkout).
2. **Catalog Read (`R-03`):** `product-service` serves catalog pages and fetches stock availability via bulk REST (`POST /internal/inventory/availability`) with graceful degradation if `inventory-service` is unavailable.
   - 2026-12-20 [Implemented] F02 / T-15. App records Quick View opens through `useRecentViews` in `frontend/src/components/RecentlyViewed.tsx`. Tab session storage holds up to four product IDs per customer or guest. The component uses current catalog results and resolves missing IDs via the existing product detail API. No server-side browsing history.
3. **Checkout Flow (`R-06`):**
   - Client sends `POST /api/v1/orders/checkout` with `Idempotency-Key`.
   - `order-service` checks `idempotency_records (user_id, idempotency_key, operation)`.
   - `order-service` fetches authoritative active status & prices from `product-service` (`POST /internal/products/bulk`).
   - `order-service` calls `inventory-service` (`POST /internal/inventory/reserve` keyed by `reservation_key`) which locks `stock_items` rows in ascending `product_id` order (`SELECT ... FOR UPDATE`), enforces `CHECK (available_qty >= 0)`, and records `stock_reservations`.
   - `order-service` persists `orders` + `order_items` (name/price snapshot), clears cart, commits `idempotency_records`, and publishes `OrderConfirmedEvent` to RabbitMQ.
   - **Failure Recovery:** If `order-service` persistence fails after `inventory-service` reservation succeeds, `order-service` triggers compensating release (`POST /internal/inventory/release` / `InventoryReleaseRequested`) so stock is never orphaned.
4. **Cancellation & Notifications (`R-07`, `R-08`, `R-09`):** `order-service` marks eligible orders `CANCELLED` and publishes `OrderCancelledEvent`; `inventory-service` restores stock idempotently via `processed_events(event_id)`, and `email-service` consumes notification events with retry + DLQ + `eventId` deduplication.

## Decisions
- **2026-12-14 [Proposed]:** Immediate confirmation / COD MVP (`CONFIRMED` on checkout) rather than TTL holds or payment gateway; reversible later by introducing a `PENDING_PAYMENT` state and `Payment` service.
- **2026-12-14 [Proposed]:** Cart kept inside `order-service`; prevents extra network hops while maintaining clean service boundaries.
- **2026-12-14 [Proposed]:** Monorepo with per-service Maven builds and Dockerfiles; keeps local dev simple while preserving independent deployment.
- **2026-12-14 [Proposed]:** Mailpit in local Docker Compose for verifiable email testing without external SMTP credentials.
- **2026-12-14 [Implemented]:** Verified Java 17 + Spring Boot `4.0.10` + Spring Cloud `2025.1.5` (`spring-cloud-starter-gateway-server-webflux`) as the baseline BOMs across all 6 services, with a root aggregator `pom.xml` that keeps each service `pom.xml` independently parented to `spring-boot-starter-parent`.
- **2026-12-14 [Approved]:** Add dedicated `email_db` (`email_delivery_logs`) with Flyway across all 5 DB-owning services (`user_db`, `product_db`, `inventory_db`, `order_db`, `email_db`), default currency `EGP`, and required `shipping_address` (`JSONB NOT NULL`) at checkout (`R-06`, `R-09`).

- 2026-12-19 [Implemented] R-03 / T-13. App shares the unfiltered first page with HeroSection, CollectionPreview and LaunchShowcase. Campaign photography maps to specific SKUs. The full CatalogSection retains independent search and filtering. Catalog requests now use the common client base and Vite proxy to avoid cross-origin failures on 127.0.0.1.
