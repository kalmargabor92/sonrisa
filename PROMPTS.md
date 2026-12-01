# Prompt History

| Field          | Value                                      |
|----------------|--------------------------------------------|
| Agent          | Claude Code (Anthropic CLI)                |
| Model          | Claude Opus 5.5 (`eu.anthropic.claude-opus-5-5`) |
| Mode           | Interactive CLI, auto mode, sandboxed Bash |
| Platform       | macOS (darwin), zsh                        |
| Repository     | `sonrisa` (branch `main`)                  |
| Operator       | Gabor Kalmar                               |

Entry format:

```
## <n>. <short title>
**Date:** YYYY-MM-DD
**User Input:**
> verbatim prompt
**Output:**
- what the agent produced / changed
**Decisions:** (optional)
- choices made, assumptions, rejected alternatives, checks run
```

---

## 1. Create CLAUDE.md and PROMPTS.md
**Date:** 2026-12-01
**User Input:**
> Create CLAUDE.md file and PROMPTS.md file. Put every prompt into the PROMPTS.md file with this format: Header should be this agent info, then the prompts should be follow the format of Date, User Input, Output (or plus the decisional things)

**Output:**
- Created `CLAUDE.md` with project context, repo layout and mandatory rules (incl. the rule to log every prompt here).
- Created `PROMPTS.md` with an agent-info header, the entry format, and this first entry.

**Decisions:**
- Started from a fresh context; only read the repo (`task/`, `.gitignore`) to ground `CLAUDE.md`.
- Put the logging rule into `CLAUDE.md` so it persists across future sessions instead of relying on conversation memory.
- No commit made (not requested).

---

## 2. Investigation section in brief analysis
**Date:** 2026-12-01
**User Input:**
> Read docs/01-brief-analysis.md file, and create an investigation section with your best knowledge. I just got this info from the PO: We want users to be able to set up alerts so they get notified when something important happens in the world — like breaking news, market movements, natural disasters, that kind of thing. Should work for both email and Slack. Make it flexible enough that we can add more channels later. We need an admin view too.

**Output:**
- Appended `## Investigation` to `docs/01-brief-analysis.md` (existing open questions left untouched), with 9 subsections: how "important" can be defined, candidate data sources, how events are detected, channels and how to add more, reliability, admin view scope, working assumptions per open question, risks, next step.

**Decisions:**
- Flagged that the PO's "info" is the original brief word for word, so it answers none of the open questions. Recorded the gaps as *working assumptions pending confirmation* instead of treating them as requirements.
- Importance = user-defined rules over normalized events using each source's own severity; rejected ML/NLP importance scoring for the first version (too costly and hard to validate).
- Picked keyless/free sources first (USGS, GDACS) plus a simulated source for testable demos.
- Vendor rate limits/pricing are from model knowledge, not checked live; marked *(verify)* rather than presented as fact.
- Tech stack left open (only noted the Java/JetBrains hints in `.gitignore`/`.idea`).
- No commit made (not requested).

---

## 3. Requirements as user stories (Given/When/Then, MoSCoW)
**Date:** 2026-12-01
**User Input:**
> Create docs/02-requirements.md from docs/01-brief-analysis.md. Find the correct decisions in the ## Decisions from investigation section. The form of the requirements should be an user stories with acceptance criteria. Use Given/When/Then because later it could be the tests. Use the MoSCoW scope.

**Output:**
- Created `docs/02-requirements.md`: conventions, glossary, MoSCoW scope table, 31 user stories (US-01…US-31) in 6 groups (Access, Channels, Rules, Ingestion, Delivery, Admin) with 94 Given/When/Then acceptance criteria (AC-xx.y IDs for test traceability), a Won't-have list, non-functional requirements, and a table of interpretations to confirm.

