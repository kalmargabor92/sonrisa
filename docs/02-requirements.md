# 02 – Requirements

Source: `docs/01-brief-analysis.md`, section **Decisions from investigation** (the source of truth). Where those decisions are silent, the agent filled the gap and marked it **[I-n]**. Every interpretation is listed in §13 for review. Nice-to-have items that are out of POC scope are in the backlog (§11).

## 1. Conventions

- **Story format:** *As a* role, *I want* goal, *so that* benefit.
- **Acceptance criteria (AC):** Given / When / Then. Each AC is meant to become one automated test, so it uses concrete values.
- **IDs:** `US-xx` for stories, `AC-xx.y` for acceptance criteria. Tests should reference the AC ID.
- **Scope (MoSCoW):**
  - **Must** – the POC fails without it
  - **Should** – important; planned within the 24h timebox
  - **Could** – only if time allows
  - **Won't** – explicitly out of scope this time
- **Roles:**
  - `USER` – external end user
  - `ADMIN` – internal user with the ADMIN role
  - `SYSTEM` – scheduled background processing
  - `DEVELOPER` – extends the codebase

## 2. Glossary

| Term | Meaning |
|---|---|
| Source | A data provider the system polls (USGS, market API, simulator…) |
| Event | A normalized item from a source: `id, source, sourceEventId, category, title, severity, location?, payload, occurredAt, fetchedAt` |
| Category | `EARTHQUAKE`, `MARKET`, `NEWS` (extensible) |
| Severity | Per-event importance coming from the source, mapped to `LOW / MEDIUM / HIGH / CRITICAL` **[I-1]** |
| Output adapter | A pluggable way of sending notifications (`EMAIL`, `SLACK`; later e.g. `FCM` push, `KAFKA`, `WEBHOOK`). Owns its config validation, message formatting, send call and error classification |
| Channel | A user's delivery destination for one output adapter, with adapter-specific config (email address, webhook URL, device token…) |
| System output | An output that isn't owned by a user and receives every notification (e.g. a Kafka topic for downstream systems). Backlog only (BL-04) |
| Rule | User-owned: category + condition + one or more of the user's channels |
| Delivery | One attempt to send one event to one channel because of one rule; status `PENDING / SENT / FAILED` |

## 3. Scope overview

| ID | Story | MoSCoW |
|---|---|---|
| **Access** |||
| US-01 | Log in | Must |
| US-02 | Role-based access | Must |
| US-03 | Self-registration | Must |
| **Channels** |||
| US-04 | Email channel | Must |
| US-05 | Slack channel | Must |
| US-06 | Send test message to a channel | Should |
| US-07 | Pluggable output adapters (email, Slack now; push, Kafka… later) | Must |
| **Rules** |||
| US-08 | Create an alert rule | Must |
| US-09 | Manage my rules (list, edit, enable/disable, delete) | Must |
| US-10 | Per-rule cooldown | Should |
| US-11 | Minimum severity condition | Could |
| US-12 | Preview a rule against recent events | Could |
| **Ingestion** |||
| US-13 | Earthquake events from USGS | Must |
| US-14 | Simulated event injection | Must |
| US-15 | Event deduplication and updates | Must |
| US-16 | Source failure isolation | Must |
| US-17 | Market price movements | Should |
| US-18 | News from RSS feeds | Could |
| US-19 | Multi-hazard disasters from GDACS | Could |
| **Delivery** |||
| US-20 | Match events to rules and notify | Must |
| US-21 | At-most-once delivery | Must |
| US-22 | Delivery log | Must |
| US-23 | Automatic retry with backoff | Should |
| US-24 | Unsubscribe from notifications | Must |
| **Admin** |||
| US-25 | Source health | Must |
| US-26 | Event listing | Must |
| US-27 | Delivery listing and troubleshooting | Must |
| US-28 | User listing (read-only) | Must |
| US-29 | Manually retry a failed delivery | Should |
| US-30 | Enable / disable a source | Should |
| US-31 | Secrets are masked | Should |

Won't-have items are listed in §10, and nice-to-have backlog items in §11.

