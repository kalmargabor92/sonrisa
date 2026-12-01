Open questions:
- This is a POC (proof of concept)?
- Time: Any Deadline? What are the necessary functions related to deadline? Milestones?
- Scale: Approx TMAU (Total Monthly Active Users)?
- Customization: Who decides the notification, the system or the user? Is there a severity threshold? Is it per rule or global?
- Data: Where does the data come from? Is it real or simulated, and what does it cost? How often is it updated? How many events per day?
- Authorization / monetization: Tiers, different price per tier? Internal Authorization or External (OAuth2, SSO)? Is it multi-tenant? Are these internal or external users?
- User interface / Admin: User interface later, Admin interface with authorization. Is it for viewing, managing or troubleshooting? Who counts as an admin?
- Add channels: How many channels? How many users per channel? How many rules per user? What exactly varies between channels: payload shape, auth, rate limits?

## Investigation

> Written by the AI agent from general knowledge, **not verified against live docs**. Vendor limits and pricing change often — every row marked *(verify)* has to be checked before it's relied on.
>
> **PO input (2026-12-01):** the PO resent the original brief word for word. It adds no new information, so all open questions above are still open. The working assumptions below fill the gaps until the PO answers; each one is a decision to confirm, not a fact.

### 1. What "something important" can mean

The brief names three domains. Each one already has a natural, source-provided measure of importance, so the system doesn't have to invent one:

| Domain | Measure of importance | Example rule |
|---|---|---|
| Natural disasters | Source severity (earthquake magnitude, GDACS alert level green/orange/red) | "Earthquake ≥ M6.0 within 500 km of Budapest" |
| Market movements | % price change over a time window | "BTC moves ±5% within 1h" |
| Breaking news | Keyword/topic match (+ optional source whitelist) | "News mentioning 'ECB' AND 'rate'" |

**Working assumption:** importance = **user-defined rule over normalized events**, with optional per-source default severity. No ML/NLP "importance" scoring in the first version (high cost, hard to validate).

### 2. Candidate data sources

| Domain | Source | Access | Notes |
|---|---|---|---|
| Earthquakes | USGS Earthquake GeoJSON feeds | Free, no API key | Feeds refresh about every minute; has magnitude, coordinates, stable event id. Best first source. |
| Multi-hazard disasters | GDACS (RSS/GeoJSON) | Free, no key | Covers earthquakes, floods, cyclones, volcanoes, wildfires; has alert levels. |
| Weather (US only) | NWS `api.weather.gov` alerts | Free, needs User-Agent header | US-only. Lower priority unless the users are in the US. |
| News | GDELT | Free | Very high volume and noisy; good for a proof of concept. |
| News | NewsAPI.org | Free dev tier *(verify: likely non-commercial / delayed)* | Not suitable for production without a paid plan. |
| News | Plain RSS feeds (Reuters, BBC, AP…) | Free | Simplest option, but check each publisher's terms of use. |
| Markets | CoinGecko | Free tier *(verify rate limits)* | Crypto, trades 24/7, so it's easy to demo. |
| Markets | Alpha Vantage / Finnhub | Free tier, API key *(verify: small daily quotas)* | Stocks/FX; free quotas are tight. |
| Any | **Simulated / manual event injector** | Internal | Needed anyway for tests and demos, because real disasters can't be triggered on demand. |

**Working assumption:** a pluggable `EventSource` interface. First version ships with **USGS (real)** + **one market source (real)** + **a simulated source**. News is added as an RSS source if time allows.

### 3. Detection model

- **Polling** each source on its own schedule (an interval per source), not push. None of the free sources above offer webhooks.
- Map each source's data into a common **`Event`** shape: `id, source, category, title, severity, location?, payload, occurredAt, fetchedAt`.
- **Deduplicate** on `(source, sourceEventId)`. USGS updates the same quake several times, so this matters.
- Market "movement" is something the system has to **calculate** (compare against an earlier price), not just a field it receives, so it needs a small store of recent prices.

### 4. Delivery channels

| Channel | Simplest integration | Things to watch |
|---|---|---|
| Email | SMTP (local: Mailpit/MailHog for testing) | Bounces, spam, unsubscribe link (legal requirement for external users) |
| Slack | **Incoming Webhook** URL per destination | About 1 msg/sec per webhook *(verify)*; using a bot token instead would require OAuth app install, which is more work |

