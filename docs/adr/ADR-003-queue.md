# ADR-003 – Dispatch queue: MongoDB job collection, not Kafka

- **Status:** **Superseded by [ADR-010](ADR-010-rabbitmq-dispatch.md)** (2026-12-01: the user asked for RabbitMQ producer/consumer for scalability). Originally accepted with the direction "a DB-backed job table is likely enough; argue against Kafka".
- **Still valid:** the *Why not Kafka* section, and MongoDB `deliveries` as the source of truth and delivery log. **Replaced:** polling the collection as the queue.
- **Related:** US-20–23, US-27, US-29, NFR-05, BL-04, `03-architecture.md` §7.4

## Context

Matched notifications must be sent asynchronously, retried with backoff (US-23), visible to admins with status and error (US-22, US-27), and retryable by hand (US-29). Volume: a few thousand events/day and hundreds of users, so at most some thousands of deliveries/day, i.e. well under 1 message/second on average.

## Decision

**Use the `deliveries` collection in MongoDB as the queue.** A delivery document *is* the job:

- Enqueue = `insert` with `status = PENDING`, `nextAttemptAt = now`. A unique index on `(eventId, ruleId, channelConfigId)` makes enqueuing idempotent (AC-21.1).
- Claim = `findOneAndUpdate({status: PENDING, nextAttemptAt ≤ now, lockedUntil < now}, {$set: {lockedUntil: now + 60s}})`, polled every ~1 s, up to *N* in parallel per channel type.
- Result: `SENT`, or a `PENDING` reschedule with backoff (1, 5, 15 min, or Slack's `Retry-After`), or `FAILED`.
- Lease expiry (`lockedUntil`) recovers jobs claimed by a crashed worker.
- Manual retry = `FAILED → PENDING` (US-29).
- The same document holds `attempts`, `attemptLog[]` and `lastError`, so it **is** the delivery log, and queue state and log can't drift apart.

## Why not Kafka

| Concern | Kafka | Mongo job collection |
|---|---|---|
| Throughput needed | Built for 10⁵+ msg/s; we need < 1 msg/s | Plenty |
| Delayed retry / backoff per message | Not native; needs retry topics or a separate scheduler | One field: `nextAttemptAt` |
| Admin queries ("all FAILED Slack deliveries yesterday") | Not queryable; you'd still have to store state in a DB | A normal indexed query |
| Manual retry of one message | Re-publish plus bookkeeping | Update one document |
| Exactly-once | Still at-least-once towards external APIs, so idempotency is needed anyway | Unique index + lease |
| Operations | Extra broker (KRaft), topics, partitions, consumer groups, monitoring, another container | Uses the DB we already run |
| Failure modes | Two systems (Kafka + DB) to keep consistent ("dual write") | One system, single-document atomic updates |

Kafka would add infrastructure and a dual-write problem and still not give us the queryable status the admin view requires.

**Kafka still has a place as an *output*** (BL-04): publishing alerts to other systems is a legitimate use. That's an output adapter, not the internal queue.

Also rejected: RabbitMQ / Redis Streams (extra infrastructure, same queryability gap); an in-memory Reactor `Sinks` queue (loses work on restart, can't satisfy US-22/US-29).

## Consequences

- ➕ No new infrastructure; easy to test with Testcontainers; the admin view comes for free.
- ➕ Restart-safe, and idempotent through the unique index.
- ➖ Polling the collection every second creates a tiny constant load. Fine at this scale. Optimization if needed: MongoDB change streams (requires a replica set).
- ➖ **At-least-once *attempts*:** a crash after the provider accepted a message but before `SENT` is stored leads to a resend when the lease expires. At most one Delivery per (event, rule, channel) is guaranteed, not exactly one provider message. Accepted for the POC.
- **When to revisit:** sustained > ~100 deliveries/s, several independent consumer services, or a need for event streaming to other teams. Then add Kafka *next to* the DB state, not instead of it.