---

## 4. Access

### US-01 Log in — **Must**
*As a* user or admin, *I want* to log in with email and password, *so that* only I can see and change my alerts.

- **AC-01.1** Given a registered user `anna@example.com` with password `Secret123!`, when she logs in with these credentials, then she is authenticated and gets the `USER` role.
- **AC-01.2** Given a registered user, when she logs in with a wrong password, then authentication fails with a generic "invalid credentials" message (it doesn't reveal whether the email exists).
- **AC-01.3** Given an unauthenticated request, when it calls any rule, channel or admin endpoint, then the response is `401 Unauthorized`.
- **AC-01.4** Given a stored user, when the user record is inspected, then the password is stored as a one-way hash (e.g. bcrypt), never in plain text.

### US-02 Role-based access — **Must**
*As the* operator, *I want* admin functions limited to `ADMIN`, and each user's data limited to that user, *so that* data and operations are protected.

- **AC-02.1** Given a logged-in `USER`, when she opens any admin view or endpoint, then the response is `403 Forbidden`.
- **AC-02.2** Given a logged-in `ADMIN`, when she opens the admin view, then access is granted.
- **AC-02.3** Given user A owns rule `R1`, when user B tries to read, edit or delete `R1`, then the response is `404 Not Found` (the rule's existence isn't revealed).
- **AC-02.4** Given the application starts with an empty database, when start-up finishes, then one `ADMIN` account exists, with credentials taken from configuration, not hard-coded **[I-2]**.

### US-03 Self-registration — **Must**
*As an* external user, *I want* to sign up with email and password, *so that* I can start using alerts without an admin.

- **AC-03.1** Given no account exists for `bob@example.com`, when Bob registers with a valid email and a password of at least 8 characters, then an account with the `USER` role is created.
- **AC-03.2** Given an account for `bob@example.com` already exists, when someone registers with the same email, then registration is rejected.
- **AC-03.3** Given someone registers, when the request asks for the `ADMIN` role, then the role is ignored and `USER` is assigned.
- **AC-03.4** Given a registered user, then there is no profile editing, password reset or account deletion in the POC. Registering and unsubscribing (US-24) are the only account actions (see §10).

## 5. Channels

### US-04 Email channel — **Must**
*As a* user, *I want* to add an email address as a channel, *so that* I receive alerts by email.

- **AC-04.1** Given a logged-in user, when she adds an `EMAIL` channel with address `anna@example.com`, then the channel is saved and listed among her channels.
- **AC-04.2** Given a logged-in user, when she adds an `EMAIL` channel with address `not-an-email`, then the request is rejected with a validation error on the address field.
- **AC-04.3** Given an `EMAIL` channel and a matching event, when the alert is sent, then the email subject contains the event category and title, and the body contains severity, time (UTC), location if present, and a link to the source.

### US-05 Slack channel — **Must**
*As a* user, *I want* to add a Slack Incoming Webhook as a channel, *so that* alerts appear in a Slack channel.

- **AC-05.1** Given a logged-in user, when she adds a `SLACK` channel with a webhook URL starting with `https://hooks.slack.com/`, then the channel is saved.
- **AC-05.2** Given a logged-in user, when she adds a `SLACK` channel with a URL on a different host, then the request is rejected (this also prevents the server being used to send requests to arbitrary hosts).
- **AC-05.3** Given a `SLACK` channel and a matching event, when the alert is sent, then one HTTP POST with a JSON body is sent to the webhook URL, and the message contains category, title, severity and the source link.

### US-06 Send test message — **Should**
*As a* user, *I want* to send a test message to a channel, *so that* I know it's configured correctly before a real event happens.

- **AC-06.1** Given a valid channel, when the user requests a test message, then a message marked "Test" is delivered and the user sees success.
- **AC-06.2** Given a Slack channel whose webhook returns `404`, when the user requests a test message, then the user sees a failure along with the error reason.

### US-07 Pluggable output adapters — **Must**
*As a* developer, *I want* every way of sending notifications behind one output adapter interface, *so that* new outputs can be added later without touching the core. That covers more chat/email-like channels (Teams, SMS, webhook), mobile push (Firebase Cloud Messaging) and message buses (Kafka). This is the brief's "flexible enough to add more channels later".

- **AC-07.1** Given the codebase, when a new output adapter is added, then the only changes needed are a new adapter implementation plus its config validation and registration. Rule matching, delivery logging and retry code stay unchanged.
- **AC-07.2** Given a test-only adapter registered in a test, when an event matches a rule targeting a channel of that adapter, then the dispatcher calls it and records a delivery exactly like it does for email and Slack.
- **AC-07.3** Given each adapter, when a channel is configured, then the adapter validates its own config (email address, webhook URL, later device token or topic name…), and an invalid config is rejected before it's saved.
- **AC-07.4** Given the dispatcher, then it hands adapters a channel-neutral notification (event, rule, recipient, unsubscribe link). Each adapter formats its own payload (email body, Slack JSON, later FCM message or Kafka record), so the core never builds adapter-specific payloads.
- **AC-07.5** Given an adapter send fails, then the adapter classifies the error as *temporary* (retry) or *permanent* (fail now), and the shared retry logic (US-23) acts on that classification without knowing the adapter type.
- **AC-07.6** Given the adapter interface, then it doesn't assume a per-user destination, so a later system-wide output (e.g. a Kafka topic, BL-04) can be added without changing the interface. The POC only implements per-user channels.
- **AC-07.7** Given an adapter type isn't registered (e.g. a config refers to `FCM` but the adapter isn't deployed), when a channel of that type is created, then it's rejected with a clear "unsupported channel type" error.

