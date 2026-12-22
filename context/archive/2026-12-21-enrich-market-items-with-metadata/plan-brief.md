# Enrich Market Items with Metadata — Plan Brief

> Full plan: `context/changes/enrich-market-items-with-metadata/plan.md`
> Research: `context/changes/enrich-market-items-with-metadata/research.md`

## What & Why

Market rows only carry numeric item IDs and bonus lists. This change loads Umbral item and variant metadata into typed tables and joins it to auction listings, so S-01 and S-02 can search by name and category and filter by stats.

## Starting Point

The Umbral adapter and a per-key JSONB cache exist but nothing uses them. The snapshot endpoint returns unpaginated rows with no names. 32k tooltips have already been fetched for analysis, and `storage-proposal.md` defines the target schema.

## Desired End State

A background job fills the metadata tables within Umbral's rate limit. A public testing endpoint, `GET /api/market/items`, returns paginated listings with metadata, category labels, stats and Umbral attribution. Unresolved listings are kept with null metadata.

## Key Decisions Made

| Decision | Choice | Why | Source |
| --- | --- | --- | --- |
| Schema scope | All three tables including stats, plus category lookup | S-02 gets stats without a second migration | Plan |
| Loading | Rate-limited background fetcher only, no JSONL seed | One loading path, self-filling | Plan |
| Failure policy | Never retry non-429 failures, never refresh resolved data | Simplest; 429 only pauses for `Retry-After` | Plan |
| Categories | Seeded `item_categories` lookup table | Stable labels queryable in SQL | Plan |
| API | New paginated endpoint, one element per listing, existing snapshot endpoint untouched | Testing endpoint; avoids breaking current contract | Plan |
| Variant link | `auction_rows.bonus` (`INTEGER[]`) replaced by `bonus_id INTEGER NOT NULL DEFAULT 0` (0 = none) | Plain equi-join with the variant primary key | Research |
| Join timing | Query-time join, nothing materialized | Metadata side is small; stays in the 500 MB budget | Research |

## Scope

**In scope:** V6 schema, Umbral fetcher and tooltip parser, scalar `bonus_id` at ingest, paginated joined endpoint with attribution, tests.

**Out of scope:** seed importer, retry or refresh, search and filter parameters, price summary table, commodity joining, frontend, removal of the old cache tables.

## Architecture / Approach

The fetcher does not use Umbral bulk `/items`. It takes `(item_id, bonus)` pairs from the stored snapshots and fetches each missing tooltip under a rate limiter, treating a variant as real only if its name differs from the base tooltip (Umbral returns 200 for unknown `bkey`s). It parses them into `item_variants`, `item_variant_stats` and `item_variant_details`, and records state per pair. Ingest stores the single bonus as a scalar integer. The endpoint pages listings and batch-loads variant metadata and stats for the page.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Metadata schema (V6) | Tables, category seed, repository | Seed accuracy for category labels |
| 2. Umbral fetcher | Tooltip client, parser, rate-limited job | Tooltip parsing edge cases, 429 handling |
| 3. Scalar bonus_id at ingest | `bonus_id` as `INTEGER` on every listing | Multi-bonus lists (not seen in data) keep only the first |
| 4. Paginated joined endpoint | `GET /api/market/items` | Page query performance |

**Prerequisites:** F-01 done; Umbral reachable from the dev machine.
**Estimated effort:** ~3-4 sessions across 4 phases.

## Open Risks & Assumptions

- Blizzard `bonus` equals Umbral `bkey` for single-bonus rows (verified); manual step 2.4 spot-checks it live.
- A fresh DB has no metadata for hours (about 4-5 h for the full load), and failures are permanent by decision.
- Default Umbral target is EU set B alliance (house 111); other sets or factions are config only.

## Success Criteria (Summary)

- The test suite passes and the endpoint returns names, categories and stats for populated variants.
- Listings without metadata are never dropped.
- The Umbral attribution appears in every response.