**Decisions:**
- Took the user-edited **Decisions from investigation** section as the source of truth, ahead of the agent's earlier §7 assumptions. Where they differ, the decisions win: the admin view now includes *managing* (not only viewing), user management is explicitly excluded, and scraping is a Won't.
- Gaps the decisions don't cover are marked as interpretations I-1…I-9 rather than presented as requirements. Most important for review: I-8 (what "managing" means for admins) and I-9 (no end-user web UI, API only).
- ACs use concrete values (magnitudes, prices, HTTP codes, timings) so they can become tests directly.
- MoSCoW: Must = end-to-end path USGS + simulator → rules → email/Slack → delivery log → admin listings, plus channel extensibility. The real market source is Should (free-tier quota risk); news RSS and GDACS are Could.
- Self-review caught and fixed two errors in the first draft: AC-17.2 contradicted itself (−4% labelled as both match and no match), so it was split into two clear ACs; and five section references pointed to the wrong sections.
- No commit made (not requested).

---

## 4. PO feedback on open points; backlog; modular outputs
**Date:** 2026-12-01
**User Input:**
> The user should get one message per rule, no combination yet. But create a backlog about this (nice to have). For the another 2, for POC do not create any user management. Only that one, the user could register and unsubscribe. Admin only could listing the users now. User inteface is not required now, so only a nice to have section. But prepare that, the outputs or notifications could be sent differently, for example for mobile devices there is a firebase, kafka etc., so this also shoul be modular.

