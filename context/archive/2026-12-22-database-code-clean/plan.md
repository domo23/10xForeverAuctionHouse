# Database Code Clean Implementation Plan

## Overview

Remove dead persistence and Umbral code and the DB objects behind it: the `refresh_attempts` table and its write path, the superseded lazy Umbral metadata cache path (provider, records, cache service, cache entities, two tables). Add PMD so unused private members are caught in the build. All Java paths are under `backend/src/main/java/com/x10/auction_house/market` (main) and `backend/src/test/java/com/x10/auction_house/market` (test).

## Current State Analysis

- `refresh_attempts` (V1 migration) is written on every refresh cycle by `MarketSnapshotPersistenceService.recordResult` and read by nothing.
- Umbral has two generations. The current one is `UmbralMetadataFetchService` + `UmbralTooltipParser` + `UmbralMetadataHttpClient.tooltip` + `ItemVariantJdbcRepository`, writing `item_variants`, `item_variant_stats`, `item_variant_details`, `item_categories`, `umbral_fetch_state` (V6). The old one is a lazy cache: `UmbralMetadataCacheService` (not injected anywhere), `UmbralMetadataProvider`/`HttpUmbralMetadataProvider` (only bean-wired in `MarketProviderConfiguration`), `UmbralItem*`/`UmbralVariant*`/`UmbralAttribution` records, `ItemMetadataCache*` and `ItemVariantMetadataCache*` entities and repositories, tables `item_metadata_cache` and `item_variant_metadata_cache` (V1).
- `backend/checkstyle.xml` (run at `validate`, includes tests) has only import/modifier/empty-block rules; checkstyle cannot detect unused methods or classes.
- No other DB columns are dead: `ruleset_name`, `house_name`, `freshness_seconds`, validators are all read. V4/V5 already did earlier column cleanup.

## Desired End State

No `refresh_attempts`, `item_metadata_cache`, `item_variant_metadata_cache` tables or code referencing them; the Umbral tooltip pipeline and `/market/items` behaviour unchanged; `./mvnw test` green with PMD enforcing unused private members/locals/parameters.

### Key Discoveries:

- `MarketSnapshotPersistenceService.java:54-76,121` — attempt creation/completion is interleaved with `operationalState.recordProbe`; only the attempt calls go.
- `BlizzardFetchResult` fields `requestId` (and `errorCode`/`errorMessage` beyond logging) exist mainly to feed the attempt record.
- `MarketProviderConfiguration.java:118-123` — the only wiring of `UmbralMetadataProvider`.
- Tests truncate `refresh_attempts` in `MarketItemsEndpointTest:55`, `MarketSnapshotEndpointTest:53`, `MarketIngestionIntegrationTest:83`; a TRUNCATE of a dropped table would fail.
- Migrations follow a forward-only style with a commented rollback block (V5, V6).

## What We're NOT Doing

- No removal of the current Umbral tooltip pipeline or its tables/properties.
- No column drops on `discovered_houses`/`market_snapshots` (all in use).
- No unused public/package-private class detection tooling (PMD cannot do it); no manual public-class sweep beyond the classes named here.
- No Flyway "tables are gone" test.

## Implementation Approach

Delete code first (phases 1–2) so the build and tests stay green against the old schema, then drop the tables in V7 (phase 3), then add PMD and fix findings (phase 4). Each phase compiles and passes tests on its own.

## Phase 1: Remove refresh_attempts code

### Overview

Delete the attempt entity/repository and the tracking in the persistence service.

### Changes Required:

#### 1. Persistence classes

**File**: `persistence/RefreshAttemptEntity.java`, `persistence/RefreshAttemptRepository.java`

**Intent**: Delete both; nothing reads attempts.

**Contract**: No remaining references to `RefreshAttempt*`.

#### 2. Persistence service

**File**: `service/MarketSnapshotPersistenceService.java`

**Intent**: Remove the `attemptRepository` field, attempt creation, every `attempt.complete(...)` call and the `refresh_attempts` debug logs. Keep the failure details in a log line (status/code/message) so FAILED refreshes remain diagnosable.

