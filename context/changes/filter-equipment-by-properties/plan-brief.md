# Filter Equipment by Properties — Plan Brief

> Full plan: `context/changes/filter-equipment-by-properties/plan.md`

## What & Why

Add advanced, server-side equipment filtering to the auction-house browse flow while keeping text search as the primary entry point. Users will combine equipment properties, common ranges, categories, and multiple stat groups in one query instead of manually scanning listings.

## Starting Point

The backend already serves the latest market snapshot with text/category filtering, exact-variant metadata, base-variant fallback, freshness fields, and SQL pagination. The frontend is currently a fixture-backed dashboard with text-only local filtering and Storybook state stories, but no advanced filter controls or test runner.

## Desired End State

Users can load backend-owned filter metadata, build a guided equipment/stat query, apply it once, and receive correctly filtered auction listings with deterministic weighted-score ordering and server-side pagination. Loading, empty, retry, subsequent-error, and stale-data states remain explicit, and invalid filters never replace the last successful rows.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Data source for material | Backend mapping from canonical item class/subclass data | Material is not currently stored as a field, so a backend-owned mapping preserves the required filter without frontend inference. |
| Public metadata values | Stable backend codes and labels | The frontend must not hardcode bind, quality, category, material, or stat mappings. |
| Stat catalog | Canonical backend registry | Dynamic tooltip discovery alone is not a stable filter contract; supported stat codes must be explicit. |
| Variant fallback | Exact row, then base row | This matches the existing display and text/category query behavior while avoiding field-by-field mixing. |
| Query transport | JSON search request | Nested stat groups and weighted sorting are clearer and less error-prone in a structured request body than query parameters. |
| Metadata surface | One aggregate metadata endpoint | The frontend can render all controls from one load and avoid coordinating several option requests. |
| Validation errors | All field errors in one structured 400 response | Users can correct a complete invalid filter draft in one interaction. |
| Unmapped material | Exclude only from active material matches | Unmapped items remain browseable and are not silently lost from unfiltered results. |
| Stat-group UX | Guided builder | It supports multiple groups and conditions without requiring users to understand the wire format. |
| Frontend verification | Vitest + React Testing Library | The new async state and Apply behavior need repeatable user-facing tests beyond visual snapshots. |
| Scale target | Indexed MVP query path | The product needs database-native filtering for the current snapshot, not a premature historical-data redesign. |
| API specification | OpenAPI contract | Backend, frontend, and review can validate one explicit request/response/error agreement before implementation. |

## Scope

**In scope:**

- OpenAPI search and metadata contracts.
- Canonical backend mappings and stat registry.
- Equipment, common, category, text, and stat-group filters.
- Inclusive ranges, exact/base fallback, weighted sorting, tie-breakers, and post-filter pagination.
- Structured backend validation errors.
- Metadata-driven React filter UI with one Apply action.
- Loading, empty, retry, subsequent-error, stale/freshness, and populated states.
- Backend integration tests, Vitest/RTL tests, and Storybook coverage.

**Out of scope:**

- Enchant filtering.
- Watchlists, authentication, notifications, historical analysis, or item-detail statistics.
- Client-side filtering or grouping listings into unique items.
- Large-scale historical query architecture and advanced prediction algorithms.

## Architecture / Approach

The frontend loads one aggregate metadata document and submits a JSON search request. Spring normalizes the request into a shared query model; PostgreSQL joins each auction to its exact variant or base variant, applies all predicates and weighted stat aggregates, counts the filtered set, sorts deterministically, and pages the result. The response retains freshness and attribution data and adds the selected weighted score.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Propose API specification and metadata authority | Proposed OpenAPI contract, canonical mappings, stat registry, material mapping, and indexes | Stable metadata must align with existing dynamic tooltip data. |
| 2. Produce the Storybook filter mockup | Reviewable fixture-backed controls, stat builder, Apply flow, and result states | UX gaps should be found before backend and API wiring. |
| 3. Implement server-side filtering and pagination | Validated JSON search, shared SQL semantics, weighted sorting, and fallback | Count/page drift or incorrect missing-stat semantics would produce misleading results. |
| 4. Wire the frontend to the filter API | Metadata-driven controls, structured requests, and preserved result states | Async errors must preserve the last successful rows and freshness. |
| 5. Verify the vertical slice | Backend/API tests, Vitest/RTL, Storybook, and contract consistency | The specification, serializers, and UI can diverge without cross-layer checks. |

**Prerequisites:** S-01 browse/search is complete; the existing market snapshot and metadata tables are available; embedded PostgreSQL test infrastructure remains usable.

**Estimated effort:** ~5 implementation sessions across 5 phases for a solo developer, with a manual review checkpoint after each phase.

## Open Risks & Assumptions

- Material remains a derived backend classification; future source data may justify replacing the mapping, but it is not required for this change.
- Existing dynamically inserted stat codes may need migration/alias handling before they are accepted by the canonical filter registry.
- The current category seed’s duplicate chest inventory combinations must continue resolving to the same canonical labels.
- The MVP remains bounded to the latest snapshot and indexed PostgreSQL predicates; no claim is made for unbounded historical-scale queries.

## Success Criteria (Summary)

- A single structured request can combine text, category, equipment, common, and multiple stat-group filters with correct exact/base fallback, weighted ordering, and pagination after filtering.
- The frontend renders all filter options from backend metadata and applies the complete draft atomically, with structured validation and correct asynchronous result states.
- Backend tests, frontend tests, Storybook, builds, lint, and the OpenAPI contract all pass without regressing existing browse/search behavior.
