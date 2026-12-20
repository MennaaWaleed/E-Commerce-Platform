# KINETIC

## Project Overview

KINETIC is a single-store electronics shop for keyboards, audio equipment and desk accessories. It combines a customer storefront and an admin dashboard for managing products, stock and orders.

[Screenshots](#screenshots) · [Main Features](#main-features) · [Architecture](#architecture) · [How to Run](#how-to-run) · [Configuration](#configuration)

![KINETIC keyboard campaign and collection in dark mode](docs/screenshots/guide/home.jpg)

## Screenshots

Account, stock and order scenarios use sample data in isolated browser sessions.

### Storefront and interactive lineup

**Light theme**

![Light theme](docs/screenshots/guide/light.jpg)

**Headphone campaign**

![Headphone campaign](docs/screenshots/guide/audio.jpg)

**Desktop DAC campaign**

![Desktop DAC campaign](docs/screenshots/guide/dac.jpg)

**Keyboard showcase**

![Keyboard showcase](docs/screenshots/guide/lineup.jpg)

**Studio audio showcase**

![Studio audio showcase](docs/screenshots/guide/studio.jpg)

**Desk equipment showcase**

![Desk equipment showcase](docs/screenshots/guide/workspace.jpg)

### Catalog, search and availability

**All products**

![All products](docs/screenshots/guide/catalog.jpg)

**Audio sorted by price**

![Audio sorted by price](docs/screenshots/guide/filter.jpg)

**Search results**

![Search results](docs/screenshots/guide/search.jpg)

**Product quick view**

![Product quick view](docs/screenshots/guide/details.jpg)

**Recently viewed**

![Four recently viewed products with prices and a Clear history button](docs/screenshots/guide/recently-viewed.jpg)

**Low stock**

![Low stock](docs/screenshots/guide/low-stock.jpg)

**Sold out**

![Sold out](docs/screenshots/guide/sold-out.jpg)

### Accounts and email verification

**Guest menu**

![Guest menu](docs/screenshots/guide/account.jpg)

**Sign in**

![Sign in](docs/screenshots/guide/signin.jpg)

**Create account**

![Create account](docs/screenshots/guide/register.jpg)

**Verification required**

![Verification required](docs/screenshots/guide/verification.jpg)

**Verified email**

![Verified email](docs/screenshots/guide/verified.jpg)

**Customer menu**

![Customer menu](docs/screenshots/guide/customer-menu.jpg)

### Bag and cash on delivery

**Empty bag**

![Empty bag](docs/screenshots/guide/empty-bag.jpg)

**Quick cart dock**

![Quick cart dock](docs/screenshots/guide/dock.jpg)

**Guest bag**

![Guest bag](docs/screenshots/guide/bag.jpg)

**Delivery address**

![Delivery address](docs/screenshots/guide/checkout.jpg)

**Order confirmation**

![Order confirmation](docs/screenshots/guide/confirmed.jpg)

### Customer orders

**No orders yet**

![No orders yet](docs/screenshots/guide/empty-orders.jpg)

**Order history**

![Order history](docs/screenshots/guide/orders.jpg)

**Cancelled order**

![Cancelled order](docs/screenshots/guide/cancelled.jpg)

### Store administration

**Administrator menu**

![Administrator menu](docs/screenshots/guide/admin-menu.jpg)

**Products and categories**

![Products and categories](docs/screenshots/guide/admin.jpg)

**Edit a product**

![Edit a product](docs/screenshots/guide/edit.jpg)

**Inventory quantities**

![Inventory quantities](docs/screenshots/guide/inventory.jpg)

**Order fulfillment**

![Order fulfillment](docs/screenshots/guide/fulfillment.jpg)

**Filter by status**

![Filter by status](docs/screenshots/guide/processing.jpg)

### Mobile storefront

**Home**

![Home](docs/screenshots/guide/phone.jpg)

**Category menu**

![Category menu](docs/screenshots/guide/mobile-menu.jpg)

**Quick view**

![Quick view](docs/screenshots/guide/mobile-details.jpg)

**Bag**

![Bag](docs/screenshots/guide/mobile-bag.jpg)

**Checkout**

![Checkout](docs/screenshots/guide/mobile-checkout.jpg)

## Main Features

**Customers**

- Search, filter and sort products, check availability and view product details.
- Reopen the last four products viewed in the current tab or clear the history.
- Add items as a guest or sign in to manage a saved cart.
- Verify an email address, check out with cash on delivery and track orders.
- Cancel confirmed or processing orders before shipment.

**Administrators**

- Create categories, add or edit products and control product visibility.
- Update stock quantities, filter orders by status and manage fulfillment.

## Technologies Used

| Layer | Tools |
| --- | --- |
| Frontend | React 19, TypeScript, Vite, Motion, Lucide |
| Backend | Java 17, Spring Boot 4, Spring Cloud Gateway, Spring Security, Maven |
| Persistence | PostgreSQL 16, Spring Data JPA, Flyway |
| Messaging and infrastructure | RabbitMQ, Mailpit, Docker Compose |

## Architecture

The [React app](frontend/src) sends API requests through the gateway. Spring Security uses JWTs to enforce customer and administrator permissions.

| Service | Responsibility |
| --- | --- |
| [API Gateway](services/api-gateway) | Routes requests and checks access to protected endpoints. |
| [User](services/user-service) | Registers users, verifies email addresses and issues access tokens. |
| [Product](services/product-service) | Manages categories, listings, prices and catalog search. |
| [Inventory](services/inventory-service) | Tracks availability, reserves stock and releases reservations. |
| [Order](services/order-service) | Manages carts, checkout, order history and status changes. |
| [Email](services/email-service) | Sends verification and order emails over SMTP. |

## Database & Communication

Each service except the stateless gateway owns a separate PostgreSQL database and applies its own Flyway migrations. Services exchange data through APIs and events instead of querying each other's databases.

- **REST** handles requests that need an immediate response. Product checks availability with Inventory. Order fetches current prices from Product and reserves stock through Inventory at checkout.
- **RabbitMQ** delivers verification and order events to Email. Inventory consumes cancellation and release events to restore stock.

## How to Run

Install Docker with Compose v2 and Node.js 22 or 24 with npm. Start Docker, then run these commands from the repository root.

```sh
docker compose --profile app up -d --build
docker compose --profile app ps
```

Once the services are healthy, start the storefront.

```sh
npm --prefix frontend ci
npm --prefix frontend run dev -- --host localhost --strictPort
```

Open [localhost:5173](http://localhost:5173). Use this hostname to match the gateway's allowed origins. Open [Mailpit](http://localhost:8025) to verify a new account, then sign in again before checkout.

**First run:** A fresh database has no products or administrator. Registration creates customers. To set up a local store, register and verify a separate account, assign it the `ADMIN` role in the user database and sign in again. Under **Account → Admin**, create a category and product, then set its quantity in **Inventory Stock**.

Stop Vite with Ctrl+C and run `docker compose --profile app down` to stop the backend while retaining local data.

## Configuration

[Docker Compose](docker-compose.yml) provides local defaults. To override them, copy [.env.example](.env.example) to `.env` in the repository root before starting the stack. Keep credentials out of version control.

- **PostgreSQL:** Use `_DB_NAME`, `_DB_USER` and `_DB_PASSWORD` with the service prefix `USER`, `PRODUCT`, `INVENTORY`, `ORDER` or `EMAIL`.
- **RabbitMQ and SMTP:** Configure `RABBITMQ_USER`, `RABBITMQ_PASSWORD`, `MAIL_HOST` and `MAIL_PORT`. The Compose defaults route email to Mailpit.
- **Frontend:** [Vite](frontend/vite.config.ts) proxies `/api` to the gateway on port 8080. Set `VITE_API_BASE_URL` in `frontend/.env.local` only when using a different API base.
