# Enrich Market Items with Metadata Implementation Plan

## Overview

Load Umbral tooltip metadata (name, quality, category, levels, weapon fields, stats, attribution) into typed Postgres tables through a rate-limited background fetcher, store each auction's single bonus ID in a scalar `bonus_id` column, and expose a paginated, joined, per-listing test endpoint. Rows whose metadata is missing are always returned, with null metadata. This is roadmap slice S-07 and prepares S-01 (search by name/category) and S-02 (filter by stats).

## Current State Analysis

- The Umbral adapter and `UmbralMetadataCacheService` exist but have no caller (`service/UmbralMetadataCacheService.java:27-55`). They make one HTTP call per key and store the whole body as opaque JSONB in `item_metadata_cache` / `item_variant_metadata_cache` (`V1__create_market_schema.sql:76-110`).
- `GET /api/market/snapshots` returns the whole latest snapshot unpaginated, with rows carrying `itemId`, `variantKey` and `bonusLists` (`api/MarketSnapshotResponse.java:10-21`, `service/MarketSnapshotQueryService.java:25-45`). `auction_rows` stores `bonus INTEGER[]` (`V5__compact_market_rows.sql`), which V6 replaces with `bonus_id INTEGER`, but every row holds at most one value (`research.md`, "Verified: bonus vs bkey").
- Umbral's variant key `bkey` is a single numeric ID (90 distinct values, max 13099), not the stringified Blizzard bonus list (`NormalizedAuction.variantKeyOf`) (`storage-proposal.md`).
- Already fetched for analysis in this change folder: 32,622 tooltips, all HTTP 200, covering 6,442 items (26,180 with a `bkey`), The bulk `/items` endpoint is deliberately not used. `scripts/fetch_umbral_tooltips.py` shows the working fetch strategy.
- Umbral limit: 200 requests per minute per IP and endpoint, `Retry-After` on 429 (`context/archive/2026-12-11-establish-market-data-freshness/umbral-market.openapi.yaml:556-561`).
- Scheduling is already enabled (`AuctionHouseApplication.java`, `MarketIngestionService.java:21`). `/api/market/snapshots` is the only public market route (`SecurityConfig.java:20`).

## Desired End State

- Flyway `V6` creates the metadata tables, the category lookup and the fetch-state table. `auction_rows.bonus` (`INTEGER[]`) is dropped and replaced by `auction_rows.bonus_id INTEGER NOT NULL DEFAULT 0`.
- A background job fills `item_variants`, `item_variant_stats` and `item_variant_details` from Umbral for every item and variant present in the stored snapshots, within Umbral's rate limit.
- `GET /api/market/items?region=&rulesetId=&houseId=&page=&size=` returns one page of listings joined with metadata, category labels, stats and Umbral attribution. It is public like the snapshot route and marked as a testing endpoint. Listings without metadata are present with `metadata: null`.
- Verify: `cd backend && ./mvnw test` passes, and a manual call against a populated local DB returns joined pages.

### Key Discoveries:

- Granularity is the variant `(item_id, bonus_id)`, with `bonus_id = 0` for the base item (`storage-proposal.md`, Findings).
- Replacing `auction_rows.bonus INTEGER[]` with `bonus_id INTEGER NOT NULL DEFAULT 0` gives a plain equi-join `auction_rows.bonus_id = item_variants.bonus_id` against the primary key, with no resolution step (`storage-proposal.md`, "Single-valued `bonus` column").
- Rows are latest-only and re-ingestable, so a migration may clear snapshots instead of backfilling (`V5__compact_market_rows.sql:1`).
- Row inserts go through `MarketRowJdbcRepository` batches, and unchanged endpoints are copied server-side between snapshots (`persistence/MarketRowJdbcRepository.java:21-72`, `service/MarketSnapshotPersistenceService.java:97-108`); the scalar `bonus_id` must be written in the insert path and copied in `copyAuctions`.
- Embedded PostgreSQL via `TestPostgres` and `FakeBlizzardProvider` are the test conventions (`src/test/.../market/support`).

## What We're NOT Doing