**Output:**
- Updated `docs/02-requirements.md`:
  - AC-21.2 resolved: one message per rule. New **§11 Backlog (nice to have)** with BL-01 (combine messages), BL-02 (end-user web UI), BL-03 (FCM mobile push), BL-04 (Kafka output), BL-05 (Teams/SMS/webhook), each with draft Given/When/Then ACs.
  - US-03 Self-registration: Should → **Must**. Added AC-03.4: no other account self-service in the POC.
  - US-24: "Unsubscribe link in emails" (Should) → "Unsubscribe from notifications" (**Must**), now covering email and Slack, repeat clicks and re-enabling (AC-24.1–24.6).
  - US-28 → "User listing (read-only)". AC-28.3 widened: no user/rule/channel editing by admins.
  - US-07 → "Pluggable output adapters" with new ACs 07.4–07.7: channel-neutral notification, each adapter formats its own payload and classifies errors as temporary or permanent, the interface allows system-wide outputs (Kafka), unknown types are rejected.
  - Glossary: added *Output adapter* and *System output*. Won't list: added user self-service account management; moved Teams/SMS and the end-user UI out of Won't into the backlog; noted that Kafka as internal infrastructure (Won't) is different from Kafka as an output (backlog).
  - Sections renumbered (Backlog §11, NFR §12, Interpretations §13); references checked with grep.

**Decisions:**
- Kept admin operational actions (retry delivery, enable/disable source, event injection) in scope: the PO's "admin only list users" is about *user* management, not operations. Flagged in I-8 as still an interpretation to confirm.
- New interpretation I-10: unsubscribe = per channel (least destructive; account and rules stay).
- New interpretation I-11: Kafka is modelled as a *system-wide* output, not a per-user channel, because a topic usually feeds other systems rather than one person. The interface (AC-07.6) must allow both, but the POC only builds per-user.
- The PO answers were recorded in `02-requirements.md` (marked "Confirmed 2026-12-01"); `01-brief-analysis.md` was left unchanged.
- No commit made (not requested).

---

## 5. Enforce prompt logging in CLAUDE.md
**Date:** 2026-12-01
**User Input:**
> Update CLAUDE.md with that, the propts should be added to the PROMPTS.MD in every time.

**Output:**
- Rewrote `CLAUDE.md`, putting **Rule #1 – Log every prompt in `PROMPTS.md`, every time** at the top: same turn, no exceptions, append-only, numbered one after another, input copied word for word, the full entry template, and "a turn isn't finished until the entry is written".
- Also restored the project context, an updated repo layout (incl. `docs/02-requirements.md`) and working rules (source of truth, interpretations, AC-ID test traceability, modular output adapters, commit convention).

**Decisions:**
- Check: `CLAUDE.md` was found **empty (0 bytes)**, and it was committed empty in `84d80b1`. The content written in entry 1 was gone, so the file was rebuilt rather than edited.
- Put the logging rule first and in imperative form, so a future session can't miss it.
- Added "append-only, keep the user's manual edits", because the user has edited earlier entries by hand.
- No commit made (not requested).

---

## 6. PROMPTS.md must record decisions, user corrections and AI output
**Date:** 2026-12-01
**User Input:**
> Update CLAUDE.MD with that, the PROMPTS.md should contains the decisions, correction from user, and also the output what the ai do.

**Output:**
- Updated Rule #1 in `CLAUDE.md`: every entry must have **Output** (what the AI did), **Decisions** (AI choices, assumptions, rejected options, self-corrections) and a new required **User corrections** section (user overrides, clarifications, PO answers, manual edits → resulting change; `None` if there were none).
- Updated the entry template in `CLAUDE.md` to match.

**Decisions:**
- Kept AI self-corrections under *Decisions* and user corrections in their own section, so it's clear who caught what. This matters for the evaluation ("how you course-corrected").
- Made *User corrections* mandatory even when empty (`None`), so leaving it out can't be mistaken for forgetting it.
- Did not go back and add the new section to entries 1–5 (append-only rule). Their user corrections are summarized here instead.

**User corrections:**
- In this session up to now (entries 1–5):
  - Entry 1: the user edited the entry by hand (shortened the input, removed the "earlier session" note).
  - Entry 2: the user wrote the *Decisions from investigation* section in `01-brief-analysis.md`. It overrode the AI's assumptions: the admin view includes managing, no user management, scraping should be avoided.
  - Entry 4: the PO answers: one message per rule (merging → backlog), no user management (only register + unsubscribe; admin only lists users), no UI now (→ backlog), outputs must be modular (FCM, Kafka).
  - Entry 5: `CLAUDE.md` had been emptied/committed empty; the user asked to create it with the logging rule.
- This prompt: the user extended the logging format → *User corrections* section added.

---

## 7. Architecture document and ADRs
**Date:** 2026-12-01
**User Input:**
> create a docs/03-architecture.md and docs/adr/*.md, one ADR per major decision. Design decisions:
> Pipeline: Source adapters → Normalizer -> Event store -> Rule matcher -> Dedup / rate limiter → Dispatch queue → Channel adapters -> Delivery log.
> Data model: User, ChannelConfig, AlertRule, Event, Match, Delivery (status, attempts, error).
> Channel interface: something like send(events) -> DeliveryResult. Show that adding a channel means adding one class plus one config entry. Consider a fake "console" or "webhook" channel to prove this. Event = recipient + notification
> Data sources: Natural disasters, News, Markets
> Candidate ADRs:
> Stack.
> Polling vs push for sources.
> Queue choice. A DB-backed job table is likely enough; argue against Kafka.
> The "importance" model.
> Admin auth (basic or seeded admin role).
> Email in dev: Mailpit or MailHog via docker-compose, so you can see real emails.
> Slack: incoming webhooks vs a bot token.
>
> Stack advice: gradle, docker, kotlin reactor, mongodb, webflux, admin simple angular or react js.

**Output:**
- Created `docs/03-architecture.md`: goals/constraints, pipeline (mermaid + stage table mapped to US IDs), package layout, data model (mermaid ER + MongoDB collections with indexes), channel adapter contract in Kotlin with the **ConsoleChannelAdapter proof (one class + one YAML entry)**, data sources table + `SourceAdapter` interface, flows (happy path sequence, event update, cooldown, delivery state machine, unsubscribe), API sketch, docker-compose services, testing strategy, security notes, **§12 deviations/open points**, ADR index.
- Created 9 ADRs in `docs/adr/`: 001 stack, 002 polling vs push, 003 queue (Mongo job collection, the case against Kafka), 004 importance model, 005 auth + seeded admin, 006 Mailpit, 007 Slack webhooks vs bot token, 008 channel adapter contract *(Proposed)*, 009 market movement detection *(Proposed)*.
- Added the new docs to the repo layout in `CLAUDE.md`.
- Checks run: all ADR links in the index resolve to files; every AC ID referenced in the new docs exists in `02-requirements.md` (diff of referenced vs defined → empty).

**Decisions:**
- **D-1** "Event = recipient + notification" modelled as `OutboundMessage(recipient, notification)`, because `Event` already means the source event; reusing the name would be confusing.
- **D-2** `send(message): Mono<DeliveryResult>` (single message) instead of `send(events)` in bulk, to keep per-delivery status and retry simple; BL-01 combines at notification level.
- **D-3** Dedup is needed at three levels (event upsert, match, delivery), not only at the single "Dedup / rate limiter" step; all three are enforced with MongoDB unique indexes.
- **D-4** The dispatch queue and the delivery log are one `deliveries` collection, so their state can't drift apart.
- **D-5** Added `source_states` and `price_ticks` collections (required by US-25/30 and US-17, missing from the given data model).
- **D-6 / ADR-009** Market movements as source-driven events over fixed windows 15/60/1440 min. This **changes US-08** (`windowMinutes` no longer free), so it's flagged for confirmation.
- **D-7** Found that unsubscribe via plain `GET` can be triggered by email link scanners; proposed confirm page + `POST`. This adjusts AC-24.3, so it's flagged.
- **D-8** Documented the honest limitation: lease-based queue = at-least-once *attempts* after a crash mid-send.
- **D-10** Admin UI: chose React + Vite + TS over Angular (less boilerplate for a few tables); marked as Proposed.
- Basic auth hardened for SPA use (no `WWW-Authenticate` challenge, same-origin via nginx); admin seeded from env, no hard-coded default.
- Flagged blocking calls in the reactive stack (`JavaMailSender`, bcrypt) to run on `boundedElastic`, a review checkpoint for generated code.
- Vendor facts (Slack rate limit, MailHog maintenance status, GDACS fields, CoinGecko quota) marked *(verify)*, not stated as fact.
- **AI self-correction:** ADR-009 first said "~symbols × 1440 events/day *per symbol*" (double counting), corrected to "~1440 events/day per symbol at 1-min polling".
- No commit made (not requested).

**User corrections:**
- The user interrupted the first version of this prompt and re-sent it **without the "dedup strategy (hashing on source + external ID)" ADR candidate**, so no separate dedup ADR was written. Dedup is covered in the architecture doc (§2, §4, §7; D-11).
- The user's design decisions (pipeline, data model, channel interface, stack) were taken as given; deviations are listed in `03-architecture.md` §12 rather than silently applied.

---

## 8. Redesign: RabbitMQ producer/consumer, Temporal as future
**Date:** 2026-12-01
**User Input:**
> Re-design a little bit, to use a RabbitMQ to put new messages by produces and consumer will process it. So the architecture is become a little bit more scaleable. Add Temporal for future improvement, to send and track messages.

**Output:**
- New `docs/adr/ADR-010-rabbitmq-dispatch.md` (Accepted, **supersedes ADR-003**): MongoDB stays the source of truth; RabbitMQ carries claim-check messages `{deliveryId, channelType, attempt}`; direct exchange `alerting.deliveries`, one queue per channel type (declared from `ChannelRegistry`), TTL retry wait queues 1m/5m/15m with dead-lettering, a DLQ for poison messages; outbox relay + stale-delivery sweeper; idempotent consumer claim; Spring AMQP.
- New `docs/adr/ADR-011-temporal-future.md` (Proposed, future): a `DeliveryWorkflow` sketch (send activities, durable timers, escalation, ack signal, retry/cancel signals, query for tracking), why not now, triggers to adopt.
- `docs/03-architecture.md`: goals table, pipeline diagram (relay → RabbitMQ → per-type queues → consumers, retry loop), stage table rows 6–7, restartability text, `messaging/` package, ArchUnit rule (only `messaging` depends on AMQP), `Delivery` fields (`publishedAt`, lease), happy-path sequence, state machine, **new §7.6 topology and failure-recovery table**, **new §7.7 scaling by role** (api / ingest / match / dispatch), rabbitmq in compose and env, messaging tests, deviations D-4/D-8 updated + D-12…D-15, ADR index.
- `ADR-003` marked Superseded (Kafka argument still valid). `ADR-001` stack + tests updated. `ADR-002`: single `ingest` instance or lease when scaling. `ADR-008`: broker-agnostic adapters, queue per type declared automatically.
- `docs/02-requirements.md`: new backlog **BL-06 Temporal workflows**, new **NFR-08** horizontal dispatch scaling, NFR-05 reworded, Won't table fixed.
- Checks run: all ADR links resolve; every AC ID referenced in architecture/ADRs exists in requirements (empty diff); grep for stale "Dispatcher / nextAttemptAt / ADR-003" references.

**Decisions:**
- Kept **MongoDB as the source of truth and delivery log**; RabbitMQ only moves work. Reason: the admin view (US-22/27) needs queryable status, which a broker can't give.
- **Outbox relay instead of publishing directly from the matcher (D-12):** the Mongo insert + broker publish is a dual write; a crash between them would lose a delivery. The sweeper covers lost messages.
- **Claim-check messages:** no webhook URLs or personal data in the broker; consumers always read fresh state.
- **Queue per channel type:** isolation (a Slack rate limit doesn't stall email), per-type prefetch as a concurrency limit, and it keeps "one class + one config entry" because queues are declared from the registry.
- **Retries via TTL + dead-letter wait queues** rather than the delayed-message plugin (non-default broker plugin). Trade-off: `Retry-After` is rounded up to a bucket; documented, and solved by Temporal later.
- **Spring AMQP over reactor-rabbitmq (D-13):** maturity and Boot integration; listener threads are off the Netty event loop, so blocking there is safe. reactor-rabbitmq maintenance status marked *(verify)*.
- **Temporal kept out of the POC** (extra server + its own SQL/Cassandra DB, *verify*) but made cheap to adopt: `ChannelAdapter`/`DeliveryResult` must stay broker-agnostic (enforced by ArchUnit).
- **Scaling caveat:** source polling must stay single-instance (or leased) to avoid double API quota use.
- **AI self-correction (D-15):** found that the requirements still listed "message broker" as Won't and NFR-05 said "single instance", which contradicts the new design. Both fixed.
- No commit made (not requested).

**User corrections:**
- The user overrode ADR-003 (MongoDB polled job collection) → RabbitMQ producer/consumer for scalability. ADR-003 kept and marked Superseded, so the decision history stays visible.
- The user added Temporal as a future improvement for sending and tracking messages → ADR-011 + BL-06.

---

## 9. Stack: two microservices, Gradle multi-module, build conventions
**Date:** 2026-12-01
**User Input:**
>   Update the stack with the following guidelines. Make this project a multi microservice project, and cut the functionalities into 2 separate application. So the gradle should be the dependency management tool and prepare for multi module. use gradlew check with later generated checkstyle pmd/detekt/checkstyle configs. Use :services:catalog-service as an example. For docker compose running use docker compose -f docker-compose.infra.yml. After kotlin code is modified then re run the affected module with detekt. For java use checkstyle pmdMain if exist. Always use ./gradlew never user locally installed gradle. Repository stucture. settings.gradle.kts, gradle.properties, gradle/wrapper/, gradle/build-logic/{versions/libs.versions.toml, settings-plugins, platform, plugins, codestyle}, commons/{mongo-reactive, mongo-test-support, rabbit-reactive, observability, web}, services/{catalog-service (Kotlin, items, publishes item.changed), order-service (Java, calls catalog, publishes order.created), notification-service (Kotlin, consumes events, notification log in Mongo), gateway-service (Kotlin, routes /catalog/** and /orders/**)}, docker/{docker-compose.yml, docker-compose.infra.yml, prometheus/, grafana/}. Then a single line: Gradle project paths mirror directories ('services/catalog-service' → ':services:catalog-service'). Build conventions. Versions: only in libs.versions.toml, never in module build file. Sections versions, libraries, bundles, plugins and each sorted alphabetically. BOM-managed libs have no version, the BOM itself always has one. Use 'strictly' only for known breakers (mongodb-driver, springBoot). Prefer bundles (reactor, kotlin, jackson-default, spring-webflux-default, observability) over single libs. Plugins are declared in the catalog too and applied via 'alias(libs.plugins.x)'.. Gradle wrapper (put this inside Versions, not as its own section): the wrapper is committed, 'gradle-wrapper.properties' has 'distributionSha256Sum' and uses the '-bin' distribution, and wrapper upgrades are separate commits.
> - Platform: 'java-platform' that imports third-party BOMs via 'api(platform(...))' plus 'constraints' for libs without a BOM. It's substituted into the main build with 'includeBuild(...)' + 'dependencySubstitution', and 'common.module-conventions-nodeps' adds it to every module. Explain in 2 lines how to add a new library (catalog first, then BOM or constraint).
> - Convention plugins: IDs '<prefix>.<layer>.<purpose>', prefix 'prep'. A module applies one module + one lang + optional support plugins. Show an example 'build.gradle.kts' for catalog-service: 'prep.module.webflux-app', 'prep.lang.kotlin-conventions', 'prep.support.componentTest', 'prep.support.mongodb-tests', 'springBoot { mainClass.set(...) }', reactor bundle, 'project(":commons:mongo-reactive")', 'project(":commons:rabbit-reactive")', reactor-test. Then a table with a one-line purpose for each: common.module-conventions-nodeps, common.module-conventions, common.test-conventions, common.app-conventions, module.webflux-app, module.library, lang.kotlin-conventions (JVM 17 toolchain, allWarningsAsErrors, '-java-parameters -Xjvm-default=all -Xjsr305=strict', kotlin-spring plugin), lang.java-conventions (toolchain 17, -Werror main only, -parameters, Checkstyle, PMD), support.componentTest, support.mongodb-tests, codestyle.detekt. The table drops the 'prep.' prefix; mention that once. Rules: keep plugins small and single-purpose, add a new plugin instead of adding conditionals, real logic goes into Kotlin classes in 'plugins/src/main/kotlin'. Use the lazy task API ('tasks.register', 'Provider'/'Property'), no 'allprojects {}'/'subprojects {}', no 'buildSrc'. Use 'implementation' by default and 'api' only when the type is part of the module's public API.
> - Reproducible jars: no 'Implementation-Version', no file timestamps, so an unchanged module gives a byte-identical jar. Never add build time, git hash or version to the manifest or resources.
> - gradle.properties: build flags (parallel, build cache, configuration cache) and 'embedded.mongodb.version' / 'embedded.mongodb.port' (0 = random). Never commit 'org.gradle.java.home' or credentials. Everything must work with the configuration cache, so no 'project' access at execution time.

**Output:**
- Asked one question (AskUserQuestion): the given `services/` tree (catalog/order/notification/gateway) conflicts with "2 separate applications". Answer: **"Our 2 apps, catalog as example"**: `services/{alerting-service, notification-service}`, with `:services:catalog-service` kept literally as the example path.
- `docs/adr/ADR-001-stack.md` rewritten (title now "Technology stack, repository structure and build conventions"):
  - Services table (alerting-service / notification-service, database per service, no gateway)
  - Stack table (JVM 17 toolchain, `commons/*`, codestyle, docker files, observability)
  - **Commands** (bash block + rules)
  - **Repository structure** + the mirror-path line
  - **Build conventions**: Versions (incl. Gradle wrapper), Platform (+ how to add a library), Convention plugins (example `build.gradle.kts`, plugin table without `prep.`, rules), Reproducible jars, gradle.properties
  - Alternatives and consequences updated
- `docs/03-architecture.md`, minimal alignment:
  - §1 goals row: "single deployable backend" → two services
  - §3 layout: packages split per service (no repo tree duplication, points to ADR-001)
  - §9: `backend` row → `alerting-service` (8080) + `notification-service` (8081), plus prometheus/grafana rows and the infra compose command
  - new deviation **D-16** (open)
  - ADR index title
- `docs/adr/ADR-006-email-dev.md`: "backend's dev profile" → "notification-service dev profile".
- Checks run: grep for stale `backend` references and ADR-001 links in docs/ and ADRs.

**Decisions:**
- **Service cut along ADR-010's producer/consumer seam:**
  - alerting-service: users, auth, rules, sources, matching, admin API, outbox
  - notification-service: consumers, channel adapters, retry, delivery log
  - Reason: RabbitMQ already sits between the two halves, so this split adds no new sync calls.
- **No gateway-service:** two backends don't justify a third app; the admin UI's nginx routes by path. Listed as an alternative so it can be added later.
- **JDK 21 → JVM 17 toolchain:** the user's `lang.*-conventions` specify toolchain 17, and the user's guideline wins over the earlier AI-proposed JDK 21.
- **`rabbit-reactive` keeps Spring AMQP inside** (ADR-010, D-13): the module name came from the user's template; no switch to reactor-rabbitmq was made silently.
- **Tests:** `support.mongodb-tests` + `embedded.mongodb.*` properties imply embedded MongoDB, not Testcontainers Mongo. Tests row changed accordingly; RabbitMQ stays on Testcontainers. This is an interpretation.
- **`admin-ui/` added to the tree** although it wasn't in the user's structure: the brief requires an admin view, and the SPA is built by npm. Marked as "not a Gradle project".
- Plugin table purposes for plugins the user didn't describe (`module-conventions-nodeps`, `module-conventions`, `test-conventions`, `app-conventions`, `module.library`, `support.*`, `codestyle.detekt`) are AI proposals derived from their names.
- **Deliberately not done (open, D-16):** with a database per service, ADR-010's consumer can no longer read the event and channel settings from Mongo, so the message contract, the owner of channel secrets and the admin routes to the delivery log need a decision. The ADR-010 / architecture redesign wasn't done, because the user had reverted an earlier full-architecture rewrite and asked only for the stack update.
- Docker commands are written as "run from `docker/`", because the user gave `-f docker-compose.infra.yml` without a path and the file lives in `docker/`.
- No commit made (not requested).

**User corrections:**
- The user overrode the single-deployable `backend` (ADR-001/03 §3) → 2 separate applications in a Gradle multi-module build with their own repository structure and build conventions.
- The user clarified via AskUserQuestion: use our 2 apps, keep `catalog-service` only as the example path.

---

## 10. CLAUDE.md engineering conventions
**Date:** 2026-12-01
**User Input:**
> update CLAUDE.md with the engineering conventions

**Output:**
- `CLAUDE.md`: new section **Engineering conventions** with four parts:
  - Services and structure
  - Commands (bash block + rules)
  - Build rules (versions/catalog, new library, plugin composition, plugin rules, lazy API / configuration cache, `implementation` vs `api`, reproducible jars, gradle.properties, wrapper)
  - Code rules (toolchain/compiler flags, `boundedElastic` for blocking calls, broker-agnostic adapters + ArchUnit, AC-ID test names)
- `CLAUDE.md` repository layout: one line pointing to the future code directories.

**Decisions:**
- **CLAUDE.md is a short, imperative summary; ADR-001 stays the source of truth,** with an explicit "ADR-001 wins" rule. This avoids two drifting copies of the full conventions (example `build.gradle.kts` and plugin table stay only in ADR-001).
- Picked the rules an agent needs while coding: commands to run after a change, where versions go, forbidden Gradle constructs. Rationale and alternatives stay in the ADR.
- Added two agent rules not stated verbatim by the user, derived from the conventions:
  - "a service never depends on another service module", implied by the two separate applications
  - "run full `./gradlew check` before reporting a milestone done"
- Code rules reuse existing decisions (ADR-001 blocking isolation, ADR-008 broker-agnostic adapters, 03 §10 AC-ID test names); nothing new was invented.
- No commit made (not requested).

**User corrections:**
- None.
