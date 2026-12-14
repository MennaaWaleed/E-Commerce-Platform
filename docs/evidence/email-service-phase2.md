# Phase 2 Verification Evidence — email-service

- Date: 2026-12-14
- Tasks: `T-03` (`R-01`), `T-12` (`R-09`)
- Implemented files (`services/email-service`):
  - Dependencies: `pom.xml` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-flyway`, `flyway-database-postgresql`, `postgresql`, `spring-boot-starter-amqp`, `spring-boot-starter-mail`, `spring-boot-starter-actuator`, `spring-boot-starter-test`)
  - Config: `application.yml` (env-driven `EMAIL_DB_*`, `RABBITMQ_*`, `MAIL_*`, `APP_MAIL_*`, `APP_RABBIT_*`, `ddl-auto: validate`, `default-requeue-rejected: false`, retry `max-attempts: 3`), `AppMailProperties`, `AppRabbitProperties`, `RabbitConfig` (`ecommerce.events` topic exchange, `ecommerce.dlx` direct exchange, `email-service.notifications` queue, `email-service.notifications.dlq` DLQ)
  - Domain & Persistence: `EmailDeliveryStatus`, `EmailDeliveryLog`, `EmailDeliveryLogRepository`
  - Consumer & Services: `NotificationEventListener`, `EmailTemplateRenderer`, `EmailDeliveryService`, `RenderedEmail`
- Passed checks:
  - Live end-to-end run (`email-service` on `8085` + `user-service` on `8081` + Docker `user_db`, `email_db`, `rabbitmq`, `mailpit`):
    - `GET http://localhost:8085/actuator/health` -> `200 UP` (Flyway `email_db` v1 validated, Hibernate `ddl-auto: validate` passed)
    - `POST /api/v1/auth/register` -> `email-service` consumed `user.email.verification.requested` -> sent email to Mailpit (`to=e2e.verify@example.com`, `subject=Verify your E-Commerce Platform email`) -> `GET /api/v1/auth/verify-email?token=...` marked user `emailVerified=true` -> `email_db.email_delivery_logs` recorded `SENT`
    - Duplicate `eventId` re-published via RabbitMQ Management API -> Mailpit count remained `1` (deduplicated)
    - Poison message missing `eventId` -> retried and routed to `email-service.notifications.dlq` (`0` in main queue, `1` in DLQ); queues & test records cleaned afterward
  - `.\mvnw.cmd test` across all modules: `BUILD SUCCESS` (`email-service`: `Tests run: 7, Failures: 0, Errors: 0, Skipped: 0` across `EmailServiceApplicationTests` [1], `EmailDeliveryServiceTest` [3], `EmailTemplateRendererTest` [3]).
- Remaining scope:
  - Remaining Phase 2 microservices (`product-service`, `inventory-service`, `order-service`, `api-gateway`).