**Contract**: `recordResult(house, auctions, commodities, startedAt)` behaviour for snapshots, validators and `operationalState.recordProbe` is unchanged; drop `startedAt` only if it becomes unused.

#### 3. Fetch result

**File**: `provider/blizzard/BlizzardFetchResult.java` (+ factories and `HttpBlizzardAuctionProvider`)

**Intent**: Remove fields no longer consumed after step 2 (e.g. `requestId`); keep `errorCode`/`errorMessage` if still logged.

**Contract**: `BlizzardFetchResultTest` updated to the new shape.

#### 4. Tests

**File**: `persistence/RefreshAttemptEntityTest.java` (delete), `persistence/EntityAccessorsTest.java`, `service/MarketIngestionIntegrationTest.java`

**Intent**: Delete the entity test, remove `RefreshAttemptEntity` from the accessor list, replace `count("refresh_attempts")` assertions with snapshot/`discovered_houses` assertions of the same scenarios (changed, not-modified, failed). Leave the TRUNCATE lists until phase 3.

### Success Criteria:

#### Automated Verification:

- Build and tests pass: `cd backend && ./mvnw test`
- No references remain: `grep -rn RefreshAttempt backend/src` returns nothing

#### Manual Verification:

- A failed refresh still logs status/code/message and keeps previous snapshot data

---

## Phase 2: Remove the old Umbral lazy-cache path

### Overview

Delete the superseded provider/cache layer; keep the tooltip pipeline.

### Changes Required:

#### 1. Provider and cache

**File**: `provider/umbral/{UmbralMetadataProvider,HttpUmbralMetadataProvider,UmbralItemKey,UmbralItemMetadata,UmbralVariantKey,UmbralVariantMetadata,UmbralAttribution}.java`, `service/UmbralMetadataCacheService.java`, `persistence/{ItemMetadataCache*,ItemVariantMetadataCache*}.java`

**Intent**: Delete; unreferenced by the current pipeline.

**Contract**: Before deleting each class, confirm via grep that nothing in the tooltip pipeline or `MarketItemsQueryService` uses it (e.g. `Region` stays in `domain`); keep anything still referenced.

#### 2. Wiring and client

**File**: `config/MarketProviderConfiguration.java`, `provider/umbral/UmbralMetadataHttpClient.java`

**Intent**: Remove the `umbralMetadataProvider` bean and the `item()`/`variant()` exchange methods; keep `tooltip` and the client bean.

#### 3. Tests

**File**: `provider/umbral/UmbralHttpProviderFixtureTest.java`, `persistence/EntityAccessorsTest.java`, `api/MarketItemsEndpointTest.java`, `service/UmbralMetadataFetchServiceTest.java`

**Intent**: Delete the fixture test and any assertions/fixtures that only served the old path; keep `UmbralTooltipParserTest` and its JSON fixtures that the parser test uses; delete unused fixtures in `backend/src/test/resources/umbral/`.

### Success Criteria:

#### Automated Verification:

- Build and tests pass: `cd backend && ./mvnw test`
- Old classes gone: `grep -rnE 'UmbralMetadataCacheService|HttpUmbralMetadataProvider|ItemMetadataCache|ItemVariantMetadataCache' backend/src` returns nothing

#### Manual Verification:

- App starts and `UmbralMetadataFetchService` still backfills `item_variants` (check logs against a local DB)

---

## Phase 3: V7 migration

### Overview

Drop the now-unreferenced tables.

### Changes Required:

#### 1. Migration

**File**: `backend/src/main/resources/db/migration/V7__drop_unused_tables.sql`

**Intent**: Drop `refresh_attempts` (with its index), `item_metadata_cache`, `item_variant_metadata_cache`; add a commented rollback block recreating them as in V1, in the style of V5/V6.

**Contract**: Forward-only; the dropped data is a log and a re-creatable cache.

#### 2. Tests

**File**: `api/MarketItemsEndpointTest.java`, `api/MarketSnapshotEndpointTest.java`, `service/MarketIngestionIntegrationTest.java`

