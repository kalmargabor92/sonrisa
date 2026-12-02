# 03 – Architecture

Input: user design decisions (2026-12-01, see `PROMPTS.md` entry 7) and `docs/02-requirements.md`. Requirement IDs (`US-xx`, `AC-xx.y`, `BL-xx`) refer to that file. Major decisions are recorded as ADRs in `docs/adr/` (index in §13). Points where this document deviates from or adds to the user's input are listed in §12.

## 1. Goals and constraints

| Driver | Consequence |
|---|---|
| POC, 24h timebox | Two services (`alerting-service`, `notification-service`, ADR-001) + simple admin SPA; no infrastructure that isn't strictly needed |
| Scale: hundreds of users, a few thousand events/day (NFR-05), designed to grow | MongoDB is the source of truth; **RabbitMQ** decouples producers from consumers, so dispatch scales horizontally (ADR-010) |
| Future multi-step delivery flows (escalation, acks, digests) | **Temporal** planned as a later improvement (ADR-011, BL-06); the POC code must not block it |
| Channels must be extensible (US-07, BL-03…05) | One `ChannelAdapter` interface; the core never knows concrete channels (ADR-008) |
| At-most-once delivery per event/rule/channel (US-21) | Idempotency comes from unique indexes, not from in-memory state |
| Sources are unreliable and rate-limited (US-16, US-17) | Each source is polled on its own, with its own health state and timeouts |
| Everything testable without live APIs (NFR-02) | Simulator source, console channel, WireMock / GreenMail / Testcontainers |

## 2. Pipeline

```mermaid
flowchart LR
    subgraph Ingestion
        SA[Source adapters<br/>USGS · GDACS · RSS · CoinGecko · Simulator] --> N[Normalizer]
        N --> ES[(Event store<br/>events)]
    end
    subgraph Matching
        ES --> RM[Rule matcher]
        RM --> DR[Dedup / rate limiter<br/>matches + cooldown]
    end
    subgraph Dispatch
        DR --> DL[(deliveries<br/>status + log<br/>source of truth)]
        DL --> OR[Outbox relay<br/>producer]
        OR --> MQ{{RabbitMQ<br/>alerting.deliveries}}
        MQ --> QE[[deliveries.email]]
        MQ --> QS[[deliveries.slack]]
        MQ --> QC[[deliveries.console]]
        QE --> W[Dispatch consumers]
        QS --> W
        QC --> W
        W --> CA[Channel adapters<br/>Email · Slack · Console]
        CA --> W
        W -->|status, attempts, error| DL
        W -.->|temporary failure| RQ[[retry wait queues<br/>1m / 5m / 15m]]
        RQ -.->|TTL expiry| MQ
    end
    DL --> ADM[Admin API / SPA]
    ES --> ADM
```

| # | Stage | Responsibility | Output | Requirements |
|---|---|---|---|---|
| 1 | **Source adapters** | Poll one external source on its own schedule (ADR-002); fetch raw items; update source health | Raw items | US-13, US-16–19, US-25, US-30 |
| 2 | **Normalizer** | Map raw items to the common `Event` shape; compute `externalId`, `severity` (ADR-004) and `contentHash` | `Event` candidates | US-13, AC-13.3 |
| 3 | **Event store** | Upsert on `(source, externalId)`. New event or changed `contentHash` → `matchState = PENDING`. Unchanged → no-op (event-level dedup) | Persisted events | US-15 |
| 4 | **Rule matcher** | For events with `matchState = PENDING`: load enabled rules of the category, evaluate conditions in memory, ignore rules created after `occurredAt` | Candidate (event, rule) pairs | US-08, US-11, US-20, AC-08.7 |
| 5 | **Dedup / rate limiter** | Insert `Match (eventId, ruleId)` (unique). Duplicate → stop. Then claim the rule's cooldown atomically → `NOTIFIED` or `SUPPRESSED_COOLDOWN` | Matches | US-10, US-21 |
| 6 | **Dispatch queue** | For `NOTIFIED` matches, insert one `Delivery` per enabled channel of the rule, `status = PENDING`, `publishedAt = null` (unique `(eventId, ruleId, channelConfigId)`). The **outbox relay** (producer) publishes `{deliveryId}` to RabbitMQ exchange `alerting.deliveries` with routing key = channel type, then sets `publishedAt` once the broker confirms (ADR-010) | Messages in per-channel queues | US-20, AC-21.1 |
| 7 | **Channel adapters** | **Consumers** (competing, manual ack, prefetch = concurrency per channel type) claim the delivery in MongoDB, build an `OutboundMessage`, call `adapter.send()`, apply the result; temporary failures go to a retry wait queue (ADR-008, ADR-010) | `DeliveryResult` | US-04, US-05, US-07, US-23 |
| 8 | **Delivery log** | The same `deliveries` document records status, attempts, attempt history and last error; the admin view reads it | Status history | US-22, US-27, US-29 |

