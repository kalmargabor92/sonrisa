# ADR-002 – Polling vs push for sources

- **Status:** Accepted
- **Related:** US-13, US-16–19, US-25, US-30, `01-brief-analysis.md` §3

## Context

Events have to come from external sources in three domains: natural disasters (USGS, GDACS), news (RSS) and markets (CoinGecko or similar). The decision in `01-brief-analysis.md` is *"real free sources + a simulator; polling every 1–5 min"*.

As far as the AI knows *(verify per source before implementing)*:
- USGS and GDACS publish feeds that are regenerated periodically; there's no subscriber webhook API for third-party apps.
- RSS is pull-only by design (WebSub exists, but few publishers support it).
- Free crypto market APIs are REST. Real-time push (WebSocket) exists mostly on exchange APIs, which bring their own connection handling and terms.

## Decision

**Poll every source on its own configurable schedule** (default 1–5 min, US-13). Each source has:
- its own `Flux.interval`, timeout and error handling, so a failure never affects other sources (AC-16.1)
- persisted health in `source_states`: last success, last error, consecutive errors (US-25)
- an enabled flag that the admin can toggle at runtime (US-30)
- conditional requests (`ETag` / `If-Modified-Since`) where the source supports them *(verify)*, to save bandwidth and quota

The **simulator** is the only push-style source: an admin endpoint injects an event straight into the normalizer (US-14).

## Alternatives considered

| Option | Why not |
|---|---|
| Push / webhooks from sources | The selected free sources don't offer them |
| WebSocket market streams | Real-time, but needs connection management, reconnect and backfill logic; overkill for "±5% in 1h" alerts. Can be added later as another `SourceAdapter` |
| One global scheduler for all sources | A slow source would delay the others; intervals differ per source and quota |

## Consequences

- ➕ Simple, testable (recorded fixtures + WireMock), works with every source.
- ➕ Natural rate-limit control: interval × symbols stays within free-tier quotas (AC-17.5).
- ➖ Latency is up to one poll interval (1–5 min) plus dispatch. That's acceptable for the POC (I-7 measures latency *after* ingestion).
- ➖ With several instances (ADR-010 scaling), polling must run in **one** `ingest` instance, or behind a per-source lease in `source_states`, to avoid double quota use. Duplicates would still be removed by dedup.
- ➖ Repeated polls return the same items, so event-level dedup is mandatory (`03-architecture.md` §2, stage 3).
