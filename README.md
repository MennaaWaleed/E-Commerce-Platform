# E-Commerce Platform

Single-vendor e-commerce platform built with a microservices architecture (Java / Spring Boot / Spring Cloud Gateway / PostgreSQL per service / RabbitMQ / React + Motion for React) to practice backend engineering and system design.

## Project Memory & Governance
All project memory lives inside this repository under `docs/`:
- [docs/SPEC.md](docs/SPEC.md) — Approved business scope & acceptance criteria (`R-01`..`R-09`, in Arabic)
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — Service boundaries, communication contracts, DB ownership & ADRs (in English)
- [docs/tasks.csv](docs/tasks.csv) — Milestone task tracker (`T-01`..`T-14`)
- [docs/WORKLOG.md](docs/WORKLOG.md) — Append-only chronological change log
- [docs/STATUS.md](docs/STATUS.md) — Current handoff & next action
- [docs/QUALITY.md](docs/QUALITY.md) — Completion & release gates
- [docs/evidence/](docs/evidence/README.md) — Non-sensitive test & check evidence

## Project Commands

- Build and run tests for all services (Maven Wrapper, Java 17+):
  ```powershell
  .\mvnw.cmd test
  ```
- Build and test a single service independently (example: `user-service`):
  ```powershell
  .\mvnw.cmd -f services\user-service\pom.xml test
  ```
- Start local infrastructure (5 isolated PostgreSQL databases, RabbitMQ, Mailpit):
  1. Copy `.env.example` to `.env` and adjust local dev values if needed (never commit `.env`).
  2. Run:
     ```powershell
     docker compose up -d
     ```
  3. Optional full containerized backend (`app` profile):
     ```powershell
     docker compose --profile app up -d
     ```
  - Local infra ports:
    - `user-db`: `localhost:5433` (`USER_DB_NAME`, `USER_DB_USER`, `USER_DB_PASSWORD`)
    - `product-db`: `localhost:5434` (`PRODUCT_DB_NAME`, `PRODUCT_DB_USER`, `PRODUCT_DB_PASSWORD`)
    - `inventory-db`: `localhost:5435` (`INVENTORY_DB_NAME`, `INVENTORY_DB_USER`, `INVENTORY_DB_PASSWORD`)
    - `order-db`: `localhost:5436` (`ORDER_DB_NAME`, `ORDER_DB_USER`, `ORDER_DB_PASSWORD`)
    - `email-db`: `localhost:5437` (`EMAIL_DB_NAME`, `EMAIL_DB_USER`, `EMAIL_DB_PASSWORD`)
    - `rabbitmq`: `localhost:5672` / Management UI `http://localhost:15672` (`RABBITMQ_USER`, `RABBITMQ_PASSWORD`)
    - `mailpit`: SMTP `localhost:1025` / Web UI `http://localhost:8025` (`MAIL_HOST`, `MAIL_PORT`)

- Readiness check (Python 3.11+):
  ```powershell
  C:\Python313\python.exe tools\check_readiness.py
  ```
- Strict release readiness check:
  ```powershell
  C:\Python313\python.exe tools\check_readiness.py --release
  ```