**Every step is restartable.** Each stage reads persisted state and writes through unique indexes. A crash between stages leaves work in `PENDING` state, and it gets picked up again without creating duplicates.
- Stages 3→4 are coupled through MongoDB (`matchState = PENDING`).
- Stages 6→7 are coupled through **RabbitMQ**, with MongoDB as the source of truth. The outbox relay plus the stale-delivery sweeper make sure a message lost between Mongo and the broker is published again, and consumers skip deliveries that are already `SENT` or `FAILED`, so duplicate messages are harmless.

Inside the process, Reactor is used *within* a stage (concurrent HTTP calls, non-blocking Mongo). RabbitMQ listeners run on their own thread pool, not on Netty event loops (ADR-010).

## 3. Module / package layout

One Gradle multi-module build with two Spring Boot WebFlux applications. The full repository structure, `commons/*` modules and build conventions are in ADR-001. Inside each service, packages follow ADR-012: `business/<component>/{boundary, control, entity}` for business logic, `integration/{mongodb, rabbitmq, security, …}` for technical code.

```
services/alerting-service/       com.sonrisa.alerting
  business/
    event/                       boundary: AdminEventController, EventResponse · control: EventQueryService, EventRepository (port), Normalizer · entity: Event, EventCategory, EventFilter
    source/                      control: SourceAdapter (port), polling · entity: SourceState
    rule/                        boundary: rule API · control: RuleMatcher, cooldown · entity: AlertRule, conditions
    delivery/                    control: match, delivery request creation (outbox) · entity: Match, outbox entry
    user/                        boundary: registration, unsubscribe · control · entity: User, ChannelConfig
  integration/
    mongodb/<component>/         *Document (@Document, indexes) + Mongo*Repository implementing the port
    source/                      usgs/, gdacs/, rss/, market/, simulator/ (SourceAdapter implementations)
    rabbitmq/                    OutboxRelay, StaleDeliverySweeper (publisher side)
    security/                    Spring Security config, admin seeding (ADR-005)
services/notification-service/   com.sonrisa.notification
  business/
    delivery/                    boundary: AdminDeliveryController, DeliveryResponse · control: DeliveryQueryService, DeliveryService (claim, apply result), retry policy, DeliveryRepository (port) · entity: Delivery, DeliveryStatus, DeliveryFilter
    channel/                     control: ChannelAdapter, ChannelRegistry · entity: OutboundMessage, DeliveryResult
  integration/
    mongodb/<component>/         *Document + Mongo*Repository
    rabbitmq/                    topology (from ChannelRegistry), DeliveryConsumer, RetryRouter
    channel/                     email/, slack/, console/ – one package per adapter, the only place that knows a channel type
admin-ui/                        React + Vite + TypeScript SPA (ADR-001)
docker/docker-compose.yml        infra + both services + admin-ui (nginx)
```

Which service owns which data across the boundary (channel settings, delivery log for the admin view) is open: D-16.

Rules enforced by an architecture test (ArchUnit):
- `business..` must not depend on `integration..`, Spring Data or the Mongo driver (ADR-012).
- `business..` must not depend on `integration.channel.email|slack|console`. This makes AC-07.1 checkable automatically, not just a convention.
- Only `integration.rabbitmq` may depend on Spring AMQP. `business.channel` and `business.delivery` stay broker-agnostic, so the later move to Temporal (ADR-011) doesn't touch adapters.

## 4. Data model

MongoDB collections (ADR-001). Each `id` is an `ObjectId`; timestamps are `Instant` (UTC, NFR-04).

```mermaid
erDiagram
    USER ||--o{ CHANNEL_CONFIG : owns
    USER ||--o{ ALERT_RULE : owns
    ALERT_RULE }o--o{ CHANNEL_CONFIG : "targets (channelIds)"
    EVENT ||--o{ MATCH : "matched by"
    ALERT_RULE ||--o{ MATCH : produces
    MATCH ||--o{ DELIVERY : "one per channel"
    CHANNEL_CONFIG ||--o{ DELIVERY : "sent to"
```

