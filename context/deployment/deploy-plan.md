# Deploy plan: 10xForeverAuctionHouse → Fly.io (+ Supabase)

> On approval this file is saved verbatim to `context/deployment/deploy-plan.md` (first step, Phase 0).
> Legend: `[ ]` todo · `[x]` done · 🧑 human-only step · 🤖 agent may do · ⚠️ gap found vs infrastructure.md

Decisions: region **fra**; Fly app + Supabase project both in Frankfurt; one Fly app serves backend + built frontend (same origin); auto-deploy on merge to `main` via **GitHub Actions** (`fly deploy --remote-only`); MVP = single machine, Supabase Free.

## Assessment: gaps in the current state / infrastructure.md

- ⚠️ Not a git repo, no GitHub remote → CI auto-deploy impossible until created.
- ⚠️ `flyctl` and Docker not installed locally (use `--remote-only` so Docker is not needed).
- ⚠️ No `Dockerfile`, `fly.toml`, `.dockerignore`, workflow. Infra doc says `fly launch` in `backend/`, but the frontend lives in `frontend/` → Dockerfile/`fly.toml` must live at **repo root** with a multi-stage build (node → maven → JRE 21).
- ⚠️ Backend context won't start without DB: JPA + Postgres driver, no `spring.datasource.*`. Needs env-driven config, pooler URL (6543), Hikari 3–5, `ddl-auto=validate/none` (no hand-rolled schema; add Flyway/Liquibase or keep entities empty for first deploy).
- ⚠️ Security: `oauth2-client` starter is on classpath (infra decision = resource server). Default security → `/actuator/health` returns 401, so Fly health checks fail and `/` SPA assets are blocked. Need: swap to `spring-boot-starter-security-oauth2-resource-server`, `issuer-uri`/JWKS from Supabase, permit `/actuator/health`, static assets, SPA fallback; `/api/**` authenticated.
- ⚠️ Actuator: only expose `health` (`management.endpoints.web.exposure.include=health`, probes enabled).
- ⚠️ SPA routing: need forward of non-`/api` paths to `index.html` (WebMvc config) once client routes exist.
- ⚠️ JVM flags: `-XX:MaxRAMPercentage=65`, `-XX:+ExitOnOutOfMemoryError` not set; Dockerfile must set `JAVA_TOOL_OPTIONS`. Also `server.shutdown=graceful`, `kill_signal=SIGTERM`.
- ⚠️ Spring Boot 4.2.0 / Java 21: build image on `eclipse-temurin:21` (JDK build, JRE runtime); local JDK is 24, CI must pin 21.
- ⚠️ Infra doc says `fly deploy --ha=false`; also add `[[vm]]` size, `auto_stop_machines = "off"`, `min_machines_running = 1`, 1 machine volume-less.
- ⚠️ Missing from infra doc: spend alert (🧑 dashboard), Supabase IPv6/pooler note, uptime monitor, rollback drill, `.env`/secrets hygiene (`.gitignore`), prod vs local profile, WebSocket/SSE idle timeout check, CORS (none needed—same origin; Supabase redirect URLs must include the Fly URL).
- ⚠️ Doc contradictions: infra says "Fly Free plan"; verify current plan/credits at https://fly.io/pricing.md before adding a card.
- Network allowlist (`.github/copilot/settings.json`) lacks fly.io, supabase.com, docs.fly.io, github docs → add if agent needs to browse them.

## Phase 0 — Persist plan & repo prerequisites
- [x] 🤖 Copy this plan to `context/deployment/deploy-plan.md`
- [x] 🤖 `git init`, root `.gitignore` (`.env*`, `node_modules`, `target`, `dist`), initial commit
- [x] 🧑 Create GitHub repo, add remote, push `main`
- [x] 🤖 Add `fly.io`, `docs.fly.io`, `supabase.com` to `.github/copilot/settings.json` allowlist

