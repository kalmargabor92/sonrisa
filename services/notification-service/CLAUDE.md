# CLAUDE.md – notification-service

Service-specific guidance. The root `CLAUDE.md` (Rule #1 `PROMPTS.md`, working rules, engineering conventions) and `docs/adr/ADR-001-stack.md` still apply and win on conflict.

## Role

Consumer side of the pipeline (`docs/03-architecture.md` §2): consumes delivery requests from RabbitMQ, sends them through channel adapters (ADR-008), handles retries (ADR-010) and keeps the delivery log. It doesn't poll sources or evaluate rules.

| | |
|---|---|
| Gradle path | `:services:notification-service` |
| Main class | `com.sonrisa.notification.NotificationServiceApplicationKt` |
| Port | 8081 |
| MongoDB database | `notification` (`MONGODB_URI`, default `mongodb://localhost:27017/notification`) |
| Config | `src/main/resources/application.properties` (no YAML) |

## Packages (`com.sonrisa.notification`, ADR-012, 03 §3)

`business/<component>/{boundary, control, entity}` for business logic, `integration/…` for technical code. `integration` → `business`, never the other way.

| Package | Content | Status |
|---|---|---|
| `business/delivery/boundary` | `AdminDeliveryController` (`GET /api/admin/deliveries`), `DeliveryResponse` | Implemented (slice 1) |
| `business/delivery/control` | `DeliveryQueryService`, `DeliveryRepository` (port); later `DeliveryService` (claim, apply result), retry policy | Query only (slice 1) |
| `business/delivery/entity` | `Delivery`, `DeliveryStatus`, `DeliveryFilter` (plain Kotlin) | Implemented (slice 1) |
| `integration/mongodb/delivery` | `DeliveryDocument` (`@Document`, unique index AC-21.1), `MongoDeliveryRepository`, `DeliveryFilter.toQuery()` | Implemented (slice 1) |
| `business/channel` | control: `ChannelAdapter`, `ChannelRegistry` · entity: `OutboundMessage`, `DeliveryResult` | ⬜ |
| `integration/channel/{email, slack, console}` | One package per adapter | ⬜ |
| `integration/rabbitmq` | Topology (from `ChannelRegistry`), `DeliveryConsumer`, `RetryRouter` | ⬜ |
| `integration/security` | Admin auth (ADR-005) | ⬜ |

Current coverage per AC: `docs/04-implementation-status.md`.

## Rules for this service

- **Adding a channel = one adapter class + one config entry** (`alerting.channels.<type>.enabled`, ADR-008). No enum or `when` over channel types in shared code. Unknown type → "unsupported channel type" (AC-07.7).
- `ChannelAdapter.send` returns `Mono<DeliveryResult>` (`Sent`, `TemporaryFailure`, `PermanentFailure`) and never throws. Adapters classify errors; the dispatcher decides about retries.
- `business` must not import `integration`, Spring Data, the Mongo driver or Spring AMQP (ArchUnit, ADR-012). Business code must not depend on `integration/channel/email|slack|console` (AC-07.1).
- Adapters are broker-agnostic. Only `integration/rabbitmq` may depend on Spring AMQP.
- Entities have no persistence annotations; `@Document` and indexes are on the `*Document` class.
- At-most-once delivery is enforced by the unique index `deliveries (eventId, ruleId, channelConfigId)` on `DeliveryDocument` (AC-21.1), not by code checks. Consumers skip deliveries that are already `SENT` or `FAILED`.
- RabbitMQ listeners run on their own thread pool. `JavaMailSender` calls run on `Schedulers.boundedElastic()`, never on the Netty event loop.
- No access to the `alerting` database or alerting-service classes. Event title, channel settings/secrets and admin routes across the boundary are open: **D-16**. That's why `DeliveryResponse` has no event title yet (AC-27.1 🟡). Don't work around it in code; raise it.
- Secrets (SMTP password, Slack webhook) come from env/config, never from the repo (NFR-03). Secret settings are masked in admin and API responses via `ChannelAdapter.mask` (US-31, Should).
- Admin endpoints are **unsecured** until the auth slice (ADR-005).

## Tests

| Source set | Use | Example |
|---|---|---|
| `src/test` | Pure unit tests, no Spring | `integration.mongodb.delivery.DeliveryFilterQueryTest` |
| `src/componentTest` | `@SpringBootTest` + `@EmbeddedMongo`, `WebTestClient`; later Testcontainers RabbitMQ, GreenMail, WireMock (Slack) | `business.delivery.boundary.AdminDeliveriesComponentTest`, `integration.mongodb.delivery.MongoDeliveryRepositoryComponentTest` |

- Tests live in the package of the class under test. Seed data through the port (`DeliveryRepository.insert`), clean with the `*Document` class.

- Test names start with the AC ID: ``fun `AC-21_1 unique index rejects …`()``.
- No live SMTP or Slack in tests (NFR-02); use `ConsoleChannelAdapter` for the end-to-end proof (AC-07.2).

```bash
./gradlew :services:notification-service:test
./gradlew :services:notification-service:componentTest
./gradlew :services:notification-service:detekt     # after every Kotlin change
./gradlew :services:notification-service:check
./gradlew :services:notification-service:bootRun    # needs the infra stack (docker/docker-compose.infra.yml)
```

When endpoints, ports or env variables change, update `README.md`. After a slice, update `docs/04-implementation-status.md`.
