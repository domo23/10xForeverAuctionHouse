# Browse and Search Market Implementation Plan

## Overview

Turn the static auction-house dashboard into a public market browser backed by the latest usable market snapshot. Phase 1 first delivers a Storybook mockup with representative market fixtures and price formatting so the visual contract can be reviewed before backend wiring.

## Current State Analysis

The frontend is a single React page with hard-coded listings, summary values, and placeholder search/category/filter controls in `frontend/src/App.tsx:1-265`. There is no frontend API client or routing, while the backend already exposes public paginated market endpoints at `GET /api/market/items` and `GET /api/market/snapshots` (`backend/src/main/java/com/x10/auction_house/market/api/MarketItemsController.java:22-31`, `MarketSnapshotController.java:17-24`).

The market response already carries pagination, metadata/category information, and bid/buyout copper values (`backend/src/main/java/com/x10/auction_house/market/api/MarketItemsResponse.java:8-55`). Archived market-data work established latest-good snapshot behavior and source-freshness/error reporting; metadata enrichment explicitly deferred search and filtering to this slice. The endpoint currently requires region, ruleset, and house identifiers, and public GET access is already permitted by `SecurityConfig`.

## Desired End State

The dashboard loads real market data from the configured default market, supports case-insensitive item-name substring search and provider-category selection, orders results by lowest buyout, and appends additional pages through a Load more control. A Storybook mockup makes this experience reviewable first, including WoW denomination display (`<gold>g <silver>s <copper>c`) rather than raw copper. Loading, empty, stale, and request-failure states are explicit and understandable.

The response and UI preserve source freshness semantics: a failed refresh continues to expose the last usable snapshot with an age/error indication rather than silently presenting it as current. Historical demand, average/median price, sell-per-hour, favorable/unfavorable analysis, equipment-property filters, authentication, and watchlists remain separate slices.

### Key Discoveries:

- The existing dashboard is illustrative only; its controls have no state or handlers (`frontend/src/App.tsx:99-265`).
- Public market browsing is already an unauthenticated backend capability (`backend/src/main/java/com/x10/auction_house/SecurityConfig.java:20-21`).
- The market endpoint already has a pagination and metadata response contract (`backend/src/main/java/com/x10/auction_house/market/api/MarketItemsResponse.java:8-55`).
- Market prices arrive from the backend as copper values and require frontend denomination formatting before display.
- Roadmap S-01 depends on the completed freshness foundation and metadata enrichment and is tracked by Change ID `browse-and-search-market` (`context/foundation/roadmap.md:136-147`).
- Archived work explicitly deferred search/filter parameters to S-01/S-02 (`context/archive/2026-12-21-enrich-market-items-with-metadata/plan.md:18-20,33-35`).

## What We're NOT Doing

- Historical aggregates or analysis such as demand, average/median price, sell per hour, or favorable/unfavorable labels.
- Equipment-statistic or enchant filtering; that belongs to S-02.
- User-selectable regions, rulesets, or auction houses; this slice uses configured backend defaults.
- Authentication, watchlists, notifications, routing, mobile/native experiences, or provider data refresh scheduling.
- Silent fallback to hard-coded sample listings or silently hiding stale/error state.

## Implementation Approach

Start with a Storybook-only market dashboard mockup backed by local fixtures. Use it to settle the visual states, result shape, category/search controls, Load more behavior, and copper price presentation before extending the public market-items path with the settled backend contract. Then add a small typed frontend API boundary and replace the mockup data with request state that resets on a new search/category selection and appends only validated next pages on Load more. Keep market configuration server-owned so the browser does not need to understand or choose region/ruleset/house identifiers.

Keep the configured default region, ruleset, and house identifiers in frontend configuration for this slice; the browser sends those values on each request but does not expose market selection controls. Add one pure frontend price formatter at the display boundary. It converts each non-negative integer copper value using 10,000 copper per gold and 100 copper per silver, and renders all three units in a stable form such as `1g 23s 90c`; the backend copper value remains unchanged in the API model.

## Critical Implementation Details

### State sequencing

