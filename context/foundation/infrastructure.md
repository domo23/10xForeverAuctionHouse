---
project: 10xForeverAuctionHouse
researched_at: 2026-12-10
recommended_platform: Fly.io
runner_up: Railway
context_type: mvp
tech_stack:
  language: Java 21 (backend) + TypeScript (frontend)
  framework: Spring Boot 4.x + React 19 (Vite)
  runtime: JVM container (backend) + static build (frontend)
---

## Recommendation

**Deploy on Fly.io (backend Docker image + frontend served from the same app), with Supabase for PostgreSQL and Auth.**

The app needs always-on processes (1-minute `@Scheduled` fetch, WebSocket/SSE notifications), which rules out serverless-only platforms. Cost was the top priority and the backend needs at least 1 GB RAM: Fly's `shared-cpu-1x` 1 GB machine is ~$6.70/month, about half of Railway and a quarter of Render. Total is two providers (Fly + Supabase), and Fly has first-class agent tooling (`flyctl`, hosted MCP server, agent skills).

Estimated monthly cost (prices checked 2026-12-10, verify before committing):

| Item | Cost |
|---|---|
| Fly `shared-cpu-1x` 1 GB, always on (iad/ewr; fra ~$7.73) | $6.70 |
| Frontend served from the backend container (Fly has no static hosting; a separate 256 MB nginx machine would add $2.19, or ~$0.15–0.50 with auto-stop) | $0 |
| Egress ~10–20 GB at $0.02/GB | ~$0.20–0.40 |
| Supabase Free (Postgres 500 MB + Auth) | $0 |
| **MVP total** | **~$7** (Fly Free plan credits $5/mo with a card, net ~$2) |
| Supabase Pro (backups, no pausing, 8 GB) | +$25 → **~$32** total |

## Platform Comparison

Vercel and Netlify were dropped by the hard filter (persistent connections required).

| Platform | CLI-first | Managed | Agent docs | Stable deploy | MCP / integration | Est. cost (1 GB backend) |
|---|---|---|---|---|---|---|
| Fly.io | Pass | Pass | Pass | Pass | Pass (soft: recently added) | ~$6.70 |
| Railway | Pass | Pass | Pass | Pass | Pass | ~$12–14 |
| Cloudflare Containers + Pages | Pass | Partial | Pass | Partial | Pass | ~$12 |
| Render | Pass | Pass | Partial | Pass | Pass | $25+ (no 1 GB tier) |

Interview answers: persistent connections = yes; minimize cost; no platform familiarity; single region fine; external providers OK (Supabase).

### Shortlisted Platforms

#### 1. Fly.io (Recommended)

