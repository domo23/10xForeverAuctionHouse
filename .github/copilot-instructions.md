# Project guidelines

10xForeverAuctionHouse: browse WoW Forever auction-house data, keep watchlists, get live notifications. Scope and success criteria: `project-idea.md`, `context/foundation/prd.md`; stack decision: `context/foundation/tech-stack.md`.

## Architecture

Two separate deployables in one repo (no root build):
- `backend/` — Spring Boot 4.x, Java 21, Maven (package `com.example.auction_house`). Planned: `@Scheduled` market fetch (~1 min), Supabase Auth (Spring Security OAuth2 resource server validating Supabase JWTs), WebSocket/SSE notifications, JPA + PostgreSQL (Supabase). Still a bare scaffold.
- `frontend/` — React 19 + TypeScript + Vite (npm), served from the same Fly.io app as the backend (same origin); Postgres and Auth are on Supabase. Auth is Supabase JWT-based, so the frontend sends the access token to the backend.

## Commands

Backend (run in `backend/`):
- Run: `./mvnw spring-boot:run`
- Test all: `./mvnw test`
- Single test: `./mvnw test -Dtest=AuctionHouseApplicationTests#contextLoads`

Frontend (run in `frontend/`):
- Dev: `npm run dev`; build (typecheck + bundle): `npm run build`; lint: `npm run lint` (oxlint, not ESLint)
- No test runner configured yet.

## Conventions

- Never write under `context/archive/`; `context/` is the source of truth for PRD and plans.
- Network access is allowlisted in `.github/copilot/settings.json` (start.spring.io, docs.spring.io, vite.dev, react.dev, registry.npmjs.org).
- Project conventions live in this file for now (no `AGENTS.md`).

<!-- BEGIN @przeprogramowani/10x-cli -->

## 10xDevs AI Toolkit - Module 2, Lesson 4

Prepare for a harder implementation stream with the **research-backed planning chain**:

```
internal research (/10x-research) + external research (exa.ai, Context7) -> /10x-plan -> /10x-implement -> success
```

The lesson focus is distinguishing internal from external research and using evidence to back planning decisions.

### Task Router - Where to start

| Skill | Use it when |
| --- | --- |
| **Internal research (lesson focus)** | |
| `/10x-research <change-id>` | You need evidence from the existing codebase — patterns, conventions, integration points, or existing implementations. Runs parallel sub-agents over the repo and writes structured findings to `research.md`. |
| **External research (lesson focus)** | |
| exa.ai | You need AI-native web search for library comparisons, best practices, or ecosystem context that the codebase cannot answer. |
| Context7 (`resolve-library-id` → `get-library-docs`) | You need live, current documentation for a specific library or framework. Resolves a library ID first, then fetches relevant doc pages. |
| **Framing spare wheel** | |
| `/10x-frame <change-id>` | The plan won't converge, the plan doesn't deliver expected results, or persistent drift keeps breaking the implementation. Use as an escape hatch on a separate problem (demonstrated on Space Explorers example), not as pre-research ritual. |
| **Planning and execution** | |
| `/10x-plan <change-id>` / `/10x-implement <change-id> phase <n>` | Use the same planning and execution chain from Lesson 2, now with upstream research evidence feeding the plan. |

### Research discipline

- Internal research (`/10x-research`) answers "what does our codebase already do?" — patterns, schemas, conventions, integration points.
- External research (exa.ai, Context7) answers "what should we do?" — library capabilities, API docs, ecosystem best practices.
- Combine both as evidence-backed input to `/10x-plan`. A plan without research evidence on a non-trivial stream is a guess.
- Agent-friendly docs (`llms.txt`, markdown-for-agents, `/md` endpoints) are a quality signal for library selection — libraries that publish agent-readable docs integrate faster.

### `/10x-frame` as spare wheel

Three triggers for reaching for `/10x-frame`:
1. The plan won't converge — research keeps opening more questions instead of narrowing to a contract.
2. The plan doesn't deliver — implementation repeatedly fails to meet success criteria.
3. Persistent drift — the implementation keeps diverging from the plan in ways that suggest the problem was mis-framed.

Demonstrated on a Space Explorers example, not the SRS path. It is an escape hatch, not a mandatory step.

### Paths used by this lesson

- `context/changes/<change-id>/research.md` - internal research output
- `context/changes/<change-id>/frame.md` - framing output when needed
- `context/changes/<change-id>/plan.md` - evidence-backed implementation contract
- `context/foundation/lessons.md` - recurring rules and pitfalls

Skills must not write to `context/archive/`. Archived changes are immutable; if a resolved target path starts with `context/archive/`, abort with: "This change is archived. Open a new change with `/10x-new` instead."

<!-- END @przeprogramowani/10x-cli -->
