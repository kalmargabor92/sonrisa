# CLAUDE.md

Guidance for Claude Code (and any other AI agent) working in this repository.

## ⚠️ Rule #1 – Log every prompt in `PROMPTS.md`, every time

For **every** user prompt, without exception, append a new entry to the end of `PROMPTS.md` **in the same turn** the prompt is handled. That includes short prompts, follow-ups, corrections and prompts that only change docs or config, including this file.

- Append only: never rewrite, reorder or delete earlier entries (the user may edit them by hand; keep their edits).
- Number entries one after another (`## <n>. <short title>`).
- Copy the user input **word for word**, typos included.
- Every entry must contain three kinds of information:
  1. **Output** – what the AI actually did: files created/changed, sections, IDs, commands/checks run.
  2. **Decisions** – choices the AI made and why, assumptions, interpretations, rejected alternatives, and the AI's own self-corrections (errors it found in its own output).
  3. **User corrections** – where the user corrected, overrode, rejected or clarified earlier AI output or assumptions (incl. PO answers relayed by the user and manual edits the user made to files), and what changed because of it. Write `- None` if there were none; don't leave the section out.
- Use this format:

```
---

## <n>. <short title>
**Date:** YYYY-MM-DD
**User Input:**
> verbatim prompt

**Output:**
- what the AI produced / changed (files, sections, IDs, checks run)

**Decisions:**
- choices made and why, assumptions, rejected alternatives, AI self-corrections

**User corrections:**
- what the user corrected/overrode/clarified → resulting change (or "None")
```

- Never fabricate prompts that weren't seen in the current session.
- A turn isn't finished until its `PROMPTS.md` entry is written.

## Project

Take-home task: **Feature Design & Build from a Vague Brief** (see `task/task-04-feature-design-and-build.txt`).

Brief, verbatim:
> "We want users to be able to set up alerts so they get notified when something important happens in the world — like breaking news, market movements, natural disasters, that kind of thing. Should work for both email and Slack. Make it flexible enough that we can add more channels later. We need an admin view too."

The evaluation is about the **process**, not the code: how the AI was directed, what decisions were made and why, what was challenged, rejected or corrected, and how output was validated. Process artifacts are the real submission.

## Repository layout

