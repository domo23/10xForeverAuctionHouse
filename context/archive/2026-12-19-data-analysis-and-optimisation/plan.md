# Data analysis and optimisation Implementation Plan

## Overview

Supabase egress was exhausted by the market ingestion backend reading whole snapshots back from the DB, and `auction_rows`/`commodity_rows` together exceed the Free 500 MB cap. This plan removes full-row reads from the probe and API paths, compacts both row tables (auction rows compact schema, commodity rows become price levels), and moves copy-forward server-side. Aggregate per-item history is explicitly deferred.

## Current State Analysis

- Every 1-minute probe per house ends in `MarketSnapshotPersistenceService.recordResult`, which calls `findFirstByHouseIdOrderByFetchedAtDesc` on the FAILED (`:64`), NOT_MODIFIED (`:75`) and CHANGED (`:82`) paths. That method has `@EntityGraph({"auctions","house"})`, so the house's entire latest auction list (~291 B/row joined) is loaded even though NOT_MODIFIED/FAILED only use `getFetchedAt()`/`getSourceLastModifiedAt()`.
- When one endpoint is `CHANGED` and the other `NOT_MODIFIED`, `rowsFrom`/`commodityRowsFrom` (`:140-171`) read the unchanged side back and re-insert it as new rows.
- `MarketSnapshotQueryService.getSnapshot` calls `findLatestByMarketKey` (entity graph + `Pageable`, in-memory pagination) and maps every auction and commodity row to DTOs.
- Row storage: `auction_rows` and `commodity_rows` have surrogate `BIGSERIAL` PKs, `snapshot_id` and `item_id` indexes, `variant_key` duplicating `bonus_lists`, all-`bigint` columns (V1, V3). Retention already keeps only the latest snapshot per house (`deleteByHouseIdAndIdNot`).
- Domain records `NormalizedAuction`/`NormalizedCommodity` flow from the Blizzard provider through `MarketSnapshot` to the API response.

## Desired End State

- A 304/FAILED probe issues no query that loads auction or commodity rows (only snapshot metadata).
- A CHANGED probe does not read unchanged rows into the app; unchanged endpoint rows are copied inside Postgres.
- `auction_rows` uses the compact schema (PK `(snapshot_id, auction_id)`, no surrogate id, no `variant_key`, no `item_id` index); commodities are stored as price levels in `commodity_levels`.
- `GET` snapshot API returns commodity price levels instead of per-listing commodities.
- Verified by: an integration test proving the probe path loads no rows, `./mvnw test` green, and (manually) Supabase egress and DB size dropping after deploy.

### Key Discoveries:

- `MarketSnapshotRepository.java:13-14` — the entity graph on the "latest" lookup is the dominant egress source; measured 66.3 MB joined vs 11.9 MB for the row columns of one snapshot.
- `MarketSnapshotPersistenceService.java:151-171` — copy-forward is both a read and a full rewrite.
- `discovered_houses` stores `Last-Modified` validators; if snapshots are dropped without clearing them, Blizzard answers 304 and nothing repopulates (see Critical Implementation Details).
- Source data can contain a repeated `auction_id` within one snapshot (snapshot 82, auction 684655926) — compact PK must tolerate it.
- Measured sizes (ruleset 2, 15 snapshots): compact auctions −48%, commodity levels −91%; combined per cycle ≈357 MB → ≈121 MB.

## What We're NOT Doing

- Per-item aggregate/time-series history tables (FR-004 groundwork) — separate change.
- Redesigning the API into paged/per-item endpoints; the endpoint stays a whole-snapshot read, only the commodity shape changes.
- Independent per-endpoint snapshot generations.
- Changing ruleset discovery logic (only verifying the production `BLIZZARD_RULESET_KEY`).
- Adding an `item_id` access path (future item search will own that decision).
- Frontend changes (no consumer of `/api/market/snapshots` found in `frontend/src`).

## Implementation Approach

Phase 1 is a zero-schema fix that removes the dominant egress and adds a regression guard. Phase 2 swaps row storage to a compact schema accessed via `JdbcTemplate` (snapshot metadata stays JPA via projections); this drops the lazy `@OneToMany` lists, avoids composite-key entities, and lets inserts tolerate duplicate `auction_id` with `ON CONFLICT DO NOTHING`. Phase 3 builds on the JDBC repository to copy unchanged rows with `INSERT … SELECT`. Phase 2 also ships the commodity-level API contract, since it removes per-listing commodity data. Phase 4 is rollout verification.

