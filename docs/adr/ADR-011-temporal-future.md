# ADR-011 – Temporal for durable delivery workflows (future)

- **Status:** Proposed – **future improvement, not part of the POC** (direction given by the user, 2026-12-01)
- **Related:** BL-06, BL-01, US-22, US-23, US-29, ADR-010

## Context

The user wants Temporal considered as a future improvement *"to send and track messages"*. ADR-010 builds sending and tracking from several pieces: Mongo status, outbox relay, sweeper, TTL retry queues and a lease. That's fine for one send-with-retry, but it gets harder once delivery becomes a **multi-step, long-running process**, for example:
- escalation: "Slack failed 3× → fall back to email"
- acknowledgement: "if the user didn't acknowledge within 15 min → notify again"
- combining or digesting several matches into one message (BL-01)
- exact `Retry-After` timers, or provider rate-limit windows of hours

## Decision (for later)

When one of the triggers below appears, model **each notification as a Temporal workflow**:

```
DeliveryWorkflow(matchId)
  ├─ for each channel of the rule:
  │    activity send(channel, notification)   ← existing ChannelAdapter, unchanged
  │    retry policy: exponential backoff, non-retryable = PermanentFailure
  │    honour Retry-After with a durable timer
  ├─ optional: escalate to fallback channel
  ├─ optional: wait for "ack" signal with timeout
  └─ record each step to Mongo `deliveries` (admin view keeps working)
signals: retry (US-29), cancel/unsubscribe (US-24)
query:   current state → admin "track" view
```

- **ChannelAdapter (ADR-008) stays unchanged:** `send()` becomes an activity, and `DeliveryResult` maps onto Temporal retry semantics (temporary → retryable, permanent → non-retryable).
- RabbitMQ (ADR-010) would no longer be needed for dispatch; the matcher would *start a workflow* instead of inserting into an outbox. It could stay for other async hand-offs.
- Temporal's own UI and visibility give per-message history ("track"). The Mongo delivery log stays as the admin-facing read model.

## Why not now

| Concern | Detail |
|---|---|
| Not needed for Must scope | The POC has single-step send-with-retry; ADR-010 covers it |
| Infrastructure | Temporal server + its own persistence (PostgreSQL/MySQL/Cassandra; **MongoDB isn't a supported persistence store** as far as the AI knows *(verify)*) → another database to run |
| Learning curve | Deterministic workflow code, versioning, worker deployment |
| Reactive fit | The Temporal Java SDK is thread-based, not Reactor; activities would block on `send()` in worker threads, which is fine but a different model *(verify for Kotlin SDK maturity)* |

## Triggers to adopt

- Any backlog item that needs multi-step or long-waiting flows (escalation, acks, digests, BL-01 with time windows).
- Retry/timing rules that TTL buckets can't express.
- A need for a per-message audit trail beyond the delivery log.

## Consequences

- ➕ Retries, timers, escalation and tracking become plain code with durable state; the sweeper, outbox and retry queues would no longer be needed for dispatch.
- ➕ Built-in history/visibility for "track messages".
- ➖ Heavier platform (server, DB, workers), and a migration from ADR-010 when it's adopted.
- Keeping `ChannelAdapter` and `DeliveryResult` free of RabbitMQ types now keeps that migration cheap. This is a **design constraint for the POC code**.