- No seed importer from `umbral-tooltips.jsonl`; the fetcher is the only loading path (decision). A fresh database starts without metadata and fills over time.
- No retry or refresh policy: a permanent 400/404 failure is recorded once and never retried (transient 5xx/I/O errors are not recorded and are naturally re-selected next run), and resolved metadata is never refreshed (decision). Pausing on HTTP 429 until `Retry-After` is rate limiting, not a retry policy.
- No search or filter parameters (name, category, stats, price) on the new endpoint; that is S-01 and S-02.
- No `variant_price_summary` table or per-variant grain.
- No commodity joining in the new endpoint (listings only).
- No change to `GET /api/market/snapshots`, and no frontend work.
- The old `item_metadata_cache` tables, `UmbralMetadataCacheService` and the per-item provider are left untouched (dead code removal is a separate cleanup).
- Umbral's own price fields (`minp`, `mkt`, `qty`) are ignored; we use our auction data.

## Implementation Approach

Build bottom-up so each phase is testable alone: schema and repository, then the fetcher that fills it, then the ingest change that links auctions to variants, then the endpoint that reads it. Everything stays inside the existing `market/{api,config,persistence,provider/umbral,service}` packages. Metadata is joined at query time, never materialized. The endpoint loads stats for a page in one batched query to avoid N+1.

## Phase 1: Metadata schema (V6)

### Overview

Create all storage and the data-access layer, with no behavior change to existing endpoints.

### Changes Required:

#### 1. Flyway migration

**File**: `backend/src/main/resources/db/migration/V6__item_variants.sql`

**Intent**: Add the three tables from the storage proposal plus a category lookup and a fetch-state table, and drop `auction_rows.bonus` (`INTEGER[]`), adding `bonus_id INTEGER`. Clear snapshots and reset house validators exactly like V5 so rows are re-ingested with `bonus_id`. Include a commented rollback block like V5.

**Contract**: Tables `item_variants (item_id, bonus_id)` PK, `stat_types`, `item_variant_stats`, `item_variant_details` (all as in `storage-proposal.md`, no `region` column), `item_categories (item_class, item_subclass, inventory_type, label)` seeded with literal `INSERT` statements generated once from the Umbral sample data (`umbral-tooltips.jsonl` `meta.cls/sub/inv` with the tooltip slot and type text); the migration does not read that file, and `label` is nullable because unseen `(class, subclass, inventory_type)` combinations get no label, `umbral_fetch_state (item_id, bonus_id, status, http_status, attempted_at)` PK `(item_id, bonus_id)` where status is `RESOLVED`, `NOT_A_VARIANT` or `FAILED`, and `auction_rows.bonus` dropped and replaced by `bonus_id INTEGER NOT NULL DEFAULT 0` (0 = no bonus; no data migration is needed because snapshots are cleared; any index on `bonus` is recreated on `bonus_id`). Indexes from the proposal: `ix_iv_type`, `ix_iv_reqlvl`, `ix_iv_dps`, `ix_iv_speed`, `ix_ivs_stat_value`.

#### 2. Persistence repository

**File**: `backend/src/main/java/com/x10/auction_house/market/persistence/ItemVariantJdbcRepository.java`

**Intent**: JDBC repository (same style as `MarketRowJdbcRepository`) for idempotent variant upsert, fetch-state recording, and the batched read used by the endpoint.