A new search or category selection must clear the accumulated result list and request the first page; Load more must retain the visible list while appending the next page only after a successful response. A failed subsequent-page request must preserve already loaded rows and expose an actionable error without converting the whole screen to an empty state.

### User experience spec

Last-good rows remain visible with an explicit freshness indication when the source is stale, while an initial request failure can show an empty error state with retry; no state may imply that stale data is fresh.

## Phase 1: Build the Storybook Market Mockup

### Overview

Create a reviewable visual contract before connecting live data. The mockup uses local fixtures but models the approved search, category, lowest-buyout, Load more, freshness, error, empty, and copper-price states.

### Changes Required:

#### 1. Storybook setup and dashboard story

**File**: `frontend/package.json`, Storybook configuration under `frontend/.storybook/`, and a market dashboard story under `frontend/src/`

**Intent**: Add the smallest Storybook setup needed to review the market browser independently of backend availability, and expose a story for the dashboard with representative fixtures.

**Contract**: The story renders the approved default, populated, loading, empty, stale, initial-error, and load-more-error states using local typed data. It must be runnable through documented frontend Storybook scripts without requiring the backend.

#### 2. Mockup interactions and price formatting

**File**: Market mockup component/fixture files under `frontend/src/`, plus the focused copper formatter

**Intent**: Make the mockup demonstrate the approved interaction contract and validate the display model before live API integration.

**Contract**: Search submits case-insensitive name-contains queries, category changes reset the visible list, Load more appends without duplication, and bid/buyout values render all three denominations using 10,000 copper per gold and 100 copper per silver (for example, `12390` becomes `1g 23s 90c`).

### Success Criteria:

#### Automated Verification:

- `cd frontend && npm run build-storybook` passes for the mockup.
- `cd frontend && npm run build` passes with the Storybook additions and strict TypeScript checking.

#### Manual Verification:

- Storybook shows the populated market mockup, search/category interactions, lowest-buyout ordering, Load more behavior, and all defined loading/empty/stale/error states.
- Storybook prices display zero, sub-silver, sub-gold, exact-boundary, and mixed values such as `1g 23s 90c` without rounding or raw copper.

## Phase 2: Define the Public Browse/Search Contract

### Overview

Make the backend market-items contract match the reviewed mockup and expose enough metadata for the live frontend to render categories, pagination, and freshness state.

### Changes Required:

#### 1. Market query and response contract

**File**: `backend/src/main/java/com/x10/auction_house/market/api/MarketItemsController.java`, the existing market query/service implementation, and `backend/src/main/java/com/x10/auction_house/market/api/MarketItemsResponse.java`

**Intent**: Add optional name and provider-category filters, lowest-buyout ordering, and load-more-compatible pagination while continuing to use the configured default market identifiers. Apply metadata predicates before both the filtered count and page `LIMIT/OFFSET`, then batch-load the selected page's full metadata for the response. Sort non-null buyouts ascending, place null buyouts last, and use ascending `auction_id` as the stable tie-breaker. Preserve source freshness and last-good snapshot information in the public response.

**Contract**: The public GET endpoint accepts the approved query semantics and returns deterministic page metadata (`hasNext`/equivalent), provider category values for the selector, and explicit source freshness state alongside market rows. Filtered counts and pages use the same metadata predicates, and ordering remains deterministic across page boundaries, including equal and null buyouts. Empty filters behave as unfiltered browsing, and missing/invalid query values return the repository-standard client error rather than silently changing meaning.

#### 2. Backend contract coverage

**File**: `backend/src/test/java/com/x10/auction_house/market/api/MarketItemsEndpointTest.java` and adjacent market tests

**Intent**: Lock the endpoint behavior before the live frontend depends on it.

**Contract**: Tests cover default-market access, case-insensitive name-contains matching, category filtering, lowest-buyout ordering including equal and null buyouts, page continuation metadata, empty results, and last-good freshness representation.

### Success Criteria:

#### Automated Verification:

- Backend endpoint tests verify search, provider-category filtering, lowest-buyout ordering, continuation metadata, empty results, and freshness fields.
- `cd backend && ./mvnw test -Dtest=MarketItemsEndpointTest` passes.

#### Manual Verification:

