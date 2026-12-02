# CLAUDE.md – alerting-service

Service-specific guidance. The root `CLAUDE.md` (Rule #1 `PROMPTS.md`, working rules, engineering conventions) and `docs/adr/ADR-001-stack.md` still apply and win on conflict.

## Role

Producer side of the pipeline (`docs/03-architecture.md` §2): users, auth, channel configs, rules, sources (polling), events, matching, admin API. It publishes delivery requests to RabbitMQ through the outbox (ADR-010). It never sends a notification itself.

| | |
|---|---|
| Gradle path | `:services:alerting-service` |
| Main class | `com.sonrisa.alerting.AlertingServiceApplicationKt` |
| Port | 8080 |
| MongoDB database | `alerting` (`MONGODB_URI`, default `mongodb://localhost:27017/alerting`) |
| Config | `src/main/resources/application.properties` (no YAML) |

## Packages (`com.sonrisa.alerting`, ADR-012, 03 §3)

`business/<component>/{boundary, control, entity}` for business logic, `integration/…` for technical code. `integration` → `business`, never the other way.

| Package | Content | Status |
|---|---|---|
| `business/event/boundary` | `AdminEventController` (`GET /api/admin/events`), `EventResponse` | Implemented (slice 1) |
| `business/event/control` | `EventQueryService`, `EventRepository` (port, incl. `findPendingMatch` / `markMatched`) | Implemented (slices 1–2) |
| `business/event/entity` | `Event`, `EventCategory`, `Severity`, `GeoPoint`, `EventAttributes`, `MatchState`, `EventFilter` | Implemented (slices 1–2) |
| `business/user/boundary` | `RegistrationController` (`POST /api/auth/register`), `AdminUserController` (`GET /api/admin/users[/{id}]`), DTOs | Implemented (slice 2) |
| `business/user/control` | `UserService` (US-03), `AdminUserQueryService` (US-28), ports `UserRepository`, `PasswordHasher` | Implemented (slice 2) |
| `business/user/entity` | `User`, `Role` | Implemented (slice 2) |
| `business/channel` | `ChannelConfig`, `DisabledReason`, `ChannelConfigRepository` port. **Model only, no API (POC cut)** | Implemented (slice 2) |
| `business/rule` | `AlertRule`, sealed `RuleCondition` (`EarthquakeCondition`, `MarketCondition`, `NewsCondition`), `RuleRepository` port with `claimCooldown`. **No rule API (POC cut)** | Implemented (slice 2) |
| `business/match` | `RuleMatcher` (pure), `GeoDistance`, `MatchService`, `MatchingScheduler`, `Match`, `MatchRepository` port | Implemented (slice 2) |
| `integration/mongodb/{event,user,channel,rule,match}` | `*Document` (indexes) + `Mongo*Repository` per port | Implemented (slices 1–2) |
| `integration/security` | `BcryptPasswordHasher` (slice 2); Spring Security config, admin seeding (ADR-005) | 🟡 |
| `business/source`, `integration/source/<type>` | `SourceAdapter` port; `usgs/`, `gdacs/`, `rss/`, `market/`, `simulator/` | ⬜ |
| `business/delivery` | Delivery request creation from `NOTIFIED` matches (outbox) – blocked by D-16 | ⬜ |
| `integration/rabbitmq` | `OutboxRelay`, `StaleDeliverySweeper` (publisher side) | ⬜ |

Current coverage per AC: `docs/04-implementation-status.md`.

## Rules for this service

- `business` must not import `integration`, Spring Data, the Mongo driver or Spring AMQP. Persistence goes through a port in `control` (e.g. `EventRepository`) implemented in `integration/mongodb` (ArchUnit, ADR-012).
- Entities have no persistence annotations; `@Document` and indexes are on the `*Document` class. Mongo field names in queries refer to the document.
- No dependency on concrete channels (those live in notification-service). Only `integration/rabbitmq` may depend on Spring AMQP.
- Dedup is enforced by MongoDB unique indexes, not by code checks: `events (source, externalId)` (AC-15.1), `matches (eventId, ruleId)` (AC-15.3), `users.email` (AC-03.2). `insertIfAbsent` ports return empty on a duplicate.
- POC scope cuts (D-17, `docs/04-implementation-status.md`): no rule CRUD, channels model only. Don't add these APIs without the user asking.
- Cooldown is one conditional Mongo update (`claimCooldown`), never read-then-write. Index creation relies on `spring.data.mongodb.auto-index-creation=true`.
- No direct access to the `notification` database or to notification-service classes. What crosses the boundary (message contract, channel secrets, delivery log for the admin view) is open: **D-16**. Don't decide it in code; raise it.
- Source polling uses `WebClient` with per-call timeouts (NFR-06); tests use WireMock or the simulator, never live APIs (NFR-02).
- Blocking calls (bcrypt) on `Schedulers.boundedElastic()`.
- Admin endpoints are **unsecured** until the auth slice (ADR-005, US-02). Don't add new admin endpoints without noting that.
- Paging through `commons/web` `PageQuery` (default 50, max 100) and `ReactiveMongoOperations.findPage` from `commons/mongo-reactive`.

## Tests

| Source set | Use | Example |
|---|---|---|
| `src/test` | Pure unit tests, no Spring | `business.match.control.RuleMatcherTest`, `integration.mongodb.event.EventFilterQueryTest` |
| `src/componentTest` | `@SpringBootTest` + `@EmbeddedMongo`, `WebTestClient` | `business.event.boundary.AdminEventsComponentTest`, `integration.mongodb.event.MongoEventRepositoryComponentTest` |

- Tests live in the package of the class under test. Seed data through the port (`EventRepository.insert`), clean with the `*Document` class.

- Test names start with the AC ID: ``fun `AC-26_1 lists 120 events newest first 50 per page`()``.
- Clean the collections in `@BeforeEach`; the embedded MongoDB is shared per JVM.
- Every `@SpringBootTest` sets `alerting.matching.enabled=false`. Spring caches contexts, so a context with the scheduler on would keep matching in the background and race other tests. Drive matching through `MatchService` with explicit timestamps.

```bash
./gradlew :services:alerting-service:test
./gradlew :services:alerting-service:componentTest
./gradlew :services:alerting-service:detekt     # after every Kotlin change
./gradlew :services:alerting-service:check
./gradlew :services:alerting-service:bootRun    # needs the infra stack (docker/docker-compose.infra.yml)
```

When endpoints, ports or env variables change, update `README.md`. After a slice, update `docs/04-implementation-status.md`.
