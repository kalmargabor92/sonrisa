# ADR-007 – Slack: Incoming Webhooks vs bot token

- **Status:** Accepted
- **Related:** US-05, US-06, US-23, US-24, US-31, AC-05.2

## Context

Users want alerts in Slack. Slack offers two main ways to post *(verify current Slack docs)*:
1. **Incoming Webhooks:** a Slack app's webhook URL, bound to one channel when it's created. POST JSON to it.
2. **Bot token + Web API (`chat.postMessage`):** a Slack app installed via OAuth into a workspace; the token can post to any channel the bot is in.

## Decision

**Use Incoming Webhooks.** The user pastes a webhook URL as the `settings.webhookUrl` of a `SLACK` channel.

- Validation: `https` and host exactly `hooks.slack.com` (AC-05.2; also stops the server being used to call arbitrary hosts).
- Sending: `WebClient` POST with a Block Kit / text payload: category, title, severity, link, unsubscribe link (AC-05.3, AC-24.2).
- Error mapping: 2xx → sent; `429` → temporary, honouring `Retry-After` (AC-23.4); 5xx/timeout → temporary; `400/403/404/410` → permanent (AC-23.3).
- The URL is a secret: it's masked in responses, logs and `lastError` (US-31).

## Alternatives considered

| | Incoming Webhook | Bot token |
|---|---|---|
| Setup for the user | Create a webhook, paste the URL | Install our Slack app via OAuth into the workspace |
| Our implementation | One HTTP POST | OAuth flow, token storage/rotation, scopes, channel IDs, bot membership |
| Target | Fixed channel per URL | Any channel/DM the bot can access |
| Extras | – | Threads, message updates, DMs to users, richer errors |
| POC fit | ✅ | ❌ too much work for no Must requirement |

## Consequences

- ➕ Smallest possible integration; works with any workspace where the user can create a webhook.
- ➖ One URL = one channel; the target can't be changed without a new URL.
- ➖ Rate limit is roughly 1 message/second per webhook *(verify)*. Handled by `429` → retry with `Retry-After`, plus small per-channel-type concurrency.
- ➖ Anyone holding the URL can post to that channel, so it has to be treated as a secret.
- **Upgrade path:** a `SLACK_BOT` adapter can be added later as a separate channel type (ADR-008) without touching the webhook adapter.