## Phase 1 — Tooling & accounts (🧑 where noted)
- [x] 🧑 `brew install flyctl` → `fly version`
- [x] 🧑 Create Fly account, `fly auth login`, add card (verify credit terms), set **spend alert** in dashboard
- [ ] 🧑 Optional: `fly setup agent` (skills + MCP https://mcp.fly.io); keep tokens in env, not committed
- [x] 🧑 Create Supabase project in **Frankfurt (eu-central)**; save DB password in password manager
- [x] 🧑 Collect: pooler connection string (transaction mode, port 6543), project ref, JWKS/issuer URL (`https://<ref>.supabase.co/auth/v1`)
- [ ] 🤖 Verify: `fly auth whoami`, `java -version` (21 for builds), `node -v`

## Phase 2 — Make the app deployable (code changes, local verify)
- [x] 🤖 `backend/pom.xml`: replace `oauth2-client` (+test) with `oauth2-resource-server` (+test)
- [x] 🤖 `application.properties` (env-driven): datasource URL/user/password, Hikari `maximum-pool-size=4`, `spring.jpa.hibernate.ddl-auto=none`, `server.port=${PORT:8080}`, `server.shutdown=graceful`, resource-server `issuer-uri`/`jwk-set-uri`, actuator `health` only
- [x] 🤖 Security config: permit `/actuator/health/**`, static assets, `/`; require auth on `/api/**`; stateless
- [x] 🤖 Add SPA fallback controller/config
- [x] 🤖 Local `application-local` profile / test profile so `./mvnw test` passes without a DB (`contextLoads`)
- [x] 🤖 Frontend: confirm `npm run build` outputs `frontend/dist`; no hard-coded API host (relative `/api`)
- [x] 🤖 Verify: `./mvnw test`; `npm run lint && npm run build`

## Phase 3 — Container & Fly config (repo root)
- [x] 🤖 `Dockerfile` multi-stage: (1) `node:22` build `frontend` → `dist`; (2) `maven`/`temurin:21` copies `dist` into `backend/src/main/resources/static`, `./mvnw -DskipTests package`; (3) `eclipse-temurin:21-jre` runtime, non-root user, `ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=65 -XX:+ExitOnOutOfMemoryError"`
- [x] 🤖 `.dockerignore` (node_modules, target, .git, context, .github)
- [x] 🤖 `fly.toml`: `app`, `primary_region="fra"`, `kill_signal="SIGTERM"`, `kill_timeout=30`, `[http_service] internal_port=8080 force_https=true auto_stop_machines="off" auto_start_machines=false min_machines_running=1`, `[[http_service.checks]] path="/actuator/health" grace_period="60s" interval="15s"`, `[[vm]] size="shared-cpu-1x" memory="1gb"`
- [x] 🧑 `fly apps create <unique-name>` (or `fly launch --no-deploy --copy-config --region fra` then review diff)
- [x] 🤖 Validate: `fly config validate`

## Phase 4 — Secrets (🧑 runs, values never in repo/chat)
- [x] 🧑 `fly secrets set SPRING_DATASOURCE_URL=… SPRING_DATASOURCE_USERNAME=… SPRING_DATASOURCE_PASSWORD=… SUPABASE_JWT_ISSUER=… -a <app>` (add `--stage` to avoid a premature restart)
- [x] 🤖 `fly secrets list -a <app>` (names only) to confirm

## Phase 5 — First manual deploy
- [x] 🤖 `fly deploy --remote-only --ha=false -a <app>`
- [x] 🤖 `fly status`, `fly machine list` → exactly **1** machine; `fly checks list` passing
- [x] 🤖 `fly logs` → Spring started, Hikari connected, no OOM
- [x] 🤖 `curl -i https://<app>.fly.dev/actuator/health` → 200; `/` serves the React app; `/api/...` without token → 401
- [x] 🧑 Supabase Auth: add Fly URL to Site URL / redirect URLs; test login → backend accepts JWT; expired/invalid token → 401
- [ ] 🤖 Edge cases: kill machine and confirm restart; check SSE/WebSocket survives idle (Fly proxy) once implemented; memory via `fly machine status`

## Phase 6 — Auto-deploy on merge (GitHub Actions)
- [x] 🧑 `fly tokens create deploy -a <app>` → add as GitHub secret `FLY_API_TOKEN`
- [x] 🤖 `.github/workflows/deploy.yml`: on push to `main` → `actions/checkout`, `superfly/flyctl-actions/setup-flyctl`, `flyctl deploy --remote-only --ha=false`; `concurrency` group to avoid parallel deploys; optional PR job running `./mvnw test` (Java 21) + frontend lint/build before deploy
- [ ] 🧑/🤖 Merge a trivial change; confirm Actions run green and the new release appears in `fly releases`

## Phase 7 — Operations & safety net
- [ ] 🤖 Uptime check (external ping on `/actuator/health`) and log-based alert plan
- [ ] 🤖 Rollback drill: `fly releases` → `fly deploy --image <previous-image>`; record command in `AGENTS.md`/README
- [ ] 🧑 Confirm Fly spend alert and Supabase usage (500 MB DB cap; Free project pauses after ~1 week inactivity — scheduler traffic keeps it active once DB is used)
- [ ] 🤖 Document in project docs: env var names, secrets procedure, human-only actions (drop DB, rotate secrets, delete app, billing)
- [ ] 🤖 Update `context/foundation/infrastructure.md` Getting Started: Dockerfile/fly.toml at repo root, resource-server swap, CI decision

## Rollback / abort criteria
- Health check failing after grace → `fly logs`, fix forward or `fly deploy --image <prev>`.
- Persistent OOM → `fly scale memory 2048` (≈ cost increase) and re-evaluate heap flags.
- Fly unacceptable (billing/reliability) → switch to Railway runner-up using the same Dockerfile.

## Human-only actions (never automated)
Fly/Supabase account & billing, spend alerts, secrets values, dropping DB/project, deleting Fly app/volumes, rotating primary secrets, creating tokens.
