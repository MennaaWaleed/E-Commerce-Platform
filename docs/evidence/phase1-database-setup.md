# Phase 1 Database Design & Flyway Migration Verification Evidence

- Date: 2026-12-14
- Scope: Approved PostgreSQL 16 Database-per-Service schemas (`user_db`, `product_db`, `inventory_db`, `order_db`, `email_db`), default currency `EGP`, required `shipping_address` (`JSONB NOT NULL`), and Flyway `11.14.1` `V1__init_schema.sql` initialization across all 5 DB-owning services.
- Verified artifacts & migrations:
  - `services/user-service/src/main/resources/db/migration/V1__init_schema.sql` -> `user_db`: `users`, `email_verification_tokens`, `flyway_schema_history` (`version=1`, `success=t`), `uq_users_email_lower`, `chk_users_role`.
  - `services/product-service/src/main/resources/db/migration/V1__init_schema.sql` -> `product_db`: `categories`, `products`, `flyway_schema_history` (`version=1`, `success=t`).
  - `services/inventory-service/src/main/resources/db/migration/V1__init_schema.sql` -> `inventory_db`: `stock_items` (with `chk_stock_items_available_qty CHECK (available_qty >= 0)`), `stock_reservations`, `stock_reservation_items`, `processed_events`, `flyway_schema_history` (`version=1`, `success=t`).
  - `services/order-service/src/main/resources/db/migration/V1__init_schema.sql` -> `order_db`: `carts`, `cart_items`, `orders`, `order_items`, `idempotency_records`, `flyway_schema_history` (`version=1`, `success=t`).
  - `services/email-service/src/main/resources/db/migration/V1__init_schema.sql` -> `email_db`: `email_delivery_logs`, `flyway_schema_history` (`version=1`, `success=t`).
- Passed checks:
  - `docker compose up -d --wait`: all 5 Postgres DB containers (`5433`..`5437`), `rabbitmq`, and `mailpit` reached `healthy`.
  - `flyway/flyway:11.14.1 migrate`: succeeded for all 5 databases (`user_db`, `product_db`, `inventory_db`, `order_db`, `email_db`) against PostgreSQL `16.16`.
  - `psql` inspection (`\dt`, `flyway_schema_history`, `\d+ stock_items`, `\d+ users`): confirmed all tables, PKs, intra-DB FKs, indexes, and CHECK constraints exist with zero cross-DB foreign keys.
  - `.\mvnw.cmd test`: `BUILD SUCCESS` across all 6 services + root aggregator.
- Remaining unrun:
  - Service JPA `ddl-auto=validate` startup checks and domain/integration tests (to be executed per microservice in Phase 2, starting with `user-service`).