- A direct request to the public endpoint returns real rows for the configured market and produces the expected result set for a name query, category query, and a page continuation.

## Phase 3: Wire the Dashboard to Live Market Data

### Overview

Replace the Storybook fixture source with a typed frontend request flow that supports the reviewed controls and preserves useful state during refresh, pagination, and failures.

### Changes Required:

#### 1. Frontend market API boundary

**File**: Add a focused module under `frontend/src/` for market API types and requests, following the existing alias and TypeScript conventions.

**Intent**: Centralize request construction, response typing, configured endpoint handling, and conversion of non-success responses into visible UI errors.

**Contract**: The client sends the configured default region, ruleset, and house identifiers plus only the supported query fields, and exposes rows, page continuation, provider categories, and freshness/error metadata without broad casts or silent success-shaped fallbacks. The identifiers are configuration values, not user-selectable controls.

#### 2. Dashboard state and controls

**File**: `frontend/src/App.tsx` and existing reusable UI components under `frontend/src/components/ui/`

**Intent**: Connect the search input, category selector, listing table, summary values, and tabs to live market state while preserving the Storybook-approved visual contract. Search submits a case-insensitive name-contains query; category changes start a fresh query; Load more appends the next page; results are ordered by lowest buyout.

**Contract**: Initial load and new queries show loading state, zero matches show an empty state, initial failures show retry, subsequent-page failures preserve loaded rows, and source staleness remains visible as a freshness banner. Historical-only metrics and placeholder equipment filters are removed or clearly deferred rather than populated with invented values.

#### 3. Frontend styling and accessibility-preserving states

**File**: `frontend/src/index.css` and any touched UI primitives

**Intent**: Make the reviewed loading, empty, stale, error, retry, and Load more states readable within the existing visual system.

**Contract**: Controls retain usable labels, disabled/loading behavior, and consistent table/card styling; Load more is unavailable when no continuation exists or while a page request is active. Displayed bid/buyout values use the Storybook-approved gold/silver/copper formatter rather than raw copper.

### Success Criteria:

#### Automated Verification:

- `cd frontend && npm run build` passes with strict TypeScript checking and the production bundle.
- `cd frontend && npm run lint` passes without new diagnostics.

#### Manual Verification:

- The dashboard loads real rows, submits name searches, changes provider categories, orders visible rows by lowest buyout, and appends the next page without duplicating or clearing existing rows.
- Initial loading, no results, initial request failure/retry, next-page failure, and stale-source messaging are distinguishable and preserve the expected rows.
- Listing and summary prices retain the Storybook-approved gold/silver/copper notation rather than raw copper.

## Phase 4: Verify the Public Vertical Slice

### Overview

Validate the backend/frontend contract together and confirm that the slice is ready for dependent item-statistics and watchlist work without accidentally expanding into those features.

### Changes Required:

#### 1. Integration and regression verification

**File**: Existing backend and frontend test/configuration files only where verification exposes a directly related defect.

**Intent**: Run the smallest complete verification set and resolve only issues caused by the new browse/search flow.

**Contract**: The public browsing flow remains unauthenticated, existing market freshness behavior is preserved, and the implementation does not require historical-analysis or watchlist data to render.

### Success Criteria:

#### Automated Verification:

- `cd backend && ./mvnw test` passes.
- `cd frontend && npm run build && npm run lint` passes.

#### Manual Verification:

- A human can open the dashboard, browse the configured market, search by partial item name, choose a provider category, load more results, and understand freshness or failure messaging without sign-in.
- Existing backend market endpoint tests and the frontend dashboard retain their intended behavior outside the new live-data path.

## Testing Strategy

### Unit Tests:

- Extend existing backend endpoint tests for query matching, category filtering, ordering, pagination continuation, empty results, and freshness/error fields.
- Review the pure price formatter and market interaction states through Storybook fixtures before connecting the live API; keep backend contracts in copper.
- Rely on TypeScript compilation and the existing oxlint configuration for frontend type/API-shape validation; no frontend test runner is introduced in this slice.

### Integration Tests:

- Exercise the public market endpoint with default configuration and the full approved query contract.
- Verify the frontend request shape against the backend response through the production build and manual browser flow, using the Storybook story as the visual reference.

