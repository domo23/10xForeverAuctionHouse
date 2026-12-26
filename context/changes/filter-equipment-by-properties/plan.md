# Filter Equipment by Properties Implementation Plan

## Overview

Implement a metadata-driven equipment filter flow across the existing Spring Boot market API and React market dashboard. The change adds a structured JSON search contract, backend-owned filter metadata, server-side equipment/common/stat filtering with exact-variant fallback, and a guided frontend builder that applies all filters together while preserving the existing freshness and failure behavior.

## Current State Analysis

The public market endpoint is `GET /api/market/items` and currently accepts only region, market identity, pagination, name, and category (`backend/src/main/java/com/x10/auction_house/market/api/MarketItemsController.java:18-43`). `MarketItemsQueryService` already selects the latest snapshot, classifies freshness, performs count/page queries, and resolves exact `(item_id, bonus_id)` metadata before falling back to `(item_id, 0)` (`backend/src/main/java/com/x10/auction_house/market/service/MarketItemsQueryService.java:30-77`).

The SQL repository applies name/category predicates separately to count and page queries and orders by buyout then auction ID (`backend/src/main/java/com/x10/auction_house/market/persistence/MarketRowJdbcRepository.java:78-119`). The schema stores item levels, required levels, binding, quality, armor, weapon speed/damage/DPS, variant identifiers, and normalized stats (`backend/src/main/resources/db/migration/V6__item_variants.sql:1-47`). `stat_types` is currently populated dynamically during metadata ingestion, and item categories are seeded from class/subclass/inventory-type combinations.

The frontend dashboard is currently fixture-backed and filters locally by text (`frontend/src/market/MarketDashboard.tsx:33-70`). Its API client supports only name/category query parameters (`frontend/src/market/api.ts:38-93`), and Storybook covers existing populated, loading, empty, stale, and initial/load-more error states (`frontend/src/market/MarketDashboard.stories.tsx:17-37`). No frontend test runner is configured (`frontend/package.json:5-12`).

## Desired End State

The backend exposes an OpenAPI-documented JSON market search request and an aggregate filter-metadata endpoint. A request can combine text search, category, equipment fields, common ranges, and multiple stat groups; validation returns structured HTTP 400 errors before querying. Filtering is performed against the effective exact-or-base variant, count and page use identical predicates, pagination occurs after filtering, and weighted-score ordering is deterministic.

The frontend loads backend-owned metadata, provides guided equipment/common/stat-group controls, keeps edits local until one Apply action, resets to the first page on apply, and renders loading, empty, retry, subsequent-error, freshness, and populated states without discarding the last successful rows. The UI and API use copper, seconds, integer damage/levels, two-decimal DPS, and stable backend codes.

### Key Discoveries:

- Existing exact-variant then base-variant fallback is already the established market metadata pattern (`MarketItemsQueryService.java:41-47`, `MarketRowJdbcRepository.java:82-110`).
- Equipment columns and stat tables already exist, so the core data path is an extension of the current read model rather than a new auction-data ingestion path (`V6__item_variants.sql:1-47`).
- Existing backend acceptance tests use MockMvc with embedded PostgreSQL and are the right place to verify SQL semantics and pagination (`backend/src/test/java/com/x10/auction_house/market/api/MarketItemsEndpointTest.java:1-230`).
- Material is not stored as a column; the agreed contract therefore requires a backend mapping from canonical class/subclass/inventory metadata, with unmapped items excluded only when a material filter is active.
- The current category seed contains both inventory types 5 and 20 under the `Chest Cloth`/`Chest Leather` labels (`V6__item_variants.sql:65-149`); the filter contract must preserve the canonical label while matching both seeded combinations.

## What We're NOT Doing

- Enchant filtering; it is explicitly deferred to a separate change.
- Client-side filtering, grouping listings into unique items, or replacing auction listings with item/variant aggregates.
- New market ingestion cadence, historical market analysis, notifications, watchlists, authentication, or item-detail statistics.
- Advanced price prediction, demand algorithms, or non-MVP performance architecture for large historical datasets.
- Hardcoding bind types, quality values, category labels, or stat names in the frontend.
- Silent fallback to invalid filters, partial query execution, or replacing successful rows with an error-shaped empty result.

## Implementation Approach