## Critical Implementation Details

- **State sequencing:** the V5 migration must reset `last_modified_header`, `commodity_last_modified_header` (and the related source/last-read validator fields in `discovered_houses`) after truncating snapshots, otherwise conditional requests return 304 and the DB stays empty until Blizzard publishes new data.
- **Debug & observability:** per-probe logging must record outcome, houseId and number of DB rows loaded (0 on the 304 path) so the fix is checkable in production logs.

## Phase 1: Read-path fix and regression guard

### Overview

Remove full-row loads from the probe and API lookups without changing the schema.

### Changes Required:

#### 1. Snapshot metadata lookup

**File**: `backend/src/main/java/com/x10/auction_house/market/persistence/MarketSnapshotRepository.java`, `.../service/MarketSnapshotPersistenceService.java`

**Intent**: The FAILED and NOT_MODIFIED paths only need `id`, `fetchedAt`, `sourceLastModifiedAt`; fetch that as a projection and drop the `auctions` entity graph from the probe lookup. The CHANGED path needs the previous snapshot entity until Phase 3 (`rowsFrom`/`commodityRowsFrom` read `previous.getAuctions()`/`getCommodities()`, `sourceTimestamps` reads its getters), so it keeps a separate entity lookup.

**Contract**: new projection `SnapshotMeta(id, fetchedAt, sourceLastModifiedAt)` returned by a derived/`@Query` method keyed by house id, ordered by `fetchedAt desc`, limit 1; used by the FAILED path (`:64`) and NOT_MODIFIED path (`:75`) only. `currentFreshness` accepts the projection. The CHANGED path (`:82`) uses a second method, `findFirstByHouseIdOrderByFetchedAtDesc` without `@EntityGraph` (rows load lazily inside the existing transaction); Phase 3 removes it.

#### 2. API lookup without in-memory pagination

**File**: `MarketSnapshotRepository.java`, `.../service/MarketSnapshotQueryService.java`

**Intent**: `findLatestByMarketKey` combines a collection fetch with `Pageable`, forcing Hibernate to paginate in memory. Look up the latest snapshot id/metadata (with house) in a query that does not fetch collections, then load rows for that single snapshot.

**Contract**: the API response shape is unchanged in this phase.

#### 3. Probe logging

**File**: `MarketSnapshotPersistenceService.java`

**Intent**: Extend the existing `log.debug` lines per probe path with the number of snapshot rows loaded so reduced reads are visible in logs.

**Contract**: log message includes `rowsLoaded=<n>`; 0 on FAILED/NOT_MODIFIED.

#### 4. Regression test

**File**: `backend/src/test/java/com/x10/auction_house/market/service/MarketIngestionIntegrationTest.java`

**Intent**: After a snapshot with auction and commodity rows exists, run a both-304 probe and assert no statement reads `auction_rows`/`commodity_rows` (or `commodity_levels` after Phase 2). Add the same assertion for the FAILED path.

**Contract**: capture executed SQL at the DataSource level (e.g. a datasource-proxy `DataSource` wrapper in the test context) and assert no captured SELECT references the row tables. Do not use Hibernate entity-load `Statistics`: Phase 2 removes the row entities and moves reads to `JdbcTemplate`, which Statistics cannot see, so the guard would pass vacuously.

### Success Criteria:

#### Automated Verification:

- Backend tests pass: `cd backend && ./mvnw test`
- New test asserts a NOT_MODIFIED/FAILED probe issues no row-table SELECT: `cd backend && ./mvnw test -Dtest=MarketIngestionIntegrationTest`
- Existing endpoint tests still pass: `cd backend && ./mvnw test -Dtest=MarketSnapshotEndpointTest`

#### Manual Verification:

- With `logging.level` debug locally, a 304 probe logs `rowsLoaded=0`.
- `GET` snapshot endpoint still returns the same payload for a seeded house.

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Compact schema and JDBC row access

### Overview

Replace per-listing commodity rows with price levels, compact auction rows, move row reads/writes to JDBC, and update the API commodity shape.

### Changes Required:

#### 1. Migration V5

**File**: `backend/src/main/resources/db/migration/V5__compact_market_rows.sql`

**Intent**: Drop and recreate row tables in the compact form and reset house validators so the next probe repopulates. Snapshot data is a latest-only, re-ingestable cache, so no backfill.

