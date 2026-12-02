# 04 – Implementation status

Which user stories (tickets in `02-requirements.md`) and NFRs the code covers. Updated after every implementation slice.

- **Slices:** 1 – Gradle architecture + one endpoint per application (`PROMPTS.md` entry 13); 2 – rules and data model: users, persistence, real matcher (`PROMPTS.md` entry 21); 3/4 – email delivery end to end + admin view (`PROMPTS.md` entry 22)
- **Build status:** ⚠️ **slices 3/4 not compiled, tests not run yet.** Gradle couldn't run in the agent sandbox, and `npm install` wasn't run for `admin-ui`. Everything below marked ✅ means "implemented and covered by a written test", not "verified green". Tests named `*Rabbit*`/`OutboxRelay*`/`DeliveryFlow*` need Docker (Testcontainers) and are skipped without it.

- **Review status:** no human developer review yet (24h cap); AI review findings in `05-code-review.md`, production gaps and DevOps in `06-developer-notes.md`

Legend: ✅ covered · 🟡 partly covered · ⬜ not started · ⏭ skipped / cut (user decision)

## Summary

| Status | Stories |
|---|---|
| ✅ | US-01, US-03, US-11, US-14, US-21, US-22, US-28, US-29 |
| 🟡 | US-02, US-04, US-07, US-08, US-09, US-10, US-15, US-17, US-18, US-20, US-24, US-25, US-26, US-27, US-31 |
| ⏭ | US-05 Slack (**TODO, skipped due to token price and time**), US-13 USGS, ingest of US-17/US-18, US-23 retries with backoff |
| ⬜ | US-06, US-12, US-16, US-19, US-30, BL-01–06 |

## POC scope cuts

This is a POC, not a production-ready solution. These parts are **deliberately not implemented** (user decisions, 2026-12-02, `PROMPTS.md` entries 21 and 22; D-17, D-19–D-21 in `03-architecture.md` §12):

| Cut | Affected ACs | What exists instead |
|---|---|---|
| **TODO – Slack channel: skipped due to token price and time** | US-05, AC-24.2, AC-31.1, AC-31.2 | Adapter contract + per-type queues are ready; a Slack adapter is one new class in `integration.channel.slack` (D-19) |
| **Sources: USGS, RSS news, simulated market ingest cut for time and money** | US-13, ingest of US-17 and US-18, US-16, US-30 | Admin simulator (US-14) is the only source. MARKET/NEWS matching stays implemented and tested (D-20) |
| No retries with backoff | US-23 | Temporary failure → `FAILED` after one attempt; manual resend (US-29). Listener retries only infrastructure errors, then DLQ (D-21) |
| **No rule CRUD API** | AC-08.1–08.6, AC-09.1, AC-09.3, AC-09.4, AC-02.3 | `RuleRepository`; demo rule via `ALERTING_DEMO_ENABLED=true`; read-only `GET /api/admin/rules` |
| **No channel API** (create, list, validate on save, re-enable) | AC-04.1, AC-04.2, AC-07.3 (on save), AC-07.7 (on save), AC-24.6, US-06 | Demo EMAIL channel via `ALERTING_DEMO_ENABLED=true`. Adapters validate at send time instead: invalid settings / unknown type → `FAILED` with a clear error |
| User management limited to register + read-only admin views | AC-03.4, AC-28.3 | `POST /api/auth/register`, `GET /api/admin/users[/{id}]` |
| Event detail with raw payload | AC-26.3 | Event list only; raw payloads come with real sources |
| Delivery list time-range filter | AC-27.2 (second half) | Status + channel type filters |
| Matcher crash window, outbox sweeper | – | Known limitation D-18; the outbox relay re-publishes unpublished entries on every run |

## Stories touched by slices 3/4

alerting-service = `A`, notification-service = `N`. Test class names without package.

