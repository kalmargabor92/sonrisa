# ADR-001 – Technology stack, repository structure and build conventions

- **Status:** Accepted (direction and build conventions given by the user, 2026-12-01; admin UI framework choice proposed by the AI)
- **Related:** NFR-01, NFR-02, NFR-05, NFR-08, ADR-008, ADR-010, `03-architecture.md` §3, §9, §12 (D-16)

## Context

The user's stack advice: Gradle, Docker, Kotlin + Reactor, MongoDB, WebFlux, and a simple Angular or React admin. The workload is mostly I/O: polling external APIs, SMTP and Slack calls. Scale is small (NFR-05) and the timebox is 24h.

The user then asked for a **multi-microservice project** with the functionality cut into **2 separate applications**, Gradle as the dependency management tool prepared for multi-module, and a fixed set of commands, repository structure and build conventions taken from their earlier projects.

## Decision

### Services

| Application | Language | Owns | Talks to |
|---|---|---|---|
| `alerting-service` | Kotlin | Users, auth, channel configs, rules, sources (polling), events, matching, admin API | Publishes delivery requests to RabbitMQ through the outbox (ADR-010) |
| `notification-service` | Kotlin | Consumers, channel adapters (ADR-008), retry queues, delivery log in MongoDB | Consumes delivery requests from RabbitMQ |

- Each service has its **own MongoDB database** (same Mongo instance in the POC) and runs, deploys and scales on its own.
- No gateway service. With two services, the admin UI's nginx routes by path prefix. The exact routes are left open (D-16).

### Stack

| Concern | Choice |
|---|---|
| Language / runtime | Kotlin 2.x on a **JVM 17 toolchain** (set in `lang.kotlin-conventions`). Java modules use the same toolchain through `lang.java-conventions` |
| Framework | Spring Boot with **Spring WebFlux** (Netty) |
| Reactive types | **Project Reactor** (`Mono` / `Flux`) + `reactor-kotlin-extensions` |
| Persistence | **MongoDB** via Spring Data MongoDB Reactive (`commons/mongo-reactive`) |
| Messaging | **RabbitMQ** via Spring AMQP, wrapped in `commons/rabbit-reactive` (ADR-010, D-13) |
| Future workflows | **Temporal** – not in the POC (ADR-011) |
| Build / dependency management | **Gradle** (Kotlin DSL) multi-module build, always run through `./gradlew`; version catalog + `java-platform` BOM + convention plugins in `gradle/build-logic` |
| Code style | detekt (Kotlin); Checkstyle + PMD (Java). Configs in `gradle/build-logic/codestyle`: detekt 1.23.8 default config, PMD quickstart ruleset, Checkstyle placeholder. **Max line length 160** (detekt `MaxLineLength`, Checkstyle `LineLength`) |
| Packaging | **Docker**: `docker/docker-compose.infra.yml` (infra only), `docker/docker-compose.yml` (infra + services + admin UI) |
| Observability | `commons/observability` (Micrometer, Actuator); Prometheus + Grafana in `docker/` |
| Admin UI | **React + Vite + TypeScript**, served by nginx (built by npm, not Gradle) |
| HTTP client | Spring `WebClient` with per-call timeouts (NFR-06), shared setup in `commons/web` |
| Email | Spring Mail (`JavaMailSender`) on `Schedulers.boundedElastic()` |
| Tests | JUnit 5, Kotest assertions, `StepVerifier`, embedded MongoDB (`support.mongodb-tests`), Testcontainers RabbitMQ, WireMock, GreenMail, ArchUnit; `componentTest` suite per service |

*Pin all versions in `libs.versions.toml` at implementation time (verify current stable).*

### Commands

Example module: `:services:catalog-service`. Swap in the real module path (`:services:alerting-service`, `:services:notification-service`).

```bash
./gradlew check                                            # whole build: compile, tests, detekt, Checkstyle, PMD
./gradlew :services:catalog-service:check                  # one module
./gradlew :services:catalog-service:test                   # unit tests
./gradlew :services:catalog-service:componentTest          # component tests (support.componentTest)
./gradlew :services:catalog-service:detekt                 # run after every Kotlin change in the module
./gradlew :services:<java-module>:checkstyleMain :services:<java-module>:pmdMain   # run after every Java change, if the tasks exist
./gradlew :services:catalog-service:bootRun                # run one service locally against the infra stack

# run from docker/
docker compose -f docker-compose.infra.yml up -d           # mongo, rabbitmq, mailpit, prometheus, grafana
docker compose -f docker-compose.infra.yml down
docker compose -f docker-compose.yml up --build            # full system (NFR-01)
```

Rules:
- Always use `./gradlew`. Never use a locally installed `gradle`.
- After Kotlin code changes, rerun `detekt` on the affected module. After Java code changes, rerun `checkstyleMain pmdMain` if they exist.
- `./gradlew check` must pass before a commit.

