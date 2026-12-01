# Prompt History

| Field          | Value                                      |
|----------------|--------------------------------------------|
| Agent          | Claude Code (Anthropic CLI)                |
| Model          | Claude Opus 5.5 (`eu.anthropic.claude-opus-5-5`) |
| Mode           | Interactive CLI, auto mode, sandboxed Bash |
| Platform       | macOS (darwin), zsh                        |
| Repository     | `sonrisa` (branch `main`)                  |
| Operator       | Gabor Kalmar                               |

Entry format:

```
## <n>. <short title>
**Date:** YYYY-MM-DD
**User Input:**
> verbatim prompt
**Output:**
- what the agent produced / changed
**Decisions:** (optional)
- choices made, assumptions, rejected alternatives, checks run
```

---

## 1. Create CLAUDE.md and PROMPTS.md
**Date:** 2026-12-01
**User Input:**
> Create CLAUDE.md file and PROMPTS.md file. Put every prompt into the PROMPTS.md file with this format: Header should be this agent info, then the prompts should be follow the format of Date, User Input, Output (or plus the decisional things)

**Output:**
- Created `CLAUDE.md` with project context, repo layout and mandatory rules (incl. the rule to log every prompt here).
- Created `PROMPTS.md` with an agent-info header, the entry format, and this first entry.

**Decisions:**
- Started from a fresh context; only read the repo (`task/`, `.gitignore`) to ground `CLAUDE.md`.
- Put the logging rule into `CLAUDE.md` so it persists across future sessions instead of relying on conversation memory.
- No commit made (not requested).

---

## 2. Investigation section in brief analysis
**Date:** 2026-12-01
**User Input:**
> Read docs/01-brief-analysis.md file, and create an investigation section with your best knowledge. I just got this info from the PO: We want users to be able to set up alerts so they get notified when something important happens in the world — like breaking news, market movements, natural disasters, that kind of thing. Should work for both email and Slack. Make it flexible enough that we can add more channels later. We need an admin view too.

**Output:**
- Appended `## Investigation` to `docs/01-brief-analysis.md` (existing open questions left untouched), with 9 subsections: how "important" can be defined, candidate data sources, how events are detected, channels and how to add more, reliability, admin view scope, working assumptions per open question, risks, next step.

**Decisions:**
- Flagged that the PO's "info" is the original brief word for word, so it answers none of the open questions. Recorded the gaps as *working assumptions pending confirmation* instead of treating them as requirements.
- Importance = user-defined rules over normalized events using each source's own severity; rejected ML/NLP importance scoring for the first version (too costly and hard to validate).
- Picked keyless/free sources first (USGS, GDACS) plus a simulated source for testable demos.
- Vendor rate limits/pricing are from model knowledge, not checked live; marked *(verify)* rather than presented as fact.
- Tech stack left open (only noted the Java/JetBrains hints in `.gitignore`/`.idea`).
- No commit made (not requested).

---

## 3. Requirements as user stories (Given/When/Then, MoSCoW)
**Date:** 2026-12-01
**User Input:**
> Create docs/02-requirements.md from docs/01-brief-analysis.md. Find the correct decisions in the ## Decisions from investigation section. The form of the requirements should be an user stories with acceptance criteria. Use Given/When/Then because later it could be the tests. Use the MoSCoW scope.

**Output:**
- Created `docs/02-requirements.md`: conventions, glossary, MoSCoW scope table, 31 user stories (US-01…US-31) in 6 groups (Access, Channels, Rules, Ingestion, Delivery, Admin) with 94 Given/When/Then acceptance criteria (AC-xx.y IDs for test traceability), a Won't-have list, non-functional requirements, and a table of interpretations to confirm.

**Decisions:**
- Took the user-edited **Decisions from investigation** section as the source of truth, ahead of the agent's earlier §7 assumptions. Where they differ, the decisions win: the admin view now includes *managing* (not only viewing), user management is explicitly excluded, and scraping is a Won't.
- Gaps the decisions don't cover are marked as interpretations I-1…I-9 rather than presented as requirements. Most important for review: I-8 (what "managing" means for admins) and I-9 (no end-user web UI, API only).
- ACs use concrete values (magnitudes, prices, HTTP codes, timings) so they can become tests directly.
- MoSCoW: Must = end-to-end path USGS + simulator → rules → email/Slack → delivery log → admin listings, plus channel extensibility. The real market source is Should (free-tier quota risk); news RSS and GDACS are Could.
- Self-review caught and fixed two errors in the first draft: AC-17.2 contradicted itself (−4% labelled as both match and no match), so it was split into two clear ACs; and five section references pointed to the wrong sections.
- No commit made (not requested).

---

## 4. PO feedback on open points; backlog; modular outputs
**Date:** 2026-12-01
**User Input:**
> The user should get one message per rule, no combination yet. But create a backlog about this (nice to have). For the another 2, for POC do not create any user management. Only that one, the user could register and unsubscribe. Admin only could listing the users now. User inteface is not required now, so only a nice to have section. But prepare that, the outputs or notifications could be sent differently, for example for mobile devices there is a firebase, kafka etc., so this also shoul be modular.