Keep the existing simple GET browse endpoint compatible, and add a dedicated JSON search endpoint for nested filters. Both paths should normalize into one backend query model and share the same repository predicate builder so count and page cannot diverge. Add one aggregate metadata endpoint for categories, equipment/material options, bind/quality mappings, and canonical stats. The frontend switches to the structured search path, while its filter draft remains local until Apply.

The canonical stat registry is backend-owned and seeded/migrated for stable supported codes; ingestion aliases normalized tooltip codes into that registry. Binding values are normalized to stable backend codes with backend labels, quality values retain stable numeric codes with backend labels, and unknown metadata values are not offered as valid filter options. Material is derived from the canonical equipment class/subclass mapping; when a material filter is active, an item with no mapped material does not match.

## Critical Implementation Details

### State sequencing

Apply must atomically submit the current text, category, equipment, common, and stat-group draft with `page = 0`; only a successful response replaces the displayed rows. While a new request is pending or fails after a successful response, retain the last successful rows and freshness metadata, with an explicit loading/error indicator layered over the result state.

### Performance constraints

The MVP query path remains database-native: filter predicates, weighted aggregation, sorting, count, and `LIMIT/OFFSET` execute in PostgreSQL before rows are returned. Add only indexes justified by the new predicates (including stat value lookups and existing equipment columns); do not introduce an in-memory scan or broad historical data redesign.

## Phase 1: Propose API Specification and Metadata Authority

### Overview

Create the reviewed API specification and establish the backend-owned values that the frontend will render and submit. Extend the persistence model only where the agreed canonical contract cannot be represented by current data.

### Changes Required:

#### 1. API specification and request model

**File**: `context/changes/filter-equipment-by-properties/api-spec.yaml`, `backend/src/main/java/com/x10/auction_house/market/api/MarketSearchRequest.java`, related API records

**Intent**: Define the JSON search request, response additions, aggregate metadata response, and structured validation error shape before implementation so backend and frontend share one contract.

**Contract**: The search request carries market identity, zero-based page/size, optional text/category, equipment filters, common inclusive ranges, bind/quality codes, stat groups, selected primary weighted-sum group, and ascending/descending direction. The response preserves existing freshness/pagination/listing fields and adds the selected weighted score per returned listing when applicable. The metadata response exposes canonical category labels, material options, stable bind/quality values with display labels, and canonical stat codes/labels.

#### 2. Canonical metadata registry

**File**: `backend/src/main/resources/db/migration/<new canonical-filter migration>.sql`, backend metadata/domain package

**Intent**: Make accepted bind, quality, material, and stat values authoritative in the backend rather than dependent on frontend constants or whichever tooltip happened to be ingested first.

**Contract**: Stable API codes and display labels are backend-owned. The stat registry supports the normalized codes used by current tooltip parsing, including `SPELL_POWER` and `STRENGTH`, and provides an explicit mapping/alias path for existing stored codes. Material maps supported armor class/subclass combinations to `CLOTH`, `LEATHER`, `MAIL`, or `PLATE`; unmapped variants are omitted from material-filter matches. Category labels remain the canonical `item_categories` labels, including the existing chest inventory-type overlap.

#### 3. Metadata read service and endpoint

**File**: `backend/src/main/java/com/x10/auction_house/market/api/*Metadata*`, `backend/src/main/java/com/x10/auction_house/market/service/*Metadata*`, repository support as needed

**Intent**: Expose one aggregate metadata document that the frontend can load once and use to render all filter controls.

**Contract**: The endpoint returns stable option codes, labels, and supported stat definitions without requiring a market snapshot query. It must not expose raw database implementation values as the public contract, and it must reject no-user-input path other than normal server failure.

#### 4. Database indexes and migration verification

**File**: `backend/src/main/resources/db/migration/<new filter indexes migration>.sql`

**Intent**: Support the new equipment/common/stat predicates without changing the latest-snapshot storage model.

**Contract**: Add only indexes required by the SQL plan, preserving existing primary keys and exact `(item_id, bonus_id)` variant identity. Migrations must be forward-only and leave existing ingested rows queryable.

### Success Criteria:

#### Automated Verification:

- OpenAPI specification validates and documents the JSON search, metadata, response, and structured-error schemas.
- Flyway applies the new canonical metadata/index migration against the embedded PostgreSQL test database.
- Backend metadata tests verify stable codes/labels, canonical stats, material mapping, and chest-category matching.