### Repository structure

```
settings.gradle.kts              includes all modules + build-logic, platform substitution
gradle.properties                build flags, embedded Mongo settings
gradle/wrapper/                  committed wrapper (jar + properties with sha256)
gradle/build-logic/
  versions/libs.versions.toml    the only place where versions live
  settings-plugins/              settings plugins (repositories, catalog wiring)
  platform/                      java-platform BOM
  plugins/                       convention plugins (prep.*), logic in src/main/kotlin
  codestyle/                     detekt.yml (detekt default), pmd.xml (PMD quickstart), checkstyle.xml (placeholder)
commons/
  mongo-reactive/                reactive Mongo config, base repositories, index setup
  mongo-test-support/            embedded Mongo fixtures for tests
  rabbit-reactive/               RabbitMQ topology helpers, publisher confirms, listener setup
  observability/                 Micrometer, Actuator, logging defaults
  web/                           WebFlux error handling, WebClient factory with timeouts
services/
  alerting-service/              Kotlin; users, rules, sources, matching, admin API; publishes delivery.requested
  notification-service/          Kotlin; consumes delivery.requested, channels, delivery log in Mongo
admin-ui/                        React + Vite + TS (npm build, not a Gradle project)
docker/
  docker-compose.yml             infra + services + admin-ui
  docker-compose.infra.yml       mongo, rabbitmq, mailpit, prometheus, grafana
  prometheus/                    scrape config
  grafana/                       provisioned datasources and dashboards
```

Gradle project paths mirror directories (`services/catalog-service` → `:services:catalog-service`).

### Build conventions

#### Versions

- Versions live **only** in `libs.versions.toml`, never in a module build file.
- Sections: `[versions]`, `[libraries]`, `[bundles]`, `[plugins]`. Each is sorted alphabetically.
- BOM-managed libraries have no version. The BOM itself always has one.
- Use `strictly` only for known breakers (`mongodb-driver`, `springBoot`).
- Prefer bundles (`reactor`, `kotlin`, `jackson-default`, `spring-webflux-default`, `observability`) over single libraries.
- Plugins are declared in the catalog too and applied via `alias(libs.plugins.x)`.
- **Gradle wrapper:**
  - the wrapper is committed
  - `gradle-wrapper.properties` has `distributionSha256Sum` and uses the `-bin` distribution
  - wrapper upgrades are separate commits

#### Platform

- `gradle/build-logic/platform` is a `java-platform`. It imports third-party BOMs via `api(platform(...))` and adds `constraints` for libraries without a BOM.
- It's substituted into the main build with `includeBuild(...)` + `dependencySubstitution`. `common.module-conventions-nodeps` adds it to every module.

To add a library:
1. Add it to `libs.versions.toml` first, without a version if a BOM manages it.
2. If no BOM manages it, add the version in `[versions]` and a `constraints` entry in the platform. Then use it from the module through `libs.<name>` or a bundle.

#### Convention plugins

- IDs have the form `<prefix>.<layer>.<purpose>`, with the prefix `prep`.
- A module applies one `module` plugin, one `lang` plugin and optional `support` plugins.

Example `services/catalog-service/build.gradle.kts`:

```kotlin
plugins {
    id("prep.module.webflux-app")
    id("prep.lang.kotlin-conventions")
    id("prep.support.componentTest")
    id("prep.support.mongodb-tests")
}

springBoot {
    mainClass.set("com.example.catalog.CatalogServiceApplicationKt")
}

dependencies {
    implementation(libs.bundles.reactor)
    implementation(project(":commons:mongo-reactive"))
    implementation(project(":commons:rabbit-reactive"))

    testImplementation(libs.reactor.test)
}
```

The table drops the `prep.` prefix (`common.app-conventions` = `prep.common.app-conventions`).

| Plugin | Purpose |
|---|---|
| `common.module-conventions-nodeps` | Base for every module: group, repositories, the platform added to all configurations, reproducible archives |
| `common.module-conventions` | `module-conventions-nodeps` + the shared default dependencies (e.g. logging, Kotlin/Jackson bundles) |
| `common.test-conventions` | JUnit Platform, test logging, shared test dependencies (JUnit 5, Kotest assertions) |
| `common.app-conventions` | Spring Boot plugin, `bootJar`, Docker image, Actuator/observability defaults for runnable apps |
| `module.webflux-app` | A Spring WebFlux application: `common.app-conventions` + `spring-webflux-default` bundle |
| `module.library` | A plain library for `commons/*`: `java-library`, no Boot jar |
| `lang.kotlin-conventions` | JVM 17 toolchain, `allWarningsAsErrors`, `-java-parameters -Xjvm-default=all -Xjsr305=strict`, `kotlin-spring` plugin |
| `lang.java-conventions` | Toolchain 17, `-Werror` on main only, `-parameters`, Checkstyle, PMD |
| `support.componentTest` | Separate `componentTest` source set and task, wired into `check` |
| `support.mongodb-tests` | Embedded MongoDB for tests, using `embedded.mongodb.version` / `embedded.mongodb.port` |
| `codestyle.detekt` | detekt with the shared config from `gradle/build-logic/codestyle`, wired into `check` |