| Collection | Key fields | Indexes |
|---|---|---|
| `users` – **User** | `email`, `passwordHash` (bcrypt), `role` (`USER`/`ADMIN`), `createdAt` | unique `email` |
| `channel_configs` – **ChannelConfig** | `userId`, `type` (string, e.g. `EMAIL`), `name`, `settings` (map, type-specific: `address`, `webhookUrl`…), `enabled`, `disabledReason` (`USER`/`UNSUBSCRIBED`/`INVALID`), `unsubscribeToken`, `createdAt` | `userId`; unique `unsubscribeToken` |
| `alert_rules` – **AlertRule** | `userId`, `name`, `category`, `condition` (typed per category, US-08), `minSeverity?`, `channelIds[]`, `cooldown`, `enabled`, `createdAt`, `lastFiredAt` | `(category, enabled)`; `userId` |
| `events` – **Event** | `source`, `externalId`, `category`, `title`, `summary`, `severity`, `location {lat, lon}?`, `url`, `attributes` (normalized: `magnitude`, `symbol`, `changePct`, `windowMinutes`…), `raw` (original payload), `contentHash`, `occurredAt`, `fetchedAt`, `updatedAt`, `matchState` (`PENDING`/`DONE`) | **unique `(source, externalId)`**; `occurredAt desc`; `(category, occurredAt)`; `matchState` |
| `matches` – **Match** | `eventId`, `ruleId`, `userId`, `status` (`PENDING`/`NOTIFIED`/`SUPPRESSED_COOLDOWN`), `matchedAt` | **unique `(eventId, ruleId)`** |
| `deliveries` – **Delivery** | `matchId`, `eventId`, `ruleId`, `userId`, `channelConfigId`, `channelType`, `status` (`PENDING`/`SENT`/`FAILED`), `attempts`, `publishedAt`, `lockedUntil` (consumer claim lease), `lastError`, `attemptLog[] {at, outcome, error}`, `createdAt`, `sentAt` | **unique `(eventId, ruleId, channelConfigId)`**; `(status, publishedAt)` (relay + sweeper); `(status, createdAt desc)`; `channelType` |
| `source_states` – *added* | `sourceId`, `enabled`, `pollInterval`, `lastSuccessAt`, `lastErrorAt`, `lastError`, `consecutiveErrors` | unique `sourceId` |
| `price_ticks` – *added* | `symbol`, `price`, `at` | `(symbol, at)`; TTL 48h |

Notes:
- **ChannelConfig** is what `02-requirements.md` calls *Channel*. `type` is a **string, not an enum**, so adding a channel type doesn't require editing a shared enum (ADR-008).
- **Match** records *why* a rule fired or was suppressed. This answers the support question "why didn't I get an alert?" (US-27) and is the natural place for BL-01 later.
- **Delivery** is the source of truth and the delivery-log entry. RabbitMQ only carries a *claim check* `{deliveryId, channelType, attempt}`, so secrets and personal data never sit in the broker, and the admin view queries MongoDB (ADR-010).
- `source_states` (US-25, US-30) and `price_ticks` (US-17, ADR-009) are not in the user's list but are needed by the requirements. See §12.
- No multi-document transactions are needed: every step is a single-document atomic operation (`insert` with a unique index, `findOneAndUpdate`). So MongoDB can run as a single node.

## 5. Channel adapter contract

The full rationale is in ADR-008. The channel receives one **`OutboundMessage` = recipient + notification**. That is how the user's "Event = recipient + notification" is modelled; the name `Event` is kept for source events (see §12).

```kotlin
interface ChannelAdapter {
    /** Unique key stored in ChannelConfig.type, e.g. "EMAIL". */
    val type: String

    /** Validates the type-specific settings before a ChannelConfig is saved (AC-07.3). */
    fun validate(settings: Map<String, String>): List<FieldError>

    /** Hides secrets in API/admin responses (US-31). */
    fun mask(settings: Map<String, String>): Map<String, String> = settings

    /** Sends one message; must not throw – every outcome is a DeliveryResult. */
    fun send(message: OutboundMessage): Mono<DeliveryResult>
}

data class OutboundMessage(
    val deliveryId: String,
    val recipient: Recipient,
    val notification: Notification,
)

data class Recipient(
    val userId: String,
    val channelConfigId: String,
    val settings: Map<String, String>,     // e.g. address, webhookUrl
)

data class Notification(                   // channel-neutral content (AC-07.4)
    val eventId: String,
    val category: String,
    val title: String,
    val summary: String?,
    val severity: Severity,
    val occurredAt: Instant,
    val location: GeoPoint?,
    val sourceName: String,
    val sourceUrl: String?,
    val ruleName: String,
    val unsubscribeUrl: String,
    val test: Boolean = false,             // US-06
)

sealed interface DeliveryResult {
    data class Sent(val providerMessageId: String? = null) : DeliveryResult
    data class TemporaryFailure(val reason: String, val retryAfter: Duration? = null) : DeliveryResult
    data class PermanentFailure(val reason: String) : DeliveryResult
}

@Component
class ChannelRegistry(adapters: List<ChannelAdapter>) {
    private val byType: Map<String, ChannelAdapter> = adapters.associateBy { it.type }

    init {
        require(byType.size == adapters.size) { "Duplicate ChannelAdapter type" }
    }

    fun find(type: String): ChannelAdapter? = byType[type]   // null → "unsupported channel type" (AC-07.7)
    fun types(): Set<String> = byType.keys
}
```

