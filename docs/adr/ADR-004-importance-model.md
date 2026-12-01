# ADR-004 – The "importance" model

- **Status:** Accepted (decided in `01-brief-analysis.md` → *Decisions from investigation*)
- **Related:** US-08, US-11, US-13, US-17–20, I-1, I-3

## Context

The brief says "notified when something **important** happens", with no definition. The decision: *"The user decides via rules (category + condition + channel). Each source provides a severity, but the system does not impose a global threshold."*

## Decision

Importance = **user-defined rules over normalized event attributes**, plus a **source-derived severity**.

1. **Rule conditions per category** (US-08): earthquake magnitude (+ optional radius), market `|changePct|` over a window, news keywords. Evaluated in memory against `Event.attributes`.
2. **Severity** `LOW / MEDIUM / HIGH / CRITICAL`, set by the normalizer from each source's own signal (I-1):

| Source | Signal | LOW | MEDIUM | HIGH | CRITICAL |
|---|---|---|---|---|---|
| USGS | magnitude | < 5.0 | 5.0–5.9 | 6.0–6.9 | ≥ 7.0 |
| GDACS | alert level | Green | – | Orange | Red |
| Market | `|changePct|` in window | < 3 % | 3–4.9 % | 5–9.9 % | ≥ 10 % *(proposed – confirm)* |
| RSS news | none | – | default | – | – |
| Simulator | from request | ✓ | ✓ | ✓ | ✓ |

3. Severity is used for display and ordering, and optionally as a `minSeverity` filter on a rule (US-11, Could). **There is no global threshold**: an event with no matching rule simply notifies nobody.
4. A mapping is **pure code per normalizer**, so every band boundary is unit-tested.

## Alternatives considered

| Option | Why not |
|---|---|
| ML/NLP importance scoring (e.g. LLM rating of news) | Costly, non-deterministic, hard to test and explain; excluded by the decisions (Won't) |
| Global system threshold (e.g. only ≥ HIGH) | Contradicts "the user decides" |
| Only severity, no conditions | Too coarse: "M6 near Budapest" and "M6 in the Pacific" are the same severity |

## Consequences

- ➕ Deterministic, explainable ("you got this because rule X: magnitude 6.4 ≥ 6.0"), directly testable with ACs.
- ➕ A new source only needs its own severity mapping, and a new category its condition type.
- ➖ News has no reliable importance signal, so keyword rules may be noisy. Mitigations: cooldown (US-10), preview (US-12, Could).
- ➖ The market bands are an AI proposal, not a decision. Flagged for confirmation.
