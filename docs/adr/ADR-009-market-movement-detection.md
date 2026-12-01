# ADR-009 – Market movement detection

- **Status:** Proposed (added by the AI; **affects US-08**, deviation D-6 in `03-architecture.md` §12)
- **Related:** US-08, US-10, US-17, ADR-004

## Context

Market sources provide **prices, not events**. A "movement" (e.g. BTC ±5% within 60 min) has to be calculated from price history. US-08 currently lets each rule choose any `windowMinutes`. Two ways to fit this into the pipeline (*source → event → rule*):

- **A. Rule-driven:** store price ticks; on every tick, evaluate every MARKET rule against its own window. A match isn't based on a stored `Event`, so the "Event store → matcher" pipeline, event dedup and the admin event list don't apply cleanly.
- **B. Source-driven fixed windows:** the market adapter computes movement events for a small, fixed set of windows. Rules match those events like any other category.

## Decision

**B. Source-driven movement events for fixed windows: 15, 60 and 1440 minutes.**

- Every poll stores `price_ticks (symbol, price, at)` (TTL 48h).
- For each tracked symbol and each window, compute `changePct` against the oldest tick inside the window. If `|changePct| ≥ 1%` (a noise floor, *proposed*), emit an `Event` with `category = MARKET`, `attributes = {symbol, windowMinutes, changePct, priceFrom, priceTo}`, and `externalId = symbol:window:bucketStart` (bucket = window length). That allows at most one event per symbol/window/bucket, updated as the move grows (contentHash → re-evaluation, as with USGS updates).
- Rule condition: `symbol`, `windowMinutes ∈ {15, 60, 1440}`, `percentChange`. Match when `event.windowMinutes == rule.windowMinutes` and `|changePct| ≥ percentChange`.
- Not enough history for a window yet → no event for that window (AC-17.4).
- Cooldown (default 30 min for MARKET, US-10) limits repeats across buckets.
- The tracked symbols are a configured list (quota, AC-17.5); a rule for an untracked symbol is rejected.

## Alternatives considered

| Option | Why not |
|---|---|
| A. Rule-driven, free windows | Bypasses the event store; harder to dedup, audit and show in admin; cost grows with rules × ticks |
| Every tick as an Event | ~1440 events/day *per symbol* at 1-min polling; floods the event store and the admin list |
| Provider-computed change (e.g. 24h change field) | Only a 24h window is commonly available *(verify)*; not enough for "within 1h" |

## Consequences

- ➕ Markets fit the same pipeline, dedup and admin views as every other source.
- ➕ Cost is bounded: symbols × 3 windows per poll, independent of the number of rules.
- ➖ **Requirement change:** `windowMinutes` is restricted to 15/60/1440 (AC-17.1–17.3 still hold for 60). Needs user confirmation.
- ➖ Bucket boundaries: a move spanning two buckets may appear as two events. Cooldown limits the noise.
- ➖ The 1% noise floor and the windows are AI proposals.
