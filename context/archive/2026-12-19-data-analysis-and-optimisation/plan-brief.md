# Data analysis and optimisation — Plan Brief

> Full plan: `context/changes/data-analysis-and-optimisation/plan.md`
> Research: `context/changes/data-analysis-and-optimisation/research.md`

## What & Why

The Supabase Free egress limit was reached and market row tables (~6M rows per cycle) exceed the 500 MB DB cap. Research traced the egress mainly to a code path: every 1-minute probe loads a house's whole latest snapshot just to read its timestamps. We fix that, then shrink storage.

## Starting Point

Ingestion keeps only the latest snapshot per house via JPA with cascaded `@OneToMany` row lists. The "latest snapshot" lookup uses an entity graph that fetches all auction rows; one-sided endpoint changes read rows back and re-insert them. Row tables use surrogate ids, extra indexes and redundant columns.

## Desired End State

A 304 probe reads only snapshot metadata. Unchanged rows are copied inside Postgres. Auction rows use a compact schema and commodities are stored (and served) as price levels, cutting a ruleset-2 cycle from ≈357 MB to ≈121 MB.

## Key Decisions Made

| Decision | Choice | Why | Source |
| --- | --- | --- | --- |
| Scope | Egress fixes + compaction; aggregate history deferred | Removes egress and ~66% storage without product decisions on history | Plan |
| Egress root cause | Drop entity graph on probe lookup | ≈13 of ≈15 GB estimated egress in sampled window | Research |
| Copy-forward | Server-side `INSERT … SELECT` | No row transfer, small change vs. per-endpoint snapshots | Plan |
| Commodity contract | Price levels, drop `auction_id`/`time_left` | −91% rows; PRD needs only aggregates; no frontend consumer | Plan |
| Migration | Drop/recreate tables, reset validators | Data is re-ingestable; avoids heavy rewrite on Free DB | Plan |
| Row access | JDBC repository, JPA only for snapshot metadata | Avoids composite-key entities and entity lists; `ON CONFLICT` handles duplicate `auction_id` | Plan |
| Verification | Integration test (0 rows loaded on 304) + `rowsLoaded` logging | Regression guard and production check | Plan |

## Scope

**In scope:** metadata-only probe lookup; API lookup fix; V5 compact schema; JDBC row repository; commodity aggregation and API level shape; server-side copy-forward; rollout verification.

**Out of scope:** aggregate/time-series history; paged or per-item API; per-endpoint snapshots; ruleset discovery changes; frontend.

## Architecture / Approach

Phase 1 fixes the reads with no schema change. Phase 2 introduces the compact tables and a `JdbcTemplate` row repository while snapshot metadata stays JPA. Phase 3 uses that repository for `INSERT … SELECT` copy-forward and ships the commodity-level API.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Read-path fix + guard | Metadata projection, API query fix, logging, 0-rows test | Hidden lazy loads elsewhere on the probe path |
| 2. Compact schema + JDBC rows | V5 migration, JDBC writer/reader, commodity aggregation | Validators not reset → empty DB; duplicate `auction_id` |
| 3. Copy-forward + API contract | SQL copy, commodity-level response | Breaking JSON change for commodities |
| 4. Rollout verification | Prod ruleset key check, deploy, Supabase usage review | Egress attribution is inferred, not yet measured |

**Prerequisites:** local Postgres/Testcontainers for tests; access to Supabase Usage page and production env vars.
**Estimated effort:** ~3-4 sessions across 4 phases.

## Open Risks & Assumptions

- Egress attribution is inferred from code and local data; Supabase's Usage breakdown is unconfirmed.
- Production `BLIZZARD_RULESET_KEY` unknown; `all` would explain ~4× duplication.
- Real frequency of one-sided changes is unmeasured.
- Estimates use text-format sizes (±30% on wire).

## Success Criteria (Summary)

- Probe (304/FAILED) path loads no rows; checkable via test and logs.
- Market tables fit comfortably under the 500 MB Free cap.
- Supabase daily egress drops to within Free-plan pace after deploy.