**Contract**:
- `auction_rows(snapshot_id bigint FK ON DELETE CASCADE, auction_id bigint, item_id int, quantity int, buyout_copper bigint, bid_copper bigint, time_left smallint, bonus int[], PRIMARY KEY (snapshot_id, auction_id))`; no surrogate id, no `variant_key`, no `item_id` index. `auction_id` stays `bigint` (max seen 690,729,846 fits int4 but bigint is the safe default). `time_left` is stored as a smallint code mapped from the Blizzard enum (SHORT/MEDIUM/LONG/VERY_LONG → 0–3) in the JDBC repository. `variantKey` is not stored; the API keeps the field and derives it from `bonus` using the existing key function (`UmbralVariantKey`/current `variantKey` builder). Duplicate `auction_id` in one snapshot: first row wins (`ON CONFLICT DO NOTHING`).
- `commodity_levels(snapshot_id bigint FK ON DELETE CASCADE, item_id int, unit_price_copper bigint, quantity int, listings int, PRIMARY KEY (snapshot_id, item_id, unit_price_copper))`.
- Drop `commodity_rows` and its sequence; delete all `market_snapshots`; null `last_modified_header`, `commodity_last_modified_header`, `source_last_modified_at`, `last_read_at` on `discovered_houses`.
- Include, as a comment block at the bottom of V5 (or a `rollback/` note next to it), the SQL that recreates the V1/V3 `auction_rows`/`commodity_rows` shape, for use in a rollback migration.

#### 2. JDBC row repository

**File**: new `backend/src/main/java/com/x10/auction_house/market/persistence/MarketRowJdbcRepository.java`

**Intent**: Batch-insert auction rows and commodity levels for a snapshot, and read them for the API, using `JdbcTemplate` so no entity lists are materialised.

**Contract**: `insertAuctions(snapshotId, List<NormalizedAuction>)` uses `ON CONFLICT (snapshot_id, auction_id) DO NOTHING`; `insertCommodityLevels(snapshotId, List<CommodityLevel>)`; `findAuctions(snapshotId)`, `findCommodityLevels(snapshotId)`. Batch size consistent with existing `hibernate.jdbc.batch_size=1000` and `reWriteBatchedInserts=true`.

#### 3. Domain: commodity levels

**File**: `domain/NormalizedCommodity.java` (replace/add `CommodityLevel`), `domain/MarketSnapshot.java`, `provider/blizzard/BlizzardRows.java`, `provider/blizzard/HttpBlizzardAuctionProvider.java`

**Intent**: Aggregate Blizzard commodity listings into `(itemId, unitPriceCopper, quantity, listings)` at ingestion; the per-listing `auctionId` and `timeLeft` are dropped.

**Contract**: `CommodityLevel(long itemId, long unitPriceCopper, long quantity, int listings)`; `NormalizedAuction.variantKey` is no longer stored (derive from `bonusLists` when building the response if the field stays in the API).

#### 4. Remove row entities and cascade

**File**: `MarketSnapshotEntity.java`, delete `AuctionRowEntity.java`/`CommodityRowEntity.java`, update `EntityAccessorsTest.java`

**Intent**: Snapshot entity keeps metadata only (no `@OneToMany` lists, no row constructor args); `MarketSnapshotPersistenceService` saves the snapshot then calls the JDBC repository inside the same transaction.

**Contract**: `ON DELETE CASCADE` continues to drive retention deletes.

#### 5. Update tests

**File**: `MarketIngestionIntegrationTest.java`, `MarketSnapshotEndpointTest.java`

**Intent**: Adjust table names/row counts (`commodity_levels`), update endpoint assertions to the level shape, add a test where one `auction_id` appears twice in a snapshot (no failure, one row kept), and a test that commodity listings with the same item/price collapse into one level with summed quantity and `listings` count.

#### 6. API response contract

**File**: `api/MarketSnapshotResponse.java`, `service/MarketSnapshotQueryService.java`

**Intent**: Moved here from Phase 3 because Phase 2 removes the per-listing commodity data the current response depends on. Return `commodities` as price levels; drop per-listing `auctionId`/`timeLeft` for commodities. Rows come from the JDBC repository.

**Contract**: `MarketSnapshotResponse.commodities` becomes `List<CommodityLevel>`. Breaking JSON change for commodities only; no frontend consumer found. Auctions keep their response shape, with `variantKey` derived from `bonus`.

### Success Criteria:

#### Automated Verification:

