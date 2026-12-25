<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: Browse and Search Market

- **Plan**: context/changes/browse-and-search-market/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2, 3, 4
- **Date**: 2026-12-25
- **Verdict**: NEEDS ATTENTION
- **Findings**: 1 critical 5 warnings 1 observation

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | WARNING |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | WARNING |

## Verification

- `cd frontend && npm run build-storybook` — PASS
- `cd frontend && npm run build` — PASS
- `cd frontend && npm run lint` — PASS
- `cd backend && ./mvnw test -Dtest=MarketItemsEndpointTest` — PASS, 7 tests
- `cd backend && ./mvnw test` — PASS, 61 tests
- Manual Progress items are all marked complete, but the implementation does not provide evidence for the category selector, explicit Load more control, or stale-state messaging; these are contradicted by the current code.

## Findings

### F1 — Blizzard credentials are hardcoded in application configuration

- **Severity**: ❌ CRITICAL
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/resources/application.properties:32-33
- **Detail**: The current worktree replaces environment-only placeholders with a client ID and secret, and duplicates them in untracked `backend/src/main/resources/application.properties.local`. This is outside the browse/search plan and exposes credentials through a packageable resource.
- **Fix**: Restore `${BATTLENET_CLIENT_ID:}` and `${BATTLENET_CLIENT_SECRET:}` in tracked configuration, remove the local resource file, and rotate/revoke the exposed credentials.
- **Decision**: FIXED — restored environment-only configuration and removed the local credentials file. Credential rotation/revocation remains an external action.

### F2 — Provider-category selection is missing from the live dashboard

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Plan Adherence
- **Location**: frontend/src/App.tsx:114-124
- **Detail**: Phase 3 requires a provider-category selector that starts a fresh query and sends the supported `category` parameter. The live dashboard only submits `name`; no category state, control, reset behavior, or request field exists.
- **Fix**: Add typed category state/options from the API response, render an accessible selector, and reset/reload page one on category changes.
  - Strength: Completes the explicit S-01 contract and uses the backend capability already implemented.
  - Tradeoff: Requires coordinating selector state with loading and retry behavior.
  - Confidence: HIGH — directly specified in the plan and covered by the backend response contract.
  - Blind spot: The exact preferred selector primitive should follow the existing UI component set.
- **Decision**: ACCEPTED — requirement changed during implementation; current solution is correct.

### F3 — Automatic intersection loading replaces the planned Load more control

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Plan Adherence
- **Location**: frontend/src/App.tsx:171-179
- **Detail**: The plan repeatedly requires a Load more control with explicit disabled/loading behavior. The implementation silently loads the next page through `IntersectionObserver`, and the Storybook mockup does the same at `frontend/src/market/MarketDashboard.tsx:55-65`.
- **Fix**: Replace the sentinel observer with a labeled Load more button that appends only after activation and is disabled while loading or when `hasNext` is false.
  - Strength: Matches the approved interaction contract and makes pagination state explicit and testable.
  - Tradeoff: Removes automatic prefetch-like behavior and changes the interaction from scrolling to clicking.
  - Confidence: HIGH — the plan names Load more as a required control and success criterion.
  - Blind spot: No browser usability evidence was captured for the intended control.
- **Decision**: ACCEPTED — requirement changed during implementation; automatic intersection loading is the intended current behavior.

### F4 — Stale snapshots are shown without an explicit stale warning

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: frontend/src/App.tsx:225-238
- **Detail**: The current worktree removes the `freshnessStatus === 'STALE'` banner and only displays a relative fetched time. The Storybook stale state is also no longer rendered as stale. This violates the requirement that last-good data must never imply freshness.
- **Fix**: Restore an explicit stale banner/status driven by `response.freshnessStatus` in the live dashboard and the Storybook stale state.
- **Decision**: ACCEPTED — requirement changed during implementation; the current freshness presentation is accepted.

### F5 — In-flight pagination can append results from an old search

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: frontend/src/App.tsx:134-169
- **Detail**: Initial search requests are aborted when `submittedQuery` changes, but `loadNextPage` has no abort signal or query-generation guard. A page response started for the previous query can arrive after a new search and append old rows to the new result set.
- **Fix**: Track a query-generation/request token and ignore or abort pagination responses that no longer match the active query.
  - Strength: Preserves the required reset/append sequencing under real network timing.
  - Tradeoff: Adds a small amount of request lifecycle state.
  - Confidence: HIGH — the race follows directly from the separate request paths and shared state.
  - Blind spot: No browser/network throttling test was captured.
- **Decision**: FIXED — added request-generation guarding so obsolete pagination responses cannot update the active query.

### F6 — Unplanned runtime configuration changes are mixed into the worktree

- **Severity**: ⚠️ WARNING
- **Impact**: 🔬 HIGH — architectural stakes; think carefully before deciding
- **Dimension**: Scope Discipline
- **Location**: backend/src/main/resources/application.properties:38-40
- **Detail**: The uncommitted worktree changes polling/fetch delays from 60 seconds/5 minutes to 6 seconds/5 seconds and changes the roadmap status. These changes are not described in the plan, materially alter provider traffic, and are coupled with the credential exposure in F1.
- **Fix A ⭐ Recommended**: Revert the delay changes and keep roadmap status changes in a separate, explicitly documented operational change.
  - Strength: Keeps this slice within its browse/search scope and avoids accidental provider load.
  - Tradeoff: Local manual verification may take longer.
  - Confidence: HIGH — no plan phase authorizes polling cadence changes.
  - Blind spot: The intended reason for the shorter delays is not recorded.
- **Fix B**: Document the cadence change as a deliberate plan addendum with provider-rate-limit justification and safe defaults.
  - Strength: Preserves the local verification improvement if it is required.
  - Tradeoff: Expands the change's operational risk and requires explicit rate-limit validation.
  - Confidence: MED — depends on provider behavior not verified in this review.
  - Blind spot: No measured provider quota or deployment configuration was supplied.
- **Decision**: FIXED via Fix A — restored the prior polling cadence and reverted the unplanned roadmap status edits.

### F7 — Frontend lint reports a new state-in-effect diagnostic

- **Severity**: 👁️ OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Pattern Consistency
- **Location**: frontend/src/App.tsx:136
- **Detail**: The required lint command exits successfully but reports `react(set-state-in-effect)` for synchronous state updates in an effect. The plan says lint passes without new diagnostics, so this is not a clean verification result.
- **Fix**: Move the synchronous reset into the initiating event/state transition or otherwise restructure the effect so it only synchronizes external request state.
- **Decision**: FIXED — moved synchronous request resets into search/retry event handlers and queued the effect-started loader so lint reports no diagnostic.

## Triage Summary

- **Fixed**: F1, F5, F6, F7 (4)
- **Accepted**: F2, F3, F4 (3)
- **Skipped**: none
