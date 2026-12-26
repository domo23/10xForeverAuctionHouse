---
project: 10xForeverAuctionHouse
version: 1
status: draft
created: 2026-12-11
updated: 2026-12-26
prd_version: 1
main_goal: speed
top_blocker: external
milestone_id: first-watchlist-flow
milestone_seq: 1
milestone_status: open
---

# Roadmap: 10xForeverAuctionHouse

> Derived from `context/foundation/prd.md` + auto-researched codebase baseline.
> Edit-in-place; the next milestone continues this file. Archive only when an independent roadmap replaces it.
> Slices below are listed in dependency order. The "At a glance" table is the index.

## Milestone

**M-1: First watchlist flow** — Status: open

- **Intent:** Prove the shortest complete path from public auction-house discovery to a signed-in user's watchlist, while respecting Blizzard's hourly market-data refresh and the notification constraints that make the product useful.
- **Source materials:** `context/foundation/prd.md` (v1)
- **Done when:** every F-NN and S-NN below is `done`.
- **Scope anchors:** FR-001–FR-011, US-01–US-05

## Vision recap

Players can already browse WoW Forever auction-house data outside the game, but current tools lack advanced filtering and notifications. This product aims to make item discovery more useful by combining the latest approximately hourly Blizzard market refresh, basic price/stock analysis, personal watchlists, and live alerts when watched items change.

## North star

**S-04: User can sign in and add a searched item to a watchlist** — this is the validation milestone, meaning the smallest milestone that tests whether the product's central assumption holds: public discovery can become a personal monitoring workflow.

> The north star is the smallest end-to-end slice whose successful delivery would prove the product's central assumption; it is placed as early as prerequisites allow.

## At a glance

| ID | Change ID | Outcome (user can …) | Prerequisites | PRD refs | Status |
| --- | --- | --- | --- | --- | --- |
| F-01 | establish-market-data-freshness | (foundation) establish a minimal market-data path with hourly upstream-refresh verification | — | Non-Functional Requirements (freshness), FR-001 | done |
| F-02 | establish-authenticated-identity | (foundation) establish the minimal authenticated identity contract needed for personal watchlists | — | Access Control, FR-005 | ready |
| F-03 | verify-live-notification-delivery | (foundation) establish a verifiable in-browser event-delivery path for watched-item alerts | — | Non-Functional Requirements (live delivery), FR-008–FR-011 | ready |
| S-07 | enrich-market-items-with-metadata | see item names, categories, variants, and Umbral attribution joined onto market rows | F-01 | US-01, FR-002, FR-003 | done |
| S-01 | browse-and-search-market | browse, search, and select auction-house items with fresh basic market data | F-01, S-07 | US-01, FR-001, FR-002 | done |
| S-02 | filter-equipment-by-properties | filter equipment by statistics and enchants | S-01 | US-02, FR-003 | in-progress |
| S-03 | inspect-item-market-statistics | inspect an item's stock, demand, prices, sell rate, and favorable/unfavorable status | S-01 | US-03, FR-004 | proposed |
| S-04 | create-item-watchlist | sign in and add a searched item to a personal watchlist | S-01, F-02 | US-04, FR-005, FR-006 | proposed |
| S-05 | configure-watch-thresholds | configure price and stock thresholds for a watched item | S-04 | US-05, FR-007 | proposed |
| S-06 | receive-watched-item-alerts | receive live alerts when a watched item appears or crosses a price or stock threshold | S-05, F-03 | US-05, FR-008, FR-009, FR-010, FR-011 | proposed |

## Streams

Navigation aid — groups items that share a prerequisite chain. Canonical ordering still lives in the dependency graph below.