### Proof: adding a channel = one class + one config entry

**1. One class** (`channel/console/ConsoleChannelAdapter.kt`):

```kotlin
@Component
@ConditionalOnProperty(prefix = "alerting.channels.console", name = ["enabled"], havingValue = "true")
class ConsoleChannelAdapter : ChannelAdapter {
    private val log = LoggerFactory.getLogger(javaClass)

    override val type = "CONSOLE"

    override fun validate(settings: Map<String, String>) = emptyList<FieldError>()

    override fun send(message: OutboundMessage): Mono<DeliveryResult> = Mono.fromCallable {
        val n = message.notification
        log.info("[ALERT] user={} {} {} – {}", message.recipient.userId, n.severity, n.category, n.title)
        DeliveryResult.Sent()
    }
}
```

**2. One config entry** (`application.properties` of notification-service):

```properties
alerting.channels.console.enabled=true
```

Nothing else changes. Spring injects the new bean into `ChannelRegistry`; the messaging topology declares `deliveries.console` and binds it with routing key `CONSOLE` automatically; `POST /api/channels` accepts `type: "CONSOLE"`; and the consumers, retry and delivery log handle it like any other channel. The console adapter also runs in the e2e test for AC-07.2, and in the dev profile, where it gives a no-setup demo channel. A `WEBHOOK` adapter (BL-05) would be the same amount of work, plus an HTTP call and host validation.

### Channel implementations (POC)

| Adapter | Transport | Error classification |
|---|---|---|
| `EMAIL` | SMTP via Spring Mail. `JavaMailSender` blocks, so it's wrapped in `Mono.fromCallable(...).subscribeOn(Schedulers.boundedElastic())` | SMTP 4xx / connection error → temporary; 5xx → permanent |
| `SLACK` | `WebClient` POST to the Incoming Webhook URL (ADR-007) | 2xx → sent; 429 → temporary with `Retry-After`; 5xx / timeout → temporary; 400/403/404/410 → permanent |
| `CONSOLE` | Log line | always sent |

## 6. Data sources

| Domain | Source | Adapter | Scope | Polling | External ID | Severity |
|---|---|---|---|---|---|---|
| Natural disasters | USGS earthquake GeoJSON feed | `UsgsSourceAdapter` | Must | 2 min | USGS feature `id` | magnitude bands (AC-13.3) |
| Natural disasters | GDACS feed | `GdacsSourceAdapter` | Could | 5 min | GDACS event id + episode *(verify field names)* | alert level Green/Orange/Red (AC-19.1) |
| News | RSS feeds (configured list) | `RssSourceAdapter` | Could | 5 min | `guid`, else `sha256(link)` | `MEDIUM` default (no source severity) |
| Markets | CoinGecko simple price *(verify quota)* | `MarketSourceAdapter` | Should | 1–5 min | `symbol:window:bucketStart` (ADR-009) | by `|changePct|` (ADR-004) |
| Any (test/demo) | Simulator | `SimulatorSource` (admin endpoint, push into the normalizer) | Must | on demand | random UUID | given in the request |

```kotlin
interface SourceAdapter {
    val id: String                         // "USGS", "GDACS", …
    val category: String
    val defaultInterval: Duration
    fun fetch(): Flux<RawItem>             // one poll; errors are counted in source_states (US-16)
}
```

The scheduler runs one `Flux.interval` per enabled source. Each poll has its own timeout (NFR-06) and its own error handling, so one failing source never stops the others (AC-16.1).

## 7. Key flows

### 7.1 Event to notification (happy path)