- Migration applies on a clean and on a populated DB (Testcontainers/`TestPostgres`): `cd backend && ./mvnw test`
- Duplicate `auction_id` and commodity aggregation tests pass: `cd backend && ./mvnw test -Dtest=MarketIngestionIntegrationTest`
- Phase 1 probe guard still passes (no row-table SELECT on 304/FAILED).
- Endpoint test asserts commodity levels in the response: `cd backend && ./mvnw test -Dtest=MarketSnapshotEndpointTest`

#### Manual Verification:

- Run the app against local Postgres with existing data; V5 applies; the next probe repopulates all houses (validators reset). Until then `GET` snapshot returns the empty/not-found response; confirm that behaviour is acceptable.
- `pg_total_relation_size` for ruleset-2 tables is ≈ the measured compact sizes (auctions ≈ 108 MB, commodity levels ≈ 13 MB per 15-house cycle).
- Response payload size for a large house is lower than before.

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 3: Server-side copy-forward and API contract

### Overview

Stop reading unchanged rows into the app.

### Changes Required:

#### 1. Copy-forward in SQL

**File**: `MarketRowJdbcRepository.java`, `MarketSnapshotPersistenceService.java`

**Intent**: When exactly one endpoint is CHANGED, insert the new snapshot's rows for the changed endpoint from the provider data and copy the unchanged endpoint with `INSERT INTO … SELECT … FROM … WHERE snapshot_id = :previous` so no rows travel to the app. Remove `rowsFrom`/`commodityRowsFrom` previous-snapshot branches.

