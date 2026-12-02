# Sonrisa – alerting POC

Users set up alerts and get notified when something important happens (earthquakes, market moves, news). There are two Spring Boot WebFlux services (Kotlin, Reactor, MongoDB, RabbitMQ) in one Gradle multi-module build, plus a React admin UI.

POC scope: email is the only real channel. **Slack is a TODO, skipped due to token price and time.** The admin simulator is the only event source (USGS, RSS and market ingest are cut for time and money). Details: `docs/04-implementation-status.md`.

| Part | Port | Path | Endpoints |
|---|---|---|---|
| `alerting-service` | 8080 | `:services:alerting-service` | public: `POST /api/auth/register`, `GET /unsubscribe/{token}` · USER: `GET /api/auth/me` · ADMIN: `GET /api/admin/users[/{id}]`, `GET /api/admin/rules`, `GET /api/admin/events`, `GET /api/admin/sources`, `POST /api/admin/simulator/events`; matcher every 10 s, outbox relay every 2 s |
| `notification-service` | 8081 | `:services:notification-service` | ADMIN: `GET /api/admin/deliveries`, `POST /api/admin/deliveries/{id}/resend`; consumes `deliveries.<type>` queues, sends email |
| `admin-ui` | 5173 | `admin-ui/` (npm) | Vite dev server, proxies `/api/admin/deliveries` → 8081 and `/api`, `/unsubscribe` → 8080 |

Flow: simulator event → matcher → outbox (`delivery_requests`) → RabbitMQ `alerting.deliveries` → notification-service → email (Mailpit) → delivery log.

> ⚠️ **Not reviewed by a developer and not production-ready** (24h time cap). Read `docs/06-developer-notes.md` first: open review findings, effort to production (≥ 1 week), missing DevOps/deployment.

Design docs: `docs/` (requirements, architecture, ADRs, code review `05`, developer notes `06`). Build conventions: `docs/adr/ADR-001-stack.md`. What's implemented: `docs/04-implementation-status.md`.

## Prerequisites

- **JDK 17** on `JAVA_HOME` (the Kotlin toolchain is 17)
- **Docker** with Compose v2, for MongoDB / RabbitMQ / Mailpit, and for the Testcontainers RabbitMQ tests
- **Node.js 18+** with npm, for `admin-ui` only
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

- Component tests start an **embedded MongoDB** (version in `gradle.properties` → `embedded.mongodb.version`, random port).
- Broker tests (`OutboxRelayComponentTest`, `DeliveryFlowComponentTest`) start RabbitMQ with **Testcontainers** (`rabbitmq:4.1-management`). Without Docker they are skipped, not failed.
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

Use one terminal per service. Both need the same admin credentials (alerting-service seeds the account, notification-service checks it):

```bash
export ADMIN_EMAIL=admin@example.com ADMIN_PASSWORD='change-me-123'
ALERTING_DEMO_ENABLED=true ./gradlew :services:alerting-service:bootRun   # http://localhost:8080, seeds the demo user/channel/rule
./gradlew :services:notification-service:bootRun                         # http://localhost:8081
```

Without `ADMIN_EMAIL` / `ADMIN_PASSWORD` no admin is seeded and all admin calls get `401` (a warning is logged).

Each service uses its own database on the local MongoDB (`alerting`, `notification`). To use another MongoDB, set `MONGODB_URI`:

```bash
MONGODB_URI=mongodb://otherhost:27017/alerting ./gradlew :services:alerting-service:bootRun
```

Try it (email demo, AC-04.3):

```bash
A="$ADMIN_EMAIL:$ADMIN_PASSWORD"
curl -s localhost:8080/actuator/health
curl -s -u "$A" localhost:8080/api/auth/me
curl -s -u "$A" -X POST localhost:8080/api/admin/simulator/events -H 'Content-Type: application/json' \
     -d '{"category": "EARTHQUAKE", "title": "M 7.1 - Simulated", "severity": "CRITICAL", "magnitude": 7.1, "latitude": -33.45, "longitude": -70.66}'
# within ~15 s: the email shows up in Mailpit at http://localhost:8025
curl -s -u "$A" "localhost:8081/api/admin/deliveries?status=SENT"
curl -s -u "$A" "localhost:8080/api/admin/sources"
```

The demo rule fires for earthquakes with magnitude ≥ 6.0 and mails `demo@example.com` (`alerting.demo.*`). The email has an unsubscribe link (`/unsubscribe/{token}`); after opening it, that channel gets no further alerts. To try a failed delivery and resend, stop Mailpit, inject an event, start Mailpit again and press **Resend** in the admin UI.

## 4. Admin UI

```bash
cd admin-ui
npm install          # dependency versions in package.json: verify they are current
npm run dev          # http://localhost:5173, both services must run
npm run build        # type check + production build into dist/
```

Log in with `ADMIN_EMAIL` / `ADMIN_PASSWORD`. Credentials are kept in memory only, so a reload logs you out (ADR-005). Tabs: Users (click a row for rules and channels), Rules, Events, Deliveries (status/channel filters, Resend for `FAILED`), Sources, Simulator.

## 5. Run as a jar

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
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | – (blank) | both: the seeded admin (alerting) and the only admin login (notification) |
| `SPRING_RABBITMQ_HOST`, `SPRING_RABBITMQ_PORT` | `localhost`, `5672` | both |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` | `localhost`, `1025` (Mailpit) | notification-service |
| `ALERTING_CHANNELS_EMAIL_FROM` | `alerts@sonrisa.local` | notification-service: sender address |
| `ALERTING_OUTBOX_ENABLED`, `ALERTING_OUTBOX_INTERVAL_MS` | `true`, `2000` | alerting-service: outbox relay |
| `ALERTING_PUBLIC_BASE_URL` | `http://localhost:8080` | alerting-service: base of unsubscribe links |
| `ALERTING_DEMO_ENABLED` | `false` | alerting-service: seeds demo user, EMAIL channel, rule (`alerting.demo.*`) |

## Troubleshooting

| Problem | Fix |
|---|---|
| `Cannot find a Java installation … languageVersion=17` | Install JDK 17 and set `JAVA_HOME` (Gradle uses it for the toolchain) |
| `bootRun` fails with a MongoDB connection timeout | Start the infra stack (step 2), or set `MONGODB_URI` |
| Admin calls return `401` | `ADMIN_EMAIL` / `ADMIN_PASSWORD` not set, or different in the two services. An existing admin in the database isn't replaced: drop the `users` collection or use its credentials |
| No email arrives | Check RabbitMQ UI (http://localhost:15672, guest/guest) for messages in `deliveries.email` / `deliveries.dlq`, and the delivery's `lastError` in the admin UI |
| Port 8080/8081 already in use | `--args='--server.port=…'` or stop the other process |
| Embedded MongoDB download fails in tests | Check access to `fastdl.mongodb.org`, or set another `embedded.mongodb.version` in `gradle.properties` |
| Gradle wrapper download fails | `gradle/wrapper/gradle-wrapper.properties` points to an internal Artifactory mirror. Outside that network, use `https://services.gradle.org/distributions/gradle-8.14.3-bin.zip` |
| Stale build after changing build logic | `./gradlew --stop` and rerun; add `--no-configuration-cache` to rule out the configuration cache |
