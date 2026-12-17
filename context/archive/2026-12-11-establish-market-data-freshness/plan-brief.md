# Establish Market Data Freshness — Plan Brief

> Full plan: `context/changes/establish-market-data-freshness/plan.md`
> Research: `context/changes/establish-market-data-freshness/research.md`

## What & Why

This plan establishes the first durable market-data path for WoW Forever. It turns the verified Blizzard auction endpoints and Umbral metadata API into a backend foundation that later public browsing and item-analysis slices can trust.

The key problem is freshness semantics: Blizzard's response can be cached and does not include a JSON publication timestamp, so an application fetch timestamp alone cannot prove that displayed data is current.

## Starting Point

The Spring Boot scaffold already includes JPA, PostgreSQL, Web MVC, security, validation, and Actuator, but it has no market provider integration, schema migration, scheduler, market model, or endpoint. Research and an OpenAPI draft already define the provider routes, normalized snapshot fields, and freshness vocabulary.

## Desired End State

The backend discovers all available Forever auction houses, conditionally probes them every minute, downloads and normalizes changed snapshots, caches Umbral item metadata, and persists the resulting listing data. It exposes a public snapshot endpoint that separates source age from fetch time and clearly reports `FRESH`, `STALE`, or `UNKNOWN`.

Transient upstream failures do not erase the last good snapshot. An uninitialized house returns a structured unavailable error instead of an empty success response.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) | Source |
| --- | --- | --- | --- |
| Auction provider | Blizzard is authoritative for auction data; Umbral supplies item metadata | Keeps the preferred authoritative market source while using the verified community metadata path where Blizzard is incomplete. | Plan |
| Provider architecture | Explicit provider adapters and normalized domain contracts | Prevents provider response shapes from leaking into persistence and later user-facing slices. | Research / Plan |
| House scope | Discover and process all available houses | The requested foundation should verify the full discovered market surface rather than a hard-coded sample house. | Plan |
| Probe cadence | Conditional validator probe once per minute; full fetch only when changed | Reduces full payload downloads while detecting upstream changes as soon as provider validators permit. | Plan |
| Freshness policy | `FRESH` through 2 hours, `STALE` after 2 hours, `UNKNOWN` when source age is missing | Tolerates one missed hourly publication while distinguishing unknown metadata from demonstrated staleness. | Plan |
| Persistence | Normalized snapshot metadata plus listing/commodity rows | Gives later browse/search and analysis slices durable, restart-safe data without forcing raw-payload retention. | Plan |
| Failure behavior | Retain last good snapshot and expose explicit stale/unknown state | Preserves useful data during transient provider failures without presenting a failed refresh as fresh. | Plan |
| Metadata behavior | Cache Umbral item/variant metadata and preserve unresolved IDs | Prevents metadata gaps from dropping market rows and preserves attribution/estimated-stat notes. | Research |

## Scope

**In scope:**

- Blizzard OAuth, ruleset/house discovery, conditional auction/commodity retrieval, and response metadata capture.
- Umbral item metadata/tooltip adapter and cache.
- PostgreSQL migration and normalized snapshot, listing, commodity, refresh-attempt, house, and metadata records.
- Minute-level conditional probing, changed-response full fetches, freshness classification, and last-good retention.
- Public `GET /api/market/snapshots` response aligned with `api-spec.yaml`.
- Automated provider, persistence, scheduler, MVC, security, and freshness tests.
- A repeatable multi-cycle live verification record for source age and cache behavior.

**Out of scope:**

- React dashboard/search UI, authentication, watchlists, notifications, advanced analytics, and business-rule comparisons.
- Automatic Umbral fallback for Blizzard auction data.
- Raw provider-payload archive or independent republishing feed.

## Architecture / Approach

Blizzard discovery and auction adapters feed a provider-neutral ingestion service. The service stores validators per discovered house, probes conditionally every minute, and persists a new normalized snapshot only after a changed full response validates successfully. Umbral metadata is cached separately by region/item/variant. A read service maps the latest successful snapshot to the existing public OpenAPI shape, calculating source freshness from provider metadata rather than fetch time.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Define provider, configuration, and normalized contracts | Typed provider boundaries, settings, domain records, and freshness/error semantics | Provider headers and nullable fields must not be collapsed into misleading defaults |
| 2. Persist snapshots and implement conditional ingestion | Migration, all-house discovery, conditional probes, changed full fetches, and last-good retention | Full snapshots are large; conditional behavior must prevent needless downloads |
| 3. Expose the market read path and operational state | Public normalized snapshot endpoint and inspectable refresh state | Stale data must remain explicit and no-snapshot state must not look successful |
| 4. Verify hourly upstream freshness and failure behavior | Deterministic fixtures and multi-cycle live evidence | Upstream cache/publication behavior may differ by house or lack usable validators |

**Prerequisites:** Blizzard credentials available only in the runtime environment, PostgreSQL connectivity for migration/integration checks, and a controlled Umbral user agent/base URL. No frontend or auth work is required.

**Estimated effort:** Approximately 4–6 focused after-hours sessions across 4 phases for a solo developer, with the live multi-cycle verification potentially spanning one or more upstream publication cycles.

## Open Risks & Assumptions

- Blizzard may ignore validators or provide incomplete source timestamps; the implementation must record this and use the hourly full-fetch fallback rather than silently treating data as fresh.
- All-house coverage may produce large snapshots and database growth; retention/cleanup is intentionally deferred but indexes and per-house evidence are required now.
- Umbral metadata may be estimated or unavailable; market rows remain valid with unresolved IDs and provider notes preserved.
- The single always-on Fly Machine is assumed to remain available for the in-process scheduler; persistence remains the source of truth across restarts.

## Success Criteria (Summary)

- All discovered houses can be conditionally probed and changed snapshots are persisted with source metadata, fetch time, normalized rows, and explicit freshness.
- A last-good snapshot remains readable through provider failure, while an uninitialized house returns a structured unavailable error.
- Multi-cycle evidence demonstrates the difference between upstream publication age and application fetch age and does not promise fresher data than the upstream source.