| Story | AC | Status | Implementation | Test | Gap |
|---|---|---|---|---|---|
| US-01 Log in | AC-01.1 | ✅ | A: HTTP Basic against `users` (`SecurityConfiguration`), `GET /api/auth/me` | A `SecurityComponentTest` › `AC-01_1 …` | – |
| | AC-01.2 | ✅ | Same empty `401` for wrong password and unknown email, no `WWW-Authenticate` | A `SecurityComponentTest` › `AC-01_2 …` | – |
| | AC-01.3 | ✅ | Everything except register / unsubscribe / health needs authentication | A `SecurityComponentTest` › `AC-01_3 …`; N `AdminDeliveriesComponentTest` › `AC-01_3 …` | – |
| | AC-01.4 | ✅ | bcrypt (`BcryptPasswordHasher`, shared `PasswordEncoder`) | `RegistrationComponentTest` › `AC-03_1 …` (`$2a$` hash) | – |
| US-02 Roles | AC-02.1, AC-02.2 | ✅ | `/api/admin/**` → `ADMIN` in both services. N knows only the admin from `ADMIN_EMAIL` / `ADMIN_PASSWORD` | A `SecurityComponentTest` › `AC-02_1/2 …`; N `AdminDeliveriesComponentTest` › `AC-02_1 …` | – |
| | AC-02.3 | ⏭ | – | – | No rule API |
| | AC-02.4 | ✅ | `AdminSeeder` → `UserService.seedAdmin`: only if no ADMIN exists; blank env → warning, nothing seeded | A `AdminSeedComponentTest` › `AC-02_4 …` (2 tests) | – |
| US-04 Email | AC-04.3 | ✅ | N: `EmailFormatter` + `EmailChannelAdapter` (`JavaMailSender` on `boundedElastic`), Mailpit locally | N `EmailFormatterTest` › `AC-04_3 …` (3), `DeliveryFlowComponentTest` › `AC-04_3 …` | Screenshot of a received email: manual (README §3) |
| | AC-04.1, AC-04.2 | ⏭ | – | – | No channel API |
| US-07 Adapters | AC-07.1 | 🟡 | N: `ChannelAdapter` beans collected by `ChannelRegistry`, no central list | N `ChannelRegistryTest` › `AC-07_1 …` | ArchUnit rule not added; extensibility diff is slice 8 |
| | AC-07.2 | ✅ | Test-only `TEST` adapter goes through the same dispatcher | N `DeliveryServiceComponentTest` › `AC-07_2 …` | – |
| | AC-07.3 | 🟡 | `validate(settings)` per adapter, checked before sending | N `EmailChannelAdapterTest`, `DeliveryServiceComponentTest` › `AC-07_3 …` | Not "before it's saved": no channel API |
| | AC-07.4 | ✅ | `OutboundMessage(recipient, notification)` (D-1) | (via AC-04_3 / AC-07_2 tests) | – |
| | AC-07.5 | 🟡 | `DeliveryResult.TemporaryFailure` / `PermanentFailure`; email maps auth/parse errors to permanent | N `EmailChannelAdapterTest` › `AC-07_5 …` (2) | Both end as `FAILED` (no retry, D-21) |
| | AC-07.6 | ✅ | `Recipient.settings` is a free map; nothing assumes a person | (by design) | – |
| | AC-07.7 | 🟡 | Unknown type → `FAILED` "unsupported channel type: X" | N `ChannelRegistryTest`, `DeliveryServiceComponentTest` › `AC-07_7 …` | At send time, not on channel creation |
| US-14 Simulator | AC-14.1 | ✅ | A: `POST /api/admin/simulator/events` stores a `PENDING` event → matcher → outbox | A `SimulatorComponentTest` › `AC-14_1 …` | – |
| | AC-14.2 | ✅ | Source `SIMULATOR`, random `externalId`; source state updated | A `SimulatorComponentTest` › `AC-14_2 …` | – |
| | AC-14.3 | ✅ | `/api/admin/**` | A `SecurityComponentTest` › `AC-14_3 …` | – |
| US-20 Match and notify | AC-20.1 | ✅ | A: `MatchService` → `DeliveryRequestService`: one outbox entry per enabled channel of the rule's user | A `DeliveryRequestComponentTest` › `AC-20_1 …` | – |
| | AC-20.5 | 🟡 | Matcher 10 s + outbox 2 s + listener | – | Not measured end to end |
| US-21 At-most-once | AC-21.1 | ✅ | Unique `(event, rule, channel)` on A `delivery_requests` and N `deliveries`; redelivered messages are dropped | A `DeliveryRequestComponentTest` › `AC-21_1 …`; N `DeliveryServiceComponentTest`, `DeliveryFlowComponentTest`, `MongoDeliveryRepositoryComponentTest` › `AC-21_1 …` | – |
| | AC-21.2 | ✅ | One request per rule | A `DeliveryRequestComponentTest` › `AC-21_2 …` | – |
| US-22 Delivery log | AC-22.1–22.3 | ✅ | N: `DeliveryService.accept/record`; `ErrorText.safe` masks setting values, max 300 chars | N `DeliveryServiceComponentTest` › `AC-22_1/2/3 …`; `ErrorTextTest` | – |
| US-24 Unsubscribe | AC-24.1 | ✅ | A builds `alerting.public-base-url/unsubscribe/{token}`; N prints it in the email | N `EmailFormatterTest`, `DeliveryFlowComponentTest` › `AC-24_1 …`; A `DeliveryRequestComponentTest` › `AC-20_1 …` (URL) | – |
| | AC-24.3 | ✅ | `GET /unsubscribe/{token}` disables that channel (`UNSUBSCRIBED`); disabled channels get no new requests | A `UnsubscribeComponentTest` › `AC-24_3 …`; `DeliveryRequestComponentTest` › `AC-24_3 …` | – |
| | AC-24.4, AC-24.5 | ✅ | Idempotent; unknown token → neutral text, `200` | A `UnsubscribeComponentTest` › `AC-24_4 …`, `AC-24_5 …` | GET side effect: D-22 |
| | AC-24.2, AC-24.6 | ⏭ | – | – | Slack skipped; no channel API |
| US-25 Source health | AC-25.1 | 🟡 | A: `source_state` per source, `GET /api/admin/sources` with `eventsLast24h` | A `AdminSourcesComponentTest` › `AC-25_1 …` | Only the simulator writes state; USGS/MARKET states are written by the test (pollers cut) |
| | AC-25.2 | ✅ | `healthy = consecutiveErrors < 3`; success resets | A `AdminSourcesComponentTest` › `AC-25_2 …` | – |
| US-27 Delivery listing | AC-27.1 | ✅ | N: now with event title and rule name (from the stored message) | N `AdminDeliveriesComponentTest` › `AC-27_1 …` (2) | – |
| | AC-27.2 | 🟡 | Status + channel type | N `AdminDeliveriesComponentTest`, `DeliveryFilterQueryTest` › `AC-27_2 …` | Time range |
| US-29 Resend | AC-29.1 | ✅ | N: `POST /api/admin/deliveries/{id}/resend`; atomic `FAILED → PENDING` claim, then send | N `AdminDeliveriesComponentTest`, `DeliveryServiceComponentTest` › `AC-29_1 …` | – |
| | AC-29.2 | ✅ | Not `FAILED` → `409`; UI shows the button only for `FAILED` | N `AdminDeliveriesComponentTest`, `DeliveryServiceComponentTest` › `AC-29_2 …` | – |
| US-31 Masking | (email) | 🟡 | Admin APIs never return `settings`; `EmailChannelAdapter.mask` → `a***@domain`; errors masked by `ErrorText` | N `EmailChannelAdapterTest` › `US-31 …`, `AdminDeliveriesComponentTest` › `AC-27_1 … settings`, `ErrorTextTest` | AC-31.1/31.2 are Slack-specific (skipped) |