**Contract**: `upsertVariant(ItemVariantRecord)` writes variant, details and stats in one transaction (delete and re-insert that variant's stats); `recordState(itemId, bonusId, status, httpStatus)`; `findVariants(Collection<VariantKey>)` returning variants with stats and category labels.

### Success Criteria:

#### Automated Verification:

- Migration applies on embedded Postgres and the full suite still passes: `cd backend && ./mvnw test`
- Repository test covers upsert idempotency (second upsert replaces stats, no duplicates) and state recording: `cd backend && ./mvnw test -Dtest=ItemVariantJdbcRepositoryTest`

#### Manual Verification:

- Run the app against local Postgres and confirm V6 applied and the category seed has rows.

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Umbral fetcher

### Overview

Add a rate-limited scheduled job that discovers what is missing and fetches it from Umbral.

### Changes Required:

#### 1. Umbral HTTP client and properties

**File**: `backend/src/main/java/com/x10/auction_house/market/provider/umbral/UmbralMetadataHttpClient.java`, `config/MarketProperties.java`, `application.properties`

**Intent**: Add a tooltip call that accepts `house` and an empty `bkey` for the base item. Do not call `/api/forever/v1/items`. Add fetcher settings: enabled flag, requests per minute (default below 200, e.g. 120), and the tooltip `house` (default 111).

**Contract**: Properties under `market.umbral.fetch.*` bound into `UmbralProperties`; the fetcher is disabled in tests unless explicitly enabled.

#### 2. Tooltip parser

**File**: `backend/src/main/java/com/x10/auction_house/market/provider/umbral/UmbralTooltipParser.java`

**Intent**: Turn a tooltip JSON into an `ItemVariantRecord`: typed columns from `meta` (`cls`, `sub`, `inv`, `ilvl`) and `q`, required level from `Requires Level N`, armor, weapon min/max damage, speed and dps from the damage and speed lines, merged green and white `+N Stat` lines into stats, and everything else plus original `lines` into details/extras. Ignore Umbral's `price`.

**Contract**: Gotchas to handle explicitly: elemental weapon damage lines go to extras, `Armor` as a stat and as its own line is stored once in the `armor` column, and a variant whose `bkey` is empty maps to `bonus_id = 0`.

#### 3. Fetch job

**File**: `backend/src/main/java/com/x10/auction_house/market/service/UmbralMetadataFetchService.java`

**Intent**: `@Scheduled` job that (1) reads distinct `(item_id, bonus_id)` pairs from the stored snapshots, (2) adds a base pair `(item_id, 0)` for every distinct item, (3) selects pairs with no `umbral_fetch_state` row, and (4) fetches their tooltips one by one through a rate limiter (`bkey` = the bonus ID, empty for the base) and upserts them. Base pairs are fetched before an item's variants. Umbral answers HTTP 200 even for an unknown `bkey` (it returns the base tooltip with the requested `bkey` echoed), so a variant tooltip counts as a real variant only if its `name` differs from the item's base tooltip name; otherwise the pair is recorded as `NOT_A_VARIANT` and is never selected again. HTTP 400/404 are recorded as `FAILED` and never selected again; 5xx, timeouts and I/O errors write no state, so the pair is simply re-selected on the next run (no counters or backoff); HTTP 429 pauses the loop for `Retry-After` and repeats the same request.

**Contract**: Variant validity is decided only by the name comparison against the base tooltip, never by an item list. If the item's base pair is not `RESOLVED` (5xx, not yet fetched, or `FAILED`), its variants are skipped without recording state and re-selected on a later run, since there is nothing to compare against. At 120 requests/min the first full backfill of the ~50,000 distinct pairs in the current data takes several hours, so the job must be resumable and run base pairs first. One run at a time (no overlapping runs); a failing request never aborts the run for other pairs; the job is idempotent and resumable because state is written after each request.

### Success Criteria:

#### Automated Verification:

- Parser fixtures from real samples (weapon, armor with suffix, elemental weapon, reagent): `cd backend && ./mvnw test -Dtest=UmbralTooltipParserTest`
- Fetch service test with a fake client: resolves missing pairs, records 404 as FAILED and never reselects it, records a variant tooltip whose name equals the base name as NOT_A_VARIANT, leaves a 5xx pair unrecorded so it is reselected, pauses on 429 and then completes, skips already resolved pairs: `cd backend && ./mvnw test -Dtest=UmbralMetadataFetchServiceTest`

#### Manual Verification:

- Against live Umbral, run the job for a few minutes with the default rate and confirm rows appear, no 429 storm, and `Retry-After` is honored.
- Confirm that bonus IDs from `auction_rows` for suffixed items (e.g. item 3186, bkey 12727) are stored as variants, and that a bonus ID with no real variant (e.g. `bkey=99999`) ends as `NOT_A_VARIANT` (see "Verified: bonus vs bkey" in `research.md`).

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 3: Scalar bonus_id at ingest

### Overview

Store each auction's single bonus ID in the scalar `bonus_id` column while saving snapshots.

### Changes Required:

#### 1. Row repository and persistence service

**File**: `domain/NormalizedAuction.java`, `provider/blizzard/HttpBlizzardAuctionProvider.java`, `persistence/MarketRowJdbcRepository.java`, `service/MarketSnapshotPersistenceService.java`

**Intent**: Write `bonus_id` as an integer when inserting (replacing the `bonus` array column and the `createArrayOf` call), and read it back as an integer. Update every SQL statement that names `bonus` (insert, select, `copyAuctions`) to use `bonus_id`; no reference to the old array column may remain.

**Contract**: `NormalizedAuction` drops `variantKey` and `bonusLists` and carries a single `int bonusId` (0 = no bonus), so the snapshot endpoint exposes `bonusId` and no `bonusLists` or `variantKey` (an intentional response change; remove `variantKeyOf`). `bonusId` is the first element of the Blizzard bonus list, set where the Blizzard response is mapped (`HttpBlizzardAuctionProvider`, `ItemRef`), or 0 when empty. If a list ever has more than one element, use the first and log a warning (never seen in the data). Update `MarketIngestionIntegrationTest` (lines ~252-254), which asserts `variantKey` and a two-element bonus list, to assert `bonusId` (single bonus, and 0 for none). No metadata lookup happens at ingest, so there is no ordering dependency on the fetcher.

### Success Criteria:

#### Automated Verification:

- Integration test extends `MarketIngestionIntegrationTest`: an auction with a bonus stores that integer, an empty bonus list stores 0, and copied snapshots keep `bonus_id`: `cd backend && ./mvnw test -Dtest=MarketIngestionIntegrationTest`
- Full suite: `cd backend && ./mvnw test`

#### Manual Verification:

- After a fresh ingest with metadata loaded, a SQL join of `auction_rows` to `item_variants` on `item_id` and `bonus_id` matches most suffixed gear listings.

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 4: Paginated joined endpoint

### Overview

Expose the joined data through a public testing endpoint.

### Changes Required:

#### 1. Controller, service and response

**File**: `api/MarketItemsController.java`, `api/MarketItemsResponse.java`, `service/MarketItemsQueryService.java`, `SecurityConfig.java`

**Intent**: Add `GET /api/market/items` that resolves the latest snapshot like `MarketSnapshotQueryService`, selects one page of listings ordered by `auction_id`, and joins metadata for that page only. Permit it publicly next to the snapshot route. Same structured errors (`MarketQueryException`) for invalid region and missing snapshot.

**Contract**: Params `region`, `rulesetId`, `houseId` as in the snapshot endpoint, plus `page` (default 0) and `size` (default 50, maximum 200, validated). Response has the snapshot header fields (as in `MarketSnapshotResponse` minus the row lists), `page`, `size`, `totalElements`, `totalPages`, a single top-level `attribution` (text, URL), and `items[]`. Each item has the listing fields (`auctionId`, `itemId`, `bonusId`, `quantity`, `buyoutCopper`, `bidCopper`, `timeLeft`) and `metadata`, which falls back to the base item's `(item_id, 0)` metadata when the exact variant has no row (e.g. `NOT_A_VARIANT` bonuses that don't change the name), and is null only when neither exists. Join with `LEFT JOIN item_variants v ON (item_id, bonus_id) ... LEFT JOIN item_variants b ON (item_id, 0)` and `COALESCE` per page. When present, `metadata` has name, suffix name, quality, icon, item level, required level, category (class, subclass and slot IDs plus labels), binding, armor, weapon block (speed, min/max damage, dps; null for non-weapons), stats as a list of code, label, value, and `itemUrl`. Stats for the page are loaded with a single batched query. Document in the controller Javadoc that this is a testing endpoint whose shape S-01 will replace.

