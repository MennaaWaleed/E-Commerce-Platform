# KINETIC — Microservices E-Commerce Platform

**KINETIC** is a full-stack, single-vendor electronics e-commerce platform built to demonstrate real-world **microservices isolation**, **atomic inventory locking**, **asynchronous event-driven messaging**, and a modern animated **React storefront**.

The platform separates customer shopping and verified **Cash on Delivery (COD)** ordering from catalog, inventory, and fulfillment administration behind an authenticated **Spring Cloud API Gateway**.

---

## Table of Contents

- [Website Walkthrough & Screenshots](#website-walkthrough--screenshots)
- [System Architecture](#system-architecture)
- [Tools & Tech Stack](#tools--tech-stack)
- [API Routes & Access Control](#api-routes--access-control)
- [Prerequisites & Environment Variables](#prerequisites--environment-variables)
- [How to Run Locally](#how-to-run-locally)
- [Testing & Verification](#testing--verification)
- [Repository Structure & Project Records](#repository-structure--project-records)

---

## Website Walkthrough & Screenshots

Styled in **Matte Obsidian** (`#0c0a09` / `#161311`) with **Warm Titanium Amber** (`#f59e0b` → `#f97316`) highlights, the storefront (`frontend/`) supports Dark and Light themes, responsive desktop/mobile layouts, and live state backed by the Java microservices.

### 1. Storefront Hero & Floating Glass Navigation
The landing view pairs a floating frosted-glass navigation bar (`Home`, `Shop`, live debounced search, Dark/Light toggle, `Orders`, `Sign In`, `Cart`) with a borderless **Next-Gen Electronics** hero banner featuring concentric ambient rings, scroll-depth parallax, and a `Shop Now` call to action.

![KINETIC Storefront Hero and Navbar](docs/screenshots/hero-storefront.png)

### 2. Interactive Electronics Lineup Showcase
Immediately below the hero, the sticky scroll showcase highlights core hardware lines (**Keyboards**, **Studio Audio**, **Desk Tech**). Switching categories dynamically updates the featured live catalog product, SKU finish badge, live inventory availability pill, and an HTML5 `<canvas>` acoustic wave backdrop synchronized with scroll progress.

![Interactive Electronics Lineup Showcase](docs/screenshots/showcase-lineup.png)

### 3. Featured Products Catalog, Live Stock & Fly-to-Cart Dock
Browsers and customers can filter by category (`Audio`, `Keyboards`, `Workspace`), sort products (`Newest`, price, name), and view real-time availability synced via Bulk REST from `inventory-service`. Out-of-stock products are visibly flagged and guarded (`Sold Out`). Adding an item triggers a curved thumbnail flight animation (`FlyToCartLayer`), a confirmation toast, and updates both the header cart counter and the floating bottom-right **Quick Cart Dock**.

![Featured Products Catalog and Floating Quick Cart Dock](docs/screenshots/featured-products.png)

### 4. Product Quick View Modal
Clicking any product card opens a modal displaying high-resolution studio product photography, category label, SKU identifier, live stock availability, detailed specifications, EGP pricing, and a stock-guarded `Add to Cart` action.

![Product Quick View Modal](docs/screenshots/product-quickview.png)

### 5. Customer Registration, Strong Password Rules & Email Confirmation
Guests can register an account with full name, phone number (`8–20` characters), email address, and a confirmed password validated against 5 real-time rules (at least 8 characters, uppercase, lowercase, digit, and special character). Submitting emits a RabbitMQ domain event consumed by `email-service` to dispatch a verification email (captured locally in Mailpit) before checkout is permitted.

![Create Account Modal with Phone and Strong Password Rules](docs/screenshots/create-account.png)

### 6. Slide-Over Cart Drawer & Idempotent COD Checkout
Items staged in a guest cart automatically merge into persistent `order-service` storage upon customer sign-in. Inside the drawer, verified `CUSTOMER` accounts review live repriced subtotals, enter Egyptian delivery details (`fullName`, `phone`, `street`, `city`, `governorate`, optional `notes`), and place a **Cash on Delivery** order protected by a per-attempt `Idempotency-Key` header. Unverified accounts are prompted cleanly to confirm their email first.

![Slide-Over Cart Drawer](docs/screenshots/cart-drawer.png)

### 7. Role-Separated Admin Operations & Customer Orders
Access control enforces strict separation between shoppers and operators:
- **Customer (`ROLE_CUSTOMER`)**: Manages their cart, completes checkout, views `My Orders`, and can self-cancel eligible `CONFIRMED` or `PROCESSING` orders—triggering `order.cancelled` over RabbitMQ so `inventory-service` restores stock and `email-service` sends an update.
- **Admin (`ROLE_ADMIN`)**: Routed to **Admin Operations** with three dedicated management tabs—**Products & Categories** (create categories, create/edit/archive products), **Inventory Stock** (adjust SKU quantities), and **Order Fulfillment** (filter orders and advance valid states `CONFIRMED → PROCESSING → SHIPPED → DELIVERED`). Cart and checkout endpoints return `403 Forbidden` for `ADMIN` tokens.

![Admin Operations Dashboard](docs/screenshots/admin-dashboard.png)

---

## System Architecture

Every domain service owns an independent PostgreSQL database with **zero cross-database foreign keys**. Synchronous calls handle reads and atomic checkout stock reservation, while RabbitMQ decouples asynchronous email notifications and cancellation compensation.

```text
React Storefront (:5173, Vite /api proxy)
        │
        ▼
api-gateway (:8080, Spring Cloud Gateway WebFlux + RS256 JWKS Security)
   ├──► user-service (:8081)      ──► user_db (:5433)
   ├──► product-service (:8082)   ──► product_db (:5434) ──(bulk stock REST)──┐
   ├──► inventory-service (:8083) ──► inventory_db (:5435) ◄──────────────────┤
   └──► order-service (:8084)     ──► order_db (:5436) ───(reserve REST)──────┘
            │                                  │
            └────────── RabbitMQ (:5672) ◄─────┘
                           │
                           ▼
                  email-service (:8085) ──► email_db (:5437)
                           │
                           ▼
                    Mailpit SMTP (:1025 / UI :8025)
```

---

## Repository Structure & Project Records

```text
E-Commerce-Platform/
├── services/
│   ├── api-gateway/          # Spring Cloud Gateway WebFlux edge router & security
│   ├── user-service/         # Auth, RS256 JWT + JWKS issuer, email verification tokens
│   ├── product-service/      # Catalog browsing, admin CRUD, bulk inventory aggregation
│   ├── inventory-service/    # Pessimistic row-locked reservations & RabbitMQ stock release
│   ├── order-service/        # Persistent cart, idempotent COD checkout, fulfillment & cancel
│   └── email-service/        # Async RabbitMQ notification templates & delivery dedup
├── frontend/                 # React 19 + TypeScript + Motion storefront & Admin UI
├── docs/
│   ├── screenshots/          # Storefront & Admin UI screenshots used in this README
│   ├── evidence/             # Per-milestone verification logs & test reports
│   ├── SPEC.md               # Business requirements (R-01..R-09) & acceptance criteria
│   ├── ARCHITECTURE.md       # System design, event contracts, ADRs, and service ownership
│   ├── tasks.csv             # Machine-checked task & evidence tracking table
│   ├── QUALITY.md            # Completion and release gate rules
│   ├── STATUS.md             # Current phase handoff state
│   └── WORKLOG.md            # Chronological engineering & verification log
├── tools/
│   └── check_readiness.py    # Traceability & evidence validator
├── .agents/skills/
│   └── kinetic-design/       # Project frontend visual system & token specification
├── docker-compose.yml        # Isolated PostgreSQL instances, RabbitMQ, Mailpit & app profile
├── .env.example              # Environment variable template
└── pom.xml                   # Root Maven multi-module aggregator
```