Extra tests without their own AC: A `SecurityComponentTest` › `registration and unsubscribe links stay public`; A `DeliveryRequestComponentTest` › foreign channel ignored; A `OutboxRelayComponentTest` (publish with confirms → `deliveries.email`, not re-published); A `AdminRulesComponentTest`; A `SimulatorComponentTest` › `400`; N `MongoDeliveryRepositoryComponentTest` › round trip, `claimFailed`.

**Admin UI** (`admin-ui/`, React + Vite + TS): login (Basic, in memory) · Users (+ detail with rules and channels) · Rules · Events (category/source filter) · Deliveries (status/channel filter, Resend for `FAILED`) · Sources · Simulator form. No automated UI tests; validation is manual (screenshots).

## Stories touched by slice 2

History as of that slice. Gaps closed later are in the slices 3/4 table.

| Story | AC | Status | Implementation | Test | Gap |
|---|---|---|---|---|---|
| US-03 Self-registration | AC-03.1 | ✅ | `POST /api/auth/register` → `201`, role `USER`, bcrypt hash on `boundedElastic` (`BcryptPasswordHasher`); `400` for invalid email / password < 8 | `RegistrationComponentTest` › `AC-03_1 …` (3 tests) | – |
| | AC-03.2 | ✅ | Unique index on `users.email`; email trimmed + lower-cased → `409` | `RegistrationComponentTest` › `AC-03_2 …` | – |
| | AC-03.3 | ✅ | `RegisterRequest` has no role field; Jackson ignores `role` | `RegistrationComponentTest` › `AC-03_3 …` | – |
| | AC-03.4 | ✅ | No profile / reset / delete endpoints | (by absence) | – |
| US-08 Create a rule | AC-08.1–08.6 | ⬜ | – | – | **POC cut: no rule API** |
| | AC-08.7 | ✅ | `RuleMatcher`: event `occurredAt` ≥ rule `createdAt` (I-4) | `RuleMatcherTest` › `AC-08_7 …` (2 tests) | – |
| US-09 Manage rules | AC-09.2 | ✅ | `enabled` check in `RuleMatcher` + `findEnabledByCategory` | `RuleMatcherTest`, `MatchServiceComponentTest` › `AC-09_2 …` | "no delivery" = no match (D-16) |
| | AC-09.1, 09.3, 09.4 | ⬜ | – | – | POC cut: no rule API |
| US-10 Cooldown | AC-10.1, AC-10.2 | 🟡 | `RuleRepository.claimCooldown`: one conditional update on `lastFiredAt` | `MatchServiceComponentTest` › `AC-10_1 …`, `AC-10_2 …` | Suppression is recorded on the match; deliveries not created yet (D-16) |
| | AC-10.3 | ✅ | `AlertRule.defaultCooldown` | `AlertRuleTest`, `MatchServiceComponentTest` › `AC-10_3 …` | – |
| US-11 Min severity | AC-11.1, AC-11.2 | ✅ | `Severity` enum (ordered), `minSeverity` in `RuleMatcher` | `RuleMatcherTest` › `AC-11_1 …`, `AC-11_2 …` | Source → severity mapping comes with ingest |
| US-15 Dedup | AC-15.3 | 🟡 | Unique `(eventId, ruleId)` on `matches`; duplicate is skipped | `MatchServiceComponentTest` › `AC-15_3 …` | No event-update flow yet (ingest) |
| US-17 Market | AC-17.1–17.3 | 🟡 | Rule side: same symbol + window, `abs(changePct) ≥ percentChange` | `RuleMatcherTest` › `AC-17_1/2/3 …` | Price ticks and window calculation (ingest, ADR-009) |
| US-18 News | AC-18.1 | 🟡 | All keywords in title + summary, case-insensitive | `RuleMatcherTest` › `AC-18_1 …` | RSS ingest |
| US-20 Match and notify | AC-20.1 | 🟡 | `MatchService` + `MatchingScheduler` (every 10 s) → one `NOTIFIED` match | `RuleMatcherTest`, `MatchServiceComponentTest` › `AC-20_1 …` | **One delivery per channel not created** (D-16) |
| | AC-20.2 | ✅ | magnitude ≥ `minMagnitude` | `RuleMatcherTest`, `MatchServiceComponentTest` › `AC-20_2 …` | – |
| | AC-20.3 | ✅ | Haversine distance (`GeoDistance`, R = 6371 km) | `RuleMatcherTest` › `AC-20_3 …`; `GeoDistanceTest` | – |
| | AC-20.4 | 🟡 | Match carries the rule's `userId` | `MatchServiceComponentTest` › `AC-20_4 …` | Per-user deliveries (D-16) |
| | AC-20.5 | ⬜ | Scheduler interval 10 s fits the 1 min budget | – | Needs ingest + dispatch end to end |
| US-28 User listing | AC-28.1 | ✅ | `GET /api/admin/users`: email, role, createdAt, ruleCount, channelCount (paged) | `AdminUsersComponentTest` › `AC-28_1 …` | Endpoint not yet ADMIN-only (US-02) |
| | AC-28.2 | ✅ | `GET /api/admin/users/{id}`: rules (category, condition, enabled, channelIds) and channels without settings; `404` if unknown | `AdminUsersComponentTest` › `AC-28_2 …` | Same |
| | AC-28.3 | ✅ | GET only | `AdminUsersComponentTest` › `AC-28_3 …` (`405` for POST/PUT/DELETE) | – |

