# ADR-010 – Dispatch via RabbitMQ (producer → queue → consumer)

- **Status:** Accepted (direction given by the user, 2026-12-01). **Supersedes ADR-003.**
- **Related:** US-20–23, US-27, US-29, NFR-05, ADR-008, ADR-011, `03-architecture.md` §2, §7.4, §7.6

## Context

ADR-003 used the MongoDB `deliveries` collection as a polled job queue. The user asked for a redesign: **producers put new messages on RabbitMQ and consumers process them**, so dispatch can scale horizontally and producers are decoupled from slow channels.

The requirements that still apply: at most one delivery per (event, rule, channel) (AC-21.1), retry with backoff and `Retry-After` (US-23), a queryable delivery log for admins (US-22, US-27), manual retry (US-29).

## Decision

1. **MongoDB stays the source of truth.** The `deliveries` document still holds status, attempts, attempt log and last error. The admin view keeps reading MongoDB, because RabbitMQ isn't queryable.
2. **RabbitMQ carries work, not state.** A message is a *claim check*: `{deliveryId, channelType, attempt}`. Consumers load the delivery, event and channel settings from MongoDB, so secrets (webhook URLs) and personal data never sit in the broker, and messages can't go stale.
3. **Topology** (declared at startup from `ChannelRegistry`, so a new channel still means one class + one config entry, ADR-008):

| Element | Name | Purpose |
|---|---|---|
| Exchange (direct) | `alerting.deliveries` | Routing key = channel type (`EMAIL`, `SLACK`, `CONSOLE`) |
| Queue per channel type | `deliveries.email`, `deliveries.slack`, `deliveries.console` | Isolation: a Slack outage or rate limit doesn't hold up email; scale each consumer pool on its own |
| Retry wait queues | `deliveries.retry.1m`, `.5m`, `.15m` | Per-queue TTL; dead-letter back to `alerting.deliveries` with the original routing key → backoff without a scheduler |
| Dead-letter queue | `deliveries.dlq` | Poison messages only (unparseable, unknown deliveryId); final *business* failures go to `FAILED` in MongoDB |

All queues are durable, messages are persistent, and publisher confirms are on.

4. **Producer = outbox relay** (avoids the dual-write problem):
   - The matcher only **inserts** the `Delivery` (`PENDING`, `publishedAt = null`) into MongoDB, idempotently through the unique index.
   - The `OutboxRelay` publishes unpublished deliveries and sets `publishedAt` after the broker confirms.
   - The `StaleDeliverySweeper` republishes `PENDING` deliveries whose `publishedAt` is older than a threshold (e.g. 20 min, longer than the longest retry wait), which recovers lost messages.
5. **Consumer:**
   - manual ack
   - `prefetch` = concurrency limit per channel type (e.g. Slack 1–2)
   - atomically claims the delivery in MongoDB (`findOneAndUpdate` `status=PENDING`, `lockedUntil < now`). If the delivery is already `SENT` or `FAILED`, it acks and skips, which makes duplicate messages harmless.
   - calls `adapter.send()` with a timeout (NFR-06), then applies the `DeliveryResult`:
     - `Sent` → `SENT`, ack
     - `TemporaryFailure` and attempts < 3 → publish to the retry wait queue for that attempt (`Retry-After` rounded up to the next bucket), ack
     - `PermanentFailure` or attempts exhausted → `FAILED`, ack
6. **Manual retry (US-29):** `FAILED → PENDING`, `publishedAt = null`, and the relay republishes it.
7. **Client library:** Spring AMQP (`spring-boot-starter-amqp`). It's mature, auto-configured, supports publisher confirms, declarative topology and Testcontainers. Listener containers run on their own thread pool, so blocking on `adapter.send()` (with a timeout) there **doesn't block Netty event loops**.

## Alternatives considered

| Option | Why not |
|---|---|
| Keep the MongoDB polled queue (ADR-003) | Works at POC scale but couples dispatch to DB polling; the user wants a scalable producer/consumer design |
| Kafka | ADR-003's arguments still hold: no per-message ack or delay, not queryable, heavier operations. RabbitMQ gives competing consumers, per-message ack and DLX/TTL retries out of the box. Kafka stays as a possible *output* (BL-04) |
| `reactor-rabbitmq` instead of Spring AMQP | Fully non-blocking, but as far as the AI knows the project is much less actively maintained *(verify)*; there's no gain at this volume |
| RabbitMQ delayed-message plugin for backoff | Needs a non-default plugin in the broker image; TTL + DLX wait queues work on stock RabbitMQ |
| Full payload in the message | Secrets and personal data in the broker; stale data on retry; bigger messages |
| Publishing directly from the matcher (no outbox) | A crash between the Mongo insert and the publish leaves a delivery that never gets sent |

## Consequences

- ➕ Dispatch scales horizontally: run more consumer instances or raise concurrency per channel queue.
- ➕ Channel isolation through per-type queues; backpressure through prefetch.
- ➕ The broker absorbs bursts (e.g. a big earthquake matching many rules).
- ➖ **One more piece of infrastructure** (RabbitMQ container, management UI on 15672) and a second failure domain.
- ➖ More moving parts: outbox relay, sweeper, retry queues. Each needs tests (Testcontainers RabbitMQ).
- ➖ Delivery is still **at-least-once *attempts*** (crash after the provider accepts but before ack/`SENT`). The MongoDB claim and status check keep duplicates rare, but can't make them impossible with external APIs.
- ➖ `Retry-After` is rounded up to fixed buckets (1/5/15 min), so it isn't followed exactly. Acceptable; Temporal timers (ADR-011) would remove this limitation.

## Deviation (2026-12-02, D-16)

- With two services and one database each (ADR-001), the consumer can't load the event and channel from alerting-service's MongoDB. **User decision: publish the full message.**
- `DeliveryRequestMessage` (`commons/rabbit-reactive`) carries the notification text, rule name, unsubscribe URL and the channel `settings`. This reverses the "Full payload in the message" row above: secrets and personal data now pass through the broker (local POC, no TLS) and are stored in notification-service's `deliveries` for resend.
- Kept from this ADR: outbox with `publishedAt` + publisher confirms, exchange `alerting.deliveries`, one queue per channel type with DLX → `deliveries.dlq`, unique `(event, rule, channel)` on both sides.
- Not built in the POC: sweeper, TTL wait queues / backoff (D-21). The outbox relay retries unpublished requests on every run.