**Contract**: `copyAuctions(previousSnapshotId, newSnapshotId)` and `copyCommodityLevels(previousSnapshotId, newSnapshotId)`. The no-previous-snapshot case inserts nothing for the unchanged endpoint (same as today's `List.of()`). The CHANGED path switches to the `SnapshotMeta` projection, retiring the entity lookup added in Phase 1.

#### 2. Tests

**File**: `MarketIngestionIntegrationTest.java` (`commodityOnlyChangeKeepsPreviousAuctionRowsAndUsesChangedSourceTime` and siblings)

**Intent**: Existing one-sided-change tests must still pass using server-side copy; using the Phase 1 SQL-capture mechanism, assert that the CHANGED path issues no SELECT on the row tables for the unchanged endpoint (only `INSERT … SELECT`).

### Success Criteria:

#### Automated Verification:

- All backend tests pass: `cd backend && ./mvnw test`
- One-sided-change tests pass: `cd backend && ./mvnw test -Dtest=MarketIngestionIntegrationTest`

#### Manual Verification:

- Locally force a one-sided change (commodity only) and confirm the auction row count of the new snapshot equals the previous one.

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 4: Rollout verification

### Overview

Confirm the production assumptions and the effect of the change on Supabase usage.

### Changes Required:

#### 1. Production checks and deploy

**File**: none (operational); record outcomes in `context/changes/data-analysis-and-optimisation/verification.md` if desired.

**Intent**: Confirm the production `BLIZZARD_RULESET_KEY` (research: if `all`, rulesets mirror each other ≈4× duplication — restricting scope is a free extra reduction), deploy V5, and compare Supabase Usage (egress by service, DB size) before and after.

**Contract**: no code change; any follow-up (e.g. ruleset restriction) becomes its own change.

### Success Criteria:

#### Automated Verification:

- Full backend suite passes on the release commit: `cd backend && ./mvnw test`

#### Manual Verification:

- Production `BLIZZARD_RULESET_KEY` confirmed and recorded.
- After deploy, all houses repopulate within a few probe cycles (no house stuck at 304 with no snapshot).
- Supabase Usage shows egress per day well below the Free daily pace (≈5 GB/month) and DB size under 500 MB.
- Production logs show `rowsLoaded=0` for NOT_MODIFIED probes.

---

## Testing Strategy

### Unit Tests:

- Commodity aggregation: same `(item, unit price)` collapses with summed quantity and `listings` count.
- Duplicate `auction_id` within a snapshot is tolerated (one row kept).

### Integration Tests:

- 304 and FAILED probes issue no row-table SELECT (SQL capture).
- One-sided changes copy the unchanged endpoint in SQL and preserve source-time semantics.
- API returns auctions and commodity levels for the latest snapshot.

### Manual Testing Steps:

1. Run locally with a populated DB; apply V5; wait one cycle and confirm all houses repopulate.
2. Compare table sizes against research measurements.
3. Check logs for `rowsLoaded=0` on NOT_MODIFIED probes.

## Performance Considerations

- Egress target: NOT_MODIFIED probes transfer only the metadata row (a few bytes) instead of ≈13 GB per ~2h40m on the sampled data.
- Memory: removing entity-list materialisation lowers heap pressure on the 1 GB Fly machine (`infrastructure.md:71`); the API still materialises one snapshot's rows as DTOs.
- Estimates come from local text-format measurements (±30% on-wire).

## Migration Notes

- V5 is destructive for market rows by design (data is latest-only and re-ingestable). Expect a short window of empty market data until probes repopulate all houses.
- Validators in `discovered_houses` must be cleared in the same migration.
- Rollback is not a plain redeploy: the previous code expects the V1/V3 row tables and cannot run against V5. Roll back by applying a forward migration (V6) that recreates the old tables from the SQL kept with V5, resetting validators again, then redeploying the previous version and re-running ingestion. Otherwise treat V5 as roll-forward only.
- Deploy by stopping the old instance before starting the new one (no rolling overlap), so the old code never writes to the dropped tables.

## References

- Related research: `context/changes/data-analysis-and-optimisation/research.md`
- Prior ingestion design: `context/changes/establish-market-data-freshness/plan.md`
- Heavy lookup: `backend/src/main/java/com/x10/auction_house/market/persistence/MarketSnapshotRepository.java:13-14`
- Probe paths and copy-forward: `backend/src/main/java/com/x10/auction_house/market/service/MarketSnapshotPersistenceService.java:64,75,82,151-171`
- API read: `backend/src/main/java/com/x10/auction_house/market/service/MarketSnapshotQueryService.java:25-57`
- Schema: `backend/src/main/resources/db/migration/V1__create_market_schema.sql:32-59`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Read-path fix and regression guard

#### Automated

- [x] 1.1 Backend tests pass: `cd backend && ./mvnw test` — 0ff8b83
- [x] 1.2 New test asserts a NOT_MODIFIED/FAILED probe issues no row-table SELECT: `cd backend && ./mvnw test -Dtest=MarketIngestionIntegrationTest` — 0ff8b83
- [x] 1.3 Existing endpoint tests still pass: `cd backend && ./mvnw test -Dtest=MarketSnapshotEndpointTest` — 0ff8b83

#### Manual

- [x] 1.4 With debug logging locally, a 304 probe logs `rowsLoaded=0` — 0ff8b83
- [x] 1.5 `GET` snapshot endpoint still returns the same payload for a seeded house — 0ff8b83

### Phase 2: Compact schema and JDBC row access

#### Automated

- [x] 2.1 Migration applies on a clean and on a populated DB: `cd backend && ./mvnw test` — 450c1c1
- [x] 2.2 Duplicate `auction_id` and commodity aggregation tests pass: `cd backend && ./mvnw test -Dtest=MarketIngestionIntegrationTest` — 450c1c1
- [x] 2.3 Phase 1 probe guard still passes (no row-table SELECT on 304/FAILED) — 450c1c1
- [x] 2.4 Endpoint test asserts commodity levels in the response: `cd backend && ./mvnw test -Dtest=MarketSnapshotEndpointTest`
 — 450c1c1
#### Manual

- [x] 2.5 App against local Postgres with existing data: V5 applies and the next probe repopulates all houses — 450c1c1
- [x] 2.6 `pg_total_relation_size` for ruleset-2 tables is approximately the measured compact sizes — 450c1c1
- [x] 2.7 Response payload size for a large house is lower than before
 — 450c1c1
### Phase 3: Server-side copy-forward and API contract

#### Automated

- [x] 3.1 All backend tests pass: `cd backend && ./mvnw test` — e7321ef
- [x] 3.2 One-sided-change tests pass: `cd backend && ./mvnw test -Dtest=MarketIngestionIntegrationTest`
 — e7321ef
#### Manual

- [x] 3.3 Locally forced commodity-only change keeps the auction row count equal to the previous snapshot
 — e7321ef
### Phase 4: Rollout verification

#### Automated

- [x] 4.1 Full backend suite passes on the release commit: `cd backend && ./mvnw test`

#### Manual

- [x] 4.2 Production `BLIZZARD_RULESET_KEY` confirmed and recorded
- [x] 4.3 After deploy, all houses repopulate within a few probe cycles
- [x] 4.4 Supabase Usage shows egress well below Free pace and DB size under 500 MB
- [x] 4.5 Production logs show `rowsLoaded=0` for NOT_MODIFIED probes
