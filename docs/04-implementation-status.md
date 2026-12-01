# 04 – Implementation status

Which user stories (tickets in `02-requirements.md`) and NFRs the code covers. Updated after every implementation slice.

- **Slice:** 1 – Gradle architecture + one endpoint per application (`PROMPTS.md` entry 13)
- **Build status:** ⚠️ **not compiled, tests not run yet.** Gradle couldn't run in the agent sandbox (`PROMPTS.md` entry 13). The wrapper has been added by the user. Everything below marked ✅ means "implemented and covered by a written test", not "verified green".

Legend: ✅ covered · 🟡 partly covered · ⬜ not started

## Summary

| Status | Stories |
|---|---|
| ✅ | – (no story is complete; US-26 is the closest) |
| 🟡 | US-15, US-21, US-22, US-26, US-27 |
| ⬜ | US-01–14, US-16–20, US-23–25, US-28–31, BL-01–06 |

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
| Access | US-01, US-02, US-03 | Auth (ADR-005). **Until then both admin endpoints are open** |
| Channels | US-04, US-05, US-06, US-07, US-31 | Dispatch + channel adapters (ADR-008, ADR-010) |
| Rules | US-08, US-09, US-10, US-11, US-12 | Rules |
| Ingestion | US-13, US-14, US-16, US-17, US-18, US-19 | Ingest (ADR-002) |
| Delivery | US-20, US-23, US-24 | Match + dispatch |
| Admin | US-25, US-28, US-29, US-30 | Admin |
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