Extra tests without their own AC: `RuleDocumentTest` (condition round trip through the flat Mongo subdocument), `MatchServiceComponentTest` › `matchPending …` (events marked `DONE`, processed once).

## Stories touched by slice 1

History as of that slice. Gaps closed later are in the slices 3/4 table.

| Story | AC | Status | Implementation | Test | Gap |
|---|---|---|---|---|---|
| US-15 Event deduplication | AC-15.1 | 🟡 | Unique index `(source, externalId)` on `events` (`EventDocument`) | `MongoEventRepositoryComponentTest` › `AC-15_1 unique index rejects…` | No polling/ingest flow yet, so "no new delivery is created" isn't tested |
| | AC-15.2 | ⬜ | – | – | Event update + re-evaluation (ingest + match slices) |
| | AC-15.3 | 🟡 | Relies on the AC-21.1 unique index | (via AC-21_1) | No update flow yet |
| US-21 At-most-once delivery | AC-21.1 | 🟡 | Unique index `(eventId, ruleId, channelConfigId)` on `deliveries` (`DeliveryDocument`) | `MongoDeliveryRepositoryComponentTest` › `AC-21_1 unique index rejects…` | The constraint exists; "matching runs again" needs the match slice |
| | AC-21.2 | ⬜ | – | – | Match slice |
| US-22 Delivery log | AC-22.1 | 🟡 | `Delivery` entity / `DeliveryDocument`: status `PENDING` by default, event, rule, channel, user, `createdAt` | – (only the model) | Nothing creates deliveries yet (dispatch slice); no test |
| | AC-22.2, AC-22.3 | ⬜ | Fields `sentAt`, `attempts`, `lastError` exist | – | Dispatch slice |
| US-26 Event listing | AC-26.1 | ✅ | `GET /api/admin/events`: newest first, 50 per page (`PageQuery`, `findPage`) | `AdminEventsComponentTest` › `AC-26_1 lists 120 events…`; `PageQueryTest` › `AC-26_1 default page size is 50` | Endpoint not yet ADMIN-only (US-02) |
| | AC-26.2 | ✅ | `category` and `source` filters | `AdminEventsComponentTest` › `AC-26_2 filters…`; `EventFilterQueryTest` › `AC-26_2…` | Same |
| | AC-26.3 | ⬜ | – | – | Event detail with raw payload and its deliveries (cross-service, D-16) |
| US-27 Delivery listing | AC-27.1 | 🟡 | `GET /api/admin/deliveries?status=FAILED`, newest first, with user, channel type, attempts, last error | `AdminDeliveriesComponentTest` › `AC-27_1…` | **Event title missing**: it lives in alerting-service (D-16) |
| | AC-27.2 | 🟡 | `channelType` filter | `AdminDeliveriesComponentTest` › `AC-27_2…`; `DeliveryFilterQueryTest` › `AC-27_2…` | Time-range filter not implemented |