```mermaid
sequenceDiagram
    participant S as Scheduler
    participant U as UsgsSourceAdapter
    participant N as Normalizer
    participant E as events
    participant M as RuleMatcher
    participant X as matches / alert_rules
    participant D as deliveries
    participant R as OutboxRelay
    participant Q as RabbitMQ
    participant W as DeliveryConsumer
    participant C as ChannelAdapter

    S->>U: poll (every 2 min)
    U->>N: RawItem(us7000abcd, mag 6.4)
    N->>E: upsert (USGS, us7000abcd), contentHash changed → matchState=PENDING
    M->>E: claim PENDING events
    M->>M: evaluate enabled EARTHQUAKE rules
    M->>X: insert Match(event, rule) [unique]
    M->>X: claim cooldown (findOneAndUpdate lastFiredAt)
    M->>D: insert Delivery per channel, status=PENDING, publishedAt=null [unique]
    M->>E: matchState=DONE
    R->>D: find unpublished PENDING
    R->>Q: publish {deliveryId} → alerting.deliveries (key=SLACK)
    Q-->>R: publisher confirm
    R->>D: publishedAt=now
    Q->>W: deliver from deliveries.slack
    W->>D: claim (status=PENDING, lockedUntil < now → now+60s)
    W->>C: send(OutboundMessage)
    C-->>W: DeliveryResult.Sent
    W->>D: status=SENT, attempts=1, sentAt
    W->>Q: ack
```

### 7.2 Event update (I-6, AC-15.2/15.3)

The USGS feed revises the magnitude from 5.8 to 6.1, so the `contentHash` changes, the event is set back to `matchState = PENDING`, and rules are evaluated again. The rule `≥ 6.0` now matches, so a `Match` is inserted and a delivery is created. A later revision to 6.3 tries to insert the same `Match`, gets a duplicate key, and stops. Result: exactly one alert.

### 7.3 Cooldown (US-10)

Once a `Match` is inserted, the matcher runs:
`findOneAndUpdate({_id: ruleId, $or: [{lastFiredAt: null}, {lastFiredAt: {$lt: now - cooldown}}]}, {$set: {lastFiredAt: now}})`.
If a document comes back, the match is `NOTIFIED`. If not, it's `SUPPRESSED_COOLDOWN` and no deliveries are created. This is atomic, so two concurrent matches can't both pass.

The order matters: insert the `Match` first, then claim the cooldown. The other way round, a duplicate event would push `lastFiredAt` forward without sending anything.

### 7.4 Delivery state machine (US-22, US-23, US-29)

```mermaid
stateDiagram-v2
    [*] --> PENDING: match NOTIFIED (outbox: publishedAt = null)
    PENDING --> PENDING: published by relay → consumed
    PENDING --> SENT: Sent
    PENDING --> PENDING: TemporaryFailure & attempts < 3<br/>→ retry wait queue 1m / 5m / 15m (Retry-After rounded up)
    PENDING --> FAILED: PermanentFailure
    PENDING --> FAILED: TemporaryFailure & attempts = 3
    FAILED --> PENDING: admin retry (US-29) → publishedAt = null → relay republishes
    SENT --> [*]
```

The consumer claims a delivery with
`findOneAndUpdate({_id, status: PENDING, lockedUntil < now}, {$set: {lockedUntil: now + 60s}})`.
If nothing comes back (already `SENT`/`FAILED`, or another consumer holds the lease), it acks and drops the message. Duplicate or republished messages are therefore harmless.

If the process crashes while sending, the message isn't acked, so RabbitMQ redelivers it, and the lease expires. That can mean **at-least-once *attempts***, which is unavoidable with external APIs. But each `(event, rule, channel)` gets at most one *Delivery* (AC-21.1). See §12 (D-8).

### 7.6 Messaging topology and guarantees (ADR-010)

| Element | Name | Notes |
|---|---|---|
| Exchange | `alerting.deliveries` (direct, durable) | Routing key = `ChannelAdapter.type` |
| Work queues | `deliveries.<type>` (one per registered adapter) | Declared at startup from `ChannelRegistry`; durable; prefetch per type (Slack 1–2, email 5, console 10) |
| Retry wait queues | `deliveries.retry.1m`, `.5m`, `.15m` | No consumers; message TTL; dead-letter back to `alerting.deliveries`, keeping the routing key |
| Dead-letter queue | `deliveries.dlq` | Poison messages only (unparseable, unknown `deliveryId`) |
| Message | `{deliveryId, channelType, attempt}` JSON, persistent | Claim check: no secrets or personal data in the broker |

