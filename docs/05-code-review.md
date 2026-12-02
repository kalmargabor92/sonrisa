# 05 – Code review (slices 3/4, uncommitted changes, 2026-12-02)

Scope: `services/alerting-service`, `services/notification-service`, `commons/rabbit-reactive`, `admin-ui`, config and docs.
Method: three AI reviewers in parallel (alerting-service, notification-service + commons + admin-ui, production/config), then every finding re-checked against the code by the main agent. Code was **not compiled or run** (Gradle/npm not available in the agent sandbox).

## 1. Review format

One finding = one row. The format is the point of this section; reuse it for future reviews.

| Field | Meaning |
|---|---|
| **ID** | `<severity letter>-<n>`, stable so commits/PRs can reference it (`fixes H-1`) |
| **Severity** | **B**locker (breaks build/data loss on the happy path) · **H**igh (data loss or security hole on a realistic path) · **M**edium (wrong under load/failure, or a hardening gap) · **L**ow (edge case, POC-acceptable) · **N**it (style) |
| **Category** | `bug` · `security` · `perf` · `config` · `structure` · `test` · `docs` |
| **Where** | `path:line` (clickable) |
| **Issue** | What is wrong, one sentence |
| **Scenario** | Concrete input/state → wrong result. No scenario = not a finding |
| **Fix** | Smallest change that removes the issue |
| **Verified** | ✅ confirmed by reading the code · 🟡 plausible, depends on runtime/library behaviour · ⬇ downgraded / ❌ rejected (with reason) |

Example:

```
### H-1 · bug · services/alerting-service/.../MatchService.kt:43
Issue:    Match row is created before cooldown/status/outbox; a failure in between leaves it PENDING forever.
Scenario: Mongo times out on claimCooldown → event stays PENDING → next run: insertIfAbsent hits the unique
          index, returns empty → no delivery request, event marked DONE → user never notified, nothing logged.
Fix:      insertIfAbsent returns the existing match; continue the chain while status == PENDING.
Test:     AC-20_1 match left PENDING by a failed run is completed on the next run
Verified: ✅
```

Rules for reviewers: rank by severity; no finding without a scenario; say what was checked and found OK, so silence isn't mistaken for coverage; mark AI-reviewer output as unverified until a human or the main agent confirms it.

## 2. Findings

### Bugs and resilience

| ID | Cat. | Where | Issue | Scenario | Fix | Verified |
|---|---|---|---|---|---|---|
| H-1 | bug | `alerting-service/.../business/match/control/MatchService.kt:43` | Match inserted first, then cooldown → status → outbox. A failure in between leaves the match `PENDING`; the retry skips it via the unique index | Transient Mongo error on `claimCooldown` → next run sees duplicate → empty → event `DONE` → **alert silently lost**. Wider than D-18 (not only crashes, any transient error) | Make `insertIfAbsent` return the existing match and continue while `status == PENDING`; then add per-rule `onErrorResume` (log + skip). Per-rule `onErrorResume` **alone is wrong**: the event would still be marked `DONE` | ✅ |
| H-2 | bug | `MatchService.kt:29` | No per-event error isolation; one bad event aborts the batch | A rule document with a missing condition field (`RuleDocument.kt` `required(...)`) throws on every run → that event and all after it in the batch are retried forever; matcher stalls | Per-event `onErrorResume` with an error log; after N failures mark the event `FAILED` instead of `DONE` | ✅ |
| M-1 | bug | `alerting-service/.../business/user/boundary/AdminSeeder.kt:18` (+ `DemoDataSeeder.kt:21`) | `.block()` at startup with no timeout/handling | Mongo not reachable at boot → exception → JVM exits. Restart loop if Mongo starts slower than the app | Fail fast is acceptable; add `.timeout(…)` and a clear log message, and a Mongo readiness dependency in compose | ✅ |
| M-2 | config | `alerting-service/.../AlertingConfiguration.kt:9` | Spring Boot's scheduler pool size is **1**; matcher and outbox relay share one thread | Slow matcher batch (100 events × many rules) delays publishing by the whole batch time | `spring.task.scheduling.pool.size=2` in `application.properties` | ✅ |
| L-1 | bug | `notification-service/.../integration/rabbitmq/DeliveryRequestListener.kt:24` | `block()` returning `null` is acked silently | Only reachable if a delivery is deleted between `insertIfAbsent` and `findByKey` (no delete code exists) | `checkNotNull(...)` so it goes to retry/DLQ | ✅ (not reachable today) |
| L-2 | bug | `notification-service/.../business/delivery/control/DeliveryService.kt:43` | Second concurrent resend gets `409` although the delivery may be `FAILED` again a moment later | Two admins click Resend at the same time; first send fails again | Acceptable: `409` is correct at the moment of the call. Reviewer rated Medium | ⬇ Low |
| L-3 | bug | `notification-service/.../business/channel/ChannelRegistry` + `integration/rabbitmq/DeliveryQueueConfiguration.kt:19` | All adapters disabled → empty queue array for `@RabbitListener` | `alerting.channels.email.enabled=false` → startup error or a listener that consumes nothing | Fail at startup with a clear message when no adapter is active | 🟡 |

