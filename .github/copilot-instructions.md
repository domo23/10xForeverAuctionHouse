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

## 10xDevs AI Toolkit - Module 2, Lesson 3

Review AI-generated code before merge with the **implementation review chain**:

```
/10x-implement -> /10x-impl-review -> triage -> (/10x-lesson | fix | skip | disagree)
```

`/10x-impl-review` is the lesson focus. Review is a quality gate, not an instruction to fix every finding.

### Task Router - Where to start

| Skill | Use it when |
| --- | --- |
| **Code review (lesson focus)** | |
| `/10x-impl-review <change-id>` | You have implemented code and want a structured review before merge. The skill checks plan adherence, scope discipline, safety and quality, architecture, pattern consistency, and success criteria, then presents findings for triage. |
| **Recurring lesson outcome** | |
| `/10x-lesson` | A finding reveals a recurring project rule or agent failure pattern. Record it in `context/foundation/lessons.md` instead of treating it as a one-off note. |

### Triage discipline

- Severity says how bad the finding is. Impact says how much the decision matters now.
- Valid outcomes: fix now, fix differently, skip, accept as risk, record as recurring rule (`/10x-lesson`), disagree.
- Fix critical findings. Do not burn hours on low-impact observations just because the agent found them.
- Conscious skipping of low-impact findings is a valid review outcome, not negligence.
- If you disagree with a finding, record why. Wrong agent reasoning is also signal.

### Review boundaries

- This lesson reviews implemented code. It does not create the plan, execute new phases, or teach CI review.
- Testing strategy and quality gates are introduced in Module 3.
- Do not use `/10x-contract` as a triage outcome in this lesson.

### Paths used by this lesson

- `context/changes/<change-id>/plan.md` - expected implementation contract
- `context/changes/<change-id>/reviews/` - review output
- `context/foundation/lessons.md` - recurring lessons

Skills must not write to `context/archive/`. Archived changes are immutable; if a resolved target path starts with `context/archive/`, abort with: "This change is archived. Open a new change with `/10x-new` instead."

<!-- END @przeprogramowani/10x-cli -->
