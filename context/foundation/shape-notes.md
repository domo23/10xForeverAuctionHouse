---
project: "10xForeverAuctionHouse"
context_type: greenfield
created: 2026-12-03
updated: 2026-12-03
checkpoint:
  current_phase: 8
  phases_completed: [1, 2, 3, 4, 5, 6, 7]
  gray_areas_resolved:
    - topic: "pain category"
      decision: "missing capability (alerts/filters); data trapped in the game; decision paralysis (is it a good price?)"
    - topic: "persona scope"
      decision: "a specific group (guild/traders); the author is the first and certain user"
  frs_drafted: 11
  product_type: web-app
  target_scale:
    users: medium
  timeline_budget:
    mvp_weeks: 4
    hard_deadline: 2026-12-31
    after_hours_only: true
  quality_check_status: accepted
---

# Shape notes — 10xForeverAuctionHouse

Seed idea: see `project-idea.md` (verbatim source).

## Vision & Problem Statement

Players can browse auction house data outside the game using existing applications, but those applications lack advanced functionality. They offer only simple filtering and no notifications for watched items. Finding items by stats, enchants, DPS, damage or armour requires manual market refreshes in the game, which cost time; when the player has no time to refresh, deals are missed.

Insight: web auction houses for other games offer much richer querying; the simplicity of the existing WoW Forever sites might be by design, and the author needs more advanced functionality.

## User & Persona

WoW Forever player who trades on the auction house (scope: guild/traders). The author is the first and certain user; other traders are expected to appreciate it. The moment: searching for specific items by statistics and enchants (stats, enchants, DPS, damage, armour), and missing a watched item appearing on the market.

## Access Control

Login with a Google account (OAuth) for the MVP. Flat user model — all logged-in users are equal, no roles. Browsing market data requires no login; creating a watchlist and receiving notifications require login.

## Success Criteria

### Primary
- First flow works end to end: user opens the site, sees the auction house dashboard (search bar at top, simple market analysis), searches for items or selects categories, logs in, and creates a watchlist after searching an item.
- Market data reflects Blizzard's approximately hourly refresh cadence; the application does not promise fresher data than the upstream source provides.
- User can filter equipment items by statistics and enchants.
- User can log in (Google) and create a watchlist of desired items.
- User receives live notification when a watchlisted item: occurs in the market; price drops below a given threshold; price rises above a given threshold; stock drops below a given quantity.
- User can check basic item statistics: stock, demand, average price, median price, sell per hour.

### Secondary
- User can act on market changes quickly: 90% of valid watchlist notifications are delivered within 2 minutes of the data refresh.

### Guardrails
- Market data freshness is bounded by Blizzard's approximately hourly publication cadence; freshness is measured from the upstream snapshot rather than from the application's fetch time.

## Timeline acknowledgment

Acknowledged on 2026-12-03: 4-week MVP requires sustained dedication; user accepted. User chose to keep all five pieces in scope (no scope-down moves).

## Functional Requirements

### Browsing & search
- FR-001: Visitor can browse auction house items on a dashboard. Priority: must-have
  > Socrates: Counter-argument considered: "a dashboard of all items is overwhelming without filters/search; search should be primary." Resolution: kept; search is the primary entry (search bar at top of dashboard).
- FR-002: Visitor can search items via a search bar and select by category. Priority: must-have
  > Socrates: Counter-argument considered: "categories need a game-specific taxonomy that costs time to build." Resolution: kept as written; cost to be checked during planning.
- FR-003: Visitor can filter equipment items by statistics and enchants. Priority: must-have
  > Socrates: Counter-argument considered: "stat/enchant data from the game may not be exposed by the data source." Resolution: kept as written; data availability is an open question.
- FR-004: Visitor can view basic item statistics (stock, demand, average price, median price, sell per hour). Priority: must-have
  > Socrates: No counter-argument; it stands as written.

### Authentication
- FR-005: User can log in with a Google account. Priority: must-have
  > Socrates: No counter-argument; it stands as written.

### Watchlist & notifications
- FR-006: Logged-in user can create a watchlist of items. Priority: must-have
  > Socrates: No counter-argument; it stands as written.
- FR-007: Logged-in user can set price and stock thresholds on watched items. Priority: must-have
  > Socrates: No counter-argument; it stands as written.
