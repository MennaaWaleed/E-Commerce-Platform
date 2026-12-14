# Phase 2 Verification Evidence — user-service

- Date: 2026-12-14
- Tasks: `T-03` (`R-01`), `T-04` (`R-02`) — `user-service` scope
- Implemented files (`services/user-service`):
  - Dependencies: `pom.xml` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-flyway`, `flyway-database-postgresql`, `postgresql`, `spring-boot-starter-validation`, `spring-boot-starter-security`, `spring-boot-starter-security-oauth2-resource-server`, `spring-boot-starter-amqp`, `spring-boot-starter-actuator`, test starters)
  - Config: `application.yml` (env-driven DB/RabbitMQ/JWT/Verification properties, `ddl-auto: validate`, `open-in-view: false`), `AppJwtProperties`, `AppVerificationProperties`, `AppRabbitProperties`, `JwtConfig` (RS256 + JWKS), `SecurityConfig`, `RabbitConfig` (`TopicExchange`, `JacksonJsonMessageConverter`)
  - Domain & Persistence: `UserRole`, `User`, `EmailVerificationToken`, `UserRepository`, `EmailVerificationTokenRepository`
  - Service & Events: `TokenHashing`, `JwtTokenService`, `AuthService`, `UserProfileService`, `EmailVerificationRequestedEvent`, `UserEventPublisher` (`@TransactionalEventListener(AFTER_COMMIT)`)
  - API & Error Handling: `AuthController` (`/api/v1/auth/register`, `/login`, `/verify-email`, `/resend-verification`), `UserController` (`/api/v1/users/me`), `JwksController` (`/.well-known/jwks.json`), `GlobalExceptionHandler`
- Passed checks:
  - Live local run (`spring-boot:run`) connected to PostgreSQL `user_db` (`localhost:5433`, Flyway + `ddl-auto: validate`) and RabbitMQ (`localhost:5672`):
    - `GET /actuator/health` -> `200 UP`
    - `GET /.well-known/jwks.json` -> `200` (`1` RSA key, `kid=user-service-rs256`)
    - `POST /api/v1/auth/register` -> `201` (`role=CUSTOMER`, `emailVerified=false`), row verified in `user_db.users`, exchange `ecommerce.events` (`topic`) verified in RabbitMQ, smoke row cleaned up
    - `GET /api/v1/users/me` with Bearer JWT -> `200`
    - Duplicate `POST /api/v1/auth/register` -> `409`, role injection -> `400`, unverified login -> `200`, bad password -> `401`
  - `.\mvnw.cmd test` across all modules (`api-gateway`, `user-service`, `product-service`, `inventory-service`, `order-service`, `email-service`, `ecommerce-platform-aggregator`): `BUILD SUCCESS` (`user-service`: `Tests run: 12, Failures: 0, Errors: 0, Skipped: 0` across `AuthAndUserControllerTest` [4], `AuthServiceTest` [6], `JwtTokenServiceTest` [1], `UserServiceApplicationTests` [1]).
- Remaining scope (outside `user-service`):
  - End-to-end Mailpit email delivery verification (`email-service` consumer for `T-03`) and API Gateway / downstream JWT enforcement (`T-04`).