### Security

| ID | Cat. | Where | Issue | Scenario | Fix | Verified |
|---|---|---|---|---|---|---|
| M-3 | security | both `integration/security/SecurityConfiguration.kt` | No brute-force protection on HTTP Basic | Unlimited password guesses against `ADMIN_EMAIL` | Rate limit / lockout per user + IP (filter or reverse proxy). Out of POC scope, document | ✅ |
| M-4 | security | both services | Basic auth sends credentials on **every** request; only safe over TLS | Any non-local deploy without TLS leaks the admin password to the network | TLS termination in nginx (ADR-001), or token after login (ADR-005 alternative) | ✅ |
| M-5 | security | `notification-service/.../business/delivery/control/DeliveryService.kt:78` | Error masking is case-sensitive (`replace(secret, "***")`) | SMTP replies `550 ANNA@EXAMPLE.COM unknown` → address visible in the admin delivery log | `replace(secret, "***", ignoreCase = true)` + test | ✅ |
| L-4 | security | `notification-service/.../integration/channel/email/EmailFormatter.kt:14` | Event title goes into the Subject header unchanged | Title with CR/LF from a future RSS source → header injection (depends on Jakarta Mail folding). Today only ADMIN can create events | Strip `\r\n` in `subject()`; body is plain text (`SimpleMailMessage`), so no HTML injection | 🟡 |
| L-5 | security | `alerting-service` Basic auth (Spring default manager) | Unknown email skips bcrypt → faster `401` | Timing reveals which emails are registered (registration's `409` already reveals it, AC-03.2) | Accept; or dummy bcrypt check for unknown users | 🟡 |
| L-6 | security | `alerting-service/src/main/resources/application.properties:30` | Demo password committed | Demo enabled on a shared host → predictable USER login (no admin rights) | `${ALERTING_DEMO_PASSWORD:…}`; demo is off by default | ✅ |
| L-7 | security | `GET /unsubscribe/{token}` | Side effect on GET (D-22) | Mail link scanner unsubscribes the user | D-7 proposal: GET = confirm page, POST = unsubscribe | ✅ known |

Checked and OK: admin APIs never return `settings` or `passwordHash`; unsubscribe tokens are `UUID.randomUUID()` (SecureRandom); bcrypt runs on `boundedElastic`; no secrets in logs; React escapes all text (no `dangerouslySetInnerHTML`); credentials in the UI are memory-only; AMQP JSON converter trusts only `com.sonrisa.commons.rabbit`; security rule order is correct; CSRF off is fine because no cookies are used.

### Performance and memory

| ID | Cat. | Where | Issue | Scenario | Fix | Verified |
|---|---|---|---|---|---|---|
| M-6 | perf | `notification-service/src/main/resources/application.properties` | Listener prefetch defaults to 250, concurrency 1 | SMTP slow (5 s timeout) → 250 messages buffered in one consumer, held in memory, redelivered on crash | `spring.rabbitmq.listener.simple.prefetch=10`, set `concurrency` explicitly | ✅ |
| M-7 | perf | both `SecurityConfiguration.kt` | bcrypt check (~50–100 ms CPU) on **every** authenticated request | Admin UI loads 5 tabs × pages → each call costs a bcrypt; a few users saturate `boundedElastic` | Session/token after login, or a short-lived cache of verified credentials | ✅ |
| M-8 | data | `EventDocument`, `MatchDocument`, `DeliveryRequestDocument`, `DeliveryDocument` | No TTL/retention; `delivery_requests` and `deliveries` hold recipient emails (PII) | Unbounded growth, PII kept forever | TTL index (e.g. 90 days) once a retention policy is decided | ✅ |
| M-9 | perf | `alerting-service/.../integration/mongodb/rule/MongoRuleRepository.kt:25` | All enabled rules of a category per event, plus one `claimCooldown` round trip per matching rule | O(events × rules) Mongo calls per batch; fine for NFR-05 (hundreds of users) | Accept for POC; later pre-filter in the query (e.g. `minMagnitude ≤ event.magnitude`) | ✅ |
| L-8 | perf | `alerting-service/.../integration/mongodb/event/EventDocument.kt:37` | `findPendingMatch` filters `matchState`, sorts `occurredAt` → in-memory sort | Large `PENDING` backlog → sort buffer | Compound index `{matchState: 1, occurredAt: 1}` | ✅ |
| L-9 | perf | `alerting-service/.../business/user/control/AdminUserQueryService.kt:43` | 2 count queries per user (N+1, max 200 per page) | Slow admin Users tab at scale | One aggregation with `$lookup`/`$group`; already noted in code | ✅ |
| N-1 | perf | `AdminUserQueryService` detail, `SourceHealthService` | `collectList()` / `Flux.sort()` unbounded | Fine while rules per user and sources are few | Bound or sort in Mongo when CRUD/sources come back | ✅ |

### Config, structure, tests

| ID | Cat. | Where | Issue | Fix | Verified |
|---|---|---|---|---|---|
| L-10 | config | `alerting-service/.../application.properties:21` | `public-base-url` literal localhost. Reviewer rated **Blocker**; relaxed binding (`ALERTING_PUBLIC_BASE_URL`) works and README documents it | Use `${ALERTING_PUBLIC_BASE_URL:…}` for visibility | ⬇ Low |
| L-11 | docs | README config table | `SPRING_RABBITMQ_USERNAME/PASSWORD`, `SPRING_MAIL_USERNAME/PASSWORD` not listed. Reviewer rated **Blocker** (guest/guest); env override already works | Add rows | ⬇ Low |
| L-12 | config | both `application.properties:3` | `auto-index-creation=true` | Fine for POC; prod: create indexes in a migration step | ✅ |
| L-13 | structure | `RuleResponse.kt:14` | Sealed `condition` serialized without a type id (tests use jsonPath because of it) | Response DTO per condition type, or `@JsonTypeInfo` on a boundary DTO (keep entity annotation-free) | ✅ |
| L-14 | test | componentTest | Missing: H-1/H-2 failure paths, case-insensitive masking, empty registry, seeder with Mongo down | Add with AC IDs (`AC-20_1 …`) | ✅ |
| N-2 | structure | `notification-service/.../DeliveryDocument.kt:19` | Single-field `@CompoundIndex` | `@Indexed(direction = DESCENDING)` | ✅ |
| N-3 | structure | `admin-ui/src/views.tsx` (295 lines) | All views in one file; types imported as values | `views/<Tab>.tsx` + `hooks/useData.ts`; `import type {…}`; abort stale fetches in `useData` | ✅ |
| ❌ | structure | `EmailChannelAdapter.kt` `validate()` | Reviewer: detekt `ReturnCount` | Rejected: a `when` expression has no `return` statements | ❌ |

## 3. Not implemented / cut (from the docs)

| Item | Source | Status |
|---|---|---|
| Slack channel (US-05, AC-24.2, AC-31.1/31.2) | D-19 | ⏭ TODO, skipped due to token price and time |
| USGS (US-13), RSS (US-18), market ingest (US-17), GDACS (US-19) | D-20 | ⏭ cut; simulator only |
| Retries with backoff (US-23) | D-21 | ⏭ cut; manual resend |
| Rule CRUD (AC-08.1–08.6, AC-09.1/09.3/09.4, AC-02.3) | D-17 | ⏭ cut; read-only admin list |
| Channel API, test message (AC-04.1/04.2, AC-24.6, US-06) | D-17 | ⏭ cut; validate at send time |
| Source failure isolation (US-16), enable/disable source (US-30) | D-20 | ⬜ no real sources |
| Rule preview (US-12) | Could | ⬜ |
| Event detail with raw payload (AC-26.3), delivery time-range filter (AC-27.2) | 04 status | ⬜ |
| Outbox sweeper / matcher crash window | D-18 | Known limitation (see H-1) |
| NFR-01 full-system compose, NFR-06 timeouts (sources), NFR-07 structured logs, `commons/observability`, Prometheus/Grafana, ArchUnit rules, Checkstyle config | 04 status | ⬜ / 🟡 |
| Backlog BL-01–BL-06 | 02 §11 | Not planned |

Doc inconsistencies found:
- D-7 ("GET confirm + POST", needs requirements update) contradicts the implemented D-22 (direct GET). Close D-7 as "superseded by D-22 for the POC".
- D-1, D-2, D-10, D-13 still "Proposed – please confirm" although the code follows them → user should confirm or reject.
- I-1 – I-12 interpretations are still unconfirmed by the PO.
- D-6 (fixed market windows) is moot while market ingest is cut.

## 4. Recommendations: organisation and structure

1. **Error isolation per item in every batch loop** (matcher, outbox): log + skip one item, never abort the batch. Same pattern everywhere, so it's reviewable.
2. **Idempotent steps return the existing record**, not empty, on duplicate key (`insertIfAbsent` → "insert or get"). Retries can then finish half-done work (fixes H-1 by design).
3. **Explicit `${ENV:default}` for every environment-specific property**, and a README row for each. Ops shouldn't need to know Spring's relaxed binding.
4. **Contract in one place:** `commons/rabbit-reactive` already holds `DeliveryRequestMessage`. Add a JSON fixture test per message version in both services so a field rename breaks the build, not production.
5. **Shared test infrastructure:** one `RabbitTestContainer` object (like `@EmbeddedMongo`) instead of a container per test class; `TestSupport.kt` per service for fixtures and `clientAs`.
6. **ArchUnit rules now, not in slice 8:** `business ↛ integration`, entities free of Spring Data, only `integration.rabbitmq` imports Spring AMQP. Today these rules are checked by reading code only.
7. **Boundary DTOs, never entities, in responses** (already followed); add type ids on DTOs, not on entities (L-13).
8. **admin-ui:** one file per view, a `hooks/` folder, `import type`, and one place for the API base paths, so the nginx routes (ADR-001) and the Vite proxy stay in sync.

## 5. Review decisions

- **Two Blockers rejected → Low** (L-10, L-11): both rely on the claim that env overrides don't work; Spring Boot relaxed binding maps `ALERTING_PUBLIC_BASE_URL` / `SPRING_RABBITMQ_*` to the properties. What remains is a documentation gap.
- **H-1 fix corrected:** the reviewer's per-rule `onErrorResume` would hide the error and still mark the event `DONE`, so the alert is still lost. The real fix is "insert or get + continue while `PENDING`".
- **H-1 raised above D-18:** D-18 documents only a crash; the same loss happens on any transient error, which is far more likely.
- **Resend race downgraded** (L-2): the 409 is a correct answer at the time of the call.
- **detekt `ReturnCount` finding rejected:** no `return` statements in a `when` expression.
- **POC-acceptable, not fixed now:** M-3, M-4, M-7, M-8, M-9 (all need decisions beyond the POC: TLS, token auth, retention). Recommended fix order if continued: H-1, H-2, M-5, M-6, M-2, L-4, then tests (L-14).
- Two reviewer runs stopped on an API error and were restarted on another model; their findings were checked the same way.