| Failure | Recovery |
|---|---|
| Crash after the Mongo insert, before publish | The relay finds `publishedAt = null` and publishes |
| Publish not confirmed | Retried by the relay; `publishedAt` stays null |
| Message lost or broker data lost | The sweeper republishes `PENDING` deliveries with `publishedAt` older than 20 min |
| Duplicate message | The consumer's claim fails → ack and skip |
| Consumer crash mid-send | No ack → RabbitMQ redelivers; the lease prevents parallel sends |
| RabbitMQ down | Deliveries pile up as `PENDING` in Mongo; the relay resumes when the broker is back; ingestion and matching keep working |

### 7.7 Scaling

The same image runs with role profiles, so the parts can be scaled on their own:

| Role | Instances | Why |
|---|---|---|
| `api` (REST + admin) | 1..n | Stateless |
| `ingest` (source polling) | **1** (or a Mongo lease per source) | Avoids polling twice and burning API quotas; duplicates would be harmless anyway (dedup) |
| `match` (rule matcher + outbox relay) | 1..n | Events are claimed atomically from `matchState = PENDING`; deliveries inserted idempotently |
| `dispatch` (RabbitMQ consumers) | 1..n | Competing consumers per channel queue |

In the POC, all roles run in one process.

### 7.5 Unsubscribe (US-24)

Every `ChannelConfig` has a random 128-bit `unsubscribeToken`, and the notification carries `GET /unsubscribe/{token}`. The token is stored rather than HMAC-signed, so it can be checked against the database (AC-24.5) and replaced if it leaks. See §12 for the problem with email link scanners.

## 8. API surface (sketch)

| Method & path | Role | Story |
|---|---|---|
| `POST /api/auth/register` | public | US-03 |
| `GET /api/auth/me` | USER | US-01 |
| `GET/POST/PUT/DELETE /api/channels[/{id}]` | USER | US-04, US-05 |
| `POST /api/channels/{id}/test` | USER | US-06 |
| `GET/POST/PUT/DELETE /api/rules[/{id}]`, `PATCH /api/rules/{id}/enabled` | USER | US-08, US-09 |
| `GET /unsubscribe/{token}` (+ `POST`, see §12) | public (token) | US-24 |
| `GET /api/admin/sources`, `PATCH /api/admin/sources/{id}` | ADMIN | US-25, US-30 |
| `GET /api/admin/events[/{id}]` | ADMIN | US-26 |
| `POST /api/admin/simulator/events` | ADMIN | US-14 |
| `GET /api/admin/rules` | ADMIN | admin view (POC) |
| `GET /api/admin/deliveries`, `POST /api/admin/deliveries/{id}/resend` (notification-service, :8081) | ADMIN | US-27, US-29 |
| `GET /api/admin/users[/{id}]` | ADMIN | US-28 |

All list endpoints are paginated (default 50, AC-26.1). Channel `settings` are always returned through `adapter.mask()` (US-31).

## 9. Deployment (local / POC)

`docker compose up` (NFR-01):

| Service | Image | Ports | Purpose |
|---|---|---|---|
| `mongo` | `mongo` (pinned major) | 27017 | Database |
| `rabbitmq` | `rabbitmq:<version>-management` | 5672 AMQP, 15672 UI | Dispatch queues (ADR-010) |
| `mailpit` | `axllent/mailpit` | 1025 SMTP, 8025 UI | Catches all outgoing email (ADR-006) |
| `alerting-service` | built by Gradle (`common.app-conventions`) | 8080 | API, admin API, ingest, matching, outbox |
| `notification-service` | built by Gradle (`common.app-conventions`) | 8081 | Delivery consumers, channel adapters, delivery log |
| `prometheus`, `grafana` | pinned images, config in `docker/` | 9090, 3000 | Metrics (`commons/observability`) |
| `admin-ui` | nginx serving the built SPA, proxies `/api` by path prefix to the services (D-16) | 4200 | Admin view (same origin → no CORS) |

Infra only (for `bootRun` against local services): `docker compose -f docker-compose.infra.yml up -d` from `docker/` (ADR-001 Commands).

Configuration comes from environment variables: `MONGODB_URI`, `RABBITMQ_HOST` / `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD`, `SMTP_*`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `PUBLIC_BASE_URL` (for unsubscribe links), `COINGECKO_API_KEY?` (NFR-03). There are no secrets in the repo.

## 10. Testing strategy