### Success Criteria:

#### Automated Verification:

- Endpoint tests (new `MarketItemsEndpointTest`, same setup as `MarketSnapshotEndpointTest`): joined fields and attribution present, a listing whose exact variant is missing falls back to base-item metadata, a listing with neither returns `metadata: null`, pagination metadata and page boundaries are correct (last partial page, page past the end returns an empty list), invalid `size`/`region` return 400, and no snapshot returns the structured upstream-unavailable error: `cd backend && ./mvnw test -Dtest=MarketItemsEndpointTest`
- Full suite: `cd backend && ./mvnw test`

#### Manual Verification:

- With a populated local DB, `curl "localhost:8080/api/market/items?region=eu&rulesetId=2&houseId=111&page=0&size=20"` returns names, categories and stats, and the page responds quickly.
- Confirm the attribution text and link match Umbral's required wording.

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding.

---

## Testing Strategy

### Unit Tests:

- Tooltip parser on fixtures (weapon, suffix armor, elemental damage, reagent, no required level).
- Bonus scalar mapping (single, empty, multiple takes first).
- Rate limiter and 429 pause handled with a fake clock or fake client.

### Integration Tests:

- Embedded Postgres: V6 migration, repository upsert and state, ingest with scalar `bonus_id`, endpoint join and pagination.

