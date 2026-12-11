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

## 10xDevs AI Toolkit - Module 2, Lesson 2

Turn one roadmap item into the first implementation cycle with the **change planning chain**:

```
/10x-roadmap -> /10x-new -> /10x-plan -> /10x-plan-review -> /10x-implement
```

`/10x-new`, `/10x-plan`, `/10x-plan-review`, and `/10x-implement` are the lesson focus. `/10x-frame` and `/10x-research` are not required rituals here; they are escalation paths introduced in the next lesson.

### Task Router - Where to start

| Skill | Use it when |
| --- | --- |
| **Change setup (lesson focus)** | |
| `/10x-new <change-id>` | You selected a roadmap item and need a stable change folder. Creates `context/changes/<change-id>/change.md` so planning, implementation, progress, commits, and later review all share one identity. Use AFTER roadmap selection, BEFORE `/10x-plan`. |
| **Planning (lesson focus)** | |
| `/10x-plan <change-id>` | You have a change folder and need a reviewable implementation plan. Reads roadmap context, foundation docs, codebase evidence, and any existing change notes; writes `plan.md` and `plan-brief.md` with phases, file contracts, success criteria, and `## Progress`. |
| **Plan readiness (lesson focus)** | |
| `/10x-plan-review <change-id>` | You have `plan.md` and need a light pre-code readiness check. Use it to catch missing end state, weak contracts, malformed progress, scope drift, or blind spots before code changes begin. |
| **Implementation (lesson focus)** | |
| `/10x-implement <change-id> phase <n>` | You have an approved plan and want to execute one phase with verification, manual gate, commit ritual, and SHA write-back to `## Progress`. |
| **Lifecycle closure** | |
| `/10x-archive <change-id>` | A change is merged or intentionally closed. Move it out of active `context/changes/` into archive state. |

### How the chain hands off

- `/10x-new` creates the durable change identity.
- `/10x-plan` turns that identity into an implementation contract.
- `/10x-plan-review` checks the plan before the agent mutates code.
- `/10x-implement` executes one planned phase, verifies, asks for manual confirmation when needed, commits, and records progress.

### Lesson boundaries

- Plan is the default router after roadmap selection. Start with `/10x-plan` unless the problem is unclear or external evidence is blocking.
- Do not run `/10x-frame + /10x-research` as ceremony for every change.
- Do not turn this lesson into a full end-to-end product build. A checkpoint with a planned and partially or fully implemented stream is valid.
- Code review of the implemented diff belongs to Lesson 3 via `/10x-impl-review`.
- Lifecycle closure via `/10x-archive` after a change is merged or intentionally closed.

### Paths used by this lesson

- `context/foundation/roadmap.md` - upstream roadmap
- `context/changes/<change-id>/change.md` - change identity
- `context/changes/<change-id>/plan.md` - implementation contract
- `context/changes/<change-id>/plan-brief.md` - compressed handoff
- `context/foundation/lessons.md` - recurring rules and pitfalls
- `docs/reference/contract-surfaces.md` - load-bearing names registry

Skills must not write to `context/archive/`. Archived changes are immutable; if a resolved target path starts with `context/archive/`, abort with: "This change is archived. Open a new change with `/10x-new` instead."

<!-- END @przeprogramowani/10x-cli -->
