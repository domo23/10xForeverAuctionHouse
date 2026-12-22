# Database Code Clean — Plan Brief

> Full plan: `context/changes/database-code-clean/plan.md`

## What & Why

Remove dead database and Umbral code: the `refresh_attempts` table and its write path, and the superseded lazy Umbral metadata cache. Add a build check that catches unused private code, so the codebase stays clean and maintainable.

## Starting Point

`refresh_attempts` is written every refresh cycle and never read. The older Umbral provider/cache path (`UmbralMetadataCacheService` etc.) is not injected anywhere; the tooltip pipeline writing `item_variants*` replaced it. Checkstyle has only import and modifier rules.

## Desired End State

No `refresh_attempts`, `item_metadata_cache` or `item_variant_metadata_cache` tables or code. Ingestion, Umbral backfill and `/market/items` behave as before. PMD fails the build on unused private members.

## Key Decisions Made

| Decision | Choice | Why |
| --- | --- | --- |
| DB drop | One new `V7` migration dropping all three tables, commented rollback | Matches V5/V6 style; data is a log and a re-creatable cache |
| Umbral scope | Remove the whole old lazy-cache path, keep the tooltip pipeline | Superseded and unreferenced |
| Unused-code check | Add PMD at `validate` (private members/locals/params) | Checkstyle cannot detect unused members |
| Tests | Delete tests of removed code; assert via snapshots instead of `refresh_attempts` | Tests follow behaviour; no migration-existence test |

## Scope

**In scope:** attempt code/table removal, old Umbral cache removal, V7, PMD, test fixes.

**Out of scope:** current tooltip pipeline, other column drops, public-class dead-code tooling, Flyway table-absence test.

## Architecture / Approach

Delete code first so each step builds green against the old schema, then drop tables in V7, then add PMD and fix its findings.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Remove refresh_attempts code | Entity/repo/tracking and dead fetch-result fields gone | Losing failure diagnostics (kept in logs) |
| 2. Remove old Umbral path | Provider, records, cache service/entities, client methods gone | Deleting something the new pipeline still uses |
| 3. V7 migration | Three tables dropped, TRUNCATEs fixed | Irreversible drop in production |
| 4. PMD check | Plugin + ruleset, findings fixed | Noise from Lombok/framework members |

**Prerequisites:** none.
**Estimated effort:** ~2 sessions across 4 phases.

## Open Risks & Assumptions

- Assumes nothing outside the repo reads the dropped tables (verify on staging).
- PMD cannot flag unused public classes; those stay unguarded.

## Success Criteria (Summary)

- `./mvnw test` and `./mvnw validate` pass.
- No references to removed tables or classes remain.
- Ingestion and `/market/items` unchanged.