| Stream | Theme | Chain | Note |
| --- | --- | --- | --- |
| A | Market discovery | `F-01` → `S-07` → `S-01` → `S-02` | Keeps the data-source risk close to the first user-visible search path; `S-07` joins Blizzard rows with Umbral metadata so search by name and category is possible. |
| B | Item analysis | `S-03` | Joins the market-discovery stream at `S-01`; basic analysis remains intentionally narrow. |
| C | Watchlist workflow | `F-02` → `S-04` → `S-05` | Advances the north star as soon as public discovery and identity are available. |
| D | Live alerts | `F-03` → `S-06` | Joins the watchlist stream at `S-05`; delivery latency is verified separately. |

## Baseline

What's already in place in the codebase as of `2026-12-11` (auto-researched + user-confirmed). Foundations below assume these are present and do not re-scaffold them.

- **Frontend:** partial — React 19, TypeScript, and Vite are scaffolded in `frontend/`; no product flow is wired.
- **Backend / API:** partial — Spring Boot, Java 21, Maven, JPA, security, validation, and WebSocket dependencies are present; no user-facing API is wired.
- **Data:** partial — PostgreSQL/Supabase is selected and the PostgreSQL/JPA dependencies exist; no schema or migrations are present.
- **Auth:** partial — Supabase Auth with JWT validation is selected and resource-server dependencies exist; integration is not wired.
- **Deploy / infra:** present — Fly.io configuration, Dockerfile, and GitHub Actions deployment workflow are present.
- **Observability:** partial — Actuator health checks are present; no separate error tracking, metrics, or dashboards were found.

## Foundations

### F-01: Establish market-data freshness

- **Outcome:** (foundation) establish the smallest market-data contract and hourly upstream-refresh verification needed for user-facing discovery.
- **Change ID:** establish-market-data-freshness
- **PRD refs:** Non-Functional Requirements (freshness), FR-001
- **Unlocks:** S-07, S-01, S-02, S-03, and the freshness verification path for S-04.
- **Prerequisites:** —
- **Parallel with:** F-02, F-03
- **Blockers:** —
- **Unknowns:**
  - How should upstream cache headers and missing freshness timestamps be represented in the application? — Owner: team. Block: no.
- **Risk:** Blizzard auction endpoints are verified and expose listing quantities and prices, but observed cache headers can outlive the hourly publication cadence; the adapter must retain upstream metadata and distinguish source age from fetch age.
- **Note:** The Umbral adapter and `UmbralMetadataCacheService` are delivered here but intentionally not wired into the market response (impl-review F5); joining is owned by S-07.
- **Status:** done

### F-02: Establish authenticated identity

- **Outcome:** (foundation) establish the minimal third-party sign-in and identity contract that supports single-user watchlists.
- **Change ID:** establish-authenticated-identity
- **PRD refs:** Access Control, FR-005
- **Unlocks:** S-04 and the authenticated boundary for S-05 and S-06.
- **Prerequisites:** —
- **Parallel with:** F-01, F-03
- **Blockers:** —
- **Unknowns:** —
- **Risk:** Keeping identity minimal avoids building roles or account features before the north-star watchlist flow.
- **Status:** ready

### F-03: Verify live notification delivery

- **Outcome:** (foundation) establish a verifiable in-browser event-delivery path and latency check for watched-item alerts.
- **Change ID:** verify-live-notification-delivery
- **PRD refs:** Non-Functional Requirements (live delivery), FR-008, FR-009, FR-010, FR-011
- **Unlocks:** S-06 and its under-10-second verification path.
- **Prerequisites:** —
- **Parallel with:** F-01, F-02
- **Blockers:** —
- **Unknowns:** —
- **Risk:** Proving delivery separately prevents the final alert slice from hiding a transport-latency failure.
- **Status:** ready

## Slices

### S-07: Enrich market items with metadata

- **Outcome:** market rows are joined with cached Umbral item metadata (name, category, variants/bonus properties), with unresolved IDs preserved and the required Umbral attribution and item link attached, so downstream slices can search by name and category.
- **Change ID:** enrich-market-items-with-metadata
- **PRD refs:** US-01, FR-002, FR-003
- **Prerequisites:** F-01
- **Parallel with:** F-02, F-03
- **Blockers:** —
- **Unknowns:**
  - What category taxonomy does Umbral expose, and is a bulk/provider-supported path available for the item volume? — Owner: team. Block: no.
  - What expiry/retry policy applies to cached unresolved metadata (currently cached with no TTL)? — Owner: team. Block: no.
