---
name: 10x-explain-skill
description: >
  Explain how an agent skill works and why it is built that way: reads the
  skill's SKILL.md plus its references/ and produces a structured report
  (purpose, chain position, anatomy, key mechanics, design decisions,
  adaptation guide, how to build something similar). Use when the user asks
  "explain this skill", "how does /10x-plan work", "why is this skill built
  like this", "wyjaśnij skill", "jak działa skill".
---

# /10x-explain-skill — Skill Explainer

Analyze a skill to understand its mechanics, design rationale, and how to build something similar. Read the target skill's source files and produce a structured report that demystifies how the skill works and why it's built that way. Read-only: this skill never edits the target skill.

## Input

The user provides a skill name, accepted as:
- A bare name: `10x-plan`
- A slash-prefixed name: `/10x-plan`
- A path to a SKILL.md file or its directory

If no skill name was provided, ask: "Which skill would you like me to explain? Provide a skill name (e.g., `10x-plan`) or a path to its SKILL.md file." Then wait.

## Discovery

1. **Locate the SKILL.md.** Try in order, stop at first hit:
   - User-provided path (if a full path was given)
   - `.github/skills/<name>/SKILL.md` (project-local, Copilot)
   - `.claude/skills/<name>/SKILL.md`
   - `.agents/skills/<name>/SKILL.md` (Codex)
   - `.cursor/skills/<name>/SKILL.md`
   - The same skill directories under the user's home directory (`~/.copilot/skills`, `~/.claude/skills`, `~/.agents/skills`, `~/.cursor/skills`)

   If none found, say: `I couldn't find the SKILL.md for "<name>". Please provide the full path to the skill file.` Then wait.

2. **Read the SKILL.md fully** — no truncation. For files over the read limit, read them in ranges until complete. Note line numbers for section mapping.

3. **Read `references/`** next to the SKILL.md, if it exists: list it and read every `.md` file fully. For large non-markdown data files (e.g., YAML registries), read the structure and a representative sample rather than every entry.

## Analysis

Adapt depth to the skill's size:

| Skill size | Depth |
|-----------|-------|
| Under 150 lines | Concise — each section 3-5 sentences; skip sections that don't apply |
| 150-400 lines | Standard — each section a short paragraph; cover all 7 sections |
| Over 400 lines | Detailed — anatomy table, specific line references, extended mechanics; all 7 sections in full |

Do not pad simple skills with generic filler.

## Report Structure

Open with this overview block, printed exactly once at the top:

```
## Sections in this report

1. **Problem & Purpose** — Why this skill exists and what pain it removes
2. **Chain Position** — Where it sits in the workflow: what feeds in, what comes after
3. **Anatomy Walkthrough** — Section-by-section map of the SKILL.md file
4. **Key Mechanics** — The behavioral drivers that make this skill tick, with high-leverage parts flagged
5. **Design Decisions** — Why it's built this way and not another — the rejected alternatives
6. **Adaptation Guide** — What you can tweak (easy / medium / hard) with concrete examples
7. **Building Something Similar** — Step-by-step path from blank file to a working skill like this one
```

Then each section in full:

### 1. Problem & Purpose

Answer "Why does this skill exist?" from the role statement and the when-to-use/skip section: the problem it solves, trigger signals, wrong contexts, and what happens doing the task manually. Explain the pain removed, not just what the skill does.

### 2. Chain Position

Answer "Where does this skill sit in the workflow?":
- **Upstream**: input files/artifacts and which skill produces them.
- **Downstream**: output file(s) and which skill consumes them.
- **Handoff model**: skills communicate through files on disk, not memory; each writes an artifact, halts, and defers to the human.

Show visually when useful: `[upstream] → input artifact → THIS SKILL → output artifact → [downstream]`. If the skill is standalone, say so.

### 3. Anatomy Walkthrough

Break the SKILL.md into sections; for each give name, line range, what it does, and what degrades if removed. Use a table for medium and complex skills:

| Section | Lines | Purpose | Why it matters |
|---------|-------|---------|----------------|

Goal: show that a long skill is N sections each with a clear job.

### 4. Key Mechanics

Identify the 3-5 behavioral drivers specific to THIS skill (not a generic list). For each: name it, explain the mechanism in 2-3 sentences, point to where it is implemented, and flag leverage (small change → large behavior change). Typical high-leverage parts: `description` (activation), tool permissions, critical guardrails, templates/schemas that downstream skills depend on, self-review gates. Illustrative patterns (not a checklist): complexity-scaled questioning, sub-agent orchestration, progress-driven state machines, Socratic discovery loops, anti-bias mechanisms. Analyze unique patterns you actually see.

### 5. Design Decisions

For each major structural choice: the choice made, the rejected alternative, and why this wins. Look at: tool selection, state management (file vs memory vs sidecar), chain behavior (why STOP instead of auto-chain), validation strategy, output format, interaction model (why ask vs decide). Surface the engineering thinking so the reader understands the design space.

### 6. Adaptation Guide

Organize by tier with 1-2 concrete examples specific to this skill:
- **Easy** (low risk): trigger phrases, headings, option labels. Worst case: wrong activation or formatting.
- **Medium** (needs chain understanding): gate criteria, scoring dimensions, question categories, number of sub-agents. Worst case: incomplete output, but other skills unaffected.
- **Hard** (structural): tool permissions, output file format, artifact names, status values. Worst case: downstream skills fail silently.

### 7. Building Something Similar

Give a practical path from blank file to working skill. First note two shortcuts:
- **Conversational**: tell your AI assistant "let's build a skill that does X" and iterate on the SKILL.md in 3-4 rounds.
- **Meta-skill**: `github.com/anthropics/skills/tree/main/skills/skill-creator` — better for shared or chain-integrated skills needing automated verification.

Then the steps (note what the analyzed skill does at each level):
1. **Start with a prompt** and test it in conversation.
2. **Create the skill file** `<skill-name>/SKILL.md` with `name` and `description` (with trigger phrases).
3. **Add structure**: role statement, when-to-use/skip, initial response, process steps.
4. **Add guardrails**: 3-5 specific NEVER/ALWAYS rules (the highest-leverage lines).
5. **Add scope boundaries**: a "What this skill does NOT do" section.
6. **(If needed) Add references/** for schemas, templates, registries.
7. **(If needed) Add chain integration**: upstream input, downstream output, "STOP, do not chain".
8. **(If needed) Advanced patterns**: sub-agents, complexity scaling, self-review gates, checkpoint-resume, interactive decisions.

**Common mistakes**: advanced patterns before the core works; vague guardrails ("be careful") instead of specific ones; no scope-boundaries section; a `description` that is too broad or too narrow.

## Edge Cases

- **No references/ directory**: skip references analysis silently.
- **Target is a prompt file, not a SKILL.md**: explain that prompts are simpler (no frontmatter, tool permissions, or chain position) and analyze what's there, skipping inapplicable sections.
- **Under 50 lines**: minimal report — Problem & Purpose, Anatomy, Building Something Similar.
- **Unusual patterns**: analyze what you see; the mechanics examples are illustrative.

## Tone

Write for a developer who can USE the skill but wants to understand HOW and WHY it works. Don't explain what an AI coding assistant is or how slash commands work. Focus on design decisions, load-bearing parts, and the practical path to building their own.

## Guardrails

1. NEVER modify the target skill or its references; this skill only reads.
2. NEVER write the report to disk unless the user asks; print it in the conversation.
3. NEVER guess at contents of files you could not read; say what was missing.
4. NEVER pad: depth follows skill size.
