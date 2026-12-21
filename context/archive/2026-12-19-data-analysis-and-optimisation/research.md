---
date: 2026-12-19T11:45:00+01:00
researcher: Dominik Golebiowski
git_commit: 9a29024
branch: main
repository: domo23/10xForverAuctionHouse
topic: "How to optimise market data storage; Supabase egress limit reached with auction_rows/commodity_rows holding ~6M rows per snapshot cycle"
tags: [research, codebase, supabase, egress, auction_rows, commodity_rows, hibernate, market-ingestion]
status: complete
last_updated: 2026-12-19
last_updated_by: Dominik Golebiowski
---

# Research: Market data storage optimisation and Supabase egress

**Date**: 2026-12-19
**Git Commit**: 9a29024 (working tree has uncommitted changes outside `backend/`)
**Branch**: main

## Research Question

`auction_rows` and `commodity_rows` hold ~6 million rows for one snapshot cycle and the Supabase egress limit was reached. How can data storage be optimised? (Local Postgres with a sample dataset was available for measurement.)

## Summary

1. **Egress is outbound DB→client traffic; writes are not egress.** Supabase counts bytes sent to clients (including via the pooler); Free plan = 5 GB uncached + 5 GB cached per cycle, org-wide (web sources: axonbuild.com/blog/supabase-egress-limit, park23.io/insights/supabase-free-tier-limits; not verified against Supabase's own docs). Inserting 6M rows is ingress. So the exhausted quota most likely comes from the backend **reading** rows back, not from writing them. Confirm in the Supabase Usage page (egress by service) — not accessible from this research.
2. **The main egress source is a code path, not the schema.** On the inspected ingestion path, every refresh cycle for a house loads the house's whole latest snapshot (all `auction_rows`) from the DB even when it only needs `fetchedAt`:
   - `findFirstByHouseIdOrderByFetchedAtDesc` carries `@EntityGraph(attributePaths = {"auctions","house"})` ([MarketSnapshotRepository.java:13-14](../../../backend/src/main/java/com/x10/auction_house/market/persistence/MarketSnapshotRepository.java)).
   - It is called on the FAILED path ([MarketSnapshotPersistenceService.java:64](../../../backend/src/main/java/com/x10/auction_house/market/service/MarketSnapshotPersistenceService.java)), the NOT_MODIFIED path (`:75`, only `getFetchedAt()`/`getSourceLastModifiedAt()` are used at `:77-78`) and the CHANGED path (`:82`).
   - Probing runs every minute (`market.polling.probe-interval=PT1M`, [application.properties](../../../backend/src/main/resources/application.properties)); in the local `refresh_attempts` (2026-12-17 20:43–23:23 UTC) there are 690 NOT_MODIFIED vs 84 CHANGED attempts.
   - **Estimate** (local data, text-format proxy, see "Schema and measured storage"; assumes each probe loads the house's current snapshot rows at ≈291 B/row): ≈13 GB (NOT_MODIFIED) + ≈1.7 GB (CHANGED) of DB→app transfer in that ~2h40m window, versus ≈2.4 GB / 0.3 GB if only the row columns were read. This exceeds a 5 GB monthly Free quota many times over.
3. **Secondary egress/memory sources**: the public API reads the whole latest snapshot (auctions via entity graph, commodities lazily) and returns it as one JSON ([MarketSnapshotQueryService.java:25-46](../../../backend/src/main/java/com/x10/auction_house/market/service/MarketSnapshotQueryService.java)); and when only one endpoint changes, unchanged rows are read back and re-inserted ("copy-forward", `MarketSnapshotPersistenceService.java:151-171`).
4. **Storage can then be shrunk 3–10x** (measured on ruleset 2, 15 snapshots, 1.04M auction + 0.85M commodity rows): commodity rows → price levels (−91%), auction rows → compact schema (−48%), plus one local-dev duplication (rulesets) described below.
5. **The product does not need raw rows for history.** The PRD asks for stock, demand, average/median price, sell per hour and comparison with history (FR-004, prd.md:38, :64, :110-112). That calls for per-item aggregates over time, not retained per-listing rows.

Recommended order (evidence-ranked; choices belong to `/10x-plan`): (a) fix the read paths (zero schema change, removes the dominant egress); (b) stop copy-forward / read-modify-write of rows; (c) compact commodity rows; (d) compact auction rows; (e) add bounded per-item aggregate history instead of keeping raw history.

## Detailed Findings

### Where egress comes from (code)

- Retention already keeps only the latest snapshot per house: `deleteByHouseIdAndIdNot` after each saved snapshot (`MarketSnapshotPersistenceService.java:101`, `MarketSnapshotRepository.java:28-31`); cascade deletes run server-side (no egress). Locally 46 snapshots exist for 46 distinct (ruleset, house) pairs, i.e. 1 per pair.
- `MarketSnapshotEntity.auctions`/`commodities` are `@OneToMany` lazy lists with `CascadeType.ALL` ([MarketSnapshotEntity.java:49-52](../../../backend/src/main/java/com/x10/auction_house/market/persistence/MarketSnapshotEntity.java)). The entity graph forces a join fetch of `auctions`; a join fetch repeats every snapshot and house column on each auction row. Measured for snapshot 78 (227,506 auctions): joined result 66.3 MB (text COPY) vs 11.9 MB for the `auction_rows` columns alone → ≈291 B vs ≈52 B per row.
- `findLatestByMarketKey` (API) combines `@EntityGraph(auctions)`, `order by`, and `Pageable` (`MarketSnapshotRepository.java:16-26`): with a collection fetch, Hibernate paginates in memory, so all matching snapshots of the key are loaded (1 normally, 2 transiently). Not verified at runtime (inference from Hibernate's documented behaviour).
- API response materialises every row of both lists as DTOs (`MarketSnapshotQueryService.java:45-46`); for snapshot 78 that is ≈227k + ≈160k objects per request (also a memory risk for a 1 GB Fly machine, `infrastructure.md:71`). The response goes to the browser (Fly egress), but the DB→app read counts against Supabase.
- Copy-forward: if exactly one endpoint is CHANGED and the other NOT_MODIFIED, the unchanged side is loaded from `previous` and re-inserted as new rows in the new snapshot (`MarketSnapshotPersistenceService.java:83-84, 151-171`). This is both a read (egress) and a full re-write of the unchanged table. Frequency of one-sided changes cannot be derived from local data (`refresh_attempts` stores only a combined outcome).
- Inserts are already JDBC-batched (`hibernate.jdbc.batch_size=1000`, `reWriteBatchedInserts=true`, application.properties:56,58; sequences step 50 in V3). Write path is not the egress problem.

### Schema and measured storage (local Postgres 17, 46 snapshots)

- Totals: `auction_rows` 3,176,218 rows, 641 MB (heap 460 MB, indexes 181 MB); `commodity_rows` 2,535,775 rows, 439 MB (heap 289 MB, indexes 150 MB). Together 1.08 GB — over Supabase Free's 500 MB DB cap (infrastructure.md:26, :96).
- Per-row indexes: surrogate PK (109 MB / 91 MB), `ix_*_snapshot` (31 / 26 MB), `ix_*_item` (41 / 32 MB) ([V1__create_market_schema.sql:45-46, 58-59](../../../backend/src/main/resources/db/migration/V1__create_market_schema.sql)). Only snapshot-keyed reads exist in the inspected backend code (item-keyed repository methods exist only for the metadata caches, `ItemMetadataCacheRepository.java:7`, `ItemVariantMetadataCacheRepository.java:7`); the `item_id` indexes have no inspected consumer yet (future item search will need an access path — that is a planning choice).
- **Local data is inflated by rulesets.** The local DB holds rulesets 1, 2, 3, 15 (`market.discovery.ruleset-key` default is `2` at application.properties:48, so a default deployment ingests only ruleset 2). For house 110, rulesets 1 vs 15 vs 3 snapshots differ in only 3 auction rows (of ≈208k) and 6 commodity rows; ruleset 1 and 15 have identical row counts per house (963,711 auction rows each). Ruleset 2 sits ≈2 h later and shares 126,920 of ≈208–227k auction ids with ruleset 1 for house 110. So, on this sample, rulesets mirror each other almost entirely; Forever's real semantics is not verified. If production ran `BLIZZARD_RULESET_KEY=all`, 4× duplication explains "~6M rows". Ruleset 2 alone: 1,040,605 auction rows + 850,366 commodity rows (15 snapshots; 3 houses empty).
- Data shape (snapshot 78, ruleset 2, house 110): all auction `quantity = 1`; `bid_copper` null on 226,357/227,506 rows; 72,402 distinct (item, variant, buyout, bid) tuples; commodity rows 160,431 collapse to 28,792 distinct (item, unit price) pairs (5.6×); `commodity.auction_id` unique per row.
- `variant_key` is redundant with `bonus_lists`: on snapshot 78, `variant_key IS NULL` ⇔ `bonus_lists = '[]'` for all 227,506 rows and the key text equals the JSON (e.g. `[12718]`). Overall ≈72% of rows have no bonus list (10% page sample).
- Source-data edge case: snapshot 82 contains **one auction_id twice** (684655926; different bid 440 vs 540). Any redesign using `(snapshot_id, auction_id)` as primary key must dedupe or tolerate this. Only 1 duplicate across the 15 ruleset-2 snapshots (commodities: none).
- Value ranges: max auction_id 690,729,846, max item_id 288,206, max buyout 99,999,999,999 (needs bigint), max commodity quantity 10,000 (all fit int4 except money). int4 `auction_id` fits today but has less headroom than bigint; risk is a planning choice.

### Measured design alternatives (scratch schema on local DB, dropped afterwards; ruleset 2 snapshots 71–85)

| Variant | Rows | Size | Note |
|---|---|---|---|
| Current `auction_rows` (est.: 641 MB × 1.04M/3.18M) | 1,040,605 | ≈210 MB | heap + 3 indexes |
| Compact auctions: no surrogate id, int4/int2, `bonus int[]`, no `variant_key`, PK `(snapshot_id, auction_id)`, no item index | 1,040,604 | 108 MB (index 41 MB) | −48% |
| Current `commodity_rows` (est.: 439 MB × 0.85M/2.54M) | 850,366 | ≈147 MB | |
| Commodity price levels `(snapshot_id,item_id,unit_price,quantity,listings)` | 157,547 | 13 MB | −91%; drops `auction_id`, `time_left` |
| Per-item auction stats/snapshot (listings, min, median buyout) | 48,391 | ≈4 MB | not a replacement for listing detail |
| Per-item commodity stats/snapshot (listings, stock, min, median, avg) | 13,479 | ≈1.2 MB | |

Combined per full ruleset-2 cycle: ≈357 MB today → ≈121 MB (auctions compact + commodity levels), −66%. Aggregate history costs ≈5.3 MB per hourly cycle (4.0 + 1.2 MB, all 15 houses) ≈ 127 MB/day if kept for every item forever — it must be bounded (top/watched items only, daily roll-up of old hours, or short window) to stay within Free 500 MB. Sizes are from one local run; `ANALYZE` was not run on `a_compact` for reltuples but byte totals come from `pg_total_relation_size`.

### Options for each lever (evidence only; selection is a plan decision)

1. **Read-path fixes (no schema change)**: FAILED/NOT_MODIFIED paths need snapshot metadata only → query without the `auctions` graph (or a projection of `id, fetchedAt, sourceLastModifiedAt`). Expected effect on the inspected window: removes ≈13 GB of the ≈15 GB estimate.
2. **Remove copy-forward reads**: when one endpoint is unchanged, copy server-side (`INSERT … SELECT … WHERE snapshot_id = :prev`, no row transfer), or keep auction and commodity generations independent (separate snapshot ids per endpoint) so unchanged data is not re-copied at all.
3. **API**: serve per-item/paged/filtered queries or aggregates computed in SQL instead of returning whole snapshots; aligns with FR-004 stats. (The frontend usage of `/api/market/snapshots` was not found in `frontend/src` by grep — consumers unconfirmed.)
4. **Schema compaction**: table above. Commodity levels lose per-listing `auction_id`; the inspected PRD/API do not require it (PRD mentions only aggregate stats) but `MarketSnapshotResponse` currently exposes it (`MarketSnapshotQueryService.java:54-57`) — a contract change.
5. **Ruleset scope**: confirm production `BLIZZARD_RULESET_KEY` (not readable from here); if it is `all`, restricting to the needed ruleset gives up to ≈4× reduction at zero design cost, given the near-identical data observed locally.
6. **Operational**: Supabase egress also counts pooler traffic; add DB-side monitoring (`pg_stat_statements` is not enabled locally; extension count = 0) or log bytes/rows per query to verify the fix.

## Code References

- `backend/src/main/java/com/x10/auction_house/market/persistence/MarketSnapshotRepository.java:13-14` - entity graph loading all auctions for "latest snapshot".
- `backend/src/main/java/com/x10/auction_house/market/persistence/MarketSnapshotRepository.java:16-26` - API query: entity graph + Pageable.
- `backend/src/main/java/com/x10/auction_house/market/persistence/MarketSnapshotRepository.java:28-31` - retention delete (latest-only).
- `backend/src/main/java/com/x10/auction_house/market/service/MarketSnapshotPersistenceService.java:64,75,82` - three calls to the heavy lookup; `:151-171` copy-forward.
- `backend/src/main/java/com/x10/auction_house/market/service/MarketIngestionService.java:21-37` - scheduled probe loop over every discovered house.
- `backend/src/main/java/com/x10/auction_house/market/service/MarketSnapshotQueryService.java:25-57` - full-snapshot API materialisation.
- `backend/src/main/java/com/x10/auction_house/market/persistence/MarketSnapshotEntity.java:49-52` - `@OneToMany` lists, `CascadeType.ALL`.
- `backend/src/main/resources/db/migration/V1__create_market_schema.sql:32-59` - row tables and indexes; `V3__batch_friendly_row_ids.sql` - sequence step 50.
- `backend/src/main/resources/application.properties:48,56,58` - ruleset scope, batch tuning.

## Architecture Insights

- Design is "latest snapshot per house, replaced on change" with JPA cascade; this was intentional for MVP (plan.md of `establish-market-data-freshness` records retention/cleanup as follow-up).
- Conditional requests (304) already avoid Blizzard downloads; the cost lies in DB round-trips done *after* the 304 (metadata lookup pulls full rows).
- PRD analytics need history of aggregates, so storage should be split: a small current "listings" view and bounded per-item time series.

## Historical Context (from prior changes)

- `context/changes/establish-market-data-freshness/plan.md:122` - snapshots retained for last-good semantics (supported: latest snapshot kept across failures, `MarketSnapshotPersistenceService.java:57-68`).
- `context/changes/establish-market-data-freshness/plan.md:296` - all-house coverage raises stored rows; retention/cleanup deferred as follow-up (supported by the present retention-only-latest delete, which was added afterwards).
- `context/foundation/infrastructure.md:25-26, :96` - plan assumed egress ≈10–20 GB (Fly, $0.02/GB) and flagged Supabase Free 500 MB as a risk with mitigation "prune or aggregate market history" (the mitigation is consistent with these findings; the Supabase egress risk itself was not listed).

## Related Research

- `context/changes/establish-market-data-freshness/research.md` and `plan.md` (ingestion design).

## Open Questions

- Supabase Usage breakdown (Database vs Pooler vs Auth) and the production `BLIZZARD_RULESET_KEY` value are not available here; the egress attribution is inferred from code and local measurements.
- Real frequency of single-endpoint changes (copy-forward) and real per-cycle change ratio: local data has one snapshot per (ruleset, house), so churn between consecutive snapshots of the same house cannot be measured; start logging per-endpoint outcomes.
- Whether rulesets 1/2/3/15 are truly distinct markets in WoW Forever (local data suggests near-identical content).
- Product choice: which items need history and for how long (drives aggregate table size); whether per-listing `auction_id` must stay in the API.
- Whether JDBC transfers binary or text on the wire (estimates use text COPY; actual may be ±30%).