## 6. Rules

### US-08 Create an alert rule — **Must**
*As a* user, *I want* to define what I care about and where I'm notified, *so that* I only get alerts that matter to me.

The condition depends on the category **[I-3]**:

| Category | Condition fields | Match when |
|---|---|---|
| `EARTHQUAKE` | `minMagnitude`; optional `latitude`, `longitude`, `radiusKm` | magnitude ≥ min, and (if an area is set) the epicentre is within the radius |
| `MARKET` | `symbol`, `percentChange`, `windowMinutes` | absolute % change of the symbol's price within the window ≥ `percentChange` |
| `NEWS` | `keywords` (list) | every keyword appears in the title or summary (case-insensitive) |

- **AC-08.1** Given a user with a channel, when she creates a rule `EARTHQUAKE, minMagnitude=6.0` targeting that channel, then the rule is saved as enabled.
- **AC-08.2** Given a user, when she creates a rule targeting a channel that belongs to another user, then the request is rejected.
- **AC-08.3** Given a user, when she creates a rule with no channel, then the request is rejected.
- **AC-08.4** Given a user, when she creates an `EARTHQUAKE` rule with `minMagnitude=-1` or `radiusKm=0`, then it is rejected with a validation error naming the field.
- **AC-08.5** Given a user, when she creates a `MARKET` rule without `symbol`, or with `percentChange ≤ 0`, then it is rejected.
- **AC-08.6** Given a user, when she creates a `NEWS` rule with an empty keyword list, then it is rejected.
- **AC-08.7** Given a newly created rule, when events that occurred *before* the rule was created are processed, then they do not trigger it (no flood of old events) **[I-4]**.

### US-09 Manage my rules — **Must**
*As a* user, *I want* to list, edit, enable/disable and delete my rules, *so that* I can change my alerts over time.

- **AC-09.1** Given a user with 2 rules and another user with 3, when the first user lists rules, then she sees exactly her 2.
- **AC-09.2** Given a disabled rule, when a matching event arrives, then no delivery is created.
- **AC-09.3** Given an enabled rule, when the user changes `minMagnitude` from 6.0 to 7.0, then a later M6.5 event does not trigger it.
- **AC-09.4** Given a deleted rule, when a matching event arrives, then no delivery is created, and earlier deliveries stay in the delivery log.

### US-10 Per-rule cooldown — **Should**
*As a* user, *I want* a quiet period after an alert, *so that* a volatile market doesn't spam me.