Cheapest GA option with 1 GB RAM. Runs Docker containers with persistent processes, shared-IPv4/IPv6 and TLS included. `fly deploy` is deterministic, docs are agent-readable (`llms.txt`, markdown), and `fly setup agent` installs skills and a hosted MCP server (https://mcp.fly.io).

#### 2. Railway

Roughly double the cost (RAM $10/GB, CPU $20/vCPU, $5 Hobby fee credited to usage). Strong DX, CLI and MCP, free static hosting. Runner-up if Fly billing or reliability becomes a problem.

#### 3. Cloudflare Containers + Pages

Free global static hosting and strong agent tooling, but Containers sleep when idle, the `basic` 1 GiB instance has only 1/4 vCPU, it needs the $5 Workers Paid plan, and Containers were beta when checked (2026-12-10). Poor fit for an always-on scheduler.

(Render was researched but fails the cost goal: next tier above 512 MB is 2 GB at $25/month.)

## Anti-Bias Cross-Check: Fly.io

### Devil's Advocate — Weaknesses

1. A 1 GB shared-cpu VM running Spring Boot (heap + metaspace + scheduler) is tight; an OOM kill restarts the machine and drops WebSocket/SSE clients.
2. `fly deploy` creates 2 machines by default, doubling the cost unless `--ha=false` / `min_machines_running = 1`.
3. Fly has notable incident history and community-only support on the Free plan.
4. Supabase is outside Fly's private network: every query crosses the public internet (latency, TLS, pooler limits).
5. Shared CPUs get throttled on sustained bursts (JSON parsing during the minute fetch).

### Pre-Mortem — How This Could Fail

Six months in, the market-fetch job stored history in Supabase Free and filled the 500 MB database, so writes failed silently and notifications stopped. The Spring app was OOM-killed twice a week at 1 GB because the heap was never capped, and Fly restarted it without any alert. A forgotten second machine doubled the bill, and the Free plan's one-member limit blocked sharing access. A stale Supabase JWT config broke login after a key rotation and nobody noticed for days because there was no monitoring. The solo developer lost user trust right when the first real users arrived.

### Unknown Unknowns

- Fly Free plan: max 3 machines, 1 member; the $5 credit is not a hard spend cap. Set a spend limit or alert.
- Supabase Free pauses projects after 1 week of inactivity and has no backups; Pro is $25/month.
- Supabase's direct DB host can be IPv6-only; use the pooler (port 6543) with a small Hikari pool (3–5 connections).
- Auth decision: Supabase Auth is used. Spring is an OAuth2 resource server validating Supabase JWTs (not an OAuth2 client login); the frontend signs in via Supabase and sends the access token to the backend.
- `auto_stop_machines` must be off, otherwise the scheduler stops running when idle.

## Operational Story

- **Preview deploys**: none on the MVP. Optional per-PR review apps via `fly deploy --app <name>-pr-<n>` in GitHub Actions (each costs a machine; destroy on PR close). Use a separate Supabase project or branch for previews if needed.
- **Secrets**: `fly secrets set` (Fly vault, write-only) for DB URL, Supabase keys (JWT issuer/JWKS settings) and the Fly token; `FLY_API_TOKEN` (deploy-scoped token) in GitHub Actions secrets; Supabase service key never in the repo or the frontend.
- **Rollback**: `fly releases` then `fly deploy --image <previous-image>` (about a minute). Supabase migrations do not roll back automatically; write reversible migrations.
- **Approval**: agent may run `fly deploy`, `fly status`, `fly logs`. Human-only: dropping the Supabase project/database, rotating primary secrets, deleting the Fly app or volumes, plan/billing changes.
- **Logs**: `fly logs -a <app>` (read-only), `fly status`, `fly checks list`; or the hosted Fly MCP server (`fly setup agent`). Supabase logs via dashboard/Supabase MCP.

## Risk Register

| Risk | Source | Likelihood | Impact | Mitigation |
|---|---|---|---|---|
| OOM kill on 1 GB machine drops SSE/WebSocket clients | Devil's advocate | M | H | Set `-XX:MaxRAMPercentage=65` (or `-Xmx`), limit threads, watch `fly logs` for OOM; scale to 2 GB if needed |
| Duplicate machine doubles the bill | Devil's advocate | H | M | `fly deploy --ha=false`, `min_machines_running = 1`; check `fly machine list` |
| Scheduler stops due to auto-stop | Unknown unknowns | M | H | `auto_stop_machines = false` in `fly.toml` |
| Supabase Free 500 MB cap reached / project paused / no backups | Pre-mortem | M | H | Prune or aggregate market history; keep the 1-minute job active; move to Pro ($25) when data matters |
| Silent failure with no monitoring | Pre-mortem | M | H | Health check in `fly.toml`, log-based alert, uptime ping |
| Supabase IPv6 / connection limits | Unknown unknowns | M | M | Use the pooler (6543), small Hikari pool, same region as Fly |
| Supabase JWT validation misconfigured in Spring (issuer/JWKS, key rotation) | Unknown unknowns | M | M | Configure Spring `issuer-uri`/JWKS from Supabase; test expired/rotated tokens; document in `AGENTS.md` |
| Fly outage / community-only support | Devil's advocate | L | M | Keep the Dockerfile portable; Railway is the runner-up |
| Billing overrun | Research finding | L | M | Set spend alert; $5 Free credit is not a cap |
| Pricing drift | Research finding | M | L | Re-check Fly and Supabase pricing pages before purchase |

## Getting Started

1. Install and sign in: `brew install flyctl && fly auth login` (add a card to get the $5 monthly credit).
2. Connect agents: `fly setup agent` (installs skills and the hosted MCP server).
3. Create the Supabase project in the region closest to your chosen Fly region (e.g. Frankfurt / `fra`); copy the pooler connection string.
4. From the repository root, review `fly.toml` and the multi-stage `Dockerfile`; deploy with `fly deploy --remote-only --ha=false -a 10x-forever-auction-house`. The config uses `shared-cpu-1x`, 1024 MB memory, `auto_stop_machines = false`, `min_machines_running = 1`, and an HTTP health check.
5. Set secrets: `fly secrets set SPRING_DATASOURCE_URL=... SPRING_DATASOURCE_USERNAME=... SPRING_DATASOURCE_PASSWORD=... SUPABASE_JWT_ISSUER=... -a 10x-forever-auction-house`. The Vite frontend is packaged into Spring's static resources (same origin, no CORS). See `docs/deployment-operations.md` for verification, rollback, and monitoring procedures.

Validate `fly.toml` keys and the Spring Boot 4.x / Java 21 JVM flags against the versions in `backend/pom.xml` before the first deploy.

## Out of Scope

The following were not evaluated in this research:
- Docker image configuration
- CI/CD pipeline setup
- Production-scale architecture (multi-region, HA, DR)