### Manual Testing Steps:

1. Start the app locally with the fetcher enabled and watch rows fill.
2. Call the endpoint and compare a few listings with Umbral's item pages.
3. Check an unresolved item still appears with null metadata.

## Performance Considerations

- Metadata tables are about 50-60 MB at 32k variants (`storage-proposal.md`), well inside the 500 MB budget. The join runs at query time on the paged listing set, never materialized.
- The page count query is a plain `COUNT` over one snapshot's rows; acceptable for a testing endpoint.
- Fetcher default rate stays below Umbral's 200 requests per minute so the first full load of about 32k tooltips takes roughly 4-5 hours.

## Migration Notes

V6 clears `market_snapshots` and resets house validators, as V5 did; the next polling cycle re-ingests everything. Existing `item_metadata_cache*` tables are untouched. Rollback is documented in a comment block at the end of V6.

## References

- Related research: `context/changes/enrich-market-items-with-metadata/research.md`
- Storage design: `context/changes/enrich-market-items-with-metadata/storage-proposal.md`
- Roadmap slice: `context/foundation/roadmap.md` (S-07)
- Fetch strategy reference: `scripts/fetch_umbral_tooltips.py`
- Row persistence pattern: `backend/src/main/java/com/x10/auction_house/market/persistence/MarketRowJdbcRepository.java:21-72`
- Endpoint test pattern: `backend/src/test/java/com/x10/auction_house/market/api/MarketSnapshotEndpointTest.java`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Metadata schema (V6)

#### Automated

- [x] 1.1 Migration applies on embedded Postgres and the full suite still passes: `cd backend && ./mvnw test` — 152edc3
- [x] 1.2 Repository test covers upsert idempotency and state recording: `cd backend && ./mvnw test -Dtest=ItemVariantJdbcRepositoryTest` — 152edc3

#### Manual

- [x] 1.3 Run the app against local Postgres and confirm V6 applied and the category seed has rows — 152edc3

### Phase 2: Umbral fetcher

#### Automated

- [x] 2.1 Parser fixtures from real samples: `cd backend && ./mvnw test -Dtest=UmbralTooltipParserTest` — b9594f5
- [x] 2.2 Fetch service test with a fake client: `cd backend && ./mvnw test -Dtest=UmbralMetadataFetchServiceTest` — b9594f5

#### Manual

- [x] 2.3 Against live Umbral, run the job for a few minutes and confirm rows appear, no 429 storm, and `Retry-After` is honored
- [x] 2.4 Confirm suffixed bonus IDs are stored as variants and an invalid `bkey` ends as `NOT_A_VARIANT` — b9594f5

### Phase 3: Scalar bonus_id at ingest

#### Automated

- [x] 3.1 Integration test for scalar `bonus_id` and snapshot copies: `cd backend && ./mvnw test -Dtest=MarketIngestionIntegrationTest` — 318ee86
- [x] 3.2 Full suite: `cd backend && ./mvnw test` — 318ee86

#### Manual

- [x] 3.3 After a fresh ingest with metadata loaded, a SQL join of `auction_rows` to `item_variants` on `item_id` and `bonus_id` matches most suffixed gear listings — 318ee86

### Phase 4: Paginated joined endpoint

#### Automated

- [x] 4.1 Endpoint tests for joined fields, null metadata, pagination and errors: `cd backend && ./mvnw test -Dtest=MarketItemsEndpointTest` — 914a017
- [x] 4.2 Full suite: `cd backend && ./mvnw test` — 914a017

#### Manual

- [x] 4.3 With a populated local DB, the curl call returns names, categories and stats and responds quickly — 914a017
- [x] 4.4 Confirm the attribution text and link match Umbral's required wording — 914a017