- **AC-10.1** Given a rule with a cooldown of 30 min that fired at 10:00, when another matching event arrives at 10:20, then no delivery is created for that rule.
- **AC-10.2** Given the same rule, when a matching event arrives at 10:31, then a delivery is created.
- **AC-10.3** Given a rule created without a cooldown, then the default cooldown is 30 min for `MARKET` and 0 for other categories **[I-5]**.

### US-11 Minimum severity condition — **Could**
*As a* user, *I want* to add "minimum severity" to any rule, *so that* I can filter by the source's own importance.

- **AC-11.1** Given a rule with `minSeverity=HIGH`, when an otherwise matching event with severity `MEDIUM` arrives, then no delivery is created.
- **AC-11.2** Given the same rule, when an otherwise matching event with severity `CRITICAL` arrives, then a delivery is created.

### US-12 Preview a rule against recent events — **Could**
*As a* user, *I want* to see which recent events a rule would have matched, *so that* I can tune it before I get spammed or miss things.

- **AC-12.1** Given 10 events stored from the last 7 days, 3 of them earthquakes ≥ M6.0, when the user previews `EARTHQUAKE, minMagnitude=6.0`, then exactly those 3 are listed and nothing is sent.

## 7. Ingestion

### US-13 Earthquake events from USGS — **Must**
*As the* system, *I want* to poll the USGS GeoJSON feed regularly, *so that* real earthquakes become events.

- **AC-13.1** Given the USGS source is enabled with an interval of 2 min, when the scheduler runs, then the feed is fetched once every 2 min (configurable within 1–5 min).
- **AC-13.2** Given a USGS feature with `id=us7000abcd`, `mag=6.2`, coordinates and time, when it is ingested, then an event is stored with `category=EARTHQUAKE`, `sourceEventId=us7000abcd`, magnitude and location in the payload, and `occurredAt` in UTC.
- **AC-13.3** Given USGS magnitudes, then severity is mapped as `<5.0 LOW`, `5.0–5.9 MEDIUM`, `6.0–6.9 HIGH`, `≥7.0 CRITICAL` **[I-1]**.
- **AC-13.4** Given a recorded USGS response (fixture), when it is parsed in a test, then no network call is made. Tests don't depend on the live feed.

### US-14 Simulated event injection — **Must**
*As a* developer or admin, *I want* to inject a synthetic event, *so that* the whole pipeline can be demoed and tested without waiting for a real disaster.

- **AC-14.1** Given an admin, when she injects an `EARTHQUAKE` event with magnitude 7.1, then it goes through the same matching and delivery path as a real event.
- **AC-14.2** Given an injected event, when it is listed, then its source is `SIMULATOR`, so it's clearly separate from real data.
- **AC-14.3** Given a `USER`, when she tries to inject an event, then the response is `403`.

### US-15 Event deduplication and updates — **Must**
*As a* user, *I want* each real-world event processed once, *so that* repeated polling doesn't send duplicate alerts.

- **AC-15.1** Given an event `(USGS, us7000abcd)` is stored, when the next poll returns the same feature unchanged, then no new event is stored and no new delivery is created.
- **AC-15.2** Given the stored event has magnitude 5.8 and a rule `minMagnitude=6.0` exists, when an update arrives with magnitude 6.1, then the stored event is updated, rules are evaluated again, and one delivery is created **[I-6]**.
- **AC-15.3** Given the event already triggered a delivery for a rule, when an update arrives with magnitude 6.3, then no second delivery is created for the same rule and channel.

### US-16 Source failure isolation — **Must**
*As the* operator, *I want* one failing source not to affect others, *so that* alerts keep flowing.

- **AC-16.1** Given the market source returns HTTP 500, when the scheduler runs, then the USGS source is still polled and its events are processed.
- **AC-16.2** Given a source returns malformed JSON, when it is polled, then the error is logged and counted for that source, and nothing crashes.
- **AC-16.3** Given a source failed and then recovers, when the next poll succeeds, then its "last success" time is updated and its consecutive error count is reset to 0.