**Intent**: Remove `refresh_attempts` from the `TRUNCATE` statements.

### Success Criteria:

#### Automated Verification:

- Migrations apply on embedded Postgres and tests pass: `cd backend && ./mvnw test`

#### Manual Verification:

- V7 applied against a Supabase/staging copy before production deploy; confirm no external reader uses the dropped tables

---

## Phase 4: PMD unused-code check

### Overview

Enforce unused private members in the build.

### Changes Required:

#### 1. Plugin and ruleset

**File**: `backend/pom.xml`, `backend/pmd-ruleset.xml`

**Intent**: Add `maven-pmd-plugin` bound to `validate` (`check` goal, test sources included, like checkstyle) with rules `UnusedPrivateField`, `UnusedPrivateMethod`, `UnusedLocalVariable`, `UnusedFormalParameter`, `UnusedAssignment` only if low-noise.

**Contract**: Build fails on violations; Lombok-generated and framework-used members handled via ruleset exclusions or `@SuppressWarnings("PMD.…")` with justification only where truly needed.

#### 2. Findings

**File**: wherever PMD reports

**Intent**: Remove genuinely dead private members/parameters/locals; do not suppress real dead code.

### Success Criteria:

#### Automated Verification:

- PMD passes: `cd backend && ./mvnw validate`
- Full suite passes: `cd backend && ./mvnw test`

#### Manual Verification:

- Introducing an unused private method locally makes `./mvnw validate` fail

---

## Testing Strategy

### Unit Tests:

- Keep `BlizzardFetchResultTest`, `UmbralTooltipParserTest`, `UmbralMetadataFetchServiceTest`, `FreshnessClassifierTest` (updated where shapes change).

### Integration Tests:

- `MarketIngestionIntegrationTest` covers changed / not-modified / failed refreshes without `refresh_attempts` assertions.
- Endpoint tests run with the V7 schema.

### Manual Testing Steps:

1. Run `./mvnw spring-boot:run` against a local DB and confirm ingestion and Umbral backfill logs.
2. Hit `/market/items` and confirm unchanged output.

## Migration Notes

V7 is irreversible in production once applied; `refresh_attempts` history is discarded intentionally, the cache tables are unused. Deploy code (phases 1–2) and V7 together; the code no longer references the tables, so ordering is safe in either direction after deploy.

## References

- Change notes: `context/changes/database-code-clean/change.md`
- Migration style: `backend/src/main/resources/db/migration/V5__compact_market_rows.sql`
- Checkstyle config: `backend/checkstyle.xml`, `backend/pom.xml:142-168`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Remove refresh_attempts code

#### Automated

- [x] 1.1 Build and tests pass: `cd backend && ./mvnw test` — 8be3c42
- [x] 1.2 No references remain: `grep -rn RefreshAttempt backend/src` returns nothing — 8be3c42

#### Manual

- [x] 1.3 A failed refresh still logs status/code/message and keeps previous snapshot data — 8be3c42

### Phase 2: Remove the old Umbral lazy-cache path

#### Automated

- [x] 2.1 Build and tests pass: `cd backend && ./mvnw test` — c61d4bc
- [x] 2.2 Old classes gone: grep for old cache/provider classes returns nothing — c61d4bc

#### Manual

- [x] 2.3 App starts and `UmbralMetadataFetchService` still backfills `item_variants` — c61d4bc

### Phase 3: V7 migration

#### Automated

- [x] 3.1 Migrations apply on embedded Postgres and tests pass: `cd backend && ./mvnw test` — 6c9f5ed

#### Manual

- [x] 3.2 V7 applied against a Supabase/staging copy; no external reader uses the dropped tables — 6c9f5ed

### Phase 4: PMD unused-code check

#### Automated

- [x] 4.1 PMD passes: `cd backend && ./mvnw validate` — 46e6d57
- [x] 4.2 Full suite passes: `cd backend && ./mvnw test` — 46e6d57

#### Manual

- [x] 4.3 Introducing an unused private method locally makes `./mvnw validate` fail — 46e6d57