| Level | Tooling | Covers |
|---|---|---|
| Unit | JUnit 5, Kotest assertions, `StepVerifier` | Normalizers (with recorded fixtures, AC-13.4), condition evaluation, severity mapping, retry policy, error classification |
| Integration | Testcontainers MongoDB | Unique indexes and idempotency (US-15, US-21), cooldown atomicity, delivery claiming |
| Messaging | Testcontainers RabbitMQ | Topology declaration per adapter, outbox relay, retry via wait queues, duplicate message skipped, sweeper republish |
| HTTP stubs | WireMock | USGS / CoinGecko / Slack responses incl. 429, 5xx, malformed JSON (US-16, US-23) |
| Email | GreenMail (in-JVM SMTP) | Email content and unsubscribe link (AC-04.3, AC-24.1) |
| E2E | Simulator source → console channel | The whole pipeline without external services (AC-07.2, AC-14.1) |
| Architecture | ArchUnit | Core doesn't depend on concrete channels (AC-07.1); only `messaging` depends on Spring AMQP |

Test names start with the AC ID, e.g. ``fun `AC-21_1 re-poll does not create a second delivery`()``.

## 11. Security notes

- Spring Security WebFlux with HTTP Basic, bcrypt, roles `USER`/`ADMIN`, and the admin seeded from environment variables (ADR-005).
- Slack webhook host allow-list `hooks.slack.com` prevents the server being used to call arbitrary hosts (AC-05.2).
- Secrets are masked in API responses, logs and `lastError` (US-31).
- Unsubscribe tokens are random and unique; an unknown token gets a neutral response (AC-24.5).

## 12. Deviations from user input, additions, open points

| # | Topic | What and why | Status |
|---|---|---|---|
| D-1 | "Event = recipient + notification" | Modelled as **`OutboundMessage(recipient, notification)`**. `Event` already means the source event in the pipeline and data model; using the same name for the channel input would be confusing | Proposed – please confirm |
| D-2 | `send(events)` (plural) | The contract is **`send(message): Mono<DeliveryResult>`**, one message per call. Batching at channel level would make per-message status, retry and the delivery log harder. Combining (BL-01) can later build *one* notification for several rules without changing the interface | Proposed – please confirm |
| D-3 | Dedup position | The user's pipeline has one "Dedup / rate limiter" step after the matcher. Dedup is actually needed at **three** points: event (store upsert), match (`(eventId, ruleId)`), delivery (`(eventId, ruleId, channelConfigId)`). The matcher step keeps the match-level dedup + cooldown, as in the user's pipeline | Added |
| D-4 | Dispatch queue vs delivery log | ~~One `deliveries` collection as queue + log (ADR-003)~~ → **RabbitMQ is the queue; MongoDB `deliveries` stays the source of truth and the log** (ADR-010) | Changed by user (2026-12-01) |
| D-5 | Extra collections | `source_states` (needed by US-25/US-30) and `price_ticks` (needed by US-17) are not in the user's data model | Added |
| D-6 | Market movement detection | The adapter emits movement events for **fixed windows (15 / 60 / 1440 min)** (ADR-009). This **changes US-08**: `windowMinutes` becomes one of those values instead of a free number | Needs a requirements update if accepted |
| D-7 | Unsubscribe via `GET` | Email security scanners often *pre-fetch* links, which would unsubscribe users without them clicking. Proposal: `GET` shows a confirmation page with one button, and `POST` unsubscribes. This adjusts AC-24.3 ("opens the link → disabled") | Needs a requirements update if accepted |
| D-8 | Crash during send | A crash after the provider accepted a message but before ack / `SENT` means it gets sent again. At most one *Delivery* is guaranteed, not exactly one *provider message*. This is acceptable for a POC; documented in ADR-010 | Known limitation |
| D-9 | Kotlin + Reactor | Spring recommends coroutines for Kotlin; Reactor (`Mono`/`Flux`) is used as requested. ADR-001 notes coroutines as an alternative | Accepted (user choice) |
| D-10 | Admin UI: Angular or React | **React + Vite + TypeScript** chosen (ADR-001): less boilerplate for a handful of read-only tables. Angular is equally viable | Proposed – please confirm |
| D-12 | RabbitMQ needs an outbox | Writing to Mongo and publishing to RabbitMQ are two systems (dual write). Solved with an outbox relay (`publishedAt`) plus a sweeper instead of publishing straight from the matcher | Added |
| D-13 | Reactor vs RabbitMQ client | Spring AMQP (blocking listener threads, off the event loop) chosen over `reactor-rabbitmq` (maintenance status *verify*) | Proposed |
| D-14 | Temporal | Future only (ADR-011, BL-06). Needs its own SQL/Cassandra persistence (*verify*), not MongoDB. POC constraint: `ChannelAdapter`/`DeliveryResult` stay free of broker types | Future |
| D-15 | Requirements conflict | `02-requirements.md` §10 listed "message broker as internal infrastructure" as Won't and NFR-05 said "single instance". Both updated to match ADR-010 | Fixed |
| D-16 | Two applications (ADR-001) | The split into `alerting-service` and `notification-service` with a database per service breaks ADR-010's assumption that the consumer reads the event and channel settings from the same MongoDB. **Decided (user, 2026-12-02): RabbitMQ with the full message.** The outbox entry (`delivery_requests`) carries notification text + channel settings; notification-service stores it in its own `deliveries` (so resend works without alerting-service) and serves `/api/admin/deliveries` on port 8081. Deviation from ADR-010's claim check, see the note there | Decided (user) |
| D-17 | POC scope cuts (user, 2026-12-02) | To save time and money the POC doesn't implement everything: **no rule CRUD API** (US-08/US-09 endpoints and their validation AC-08.2–08.6, AC-09.1, AC-09.3, AC-09.4), **channels are model + persistence only** (no channel API, US-04–06), user management stays limited to register + read-only admin views (§10 of `02-requirements.md`). Rules are inserted through `RuleRepository` (tests, seed data). Full list: `04-implementation-status.md` → *POC scope cuts* | Accepted (user) |
| D-18 | Matcher crash window | The matcher inserts the `Match` (unique `(eventId, ruleId)`) and then claims the cooldown and sets the status. A crash in between leaves a `PENDING` match; re-evaluation hits the unique index and skips it, so that alert is lost. A sweeper for old `PENDING` matches would close it, together with delivery creation (D-16) | Known limitation |
| D-19 | Slack (US-05, AC-24.2, AC-31.x) | **TODO – skipped due to token price and time** (user, 2026-12-02). No Slack adapter, no Block Kit formatting. The adapter contract (ADR-008) and per-type queues are ready for it: a `SlackChannelAdapter` in `integration.channel.slack` is the whole change | Skipped (user) |
| D-20 | Event sources | **Cut for time and money** (user, 2026-12-02): USGS (US-13), RSS news ingest (US-18) and simulated market ingest (US-17). The admin simulator (US-14) is the only source; rule matching for MARKET/NEWS stays implemented and tested | Cut (user) |
| D-21 | Retries with backoff (US-23) | Not requested in this slice. A temporary failure becomes `FAILED` after one attempt; the RabbitMQ listener retries only infrastructure errors (3 attempts, then DLQ). Manual resend (US-29) is the recovery path | Cut (POC) |
| D-22 | Unsubscribe via `GET` | `GET /unsubscribe/{token}` disables the channel directly (no `POST` confirm page). Mail link scanners that prefetch URLs could unsubscribe a user; acceptable for the POC | Known limitation |
| D-23 | `CONSOLE` channel | Walking-skeleton adapter kept, off by default (`alerting.channels.console.enabled`); used by component tests as a channel that always succeeds | Added |
| D-11 | Dedup ADR | Dedup is covered in §2/§4/§7 rather than in its own ADR, because the user removed it from the candidate list | Following user input |