- FR-008: Logged-in user receives a live notification when a watched item occurs on the market. Priority: must-have
  > Socrates: No counter-argument; it stands as written.
- FR-009: Logged-in user receives a live notification when a watched item's price drops below a threshold. Priority: must-have
  > Socrates: No counter-argument; it stands as written.
- FR-010: Logged-in user receives a live notification when a watched item's price rises above a threshold. Priority: must-have
  > Socrates: No counter-argument; it stands as written.
- FR-011: Logged-in user receives a live notification when a watched item's stock drops below a given quantity. Priority: must-have
  > Socrates: Counter-argument considered: "stock-drop needs reliable per-item quantity tracking at a minute-level cadence." Resolution: removed the minute-level cadence assumption; tracking is evaluated on each available Blizzard refresh.

## User Stories

### US-01: Visitor finds an item from the dashboard

- **Given** a visitor on the auction house dashboard
- **When** they type an item name in the search bar or select a category
- **Then** they see matching items with market data from the latest available Blizzard refresh and simple market analysis

### US-02: Visitor filters equipment by stats and enchants

- **Given** a visitor viewing equipment items
- **When** they filter by statistics and enchants
- **Then** only equipment matching those statistics and enchants is shown

### US-03: Visitor checks basic item statistics

- **Given** a visitor viewing an item
- **When** they open its details
- **Then** they see stock, demand, average price, median price and sell per hour, and whether current price/stock is favorable compared with history

### US-04: User logs in and watches an item

- **Given** a visitor who has searched for an item
- **When** they log in with their Google account and add the item to a watchlist
- **Then** the item appears in their watchlist

### US-05: User is notified about a watched item

- **Given** a logged-in user watching an item with thresholds set
- **When** the item occurs on the market, its price drops below or rises above a threshold, or its stock drops below a given quantity
- **Then** the user receives a live notification in less than 10 seconds

## Business Logic

The app tells the user whether an item's current price/stock is favorable compared with its history.

(Restated by the user during the cross-check; earlier phrasing was "Is it worth buying or selling item".)

The application collects market data and, based on history, decides what the demand and stock for an item are. For example, it can compute the average stock for a given item and compare it with the current stock. Demand is judged from the average number of items bought per hour or per data fetch from the game server; demand is high if it is, for example, 2x greater than the average (the 2x factor is an example from the user, not yet a fixed threshold). More advanced algorithms are possible but are out of MVP scope (advanced analysis is a non-goal).

## Non-Functional Requirements

- Market data shown to the user comes from the latest available Blizzard refresh, which is approximately hourly.
- A watched-item event reaches the user live in less than 10 seconds.

## Non-Goals

- No advanced analysis at the start — MVP provides only basic item analysis.
- No subscription or paid services.
- No recipe integration and profit calculation.
- No integration with an in-game addon.
- Avoid building our own advanced demand/price prediction algorithms — keeps analysis basic.
- No multi-realm / multi-game support.
- No mobile app / native push.
- No guild/team shared watchlists (single-user watchlists only).
- No full accessibility (WCAG-AA) commitment in MVP.

## Open Questions (running)

1. **Secondary success criterion overlaps Primary** — "User receives notifications" duplicates the Primary notification criteria; clarify what the distinct nice-to-have is. Owner: user.
2. **"Demand" and "stocked enough" definitions** — Demand: average items bought per hour or per data fetch; high if e.g. 2x the average (example, threshold not fixed). "Stocked enough": compare current stock with historical average stock; threshold not pinned. Owner: user.
3. **US-01 resolved** — US-01..US-05 added; acceptance criteria sub-bullets (e.g. notification thresholds, "favorable" definition) still to be refined. Owner: user.
4. **Are item stats/enchants exposed by the game data source?** — Owner: user. Affects FR-003.
5. **Is reliable per-item quantity tracking on each hourly Blizzard refresh feasible?** — Owner: user. Affects FR-011.
6. **Business rule restated declaratively** — resolved; "demand" and "stocked enough" definitions remain open (see 2).

## Forward: tech-stack

- Authentication preference: Google OAuth login (user's original wording), kept out of the PRD to preserve stack openness.
- Live notification delivery channel (in-browser, no native push per Non-Goals) is a stack decision.
