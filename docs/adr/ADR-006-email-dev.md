# ADR-006 – Email in development: Mailpit

- **Status:** Accepted (user: "Mailpit or MailHog via docker-compose, so you can see real emails")
- **Related:** US-04, US-24, NFR-01, NFR-02

## Context

Developers and reviewers need to see real rendered alert emails (subject, body, unsubscribe link) without sending to real inboxes and without SMTP credentials.

## Decision

- **Mailpit** in `docker-compose.yml`: SMTP on `1025`, web UI on `8025`. The notification-service dev profile points `spring.mail.host=mailpit`, `port=1025`.
- Production / other environments: any SMTP server, configured only through `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM` (NFR-03).
- **Automated tests use GreenMail** (in-JVM SMTP), so email tests don't need Docker. The Mailpit REST API can be used for a manual or e2e check.

## Alternatives considered

| Option | Why not |
|---|---|
| MailHog | Same idea, but as far as the AI knows it hasn't been actively maintained for years *(verify)*; Mailpit is the maintained successor, with an API and a better UI |
| Real SMTP provider (SendGrid, SES) in dev | Needs accounts and credentials; risk of mailing real people |
| Log-only email in dev | Doesn't show the real rendering or links; the console channel already covers "log only" |

## Consequences

- ➕ `docker compose up` → open `http://localhost:8025` → see every alert email.
- ➕ No credentials in dev.
- ➖ Mailpit doesn't test deliverability (SPF/DKIM, spam scoring). That's out of POC scope.
