# Browse and Search Market — Plan Brief

> Full plan: `context/changes/browse-and-search-market/plan.md`

## What & Why

This plan turns the static auction-house dashboard into a live public market browser. Visitors can search item names, choose provider categories, inspect current snapshot data, and load more results ordered by lowest buyout without signing in. Prices are shown in WoW's gold/silver/copper notation instead of raw copper.

## Starting Point

The React dashboard currently renders hard-coded rows, metrics, and placeholder controls. The backend already exposes public paginated market data with metadata and price fields, and prior foundation work established last-good snapshot and source-freshness semantics.

## Desired End State

The dashboard requests the configured default market and renders real rows. Search, category selection, and Load more update the results predictably; copper prices are rendered as values such as `1g 23s 90c`; stale source data, empty results, and request failures are visible and differentiated.

Historical analysis, equipment-property filtering, authentication, watchlists, and notifications remain separate roadmap slices.

## Key Decisions Made

| Decision | Choice | Why | Source |
| --- | --- | --- | --- |
| Analysis scope | Snapshot data only | Historical aggregates belong to S-03 and are not required for public discovery. | Plan |
| Search matching | Case-insensitive name contains | Supports the discovery flow without requiring exact item names. | Plan |
| Categories | Provider categories | S-07 already joins provider metadata and the roadmap requires category selection. | Research / Plan |
| Ordering | Lowest buyout first | Matches the chosen market-browsing priority. | Plan |
| Price display | Gold/silver/copper notation | Converts backend copper into the familiar in-game format without changing the API value. | Plan |
| Pagination | Load more | Preserves the bounded backend page contract while keeping browsing continuous. | Plan |
| Stale/failure state | Last-good data plus freshness banner | Retains useful browsing while making source age explicit. | Research / Plan |
| Market selection | Configured default identifiers in frontend configuration | Avoids expanding S-01 into multi-market configuration while matching the existing endpoint contract. | Plan |
| Testing | Backend contract tests plus frontend build/lint/manual checks | Fits current tooling and targets the highest-risk integration boundary. | Plan |

## Scope

**In scope:**

- Storybook market mockup with typed local fixtures and reviewable interaction/error states.
- Public market-items query contract for name and provider category.
- Lowest-buyout ordering and load-more pagination metadata.
- Configured default market identifiers.
- Current snapshot rows, provider categories, source freshness, and refresh/request error states.
- Gold/silver/copper price formatting for displayed bid and buyout values.
- Live dashboard wiring and focused backend endpoint tests.

**Out of scope:**

- Historical demand, average/median price, sell-per-hour, or favorable/unfavorable analysis.
- Equipment statistic/enchant filters.
- User-selectable markets, authentication, watchlists, notifications, routing, and new test-runner setup.

## Architecture / Approach

The first phase adds a Storybook-only market dashboard backed by typed local fixtures, including the approved interaction, error, freshness, and price-display states. After that visual contract is reviewed, the existing public market-items endpoint becomes the integration boundary; the backend returns rows plus pagination, category, and freshness metadata, and a typed frontend API module replaces fixtures while preserving the Storybook behavior.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Storybook market mockup | Reviewable market browser UI, fixtures, states, and copper price formatting | Storybook setup adds frontend tooling before live integration |
| 2. Public browse/search contract | Backend query behavior, response metadata, and endpoint tests | Existing endpoint is marked as a testing path and may need careful compatibility handling |
| 3. Live dashboard wiring | Searchable, category-aware dashboard with Load more and explicit states | Client state transitions could duplicate or clear rows |
| 4. Vertical-slice verification | Automated checks and manual proof of the public flow | Upstream freshness/error cases need realistic verification |

**Prerequisites:** F-01 market-data freshness and S-07 metadata enrichment are complete; backend configured market values are available.

**Estimated effort:** ~3–4 focused implementation sessions across 4 phases.

## Open Risks & Assumptions

- Provider category values are available through the enriched market metadata path and can be exposed for selection without inventing a separate taxonomy.
- Existing last-good snapshot/freshness fields can be carried through the public response without a schema migration.
- The MVP's unknown QPS/data-volume targets do not require client caching or a different pagination strategy.
- The current public endpoint can be evolved compatibly for the frontend rather than replaced.

## Success Criteria (Summary)

- A visitor can browse live market rows, search partial names, choose a provider category, and load more results ordered by lowest buyout.
- Displayed prices use correct gold/silver/copper denominations, including mixed values such as `1g 23s 90c`.
- Stale data and refresh/request failures are explicit while already loaded usable rows remain available where applicable.
- Backend tests and frontend build/lint pass, with the end-to-end public flow manually verified without authentication.
