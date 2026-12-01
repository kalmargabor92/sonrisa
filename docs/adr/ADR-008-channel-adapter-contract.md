# ADR-008 – Channel adapter contract

- **Status:** Proposed (based on the user's "send(events) → DeliveryResult" and "Event = recipient + notification"; deviations D-1/D-2 in `03-architecture.md` §12)
- **Related:** US-07 (AC-07.1–07.7), US-23, US-31, BL-01, BL-03–05

## Context

The brief requires "flexible enough that we can add more channels later". The PO also named Firebase push and Kafka as future outputs. The user asked to show that **adding a channel = one class + one config entry**, proven with a fake channel.

## Decision

1. One interface, `ChannelAdapter { type; validate(settings); mask(settings); send(OutboundMessage): Mono<DeliveryResult> }` (full code in `03-architecture.md` §5).
2. **`OutboundMessage = recipient + notification`**: the recipient holds the user/channel IDs and type-specific settings; the notification is channel-neutral content. Each adapter formats its own payload (AC-07.4).
3. **`DeliveryResult` is a sealed type:** `Sent`, `TemporaryFailure(reason, retryAfter?)`, `PermanentFailure(reason)`. Adapters classify errors; the shared dispatcher decides about retries (AC-07.5). `send` never throws.
4. **`type` is a string**, and adapters are discovered as Spring beans by `ChannelRegistry`. There's no central enum or `when` to edit. Unknown type → "unsupported channel type" (AC-07.7).
5. Activation per adapter through a config property (`alerting.channels.<type>.enabled`, `@ConditionalOnProperty`). Email and Slack are on by default.
6. **Proof:** a `ConsoleChannelAdapter` (log only), enabled by one `application.properties` entry. It's used in the dev profile and in the e2e test (AC-07.2). An ArchUnit test checks that core packages don't depend on concrete adapters (AC-07.1).
7. One message per `send` call (not `send(events)` in bulk), so status, retry and logging stay per delivery.
8. **Broker-agnostic:** adapters know nothing about RabbitMQ. The messaging layer declares one queue per registered `type` (`deliveries.<type>`) from `ChannelRegistry`, so a new adapter gets its queue automatically and the "one class + one config entry" rule still holds (ADR-010). The same contract maps onto Temporal activities later (ADR-011).
9. The interface doesn't assume a user. A future system output (Kafka, BL-04) can use a `Recipient` for a system target; the POC only creates per-user deliveries (AC-07.6, I-11).

## Alternatives considered

| Option | Why not |
|---|---|
| `send(events: List<…>)` batch API | Partial failures in a batch make per-message status and retry complex; no channel in scope needs batching. BL-01 combines at the *notification* level instead |
| `enum ChannelType` + `when` in the dispatcher | Every new channel edits shared code; breaks "one class + one config entry" |
| Adapters throw exceptions | Error classification would leak into the dispatcher (it would need to know SMTP or HTTP codes) |
| Plugin JARs / ServiceLoader | Overkill for one deployable; Spring beans are enough |

## Consequences

- ➕ New channels (Webhook, Teams, SMS, FCM) are isolated packages; core code and tests stay unchanged.
- ➕ Retry policy, delivery log and admin views work for every channel for free.
- ➖ Channel-specific features (Slack threads, email attachments) must fit the neutral `Notification`, or be added as optional fields.
- ➖ `settings` is an untyped `Map<String, String>` at the boundary; each adapter must validate strictly (AC-07.3).