- **Risk:** The existing `UmbralMetadataCacheService` is unwired, performs one provider call per key, and caches failures indefinitely; it must be made bulk-friendly and refreshable without discarding market rows when metadata fails or Umbral rate limits apply.
- **Status:** done

### S-01: Browse and search the market

- **Outcome:** user can browse auction-house items (with names and categories from S-07), search by name, select a category, and see fresh basic market data.
- **Change ID:** browse-and-search-market
- **PRD refs:** US-01, FR-001, FR-002, Non-Functional Requirements (freshness)
- **Prerequisites:** F-01, S-07
- **Parallel with:** —
- **Blockers:** —
- **Unknowns:**
  - What category taxonomy is available from the selected data source? — Owner: user. Block: no. (Item-metadata join is delivered by S-07.)
- **Risk:** This is the first public vertical slice, but it cannot be planned responsibly until the external data path is confirmed.
- **Status:** done

### S-02: Filter equipment by properties

- **Outcome:** user can filter equipment items by available statistics and enchants.
- **Change ID:** filter-equipment-by-properties
- **PRD refs:** US-02, FR-003
- **Prerequisites:** S-01
- **Parallel with:** S-03, S-04
- **Blockers:** —
- **Unknowns:**
  - Are the required equipment statistics and enchants exposed consistently by the selected data source (Umbral variant/tooltip data joined in S-07)? — Owner: user. Block: yes.
- **Risk:** This slice is valuable only if the external data contains the requested properties; otherwise planning would invent a filter contract.
- **Status:** in-progress

### S-03: Inspect item market statistics

- **Outcome:** user can open an item and see stock, demand, average price, median price, sell per hour, and a basic favorable/unfavorable comparison with history.
- **Change ID:** inspect-item-market-statistics
- **PRD refs:** US-03, FR-004
- **Prerequisites:** S-01
- **Parallel with:** S-02, S-04
- **Blockers:** —
- **Unknowns:**
  - What concrete threshold defines demand and favorable stock/price status? — Owner: user. Block: yes.
- **Risk:** The view can ship simply, but its labels must not imply a business rule the PRD has not chosen.
- **Status:** proposed

### S-04: Create an item watchlist

- **Outcome:** user can sign in after searching and add the selected item to a personal watchlist.
- **Change ID:** create-item-watchlist
- **PRD refs:** US-04, FR-005, FR-006
- **Prerequisites:** S-01, F-02
- **Parallel with:** S-02, S-03
- **Blockers:** —
- **Unknowns:** —
- **Risk:** This is the north star and should be attempted as soon as the public discovery and minimal identity contracts are available.
- **Status:** proposed

### S-05: Configure watch thresholds

- **Outcome:** user can configure price and stock thresholds for a watched item.
- **Change ID:** configure-watch-thresholds
- **PRD refs:** US-05, FR-007
- **Prerequisites:** S-04
- **Parallel with:** —
- **Blockers:** —
- **Unknowns:**
  - Which threshold combinations and boundary semantics are required for the MVP? — Owner: user. Block: yes.
- **Risk:** Threshold setup should remain a focused extension of the watchlist rather than becoming a general preferences system.
- **Status:** proposed

### S-06: Receive watched-item alerts

- **Outcome:** user can receive a live notification when a watched item appears or crosses a configured price or stock threshold.
- **Change ID:** receive-watched-item-alerts
- **PRD refs:** US-05, FR-008, FR-009, FR-010, FR-011, Non-Functional Requirements (live delivery)
- **Prerequisites:** S-05, F-03
- **Parallel with:** —
- **Blockers:** Reliable per-item quantity tracking depends on external data feasibility.
- **Unknowns:**
  - What event deduplication and repeat-notification behavior is expected? — Owner: user. Block: no.
  - Can the selected data source support the stock-drop event reliably at the required cadence? — Owner: user. Block: yes.
