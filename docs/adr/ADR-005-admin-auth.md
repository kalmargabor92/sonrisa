# ADR-005 – Authentication and seeded admin

- **Status:** Accepted
- **Related:** US-01–03, US-28, AC-02.4, I-2, NFR-03

## Context

The decisions say: single tenant, simple built-in login, roles `USER` / `ADMIN`, no SSO, no user management. Users self-register (US-03), and admins can only list users (US-28). Since there's no user management, there's **no way to create an admin from the UI**.

## Decision

- **Spring Security (WebFlux)** with **HTTP Basic** over the API, credentials checked against `users` (bcrypt hash, AC-01.4).
- Roles: `USER` (default on registration; a requested role is ignored, AC-03.3) and `ADMIN`. `/api/admin/**` requires `ADMIN`.
- **Seeded admin:** on startup, if no user with role `ADMIN` exists and `ADMIN_EMAIL` / `ADMIN_PASSWORD` are set, create that admin. If they're not set, log a warning and create no admin. There are no hard-coded defaults (AC-02.4, NFR-03).
- Basic-auth hardening for a browser SPA:
  - suppress the `WWW-Authenticate` challenge, so browsers don't cache credentials (prevents CSRF via auto-sent credentials); the SPA sends `Authorization` explicitly
  - the SPA is served same-origin through the nginx proxy, so no CORS is needed
  - HTTPS is required outside local dev
- Public endpoints: `POST /api/auth/register`, `/unsubscribe/**`, health.

## Alternatives considered

| Option | Why not (for the POC) |
|---|---|
| OAuth2 / OIDC / SSO | Excluded (Won't); needs an identity provider |
| JWT issued by the app | Token issuing, expiry, refresh and revocation are extra work with no POC benefit |
| Session cookie + form login | Fine, but needs CSRF tokens and session storage with WebFlux; Basic is simpler for an API + small SPA |
| Admin created via a public endpoint or a fixed default password | A security risk |

## Consequences

- ➕ Minimal code, standard Spring Security, easy to test with `WebTestClient`.
- ➖ The password is sent on every request, so HTTPS is mandatory outside dev; the SPA keeps credentials in memory only (lost on reload, which is acceptable for an internal admin POC).
- ➖ bcrypt is CPU-bound, so it has to stay off the event loop (ADR-001).
- **Upgrade path:** switch to OIDC (Spring Security resource server) without changing role checks.