### US-17 Market price movements — **Should**
*As a* user, *I want* to be alerted when a price moves sharply, *so that* I can react to market movements.

- **AC-17.1** Given BTC was 100.00 at 09:00 and is 106.00 at 10:00, when a rule `MARKET, BTC, percentChange=5, windowMinutes=60` is evaluated, then it matches (+6%).
- **AC-17.2** Given BTC was 100.00 at 09:00 and is 95.00 at 10:00, when the same rule is evaluated, then it matches (−5%, so the direction doesn't matter).
- **AC-17.3** Given BTC was 100.00 at 09:00 and is 96.00 at 10:00, when the same rule is evaluated, then it does **not** match (−4%).
- **AC-17.4** Given there's no stored price older than the window yet (just after start-up), when the rule is evaluated, then it doesn't match and doesn't error.
- **AC-17.5** Given the market provider's free-tier limit, when polling is configured, then the interval and symbol list stay within the documented quota *(verify the quota before implementing)*.

### US-18 News from RSS feeds — **Could**
*As a* user, *I want* news items from configured RSS feeds, *so that* I'm alerted about breaking news on my keywords.

- **AC-18.1** Given an RSS feed with an item titled "ECB raises interest rate", when a rule `NEWS, keywords=[ECB, rate]` exists, then a delivery is created.
- **AC-18.2** Given the same item appears in the next poll, then no new event is stored (deduplicated by GUID, or by link if there's no GUID).
- **AC-18.3** News is taken only from official feeds or APIs. Scraping websites is not implemented (see §10).

### US-19 Multi-hazard disasters from GDACS — **Could**
*As a* user, *I want* floods, cyclones and other disasters, not only earthquakes, *so that* I get broader disaster coverage.

- **AC-19.1** Given a GDACS item with alert level `Red`, when it is ingested, then an event is stored with severity `CRITICAL` (`Green→LOW`, `Orange→HIGH`, `Red→CRITICAL`) **[I-1]**.

## 8. Delivery

### US-20 Match events to rules and notify — **Must**
*As a* user, *I want* to be notified on all of a rule's channels when it matches, *so that* I learn about the event where I am.

- **AC-20.1** Given an enabled rule `EARTHQUAKE, minMagnitude=6.0` targeting an email and a Slack channel, when an M6.4 event is ingested, then two deliveries are created, one per channel.
- **AC-20.2** Given the same rule, when an M5.9 event is ingested, then no delivery is created.
- **AC-20.3** Given a rule with `latitude=47.50, longitude=19.04, radiusKm=500` (Budapest), when an M6.1 event occurs 300 km away, then it matches; when one occurs 800 km away, then it doesn't.
- **AC-20.4** Given 3 users have matching rules, when one event is ingested, then each user gets only their own deliveries.
- **AC-20.5** Given a new event, when it is ingested, then a matching delivery is attempted within 1 min of ingestion (not counting retries) **[I-7]**.

### US-21 At-most-once delivery — **Must**
*As a* user, *I want* to never receive the same alert twice, *so that* I trust the system.

- **AC-21.1** Given a delivery for `(event E, rule R, channel C)` exists, when matching runs again for E (re-poll, update, restart), then no second delivery is created for `(E, R, C)`. This is enforced by a unique constraint, not only by application logic.
- **AC-21.2** Given two rules of the same user both match E and target the same channel C, then the user gets one message per rule (two messages). Merging them into one message is backlog item BL-01.

### US-22 Delivery log — **Must**
*As an* admin, *I want* every delivery recorded with its status, *so that* I can see what was sent and what failed.

- **AC-22.1** Given a delivery is created, then it's stored with status `PENDING`, event, rule, channel, user, and creation time.
- **AC-22.2** Given the channel accepts the message, then the status becomes `SENT` and the send time is recorded.
- **AC-22.3** Given the channel rejects the message, then the status becomes `FAILED`, and the attempt count and the last error message (truncated to a safe length, no secrets) are recorded.

### US-23 Automatic retry with backoff — **Should**
*As a* user, *I want* temporary failures retried, *so that* a short Slack or SMTP outage doesn't lose my alert.

- **AC-23.1** Given Slack returns `503` on the first attempt and `200` on the second, then the delivery ends as `SENT` with `attempts=2`.
- **AC-23.2** Given Slack returns `503` on every attempt, when 3 attempts with increasing delays (e.g. 1, 5, 15 min) have all failed, then the delivery is `FAILED` and isn't retried automatically again.
- **AC-23.3** Given Slack returns `404` (invalid webhook) or `400`, then the error is treated as permanent: the delivery is `FAILED` immediately, with no retry.
- **AC-23.4** Given Slack returns `429` with a `Retry-After` header, then the next attempt waits at least that long.

### US-24 Unsubscribe from notifications — **Must**
*As an* external user, *I want* to unsubscribe from alerts with one click from the notification itself, *so that* I can stop them without logging in. Email sent to external users is expected to have this anyway.

Unsubscribing is per channel: it turns off that channel, and the account and rules stay **[I-10]**.

- **AC-24.1** Given an alert email, then it contains a unique unsubscribe link for that channel.
- **AC-24.2** Given an alert Slack message, then it contains a unique unsubscribe link for that channel.
- **AC-24.3** Given the user opens the link, then that channel is disabled, no further deliveries are created for it, and a confirmation is shown. Other channels of the same user keep working.
- **AC-24.4** Given the link is opened a second time, then nothing changes and the same confirmation is shown.
- **AC-24.5** Given a tampered or unknown unsubscribe token, then nothing is changed and a neutral message is shown.
- **AC-24.6** Given a channel disabled by unsubscribe, when the logged-in user re-enables it through the API, then deliveries resume for new events.

## 9. Admin

Admin scope from the decisions: *viewing, managing and troubleshooting*; user, rule, event and delivery listing plus source health. Confirmed on 2026-12-01: for users, admins can **only list** them, with no user management of any kind. "Managing" covers only operational actions on deliveries and sources (US-29, US-30) plus event injection (US-14) **[I-8]**.

### US-25 Source health — **Must**
*As an* admin, *I want* to see every source's health, *so that* I notice when data stops coming in.

- **AC-25.1** Given sources USGS and MARKET, when the admin opens source health, then each shows: name, enabled flag, poll interval, last successful fetch, last error message, consecutive error count, events ingested in the last 24h.
- **AC-25.2** Given USGS failed its last 3 polls, then it shows `consecutiveErrors=3` and is visibly flagged as unhealthy.

### US-26 Event listing — **Must**
*As an* admin, *I want* to browse ingested events, *so that* I can verify what the system saw.

- **AC-26.1** Given 120 events, when the admin opens the event list, then events are shown newest first, 50 per page.
- **AC-26.2** Given events of several categories, when the admin filters by `category=EARTHQUAKE` and/or source, then only matching events are listed.
- **AC-26.3** Given an event, when the admin opens it, then she sees its normalized fields, the raw source payload, and the deliveries it caused.

### US-27 Delivery listing and troubleshooting — **Must**
*As an* admin, *I want* to find failed deliveries and see why they failed, *so that* I can fix problems.

- **AC-27.1** Given deliveries in all statuses, when the admin filters by `status=FAILED`, then only failed deliveries are listed, newest first, with user, channel type, event title, attempts and last error.
- **AC-27.2** Given deliveries, when the admin filters by channel type and time range, then the list is narrowed to match.

### US-28 User listing (read-only) — **Must**
*As an* admin, *I want* to see users and their rules, *so that* I can support users and understand usage.

- **AC-28.1** Given 5 users, when the admin opens the user list, then each user shows email, role, created date, number of rules and number of channels.
- **AC-28.2** Given a user, when the admin opens that user, then their rules (category, condition, enabled, channels) are listed read-only.
- **AC-28.3** Given the admin view, then there's no option to create, edit, delete, disable or change the role of a user, or to edit their rules or channels (see §10).

### US-29 Manually retry a failed delivery — **Should**
*As an* admin, *I want* to retry a failed delivery after fixing the cause, *so that* the user still gets the alert.

- **AC-29.1** Given a `FAILED` delivery, when the admin clicks retry, then a new attempt is made, and the status becomes `SENT` or stays `FAILED` with an updated error and attempt count.
- **AC-29.2** Given a `SENT` delivery, then the retry action isn't available (so it can't be sent twice).

### US-30 Enable / disable a source — **Should**
*As an* admin, *I want* to pause a misbehaving or quota-exhausted source, *so that* it stops being polled without a redeploy.

- **AC-30.1** Given USGS is enabled, when the admin disables it, then it isn't polled on the next scheduler runs, and source health shows it disabled.
- **AC-30.2** Given it's disabled, when the admin enables it, then polling resumes on the next scheduled run.

### US-31 Secrets are masked — **Should**
*As the* operator, *I want* webhook URLs and other channel secrets hidden in views and logs, *so that* they don't leak.

- **AC-31.1** Given a Slack channel, when it's shown in the admin view or in API responses, then the webhook URL is masked (e.g. `https://hooks.slack.com/…/****abcd`).
- **AC-31.2** Given a failed Slack delivery, then the stored error message and application logs don't contain the full webhook URL.

---

## 10. Won't have (this time)

| Item | Reason (from the decisions) |
|---|---|
| ML/NLP "importance" scoring | Rules over source severity instead; costly and hard to validate |
| Global, system-imposed severity threshold | The user decides via rules |
| SSO / OAuth2 login | Simple built-in login only |
| Billing tiers / monetization | Not in scope |
| Multi-tenancy | Single tenant |
| Admin user management (create, edit, delete, disable, change role) | Confirmed: admins can only list users in the POC |
| User self-service account management (profile edit, password reset, account deletion) | Confirmed: only register (US-03) and unsubscribe (US-24) in the POC |
| Web scraping of news sites | Avoid: rate limits, legal issues. Official feeds/APIs only |
| Slack bot / OAuth app install | Incoming Webhooks are enough for the POC |
| Kafka as internal infrastructure | RabbitMQ is the dispatch broker (ADR-010). (Kafka as an *output* is backlog item BL-04, which is a different thing) |
| Temporal workflows | Future improvement (BL-06, ADR-011) |

## 11. Backlog (nice to have)

Not in the POC. The design must not block these items (see US-07). The ACs are drafts and get refined when an item is picked up.

### BL-01 Combine multiple matching rules into one message
*As a* user, *I want* one message when several of my rules match the same event on the same channel, *so that* I'm not notified twice about one thing.

- **AC-BL01.1** Given rules R1 and R2 of the same user both match event E and target channel C, when E is processed, then one message is sent to C, listing both rules as the reason.
- **AC-BL01.2** Given the combined message, then the delivery log still shows which rules caused it.

### BL-02 End-user web UI
*As a* user, *I want* a web UI to register, manage channels and rules, and unsubscribe, *so that* I don't need the API.

- **AC-BL02.1** Given the UI, then everything a user can do through the API in the POC (US-03…US-12, US-24) is also possible in the UI.

### BL-03 Mobile push via Firebase Cloud Messaging (FCM)
*As a* mobile user, *I want* push notifications on my phone, *so that* I see alerts immediately.

- **AC-BL03.1** Given a channel of type `FCM` with a device registration token, when a matching event arrives, then a push notification is sent through FCM using the US-07 adapter interface, with no change to the core.
- **AC-BL03.2** Given FCM reports the token as invalid or unregistered, then the error is permanent and the channel is disabled.

### BL-04 Kafka output for downstream systems
*As an* integrating system, *I want* every notification published to a Kafka topic, *so that* other services can consume alerts.

- **AC-BL04.1** Given a configured system output of type `KAFKA` with topic `alerts.notifications`, when any delivery is created, then a record keyed by event ID is published with event, rule and user ID.
- **AC-BL04.2** Given the broker is unavailable, then the error is temporary and the shared retry logic (US-23) applies.

### BL-05 More channels: Microsoft Teams, SMS, generic webhook
*As a* user, *I want* more destinations, *so that* I get alerts where I work.

- **AC-BL05.1** Given each new type, then it's added only as a new output adapter (AC-07.1).

### BL-06 Durable delivery workflows with Temporal
*As an* operator, *I want* each notification sent and tracked as a durable workflow, *so that* multi-step flows (escalation to a fallback channel, acknowledgements, digests, exact `Retry-After` timers) are reliable and every step is traceable.

- **AC-BL06.1** Given a Slack delivery that fails 3× with temporary errors, when a fallback channel is configured, then the workflow sends it through the fallback channel, and every step is visible in the delivery history.
- **AC-BL06.2** Given `Retry-After: 120`, then the next attempt runs after 120 s (not rounded to a bucket).
- **AC-BL06.3** Given the migration, then the existing `ChannelAdapter` implementations are reused unchanged as activities (ADR-011).

## 12. Non-functional requirements

| ID | Requirement | MoSCoW |
|---|---|---|
| NFR-01 | Runs locally with one command (e.g. Docker Compose), including a local mail catcher (Mailpit) | Must |
| NFR-02 | All Must ACs are covered by automated tests; no test calls a live external API | Must |
| NFR-03 | Secrets (SMTP password, admin bootstrap password, API keys) come from environment/config, never from the repo | Must |
| NFR-04 | All timestamps are stored and shown in UTC | Must |
| NFR-05 | Sized for hundreds of users and a few thousand events/day; runs as a single instance in the POC | Must |
| NFR-08 | Dispatch scales horizontally: more consumer instances can be added without code changes (RabbitMQ competing consumers, ADR-010) | Should |
| NFR-06 | Each source and channel call has a timeout (e.g. 10 s), so a hanging provider can't block the scheduler | Should |
| NFR-07 | Structured logs with event/delivery IDs for troubleshooting | Should |

## 13. Interpretations to confirm (gaps not covered by the decisions)

| ID | Interpretation | Why |
|---|---|---|
| I-1 | A common 4-level severity scale, mapped per source (USGS magnitude bands, GDACS colours) | The decisions say "each source provides a severity" but don't give a shared scale; without one, severity can't be compared across sources |
| I-2 | The first ADMIN account is created on start-up from config | "No user management", so there's no other way to create an admin |
| I-3 | The condition fields for each category (table in US-08) | The decisions say "category + condition" without defining conditions |
| I-4 | A new rule only fires on events that occur after it's created | Avoids an alert flood from old events when a rule is created |
| I-5 | Default cooldown 30 min for MARKET, 0 for others | The investigation mentioned 30 min for market noise; disasters and news are less repetitive |
| I-6 | An updated event is evaluated again; it can trigger a rule that didn't match before, but never twice | USGS often revises magnitudes; deduplication (US-21) prevents double alerts |
| I-7 | Delivery attempted within 1 min of ingestion | Measurable latency target; end-to-end latency is mostly the poll interval (1–5 min) |
| I-8 | ✅ *Confirmed 2026-12-01:* no user management; admins only list users. Still an interpretation: "managing" = retrying deliveries + enabling/disabling sources + event injection | Those actions aren't user management, so they stay in scope (Should). Remove them if the PO disagrees |
| I-9 | ✅ *Confirmed 2026-12-01:* no end-user UI in the POC; users use the REST API. The UI is backlog item BL-02 | — |
| I-10 | Unsubscribe is per channel (disables the channel; account and rules stay) | "The user could unsubscribe" doesn't say from what; per channel is the least destructive option and matches email practice |
| I-11 | Outputs can be per-user (email, Slack, FCM) or system-wide (Kafka); the adapter interface allows both, but the POC implements only per-user | Kafka typically feeds other systems rather than one person |
| I-12 | Simulator injection (US-14): `severity` defaults to `MEDIUM`, `occurredAt` to the injection time; `category` and `title` are required | US-14 doesn't name the fields; the defaults keep the admin form short. Added in slice 3/4 (`PROMPTS.md` entry 22) |

**Resolved:** AC-21.2 – one message per rule, no merging (*confirmed 2026-12-01*); merging is backlog item BL-01.
