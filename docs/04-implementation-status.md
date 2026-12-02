# 04 – Implementation status

Which user stories (tickets in `02-requirements.md`) and NFRs the code covers. Updated after every implementation slice.

- **Slices:** 1 – Gradle architecture + one endpoint per application (`PROMPTS.md` entry 13); 2 – rules and data model: users, persistence, real matcher (`PROMPTS.md` entry 21)
- **Build status:** ⚠️ **slice 2 not compiled, tests not run yet.** Gradle couldn't run in the agent sandbox (`PROMPTS.md` entries 13, 21). The wrapper has been added by the user. Everything below marked ✅ means "implemented and covered by a written test", not "verified green".

Legend: ✅ covered · 🟡 partly covered · ⬜ not started

## Summary

| Status | Stories |
|---|---|
| ✅ | US-03, US-11, US-28 |
| 🟡 | US-08, US-09, US-10, US-15, US-17, US-18, US-20, US-21, US-22, US-26, US-27 |
| ⬜ | US-01, US-02, US-04–07, US-12–14, US-16, US-19, US-23–25, US-29–31, BL-01–06 |

## POC scope cuts

This is a POC, not a production-ready solution. To save time and money, these parts are **deliberately not implemented** (user decision, 2026-12-02, `PROMPTS.md` entry 21; D-17 in `03-architecture.md` §12):

| Cut | Affected ACs | What exists instead |
|---|---|---|
| **No rule CRUD API** (create, list, update, delete, enable/disable) | AC-08.1–08.6, AC-09.1, AC-09.3, AC-09.4 | `AlertRule` entity, `RuleRepository` port + Mongo persistence. Rules are inserted through the repository (tests, seed data). The matcher fully honours `enabled`, conditions, `minSeverity`, cooldown |
| No rule validation (field errors, channel ownership) | AC-08.2–08.6 | – (comes with the rule API) |
| **Channels: model + persistence only**, no channel API, no validation, no adapters in alerting-service | US-04–06, AC-07.3 | `ChannelConfig` entity, `ChannelConfigRepository`, unique `unsubscribeToken`; admin detail shows channels without `settings` |
| User management limited to register + read-only admin views (as `02-requirements.md` §10) | AC-03.4, AC-28.3 | `POST /api/auth/register`, `GET /api/admin/users[/{id}]` |
| No login / JWT / ADMIN check | US-01, US-02 | All admin endpoints are open; run locally only |
| No delivery creation from matches | AC-20.1 (second half), AC-21.2 | `Match` records with status `NOTIFIED` / `SUPPRESSED_COOLDOWN`. Blocked by D-16 (cross-service contract) |
| Matcher crash window not handled | – | Known limitation D-18 |

## Stories touched by slice 2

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

| Area | Stories | Planned slice |
|---|---|---|
| Access | US-01, US-02 | Auth (ADR-005). **Until then all admin endpoints are open** |
| Channels | US-04, US-05, US-06, US-07, US-31 | Dispatch + channel adapters (ADR-008, ADR-010); channel API is a POC cut |
| Rules | US-12; rule API of US-08/US-09 | Rule API is a POC cut (see above) |
| Ingestion | US-13, US-14, US-16, US-19; ingest side of US-17, US-18 | Ingest (ADR-002) |
| Delivery | US-23, US-24; delivery creation of US-20 | Dispatch (after D-16) |
| Admin | US-25, US-29, US-30 | Admin |
| Backlog | BL-01 – BL-06 | Not planned for the POC |

## Non-functional requirements

| NFR | Status | Notes |
|---|---|---|
| NFR-01 one-command local run | 🟡 | `docker/docker-compose.infra.yml` (mongo, rabbitmq, mailpit). Services and admin UI aren't in a compose file yet |
| NFR-02 Must ACs tested, no live APIs | 🟡 | Tests use embedded MongoDB only; most Must ACs aren't implemented yet |
| NFR-03 secrets from env | 🟡 | `MONGODB_URI` from env with a local default; no secrets in the repo so far |
| NFR-04 UTC timestamps | 🟡 | All timestamps are `Instant` (UTC, ISO-8601 `Z` in JSON). No explicit test |
| NFR-05, NFR-06, NFR-07, NFR-08 | ⬜ | Come with ingest, dispatch and observability |

## Enablers (no story; ADR-001)

| Item | Status | Notes |
|---|---|---|
| Gradle multi-module build: catalog, platform, `prep.*` convention plugins | ✅ written, ⚠️ not run | Wrapper added by the user. It points to the Swisscom Artifactory `-all` zip without `distributionSha256Sum`, which differs from ADR-001 (`-bin` + sha256); see `PROMPTS.md` entry 15 |
| `commons/web`, `commons/mongo-reactive`, `commons/mongo-test-support` | ✅ written, ⚠️ not run | |
| `commons/rabbit-reactive`, `commons/observability` | ⬜ | Dispatch / observability slices |
| detekt / Checkstyle / PMD configs | 🟡 | detekt = full 1.23.8 default config, PMD = quickstart ruleset, max line length 160. Checkstyle is still a placeholder |
| `docker/docker-compose.yml`, Prometheus, Grafana | ⬜ | |
| Package structure `business` / `integration` (ADR-012) | ✅ written, ⚠️ not run | Both services. Entities are annotation-free; Mongo mapping in `integration.mongodb` |
| ArchUnit rules (03 §3, ADR-012) | ⬜ | Added when `integration.channel` and `integration.rabbitmq` exist |