#### Manual Verification:

- Review the API specification and confirm every requirement field uses the agreed units and inclusive-bound semantics.
- Open the metadata endpoint and verify the returned options are sufficient to render filters without frontend constants.

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the API specification and metadata contract are acceptable before proceeding.

## Phase 2: Produce the Storybook Filter Mockup

### Overview

Create a fixture-backed Storybook mockup of the complete filter experience before backend wiring. This gives the filter controls, stat-group builder, Apply behavior, and all result states a reviewable visual contract.

### Changes Required:

#### 1. Equipment and common filter panel

**File**: `frontend/src/market/MarketDashboard.tsx`, new filter panel components under `frontend/src/market/`

**Intent**: Build the visible controls for text/category, weapon properties, material, price, item level, required level, bind type, and quality using fixture metadata.

**Contract**: Draft filter values are local until one Apply action. The mockup must show copper conversion for price ranges, canonical option labels, open-ended ranges, and invalid local values without hiding the last successful rows.

#### 2. Guided stat-group builder

**File**: New stat-group builder components and fixture state under `frontend/src/market/`

**Intent**: Show how users add and edit multiple `and`, `not`, and weighted-sum groups before the API exists.

**Contract**: Every group contains one or more stat conditions; missing weight displays/defaults to `1`; the mockup lets the user choose the primary weighted group and sort direction; empty groups and invalid bounds have visible validation states.

#### 3. Result-state stories

**File**: `frontend/src/market/MarketDashboard.stories.tsx`

**Intent**: Add the required visual states to Storybook using fixtures, independent of network availability.

**Contract**: Stories cover the populated filter view, validation errors, loading, explicit empty results, initial retry, subsequent query error preserving rows, stale/unknown freshness, and weighted-score result ordering.

#### 4. Mock Apply and request preview

**File**: `frontend/src/market/MarketDashboard.tsx`, fixture/request-preview helpers

**Intent**: Make the phase-2 mockup demonstrate the complete interaction without depending on the backend.

**Contract**: Apply resets the mock page to zero/first page, submits text/category plus every draft filter together to a visible request preview or fixture callback, and keeps prior rows visible while the mock request is loading or fails.

### Success Criteria:

#### Automated Verification:

- TypeScript build and oxlint pass for the fixture-backed mockup.
- Storybook builds with the complete filter panel, stat-group builder, Apply preview, validation, and result-state stories.

#### Manual Verification:

- Review the Storybook mockup and confirm all required equipment/common/stat controls are understandable and grouped coherently.
- Build a multi-group query, Apply it, and confirm the preview contains text/category plus every advanced filter and resets pagination.
- Trigger validation, loading, empty, retry, subsequent-error, and stale states and confirm the last successful rows remain visible where required.

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual approval of the Storybook mockup before proceeding to backend implementation.

## Phase 3: Implement Server-Side Filtering and Pagination

### Overview

Implement validation, effective-variant selection, combined SQL predicates, weighted stat scoring, deterministic ordering, and structured API errors while preserving the existing snapshot/freshness behavior.

### Changes Required:

#### 1. Search validation and error contracts

**File**: `backend/src/main/java/com/x10/auction_house/market/api/MarketSearchRequest.java`, validation classes, `MarketApiExceptionHandler.java`, `MarketErrorResponse.java`

**Intent**: Reject invalid filter combinations before database execution and return all actionable field errors in the repository’s structured error style.

**Contract**: Reject min greater than max, negative price/level/damage values, non-finite weights, empty stat groups, unknown canonical metadata/stat codes, invalid group references, and invalid page/size values with HTTP 400. Errors include a stable code, request ID, and field/path details for every invalid field; no prior query result is replaced by a success-shaped fallback.

#### 2. Effective variant and predicate query model

**File**: `backend/src/main/java/com/x10/auction_house/market/service/MarketItemsQueryService.java`, new query/filter domain records

**Intent**: Normalize the request once and define the exact semantics used by both count and page queries.

**Contract**: Each auction listing evaluates against the exact `(item_id, bonus_id)` variant when that row exists, otherwise the base `(item_id, 0)` row. Implement this as a shared effective-variant CTE/subquery keyed by auction row, selecting the exact row by existence rather than `COALESCE` per property; a present exact row with a null property must not trigger field-by-field fallback. Reuse that effective row for count, page, category, and both GET/JSON search paths. Weapon filters require non-null weapon fields; open-ended ranges are inclusive; missing stats fail bounded `and` conditions, `not` conditions match only when their condition matches, and missing stats contribute zero only to an unbounded weighted score.