**Output:**
- Updated `docs/02-requirements.md`:
  - AC-21.2 resolved: one message per rule. New **§11 Backlog (nice to have)** with BL-01 (combine messages), BL-02 (end-user web UI), BL-03 (FCM mobile push), BL-04 (Kafka output), BL-05 (Teams/SMS/webhook), each with draft Given/When/Then ACs.
  - US-03 Self-registration: Should → **Must**. Added AC-03.4: no other account self-service in the POC.
  - US-24: "Unsubscribe link in emails" (Should) → "Unsubscribe from notifications" (**Must**), now covering email and Slack, repeat clicks and re-enabling (AC-24.1–24.6).
  - US-28 → "User listing (read-only)". AC-28.3 widened: no user/rule/channel editing by admins.
  - US-07 → "Pluggable output adapters" with new ACs 07.4–07.7: channel-neutral notification, each adapter formats its own payload and classifies errors as temporary or permanent, the interface allows system-wide outputs (Kafka), unknown types are rejected.
  - Glossary: added *Output adapter* and *System output*. Won't list: added user self-service account management; moved Teams/SMS and the end-user UI out of Won't into the backlog; noted that Kafka as internal infrastructure (Won't) is different from Kafka as an output (backlog).
  - Sections renumbered (Backlog §11, NFR §12, Interpretations §13); references checked with grep.

**Decisions:**
- Kept admin operational actions (retry delivery, enable/disable source, event injection) in scope: the PO's "admin only list users" is about *user* management, not operations. Flagged in I-8 as still an interpretation to confirm.
- New interpretation I-10: unsubscribe = per channel (least destructive; account and rules stay).
- New interpretation I-11: Kafka is modelled as a *system-wide* output, not a per-user channel, because a topic usually feeds other systems rather than one person. The interface (AC-07.6) must allow both, but the POC only builds per-user.
- The PO answers were recorded in `02-requirements.md` (marked "Confirmed 2026-12-01"); `01-brief-analysis.md` was left unchanged.
- No commit made (not requested).

---

## 5. Enforce prompt logging in CLAUDE.md
**Date:** 2026-12-01
**User Input:**
> Update CLAUDE.md with that, the propts should be added to the PROMPTS.MD in every time.

**Output:**
- Rewrote `CLAUDE.md`, putting **Rule #1 – Log every prompt in `PROMPTS.md`, every time** at the top: same turn, no exceptions, append-only, numbered one after another, input copied word for word, the full entry template, and "a turn isn't finished until the entry is written".
- Also restored the project context, an updated repo layout (incl. `docs/02-requirements.md`) and working rules (source of truth, interpretations, AC-ID test traceability, modular output adapters, commit convention).

**Decisions:**
- Check: `CLAUDE.md` was found **empty (0 bytes)**, and it was committed empty in `84d80b1`. The content written in entry 1 was gone, so the file was rebuilt rather than edited.
- Put the logging rule first and in imperative form, so a future session can't miss it.
- Added "append-only, keep the user's manual edits", because the user has edited earlier entries by hand.
- No commit made (not requested).

---

## 6. PROMPTS.md must record decisions, user corrections and AI output
**Date:** 2026-12-01
**User Input:**
> Update CLAUDE.MD with that, the PROMPTS.md should contains the decisions, correction from user, and also the output what the ai do.

**Output:**
- Updated Rule #1 in `CLAUDE.md`: every entry must have **Output** (what the AI did), **Decisions** (AI choices, assumptions, rejected options, self-corrections) and a new required **User corrections** section (user overrides, clarifications, PO answers, manual edits → resulting change; `None` if there were none).
- Updated the entry template in `CLAUDE.md` to match.

**Decisions:**
- Kept AI self-corrections under *Decisions* and user corrections in their own section, so it's clear who caught what. This matters for the evaluation ("how you course-corrected").
- Made *User corrections* mandatory even when empty (`None`), so leaving it out can't be mistaken for forgetting it.
- Did not go back and add the new section to entries 1–5 (append-only rule). Their user corrections are summarized here instead.

**User corrections:**
- In this session up to now (entries 1–5):
  - Entry 1: the user edited the entry by hand (shortened the input, removed the "earlier session" note).
  - Entry 2: the user wrote the *Decisions from investigation* section in `01-brief-analysis.md`. It overrode the AI's assumptions: the admin view includes managing, no user management, scraping should be avoided.
  - Entry 4: the PO answers: one message per rule (merging → backlog), no user management (only register + unsubscribe; admin only lists users), no UI now (→ backlog), outputs must be modular (FCM, Kafka).
  - Entry 5: `CLAUDE.md` had been emptied/committed empty; the user asked to create it with the logging rule.
- This prompt: the user extended the logging format → *User corrections* section added.
