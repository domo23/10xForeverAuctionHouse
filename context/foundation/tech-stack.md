---
starter_id: custom
custom_starter:
  name: React (Vite, TypeScript) + Spring Boot + PostgreSQL
  docs_url: https://docs.spring.io/spring-boot/
package_manager: npm
project_name: 10xForeverAuctionHouse
hints:
  language_family: multi
  team_size: solo
  deployment_target: fly.io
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
---

## Why this stack

Solo developer building a medium-scale auction-house tracker with a 4-week after-hours MVP, who chose React + TypeScript (Vite, React docs at https://react.dev, Vite at https://vite.dev) for the frontend, Spring Boot (Java 21, Maven) for the backend, and PostgreSQL on Supabase (which also provides Auth). The backend Docker image and frontend are hosted on Fly.io (see infrastructure.md). No single registry starter covers this split, so it is recorded as custom and scaffolded from the official generators (Vite and start.spring.io). Spring covers the PRD's needs natively: scheduled market fetches aligned with Blizzard's approximately hourly refresh cadence (@Scheduled), third-party sign-in (Supabase Auth issues JWTs; Spring Security validates them as an OAuth2 resource server), and live notifications under 10 seconds after a refresh (WebSocket/SSE). Heads-up: the frontend is built into the Spring Boot container and served from the same Fly.io app (same origin, no extra cost, no CORS), and the self-check left "recognizing inconsistent agent output" unchecked, so put conventions in AGENTS.md.