#### 3. SQL filtering, weighted sums, and ordering

**File**: `backend/src/main/java/com/x10/auction_house/market/persistence/MarketRowJdbcRepository.java`

**Intent**: Move all filtering and sorting into PostgreSQL and keep count/page semantics identical.

**Contract**: Combine text, category, equipment, common, and all stat groups with AND. An `and` group requires every condition; a `not` group excludes a row when any condition matches; a weighted-sum group calculates weighted stat values, applies inclusive group bounds when present, and exposes the selected primary group score. Sort by selected score in the requested direction, then buyout ascending and auction ID ascending. Count must use the exact same effective-variant CTE/subquery and predicates as the page query, with `LIMIT/OFFSET` applied after filtering; preserve these semantics for the compatible GET endpoint as well as the new JSON route.

#### 4. Search endpoint and response mapping

**File**: `backend/src/main/java/com/x10/auction_house/market/api/MarketItemsController.java`, `MarketItemsResponse.java`

**Intent**: Add the structured search route while retaining simple browse compatibility and existing freshness/attribution behavior.

**Contract**: The JSON search route accepts the documented request, returns auction listings rather than grouped items, preserves source freshness fields, and includes the selected weighted score for each returned row when a weighted group is active. Existing GET behavior remains available for current callers and continues to use the shared query semantics.

### Success Criteria:

#### Automated Verification:

- Backend/API tests cover combined text, category, equipment, common, and stat filters with inclusive and open-ended ranges.
- Backend/API tests cover `and`, `not`, and weighted-sum groups, missing stats, default weight `1`, selected sort direction, weighted-score tie-breakers, and pagination after filtering.
- Backend/API tests cover exact-variant metadata and base-variant fallback, including weapon-only non-null behavior.
- Backend/API tests verify all structured validation failures return HTTP 400 with field-level details.
- Existing freshness, attribution, empty-page, missing-snapshot, and simple GET tests continue to pass.

#### Manual Verification:

- Submit representative JSON searches and confirm only matching auction listings appear, with stable ordering across repeated requests.
- Verify a query with equal weighted scores orders by buyout and then auction ID, and verify page boundaries do not reintroduce filtered-out rows.

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that representative API searches and ordering are correct before proceeding.

## Phase 4: Wire the Frontend to the Filter API

### Overview

Replace fixture-only behavior with the approved metadata-driven filter draft and structured search submission, preserving the reviewed Storybook interaction contract.

### Changes Required:

#### 1. API client and typed filter state

**File**: `frontend/src/market/api.ts`, new filter types/helpers

**Intent**: Serialize the agreed JSON request, parse metadata and extended listing responses, and surface structured validation errors without hardcoded backend mappings.

**Contract**: The client sends copper prices, seconds, integer damage/levels, two-decimal DPS, stable codes, stat groups, selected weighted group, direction, and page/size in one JSON request. Runtime response validation covers metadata, weighted score, freshness, pagination, and field-level errors.

#### 2. Connect approved controls, stat builder, and request orchestration

**File**: `frontend/src/App.tsx`, `frontend/src/market/MarketDashboard.tsx`, filter panel/stat-group components

**Intent**: Replace fixture callbacks with the real metadata/search client while retaining the approved mockup structure and behavior and updating the live request orchestration.

**Contract**: Metadata drives every option; Apply submits the complete draft at page zero; `App.tsx` owns the metadata/search request transitions without clearing the last successful rows or freshness metadata during a later request; initial failures show retry; later failures preserve the last successful rows and freshness; successful zero-row responses show explicit empty state; stale/unknown freshness remains visible.

#### 3. Frontend test setup

**File**: `frontend/package.json`, frontend test configuration, new `frontend/src/market/*.test.ts(x)` files

**Intent**: Add the selected Vitest + React Testing Library harness for the behavior introduced by this change.

**Contract**: The test command is explicit and repeatable, uses mocked metadata/search responses, and verifies user-visible state transitions rather than implementation details. Existing build and lint commands remain unchanged.

### Success Criteria:

#### Automated Verification:

- TypeScript build and oxlint pass with the structured request, metadata, filter state, and response types.
- Frontend tests cover metadata rendering, local validation, Apply/page reset, loading, empty, initial retry, subsequent-error row preservation, freshness, and weighted-score display.

#### Manual Verification:

- Run the approved Storybook flow against the real API client and confirm the request model and returned weighted score match the OpenAPI contract.
- Verify invalid edits leave the last successful rows visible, Apply resets pagination, and stale freshness remains visible during later errors.

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the wired filter-builder interactions and result states meet the approved mockup.

## Phase 5: Verify the Vertical Slice

### Overview

Complete cross-layer verification and ensure the API specification, backend behavior, and UI states remain aligned.

### Changes Required:

#### 1. Backend integration and contract coverage

**File**: `backend/src/test/java/com/x10/auction_house/market/api/MarketItemsEndpointTest.java`, new focused repository/service tests

**Intent**: Exercise the complete request-to-SQL-to-response path against PostgreSQL and protect the exact semantics specified for this change.

**Contract**: Tests seed exact and base variants, stats, categories, mappings, and auction rows; assert inclusive/open-ended behavior, missing-stat semantics, weighted sorting/ties, invalid requests, response scores, and pagination-after-filtering.

#### 2. Final API/UI consistency review

**File**: `context/changes/filter-equipment-by-properties/api-spec.yaml`, frontend API types, backend API records

**Intent**: Compare the specification, runtime validators, serializers, and stories so units, code values, bounds, score fields, and error paths cannot drift.

**Contract**: Every documented request/response field has matching backend and frontend handling, and every acceptance criterion has an automated or manual verification entry.

### Success Criteria:

#### Automated Verification:

- Backend `./mvnw test` passes, including the advanced filter and API contract tests.
- Frontend `npm run build`, `npm run lint`, the new frontend test command, and `npm run build-storybook` pass.
- API specification validation passes and the plan’s acceptance criteria map one-to-one to test or manual verification.

#### Manual Verification:

- Run one end-to-end search from text entry through advanced filter Apply and confirm the displayed rows, score ordering, pagination, and freshness state match the API response.
- Exercise invalid ranges, unknown metadata/stat codes, empty groups, no-match results, initial retry, and subsequent-error preservation in the browser/Storybook.

**Implementation Note**: After completing this phase and all automated verification passes, pause here for final human acceptance of the vertical slice.

## Testing Strategy

### Unit Tests:

- Validate request ranges, finite weights, group non-emptiness, canonical code lookup, material mapping, stat aliasing, and score calculation semantics.
- Validate frontend copper conversion, request serialization, response/error parsing, draft validation, and Apply pagination reset.

### Integration Tests:

- Use the existing embedded PostgreSQL and MockMvc setup to verify effective-variant SQL, exact/base fallback, all filter combinations, weighted aggregates, deterministic tie-breaking, and count/page agreement.
- Use mocked frontend API responses to verify metadata-driven rendering and every asynchronous result state.

### Manual Testing Steps:

1. Load metadata and verify categories, materials, bind/quality options, and stats are rendered from the response.
2. Build an `and` group, a `not` group, and two weighted groups; select one weighted group and direction, then Apply.
3. Confirm invalid ranges and empty groups show structured/local errors while prior rows remain visible.
4. Confirm a successful zero-result response, initial retry, later error, and stale freshness indicator each render the intended state.

## Performance Considerations

All filtering, stat aggregation, weighted scoring, ordering, count, and pagination execute in PostgreSQL. Keep the existing latest-snapshot model and add targeted indexes for new range/stat lookups. The MVP target is an indexed query path for the current market snapshot, not a redesign for unbounded historical datasets.

## Migration Notes

Apply the canonical metadata and index migration through Flyway. Existing item variants and auction rows remain valid; legacy dynamically discovered stat codes must be mapped to the canonical registry before they can be accepted by new filter requests. No data backfill should delete listings or collapse variants. If a variant has no backend material mapping, it remains visible for unfiltered browsing but cannot satisfy an active material filter.

## References