Rules:
- Keep plugins small and single-purpose. Add a new plugin instead of adding conditionals to an existing one.
- Real logic goes into Kotlin classes in `plugins/src/main/kotlin`, not into script bodies.
- Use the lazy task API (`tasks.register`, `Provider` / `Property`).
- No `allprojects {}` / `subprojects {}`, no `buildSrc`.
- Use `implementation` by default. Use `api` only when the type is part of the module's public API.

#### Reproducible jars

- No `Implementation-Version`, no file timestamps (`isPreserveFileTimestamps = false`, `isReproducibleFileOrder = true`), so an unchanged module gives a byte-identical jar.
- Never add build time, git hash or version to the manifest or resources.

#### gradle.properties

```properties
org.gradle.parallel=true
org.gradle.caching=true
org.gradle.configuration-cache=true
embedded.mongodb.version=<pinned>   # verify at implementation time
embedded.mongodb.port=0             # 0 = random free port
```

- Contains build flags (parallel, build cache, configuration cache) and `embedded.mongodb.version` / `embedded.mongodb.port` (0 = random).
- Never commit `org.gradle.java.home` or credentials.
- Everything must work with the configuration cache, so no `project` access at execution time.

## Alternatives considered

| Option | Why not (for this POC) |
|---|---|
| Single deployable `backend` (previous version of this ADR) | Simpler, but the user asked for 2 separate applications. The split follows the existing producer/consumer seam of ADR-010 |
| Four services as in the user's template (catalog, order, notification, gateway) | Template only. This domain has two natural parts; `catalog-service` is kept as the example path in commands and build files |
| Dedicated `gateway-service` | Not worth a third app for two backends; the admin UI's nginx routes by path. It can be added later under `services/` |
| `buildSrc` / `allprojects {}` | Rejected by the build conventions: they invalidate the whole build on change and hide cross-module config |
| Maven | The user chose Gradle |
| Kotlin **coroutines** instead of Reactor | Spring's preferred Kotlin style and easier to read. Rejected only because the user asked for Reactor; WebFlux supports both, so a later switch is local |
| Spring MVC (blocking) | Would work at this scale, but the user chose WebFlux. Fan-out HTTP polling suits non-blocking I/O |
| PostgreSQL | Strong unique constraints, joins for admin listings, `SKIP LOCKED` for the queue. Rejected because the user chose MongoDB. Everything needed (unique compound indexes, atomic `findOneAndUpdate`, TTL indexes) exists in MongoDB too |
| Angular admin | Fine too, but heavier (modules, RxJS, CLI) for ~5 read-only tables plus 3 action buttons |

## Consequences

- ➕ Ingest/matching and dispatch deploy and scale independently (NFR-08). A Slack outage can't slow down the API.
- ➕ Versions, plugins and build logic are in one place. Adding a service = a new directory + a `build.gradle.kts` with 3–4 plugin IDs.
- ➕ Reproducible jars + configuration cache + build cache keep builds fast and incremental.
- ➕ MongoDB handles flexible `settings` / `condition` / `raw` payloads per channel and source type without schema migrations.
- ➖ **Cross-service data ownership is open (D-16).** ADR-010's consumer loads the event and channel settings from MongoDB. With one database per service, notification-service can't read alerting-service's data, so the message contract, where channel secrets live and the admin routes for the delivery log must be decided. ADR-010 and `03-architecture.md` need a follow-up update.
- ➖ More build setup up front (build-logic, platform, codestyle configs) before the first feature compiles.
- ➖ Two services = two failure domains plus RabbitMQ between them. End-to-end tests need the infra compose stack.
- ➖ **Blocking pieces must be isolated:** `JavaMailSender` and bcrypt hashing run on `boundedElastic`, otherwise they'd block Netty event loops. This is a review checkpoint for generated code.
- ➖ No joins: admin views (e.g. user list with rule/channel counts, AC-28.1) need aggregation pipelines or small extra queries. Acceptable at this scale.
- ➖ No multi-document transactions are used. The design relies on single-document atomicity plus unique indexes (`03-architecture.md` §4).
- ➖ Spring AMQP listeners are thread-based, not Reactor; they run on their own pool, off the Netty event loop (ADR-010).
- ➖ Reactor stack traces are hard to debug; use `checkpoint()` / Reactor debug agent in dev.