**Extensibility (the brief's "add more channels later"):** a `NotificationChannel` interface, e.g. `send(Notification, ChannelConfig)`. Each channel brings its own config schema (email address, webhook URL…) and formats its own message. Adding Teams, SMS or a generic webhook means adding one class + its config, with no change to how rules are matched.

### 5. What the pipeline needs to be reliable

- **Idempotency:** the same event + rule + user is sent at most once (unique key on deliveries).
- **Retries with backoff** for temporary channel failures; mark a delivery as failed and surface it in the admin view.
- **Throttling / digest:** a market rule can fire repeatedly. A per-rule cooldown (e.g. at most one alert per 30 min) keeps users from being spammed.
- **Delivery log:** every attempt gets a status (`PENDING / SENT / FAILED`) and an error message. The admin view is built mostly on this log.

### 6. Admin view – likely scope

The brief doesn't say who the admin is or what they do. The most useful minimum is **operations visibility**:
- Status of each source: when it last fetched successfully, error count
- Recent events (what was ingested)
- Deliveries, with failed ones and the option to retry
- Users and their rules (read-only first; managing them comes later)
- Simple role check: `ADMIN` vs `USER`

### 7. Proposed working assumptions (pending PO confirmation)

| Open question | Working assumption |
|---|---|
| POC? | Yes, a working proof of concept, built so its parts can be replaced later |
| Deadline | The task's 24h timebox |
| Scale | Small: hundreds of users, a few thousand events/day, so a single service + one relational DB is enough |
| Who decides what gets notified | The user, via rules (category + condition + channel) |
| Data | Real free sources + a simulator; polling every 1–5 min |
| Auth / tenancy | Single tenant, simple built-in login with USER/ADMIN roles; no SSO, no billing tiers |
| Users | External end users + internal admins |
| Channels | Email + Slack now; interface ready for more |
| Admin | Monitoring + troubleshooting first (sources, events, deliveries) |

### 8. Main risks

- **Noise vs signal:** loose rules produce spam, and strict ones miss events. Mitigation: cooldowns + previewing which recent events a rule would have matched.
- **Free-tier limits** on market/news APIs. Mitigation: caching, per-source rate limiting, simulator fallback.
- **Testability:** real events are unpredictable. Mitigation: the simulated source + stub channels in tests.
- **Scope creep** from the open-ended brief. Mitigation: the assumptions table above is the scope; anything else is "later".

### 9. Suggested next step

Get the PO to confirm or correct the assumptions in §7, then write `docs/02-plan.md`: deliverables, order of work, and the tech stack. The repo's `.gitignore` and `.idea` point towards Java/JetBrains (e.g. Spring Boot), but that's still to be decided.

## Decisions from investigation
- This is a POC (proof of concept)?
  - Yes, a working proof of concept, built so its parts can be replaced later.
- Time: Any Deadline? What are the necessary functions related to deadline? Milestones?
  - The task's 24h timebox.
- Scale: Approx TMAU (Total Monthly Active Users)?
  - Small: hundreds of users, a few thousand events/day, so a single service + one DB is enough.
- Customization: Who decides the notification, the system or the user? Is there a severity threshold? Is it per rule or global?
  - The user decides via rules (category + condition + channel). Each source provides a severity, but the system does not impose a global threshold.
- Data: Where does the data come from? Is it real or simulated, and what does it cost? How often is it updated? How many events per day?
  - Real free sources + a simulator; polling every 1–5 min. A few thousand events/day. Scraping also an options for news sources, but it should be avoided if possible. (rate limiting, legal issues, etc.)
- Authorization / monetization: Tiers, different price per tier? Internal Authorization or External (OAuth2, SSO)? Is it multi-tenant? Are these internal or external users?
  - Single tenant, simple built-in login with USER/ADMIN roles; no SSO, no billing tiers. External end users + internal admins.
- User interface / Admin: User interface later, Admin interface with authorization. Is it for viewing, managing or troubleshooting? Who counts as an admin?
  - Viewing, managing and troubleshooting. Admins are internal users with the ADMIN role. User listing, rule listing, event listing, delivery listing, source health. No user management in the first version.
- Add channels: How many channels? How many users per channel? How many rules per user? What exactly varies between channels: payload shape, auth, rate limits?
  - Email + Slack now; interface ready for more. Each channel has its own payload shape, auth and rate limits.