- Product requirements: `context/changes/filter-equipment-by-properties/requirements.md`
- Existing market endpoint: `backend/src/main/java/com/x10/auction_house/market/api/MarketItemsController.java:18-43`
- Existing query and fallback: `backend/src/main/java/com/x10/auction_house/market/service/MarketItemsQueryService.java:30-77`
- Existing SQL filtering/pagination: `backend/src/main/java/com/x10/auction_house/market/persistence/MarketRowJdbcRepository.java:78-119`
- Metadata schema: `backend/src/main/resources/db/migration/V6__item_variants.sql:1-47`
- Existing frontend dashboard: `frontend/src/market/MarketDashboard.tsx:33-160`
- Existing backend API tests: `backend/src/test/java/com/x10/auction_house/market/api/MarketItemsEndpointTest.java:1-230`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles.

### Phase 1: Propose API Specification and Metadata Authority

#### Automated

- [x] 1.1 OpenAPI specification validates and documents the JSON search, metadata, response, and structured-error schemas. — 62fafb9
- [x] 1.2 Flyway applies the new canonical metadata/index migration against the embedded PostgreSQL test database. — 62fafb9
- [x] 1.3 Backend metadata tests verify stable codes/labels, canonical stats, material mapping, and chest-category matching. — 62fafb9

#### Manual

- [x] 1.4 Review the API specification and confirm every requirement field uses the agreed units and inclusive-bound semantics. — 62fafb9
- [x] 1.5 Open the metadata endpoint and verify the returned options are sufficient to render filters without frontend constants. — 62fafb9

### Phase 2: Produce the Storybook Filter Mockup

#### Automated

- [ ] 2.1 TypeScript build and oxlint pass for the fixture-backed mockup.
- [ ] 2.2 Storybook builds with the complete filter panel, stat-group builder, Apply preview, validation, and result-state stories.

#### Manual

- [ ] 2.3 Review the Storybook mockup and confirm all required equipment/common/stat controls are understandable and grouped coherently.
- [ ] 2.4 Build a multi-group query, Apply it, and confirm the preview contains text/category plus every advanced filter and resets pagination.
- [ ] 2.5 Trigger validation, loading, empty, retry, subsequent-error, and stale states and confirm the last successful rows remain visible where required.

### Phase 3: Implement Server-Side Filtering and Pagination

#### Automated

- [ ] 3.1 Backend/API tests cover combined text, category, equipment, common, and stat filters with inclusive and open-ended ranges.
- [ ] 3.2 Backend/API tests cover `and`, `not`, and weighted-sum groups, missing stats, default weight `1`, selected sort direction, weighted-score tie-breakers, and pagination after filtering.
- [ ] 3.3 Backend/API tests cover exact-variant metadata and base-variant fallback, including weapon-only non-null behavior.
- [ ] 3.4 Backend/API tests verify all structured validation failures return HTTP 400 with field-level details.
- [ ] 3.5 Existing freshness, attribution, empty-page, missing-snapshot, and simple GET tests continue to pass.

#### Manual

- [ ] 3.6 Submit representative JSON searches and confirm only matching auction listings appear, with stable ordering across repeated requests.
- [ ] 3.7 Verify a query with equal weighted scores orders by buyout and then auction ID, and verify page boundaries do not reintroduce filtered-out rows.

### Phase 4: Wire the Frontend to the Filter API

#### Automated

- [ ] 4.1 TypeScript build and oxlint pass with the structured request, metadata, filter state, and response types.
- [ ] 4.2 Frontend tests cover metadata rendering, local validation, Apply/page reset, loading, empty, initial retry, subsequent-error row preservation, freshness, and weighted-score display.

#### Manual

- [ ] 4.3 Run the approved Storybook flow against the real API client and confirm the request model and returned weighted score match the OpenAPI contract.
- [ ] 4.4 Verify invalid edits leave the last successful rows visible, Apply resets pagination, and stale freshness remains visible during later errors.

### Phase 5: Verify the Vertical Slice

#### Automated

- [ ] 5.1 Backend `./mvnw test` passes, including the advanced filter and API contract tests.
- [ ] 5.2 Frontend `npm run build`, `npm run lint`, the new frontend test command, and `npm run build-storybook` pass.
- [ ] 5.3 API specification validation passes and the plan’s acceptance criteria map one-to-one to test or manual verification.

#### Manual

- [ ] 5.4 Run one end-to-end search from text entry through advanced filter Apply and confirm the displayed rows, score ordering, pagination, and freshness state match the API response.
- [ ] 5.5 Exercise invalid ranges, unknown metadata/stat codes, empty groups, no-match results, initial retry, and subsequent-error preservation in the browser/Storybook.
