---
bootstrapped_at: 2026-12-07T19:10:00Z
starter_id: custom
starter_name: React (Vite, TypeScript) + Spring Boot + PostgreSQL
project_name: 10xForeverAuctionHouse
language_family: multi
package_manager: npm
cwd_strategy: subdir-then-move
bootstrapper_confidence: best-effort
phase_3_status: ok
audit_command: "null"
---

## Hand-off

```yaml
starter_id: custom
custom_starter:
  name: React (Vite, TypeScript) + Spring Boot + PostgreSQL
  docs_url: https://docs.spring.io/spring-boot/
package_manager: npm
project_name: 10xForeverAuctionHouse
hints:
  language_family: multi
  team_size: solo
  deployment_target: cloudflare-pages
  ci_provider: github-actions
  ci_default_flow: auto-deploy-on-merge
  bootstrapper_confidence: best-effort
  path_taken: custom
  quality_override: false
  self_check_answers:
    typed: true
    from_official_starter: true
    conventions: true
    docs_current: true
    can_judge_agent: false
  has_auth: true
  has_payments: false
  has_realtime: true
  has_ai: false
  has_background_jobs: true
```

## Why this stack

Solo developer building a medium-scale auction-house tracker with a 4-week after-hours MVP, who chose React + TypeScript (Vite, React docs at https://react.dev, Vite at https://vite.dev) for the frontend, Spring Boot (Java 21, Maven) for the backend, and PostgreSQL. No single registry starter covers this split, so it is recorded as custom and scaffolded from the official generators (Vite and start.spring.io). Spring covers the PRD's needs natively: scheduled market fetches aligned with Blizzard's approximately hourly refresh cadence (@Scheduled), third-party sign-in (Supabase Auth issues JWTs; Spring Security validates them as an OAuth2 resource server), and live notifications under 10 seconds after a refresh (WebSocket/SSE). Postgres and Auth run on Supabase; the backend Docker image and frontend are hosted on Fly. Heads-up: the frontend is built into the Spring Boot container and served from the same Fly.io app (same origin, no extra cost, no CORS), and the self-check left "recognizing inconsistent agent output" unchecked, so put conventions in AGENTS.md.

## Pre-scaffold verification

| Signal      | Value                                          | Severity | Notes                                              |
| ----------- | ---------------------------------------------- | -------- | -------------------------------------------------- |
| npm package | create-vite v9.4.0 modified 2026-11-26         | fresh    | Vite generator                                     |
| GitHub repo | not run                                        | n/a      | docs_url is docs.spring.io, not a GitHub URL       |
| Initializr  | start.spring.io metadata reachable, Boot 4.2.0 | fresh    | default Java 17; Java 21 requested explicitly      |

## Scaffold log

**Resolved invocation** (user-approved, from vite.dev and start.spring.io):
1. `npm create vite@latest .bootstrap-scaffold/frontend -- --template react-ts --no-interactive && (cd .bootstrap-scaffold/frontend && npm install)`
2. `curl -sSf https://start.spring.io/starter.zip -d type=maven-project -d language=java -d javaVersion=21 -d groupId=com.example -d artifactId=auction-house -d name=auction-house -d dependencies=web,security,oauth2-client,websocket,data-jpa,postgresql,validation,actuator -o .bootstrap-scaffold/backend.zip && unzip -q .bootstrap-scaffold/backend.zip -d .bootstrap-scaffold/backend`

**Strategy**: subdir-then-move
**Exit code**: 0
**Files moved**: 2 directories (`frontend/`, `backend/`)
**Conflicts (.scaffold siblings)**: none
**.gitignore handling**: scaffolds' .gitignore files live inside `frontend/` and `backend/`; no root .gitignore exists
**.bootstrap-scaffold cleanup**: deleted

## Post-scaffold audit

**Tool**: skipped — no built-in audit tool for multi
**Recommended external tool**: `npm audit` in `frontend/`; OWASP dependency-check (`mvn org.owasp:dependency-check-maven:check`) in `backend/`.

Supplementary (informational): `npm audit` in `frontend/` → 0 CRITICAL, 0 HIGH, 0 MODERATE, 0 LOW. `./mvnw dependency:resolve` in `backend/` succeeded.

## Hints recorded but not acted on

| Hint                    | Value                                                                                  |
| ----------------------- | -------------------------------------------------------------------------------------- |
| bootstrapper_confidence | best-effort (scaffolding may need manual touch-up)                                     |
| quality_override        | false                                                                                  |
| path_taken              | custom                                                                                 |
| self_check_answers      | typed, from_official_starter, conventions, docs_current: true; can_judge_agent: false  |
| team_size               | solo                                                                                   |
| deployment_target       | cloudflare-pages                                                                       |
| ci_provider             | github-actions                                                                         |
| ci_default_flow         | auto-deploy-on-merge                                                                   |
| has_auth                | true                                                                                   |
| has_payments            | false                                                                                  |
| has_realtime            | true                                                                                   |
| has_ai                  | false                                                                                  |
| has_background_jobs     | true                                                                                   |

## Next steps

Next: a future skill will set up agent context (CLAUDE.md, AGENTS.md). For now, your project is scaffolded and verified — happy hacking.

Useful manual steps in the meantime:
- `git init` (if you have not already) to start your own repo history.
- Add a PostgreSQL datasource config to `backend/` (Spring will fail to start until one exists).
- Address audit findings per your project's risk tolerance.