- `task/` – original task description (read-only, do not edit)
- `docs/01-brief-analysis.md` – open questions, investigation, **Decisions from investigation** (owned by the user)
- `docs/02-requirements.md` – user stories with Given/When/Then ACs, MoSCoW scope, backlog, NFRs, interpretations
- `docs/03-architecture.md` – pipeline, data model, channel adapter contract, flows, deviations (§12)
- `docs/adr/ADR-xxx-*.md` – one ADR per major decision (index in `03-architecture.md` §13)
- `docs/04-implementation-status.md` – which stories/ACs the code covers, with test names; update after every slice
- `docs/05-code-review.md` – review format, findings with IDs (H-1, M-5, …), cut items
- `docs/06-developer-notes.md` – review status, effort to production, DevOps/deployment gaps
- `PROMPTS.md` – full prompt history (mandatory deliverable, see Rule #1)
- `CLAUDE.md` – this file
- `services/*/CLAUDE.md` – per-service role, packages, boundaries and test setup; read before changing that service
- `README.md` – how to build, test and run the services with Gradle; update when commands, ports or env variables change
- Code (once implemented): `services/`, `commons/`, `gradle/build-logic/`, `admin-ui/`, `docker/` – see *Engineering conventions* below

## Working rules

1. **Source of truth:** the user-written *Decisions from investigation* section and the PO answers recorded in `docs/02-requirements.md` win over the agent's own assumptions.
2. **Don't assume AI output is correct.** State assumptions explicitly, mark gaps as interpretations (`[I-n]`) instead of silently deciding, and record checks, rejected options and course-corrections in the `PROMPTS.md` entry.
3. **Don't invent requirements.** Anything not covered goes to the interpretations table or the backlog, not into Must scope.
4. **Requirements → tests:** acceptance criteria use Given/When/Then with concrete values; tests should reference AC IDs (`AC-xx.y`).
5. **Keep outputs modular:** notification outputs go through the output adapter interface (US-07), so FCM, Kafka and others can be added without core changes.
6. **Commits:** one per milestone with meaningful messages, prefixed with the ticket (e.g. `JIRA-3 …`). Only commit when the user asks.
7. Keep documents short and factual; prefer lists and tables over prose.

## Engineering conventions

Full version and rationale: `docs/adr/ADR-001-stack.md`. If this section and ADR-001 disagree, ADR-001 wins; fix this section.

### Services and structure

- Two applications: `services/alerting-service` (users, rules, sources, matching, admin API, outbox) and `services/notification-service` (consumers, channel adapters, retry, delivery log). Both Kotlin, Spring Boot WebFlux + Reactor.
- Shared code only in `commons/{mongo-reactive, mongo-test-support, rabbit-reactive, observability, web}`. A service never depends on another service module.
- Build logic only in `gradle/build-logic/{versions, settings-plugins, platform, plugins, codestyle}`.
- Gradle project paths mirror directories (`services/catalog-service` → `:services:catalog-service`).

### Commands

```bash
./gradlew check                                        # must pass before every commit
./gradlew :services:catalog-service:check              # one module (example path)
./gradlew :services:catalog-service:detekt             # after every Kotlin change in that module
./gradlew :services:<java-module>:checkstyleMain :services:<java-module>:pmdMain   # after Java changes, if the tasks exist
docker compose -f docker-compose.infra.yml up -d       # from docker/: infra only
```

- Always `./gradlew`, never a locally installed `gradle`.
- Run only the affected module after a change; run the full `./gradlew check` before reporting a milestone as done.

### Build rules

- **Versions** only in `gradle/build-logic/versions/libs.versions.toml` (sections `versions`, `libraries`, `bundles`, `plugins`, each sorted alphabetically). Never a version in a module build file.
  - BOM-managed libraries have no version; the BOM always has one.
  - `strictly` only for known breakers (`mongodb-driver`, `springBoot`).
  - Prefer bundles over single libraries. Plugins are applied via `alias(libs.plugins.x)`.
- **New library:** add it to the catalog first, then make sure a BOM manages it or add a `constraints` entry in the platform.
- **Modules** apply one `prep.module.*` + one `prep.lang.*` + optional `prep.support.*` plugins.
- **Plugins** stay small and single-purpose; add a new plugin instead of conditionals. Logic goes into Kotlin classes in `plugins/src/main/kotlin`.
- Lazy task API only (`tasks.register`, `Provider` / `Property`). No `allprojects {}` / `subprojects {}`, no `buildSrc`. Everything must work with the configuration cache (no `project` access at execution time).
- `implementation` by default; `api` only when the type is part of the module's public API.
- Reproducible jars: never add build time, git hash or version to the manifest or resources.
- Never commit `org.gradle.java.home` or credentials.
- Gradle wrapper: committed, `distributionSha256Sum` set, `-bin` distribution. Wrapper upgrades go in their own commit.

### Code rules

- Kotlin: JVM 17 toolchain, warnings are errors, `-Xjsr305=strict`. Java (if added): toolchain 17, `-Werror` on main, Checkstyle + PMD.
- Blocking calls (`JavaMailSender`, bcrypt) run on `Schedulers.boundedElastic()`, never on the Netty event loop.
- Packages per service (ADR-012): `business/<component>/{boundary, control, entity}` for business logic, `integration/{mongodb, rabbitmq, security, …}` for technical code. `integration` depends on `business`, never the other way.
  - `boundary`: controllers + request/response DTOs. `control`: services + ports (interfaces). `entity`: plain Kotlin, no Spring Data/Mongo annotations.
  - Mongo mapping (`*Document`, indexes, queries) and `Mongo*Repository` implementing the port live in `integration/mongodb/<component>`.
- Channel adapters stay broker-agnostic (ADR-008); only `integration.rabbitmq` depends on Spring AMQP (ArchUnit).
- Test names start with the AC ID, e.g. ``fun `AC-21_1 re-poll does not create a second delivery`()``.
- Max line length 160 (detekt and Checkstyle configs in `gradle/build-logic/codestyle`).
- Spring configuration goes in `application.properties` (and `application-<profile>.properties`), not YAML.