### Manual Testing Steps:

1. Open the dashboard without signing in and confirm the first page uses live market data.
2. Submit a partial item-name query, choose a provider category, and confirm rows reset to the new query.
3. Confirm visible rows are ordered by lowest buyout and Load more appends the next page without duplicates.
4. Simulate or observe an initial request failure, next-page failure, and stale snapshot; confirm each state preserves the specified rows and messaging.

## Performance Considerations

Load more keeps each request bounded to one server page and avoids fetching the full market into the browser. Search and category changes request only the first page, while subsequent-page failures do not trigger a full reload. The plan does not introduce client-side caching or speculative requests because the source is approximately hourly and the MVP has no measured scale target.

## Migration Notes

No database migration is expected. The change evolves the existing public endpoint and frontend prototype; existing stored market snapshots and last-good refresh state remain the source of truth.

## References

- `project-idea.md:4-8,20-21`
- `context/foundation/prd.md:32-38,48-64`
- `context/foundation/roadmap.md:136-147`
- `frontend/src/App.tsx:99-265`
- `backend/src/main/java/com/x10/auction_house/market/api/MarketItemsController.java:22-31`
- `backend/src/main/java/com/x10/auction_house/market/api/MarketItemsResponse.java:8-55`
- `backend/src/main/java/com/x10/auction_house/SecurityConfig.java:20-21`
- `context/archive/2026-12-11-establish-market-data-freshness/plan.md:19-21,45-53`
- `context/archive/2026-12-21-enrich-market-items-with-metadata/plan.md:18-20,33-35`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles.

### Phase 1: Build the Storybook Market Mockup

#### Automated

- [x] 1.1 `cd frontend && npm run build-storybook` passes for the mockup. — 20dda53
- [x] 1.2 `cd frontend && npm run build` passes with the Storybook additions and strict TypeScript checking. — 20dda53

#### Manual

- [x] 1.3 Storybook shows the populated market mockup, search/category interactions, lowest-buyout ordering, Load more behavior, and all defined loading/empty/stale/error states. — 20dda53
- [x] 1.4 Storybook prices display zero, sub-silver, sub-gold, exact-boundary, and mixed values such as `1g 23s 90c` without rounding or raw copper. — 20dda53

### Phase 2: Define the Public Browse/Search Contract

#### Automated

- [x] 2.1 Backend endpoint tests verify search, provider-category filtering, lowest-buyout ordering, continuation metadata, empty results, and freshness fields. — 4398397
- [x] 2.2 `cd backend && ./mvnw test -Dtest=MarketItemsEndpointTest` passes. — 4398397

#### Manual

- [x] 2.3 A direct request to the public endpoint returns real rows for the configured market and produces the expected result set for a name query, category query, and a page continuation. — 4398397

### Phase 3: Wire the Dashboard to Live Market Data

#### Automated

- [x] 3.1 `cd frontend && npm run build` passes with strict TypeScript checking and the production bundle. — c3ca6d2
- [x] 3.2 `cd frontend && npm run lint` passes without new diagnostics. — c3ca6d2

#### Manual

- [x] 3.3 The dashboard loads real rows, submits name searches, changes provider categories, orders visible rows by lowest buyout, and appends the next page without duplicating or clearing existing rows. — c3ca6d2
- [x] 3.4 Initial loading, no results, initial request failure/retry, next-page failure, and stale-source messaging are distinguishable and preserve the expected rows. — c3ca6d2
- [x] 3.5 Listing and summary prices retain the Storybook-approved gold/silver/copper notation rather than raw copper. — c3ca6d2

### Phase 4: Verify the Public Vertical Slice

#### Automated

- [x] 4.1 `cd backend && ./mvnw test` passes. — 86a88bd
- [x] 4.2 `cd frontend && npm run build && npm run lint` passes. — 86a88bd

#### Manual

- [x] 4.3 A human can open the dashboard, browse the configured market, search by partial item name, choose a provider category, load more results, and understand freshness or failure messaging without sign-in. — 86a88bd
- [x] 4.4 Existing backend market endpoint tests and the frontend dashboard retain their intended behavior outside the new live-data path. — 86a88bd
