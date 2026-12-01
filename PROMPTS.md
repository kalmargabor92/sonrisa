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