## 13. ADR index

| ADR | Title | Status |
|---|---|---|
| [ADR-001](adr/ADR-001-stack.md) | Technology stack, repository structure, build conventions | Accepted |
| [ADR-002](adr/ADR-002-polling-vs-push.md) | Polling vs push for sources | Accepted |
| [ADR-003](adr/ADR-003-queue.md) | Dispatch queue: MongoDB job collection, not Kafka | **Superseded by ADR-010** |
| [ADR-004](adr/ADR-004-importance-model.md) | The "importance" model | Accepted |
| [ADR-005](adr/ADR-005-admin-auth.md) | Authentication and seeded admin | Accepted |
| [ADR-006](adr/ADR-006-email-dev.md) | Email in development: Mailpit | Accepted |
| [ADR-007](adr/ADR-007-slack.md) | Slack: Incoming Webhooks vs bot token | Accepted |
| [ADR-008](adr/ADR-008-channel-adapter-contract.md) | Channel adapter contract | Proposed |
| [ADR-009](adr/ADR-009-market-movement-detection.md) | Market movement detection | Proposed |
| [ADR-010](adr/ADR-010-rabbitmq-dispatch.md) | Dispatch via RabbitMQ (producer → queue → consumer) | Accepted |
| [ADR-011](adr/ADR-011-temporal-future.md) | Temporal for durable delivery workflows | Proposed (future) |
| [ADR-012](adr/ADR-012-package-structure.md) | Package structure: `business` (boundary / control / entity) and `integration` | Accepted |

*Accepted* = the user gave the direction, and the ADR records the rationale. *Proposed* = added by the AI and waiting for user review.
