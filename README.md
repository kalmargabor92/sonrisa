# Sonrisa – alerting POC

Users set up alerts and get notified by email or Slack when something important happens (earthquakes, market moves, news). There are two Spring Boot WebFlux services (Kotlin, Reactor, MongoDB) in one Gradle multi-module build.

| Service | Port | Gradle path | Endpoint so far |
|---|---|---|---|
| `alerting-service` | 8080 | `:services:alerting-service` | `POST /api/auth/register`, `GET /api/admin/users[/{id}]`, `GET /api/admin/events`; matcher every 10 s |
| `notification-service` | 8081 | `:services:notification-service` | `GET /api/admin/deliveries` |

Design docs: `docs/` (requirements, architecture, ADRs). Build conventions: `docs/adr/ADR-001-stack.md`. What's implemented: `docs/04-implementation-status.md`.

## Prerequisites

- **JDK 17** on `JAVA_HOME` (the Kotlin toolchain is 17)
- **Docker** with Compose v2, for MongoDB / RabbitMQ / Mailpit
- No local Gradle installation. Always use `./gradlew`; the wrapper downloads Gradle 8.14.3 on the first run

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)   # macOS; on Linux point it to your JDK 17
```

## 1. Build and test

```bash
./gradlew check                                         # compile, unit + component tests, detekt – whole build
./gradlew :services:alerting-service:check              # one module
./gradlew :services:alerting-service:test               # unit tests only
./gradlew :services:alerting-service:componentTest      # Spring + embedded MongoDB tests
./gradlew :services:alerting-service:detekt             # after Kotlin changes in that module
```

- Tests don't need Docker: component tests start an **embedded MongoDB** (version in `gradle.properties` → `embedded.mongodb.version`, random port).
- The first test run downloads the MongoDB binary from `fastdl.mongodb.org` into `~/.embedmongo`.
- Test reports: `services/<name>/build/reports/tests/`. Detekt reports: `services/<name>/build/reports/detekt/`.

## 2. Start the infrastructure

```bash
cd docker
docker compose -f docker-compose.infra.yml up -d        # mongo :27017, rabbitmq :5672 (UI :15672), mailpit :1025 (UI :8025)
cd ..
```

Stop it with `docker compose -f docker-compose.infra.yml down` from `docker/`. Add `-v` to also delete the MongoDB volume.

## 3. Run the services

Use one terminal per service:

```bash
./gradlew :services:alerting-service:bootRun            # http://localhost:8080
./gradlew :services:notification-service:bootRun        # http://localhost:8081
```

Each service uses its own database on the local MongoDB (`alerting`, `notification`). To use another MongoDB, set `MONGODB_URI`:

```bash
MONGODB_URI=mongodb://otherhost:27017/alerting ./gradlew :services:alerting-service:bootRun
```

Try it:

```bash
curl -s localhost:8080/actuator/health
curl -s -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \
     -d '{"email": "bob@example.com", "password": "s3cret-pw"}'
curl -s localhost:8080/api/admin/users
curl -s "localhost:8080/api/admin/events?category=EARTHQUAKE&page=0&size=50"
curl -s "localhost:8081/api/admin/deliveries?status=FAILED"
```

Events and deliveries stay empty until ingestion and dispatch are implemented. Rules have no API (POC scope cut, see `docs/04-implementation-status.md`); insert them into the `alert_rules` collection to try the matcher. ⚠️ The admin endpoints aren't secured yet (ADR-005 comes with the auth slice), so only run them locally.

## 4. Run as a jar

```bash
./gradlew :services:alerting-service:bootJar
java -jar services/alerting-service/build/libs/alerting-service.jar
```

Jars are reproducible: there's no version, timestamp or git hash in the jar, so an unchanged module builds byte-identical.

## Configuration

Spring config lives in `src/main/resources/application.properties` per service. You can override any property with an environment variable (`SERVER_PORT=9090`) or an argument:

```bash
./gradlew :services:alerting-service:bootRun --args='--server.port=9090'
```

| Variable | Default | Used by |
|---|---|---|
| `MONGODB_URI` | `mongodb://localhost:27017/<service>` | both services |
| `ALERTING_MATCHING_ENABLED` | `true` | alerting-service: runs the matcher scheduler |
| `ALERTING_MATCHING_INTERVAL_MS` | `10000` | alerting-service: delay between matcher runs |
| `ALERTING_MATCHING_BATCH_SIZE` | `100` | alerting-service: PENDING events per run |

## Troubleshooting

| Problem | Fix |
|---|---|
| `Cannot find a Java installation … languageVersion=17` | Install JDK 17 and set `JAVA_HOME` (Gradle uses it for the toolchain) |
| `bootRun` fails with a MongoDB connection timeout | Start the infra stack (step 2), or set `MONGODB_URI` |
| Port 8080/8081 already in use | `--args='--server.port=…'` or stop the other process |
| Embedded MongoDB download fails in tests | Check access to `fastdl.mongodb.org`, or set another `embedded.mongodb.version` in `gradle.properties` |
| Gradle wrapper download fails | `gradle/wrapper/gradle-wrapper.properties` points to an internal Artifactory mirror. Outside that network, use `https://services.gradle.org/distributions/gradle-8.14.3-bin.zip` |
| Stale build after changing build logic | `./gradlew --stop` and rerun; add `--no-configuration-cache` to rule out the configuration cache |
