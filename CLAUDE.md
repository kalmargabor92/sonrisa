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
- `PROMPTS.md` – full prompt history (mandatory deliverable, see Rule #1)
- `CLAUDE.md` – this file

## Working rules

1. **Source of truth:** the user-written *Decisions from investigation* section and the PO answers recorded in `docs/02-requirements.md` win over the agent's own assumptions.
2. **Don't assume AI output is correct.** State assumptions explicitly, mark gaps as interpretations (`[I-n]`) instead of silently deciding, and record checks, rejected options and course-corrections in the `PROMPTS.md` entry.
3. **Don't invent requirements.** Anything not covered goes to the interpretations table or the backlog, not into Must scope.
4. **Requirements → tests:** acceptance criteria use Given/When/Then with concrete values; tests should reference AC IDs (`AC-xx.y`).
5. **Keep outputs modular:** notification outputs go through the output adapter interface (US-07), so FCM, Kafka and others can be added without core changes.
6. **Commits:** one per milestone with meaningful messages, prefixed with the ticket (e.g. `JIRA-3 …`). Only commit when the user asks.
7. Keep documents short and factual; prefer lists and tables over prose.
