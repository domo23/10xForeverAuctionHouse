<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: Enrich Market Items with Metadata

- **Plan**: context/changes/enrich-market-items-with-metadata/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2, 3, 4
- **Date**: 2026-12-22
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 4 warnings, 3 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | PASS |

Automated criteria re-run: ItemVariantJdbcRepositoryTest 3, UmbralTooltipParserTest 9, UmbralMetadataFetchServiceTest 7, MarketIngestionIntegrationTest 10, MarketItemsEndpointTest 4, full suite 57 — all green. All manual rows are checked and carry observable evidence (live endpoint call, SQL join, fetcher run).

## Findings

### F1 — Unbounded 429 pause and retry loop in the fetcher

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/x10/auction_house/market/service/UmbralMetadataFetchService.java:135-170
- **Detail**: The 429 branch is a `while(true)` with no retry cap, and `Retry-After` is parsed with no upper bound (`Retry-After: 999999999` blocks the scheduler thread effectively forever). The `running` flag then stays true, so no later run can start. A permanently throttled upstream spins forever.
- **Fix**: Cap the pause (e.g. 5 min) and the number of 429 retries per pair; on exceeding the cap, end the run (state stays unwritten, so the pair is reselected next run).
- **Decision**: FIXED — pause capped at 5 min, run aborts after 5 consecutive 429s for one pair (test added)

### F2 — Parse failures and persistent 4xx are retried every run

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: UmbralMetadataFetchService.java:118-158; ItemVariantJdbcRepository.java (findPendingPairs); UmbralTooltipParser.java (Integer.valueOf)
- **Detail**: A tooltip that makes the parser throw (`NumberFormatException`, `IllegalArgumentException`) or a 401/403 writes no state, so the pair is reselected every 60 s and burns rate budget forever. The plan only allows no-state for 5xx/timeouts/I-O.
- **Fix A ⭐ Recommended**: Record `FAILED` for parse errors (a deterministic failure) and leave 5xx/timeouts/401/403 unrecorded.
  - Strength: Matches the plan's "permanent failure is recorded once" rule; stops poison pairs.
  - Tradeoff: A parser bug fixed later requires clearing those FAILED rows manually.
  - Confidence: HIGH — parse failure on the same body is deterministic.
  - Blind spot: How many real tooltips currently fail to parse is unknown.
- **Fix B**: Leave as is and log parse failures at WARN once per pair.
  - Strength: Zero behavior change; plan-literal.
  - Tradeoff: Poison pairs keep consuming requests every run.
  - Confidence: MED — depends on how rare they are.
  - Blind spot: No measurement of poison-pair count.
- **Decision**: FIXED via Fix A — parser exceptions record FAILED (test added); 5xx/timeouts/401/403 stay unrecorded

### F3 — `bonusIdOf` can fail the whole ingest and floods logs

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/x10/auction_house/market/provider/blizzard/HttpBlizzardAuctionProvider.java:128-135
- **Detail**: `Math.toIntExact` throws for a bonus above `Integer.MAX_VALUE`, and a null list element causes an NPE; either aborts the whole snapshot. Separately, a `log.warn` per multi-bonus auction can emit up to 200k lines per poll if multi-bonus lists ever appear (never seen in data).
- **Fix**: Return 0 for null/out-of-range values, and log one aggregated warning per ingest instead of per auction.
- **Decision**: FIXED — bonusIdOf returns 0 for null/out-of-range; one aggregated warning per ingest (tests added)

### F4 — Public endpoint allows unbounded `page` and a COUNT on every request

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: MarketItemsController.java:30; MarketItemsQueryService.java:41-43; SecurityConfig.java:20
- **Detail**: `/api/market/items` is unauthenticated; `page=2147483647&size=200` yields a huge OFFSET, and each call runs `count(*)` over up to ~200k rows. Cheap per call, but a free repeatable heavy query path. The plan accepts the plain COUNT for a testing endpoint but does not bound `page`.
- **Fix A ⭐ Recommended**: Add `@Max` on `page` (or short-circuit to an empty page when `page * size >= total` before the page query).
  - Strength: One-line validation closes the cheap DoS; keeps the contract (past-the-end returns empty list).
  - Tradeoff: Does not remove the COUNT cost.
  - Confidence: HIGH — trivial and covered by the existing pagination test.
  - Blind spot: No rate limiting exists at the app level either.
- **Fix B**: Accept as a testing endpoint (S-01 replaces it).
  - Strength: No work; endpoint is explicitly temporary.
  - Tradeoff: Leaves a public heavy query until S-01.
  - Confidence: MED — depends on deployment exposure.
  - Blind spot: Fly.io-level limits not checked.
- **Decision**: ACCEPTED — testing endpoint, replaced by S-01; unbounded page and per-request COUNT tolerated until then

### F5 — Variant row keyed from the response body, not the requested pair

- **Severity**: 👁 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: UmbralTooltipParser.java:140-143; UmbralMetadataFetchService.java:121-127
- **Detail**: `upsertVariant` writes under the `bkey` found in the tooltip body while `recordState` uses the requested pair. Umbral echoes the requested bkey today, so this is only a risk if it ever returns a blank/different key, which would write a variant over the base row `(item, 0)`.
- **Fix**: Pass the requested bonus ID into `parse` (or reject a response whose key differs from the request).
- **Decision**: SKIPPED

### F6 — `stat_types` ids allocated as MAX(id)+1 into a SMALLINT

- **Severity**: 👁 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: backend/src/main/java/com/x10/auction_house/market/persistence/ItemVariantJdbcRepository.java:66-70
- **Detail**: Two concurrent writers would collide on the primary key (`ON CONFLICT (code)` does not cover it). Safe today because the `running` flag serialises the only writer; the SMALLINT limit is 32767.
- **Fix**: Use an identity column/sequence when `stat_types` next changes.
- **Decision**: SKIPPED

### F7 — Documented deviations from the plan's endpoint wording

- **Severity**: 👁 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Adherence
- **Location**: MarketItemsQueryService.java:41-57; MarketItemsResponse.java (Category)
- **Detail**: The plan said a SQL `LEFT JOIN … COALESCE` and category "labels"; the implementation pages in SQL, loads exact and base variants in one batched `findVariants`, falls back in Java, and exposes a single `label`. Functionally equivalent, no N+1. Small extras not in the plan: 30 s read timeout on the Umbral client, `requestsPerMinute > 0` validation, `fetch.initial-delay-ms`/`delay-ms` properties.
- **Fix**: Record the deviations as a plan addendum so later reviews use the actual design as ground truth.
- **Decision**: SKIPPED