- **Risk:** This is the highest integration-risk user slice because it combines refresh cadence, threshold evaluation, and live delivery.
- **Status:** proposed

## Backlog Handoff

| Roadmap ID | Change ID | Suggested issue title | Ready for `/10x-plan` | Notes |
| --- | --- | --- | --- | --- |
| F-01 | establish-market-data-freshness | Establish market-data freshness path | yes | Implemented and impl-reviewed; Umbral cache service intentionally left unwired for S-07. |
| F-02 | establish-authenticated-identity | Establish authenticated identity for watchlists | yes | Run `/10x-plan establish-authenticated-identity`. |
| F-03 | verify-live-notification-delivery | Verify live notification delivery | yes | Run `/10x-plan verify-live-notification-delivery`. |
| S-07 | enrich-market-items-with-metadata | Join market rows with Umbral item metadata | yes | Depends only on F-01 (implemented); run `/10x-new-plan enrich-market-items-with-metadata`. |
| S-01 | browse-and-search-market | Build the public market browse and search flow | no | Depends on F-01 and S-07. |
| S-02 | filter-equipment-by-properties | Add equipment stat and enchant filters | no | Depends on S-01 (and S-07 metadata) and data availability. |
| S-03 | inspect-item-market-statistics | Add item market statistics | no | Depends on S-01 and a chosen business rule. |
| S-04 | create-item-watchlist | Add sign-in and personal item watchlists | no | North star; depends on S-01 and F-02. |
| S-05 | configure-watch-thresholds | Add watched-item price and stock thresholds | no | Depends on S-04 and threshold decisions. |
| S-06 | receive-watched-item-alerts | Deliver live watched-item alerts | no | Depends on S-05, F-03, and stock tracking feasibility. |

## Open Roadmap Questions

1. **Secondary success criterion overlaps Primary** — the current 90% within 2 minutes wording needs confirmation. Owner: user. Block: roadmap-wide.
2. **"Stocked enough" threshold** — define the comparison with historical average stock and the demand threshold. Owner: user. Block: S-03.
3. **Acceptance criteria for US-01..US-05** — refine notification thresholds and the definition of favorable. Owner: user. Block: S-03, S-05, S-06.
4. **Are item stats/enchants exposed by the game data source?** — Owner: user. Block: S-02.
5. **target_scale.qps** — capture the expected request rate. Owner: user. Block: roadmap-wide.
6. **target_scale.data_volume** — capture the expected stored market-data volume. Owner: user. Block: roadmap-wide.

## Parked

- **Advanced analysis and prediction** — parked because the MVP provides only basic item analysis.
- **Subscriptions, paid services, recipe/profit features, addon integration, multi-realm/game support** — parked because they are explicit PRD non-goals.
- **Mobile app, native push, shared guild watchlists, and full WCAG-AA commitment** — parked because they are explicit PRD non-goals.

## Milestone History

(Empty on the first milestone.)

## Done

(Empty on first generation. `/10x-archive` appends entries here.)
- **F-01: (foundation) establish the smallest market-data contract and hourly upstream-refresh verification needed for user-facing discovery.** — Archived 2026-12-21 → `context/archive/2026-12-11-establish-market-data-freshness/`. Lesson: —.
- **S-01: user can browse auction-house items (with names and categories from S-07), search by name, select a category, and see fresh basic market data.** — Archived 2026-12-25 → `context/archive/2026-12-25-browse-and-search-market/`. Lesson: —.
- **S-07: market rows are joined with cached Umbral item metadata (name, category, variants/bonus properties), with unresolved IDs preserved and the required Umbral attribution and item link attached, so downstream slices can search by name and category.** — Archived 2026-12-22 → `context/archive/2026-12-21-enrich-market-items-with-metadata/`. Lesson: —.