Extra tests without their own AC: invalid page/size and unknown enum values → `400` (`PageQueryTest`, both `Admin*ComponentTest` classes).

## Not started

| Area | Stories | Notes |
|---|---|---|
| Channels | US-06 | Needs the channel API (cut) |
| Rules | US-12 | Could |
| Ingestion | US-16, US-19, US-30 | Real sources cut (D-20) |
| Backlog | BL-01 – BL-06 | Not planned for the POC |

## Non-functional requirements

| NFR | Status | Notes |
|---|---|---|
| NFR-01 one-command local run | 🟡 | `docker/docker-compose.infra.yml` (mongo, rabbitmq, mailpit) + `bootRun` per service + `npm run dev`. No full-system compose file yet |
| NFR-02 Must ACs tested, no live APIs | 🟡 | Embedded MongoDB, Testcontainers RabbitMQ, a capturing `JavaMailSender`; no live APIs. Cut Must stories are untested by definition |
| NFR-03 secrets from env | ✅ | `ADMIN_EMAIL` / `ADMIN_PASSWORD` from env, no defaults; `MONGODB_URI`, `SPRING_RABBITMQ_*`, `SPRING_MAIL_*` overridable. Demo password in properties is for the opt-in demo user only |
| NFR-04 UTC timestamps | 🟡 | All timestamps are `Instant` (UTC, ISO-8601 `Z` in JSON). No explicit test |
| NFR-05, NFR-06, NFR-07, NFR-08 | ⬜ | Come with ingest, dispatch and observability |

## Enablers (no story; ADR-001)

| Item | Status | Notes |
|---|---|---|
| Gradle multi-module build: catalog, platform, `prep.*` convention plugins | ✅ written, ⚠️ not run | Wrapper added by the user. It points to the Swisscom Artifactory `-all` zip without `distributionSha256Sum`, which differs from ADR-001 (`-bin` + sha256); see `PROMPTS.md` entry 15 |
| `commons/web`, `commons/mongo-reactive`, `commons/mongo-test-support` | ✅ written, ⚠️ not run | |
| `commons/rabbit-reactive` | ✅ written, ⚠️ not run | `DeliveryRequestMessage`, `DeliveryTopology`, JSON converter auto-config |
| `commons/observability` | ⬜ | Observability slice |
| detekt / Checkstyle / PMD configs | 🟡 | detekt = full 1.23.8 default config, PMD = quickstart ruleset, max line length 160. Checkstyle is still a placeholder |
| `docker/docker-compose.yml`, Prometheus, Grafana | ⬜ | |
| Package structure `business` / `integration` (ADR-012) | ✅ written, ⚠️ not run | Both services. Entities are annotation-free; Mongo mapping in `integration.mongodb` |
| ArchUnit rules (03 §3, ADR-012) | ⬜ | Packages exist now; rules not written yet (slice 8) |
