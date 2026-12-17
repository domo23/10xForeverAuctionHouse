<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: Establish Market Data Freshness

- **Plan**: context/changes/establish-market-data-freshness/plan.md
- **Scope**: Full plan (completed phases only; Phase 3 has unchecked manual items, its code was read for context)
- **Reviewed phases**: 1, 2, 4
- **Date**: 2026-12-17
- **Verdict**: REJECTED
- **Findings**: 2 critical, 2 warnings, 2 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | FAIL |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | FAIL |

## Findings

### F1 — Shared validators for two different endpoints defeat conditional probing

- **Severity**: ❌ CRITICAL
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Plan Adherence
- **Location**: backend/src/main/java/com/x10/auction_house/market/service/MarketIngestionService.java:51-52; MarketSnapshotPersistenceService.java:~98-115,~125
- **Detail**: One ETag/Last-Modified pair per house is sent to both the auctions and the `/commodities` endpoints, and only the auctions response headers are stored (firstTimestamps prefers auctions metadata). The commodities endpoint has its own validators, so it will normally return 200 each minute. That means a full commodity download every tick and a CHANGED outcome (a new full snapshot copying the unchanged side) every minute. This contradicts the plan: "full response bodies must only be downloaded after a conditional request indicates a change", and "304 produces no new snapshot".
- **Fix**: Persist and send validators separately per endpoint (e.g. auction_etag/auction_last_modified and commodity_etag/commodity_last_modified via a new migration), and take the snapshot source time from the endpoint that changed.
  - Strength: Restores the intended 304 behaviour for each endpoint independently.
  - Tradeoff: Schema migration plus entity/service changes.
  - Confidence: MED — based on code reading and the documented separate routes; not verified live.
  - Blind spot: Blizzard may return identical validators for both routes.
- **Decision**: FIXED via Fix now (V2 migration; per-endpoint validators; source time from changed endpoint)

### F2 — Checked success criteria have no matching tests

- **Severity**: ❌ CRITICAL
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Success Criteria
- **Location**: backend/src/test/java/com/x10/auction_house/market/
- **Detail**: Items 2.2, 2.3, 2.4, 3.1, 3.2 and 4.2 are marked [x], but the market tests are only FreshnessClassifierTest, RefreshAttemptEntityTest, BlizzardFetchResultTest and the Blizzard/Umbral HTTP fixture tests. There are no ingestion/scheduler, repository, restart-reload, MVC or security tests. `./mvnw test` also fails here (13 run, 2 errors): AuctionHouseApplicationTests.contextLoads cannot connect to PostgreSQL (Flyway), and a stale com.example test class exists in target/. This may be environmental, but the plan itself lists no DB-free test setup.
- **Fix**: Add the missing service, repository (Testcontainers/docker-compose PostgreSQL), MVC and security tests, and give contextLoads a DB-independent configuration.
  - Strength: Makes the F1 and 304/last-good behaviour provable.
  - Tradeoff: Largest piece of work in this review.
  - Confidence: HIGH — test tree listed directly.
  - Blind spot: Tests may live elsewhere in an uncommitted state.
- **Decision**: FIXED via Fix now (embedded-PostgreSQL ingestion + MVC/security tests; contextLoads uses embedded PG; 24 tests pass)

### F3 — Manual verification marked done without evidence

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: plan.md Progress 4.4, 4.5; verification.md
- **Detail**: 4.4 and 4.5 (live multi-cycle probe, all houses reported) are [x], but verification.md contains only a procedure and an empty results table. 3.4/3.5 remain unchecked while change.md is `implemented`.
- **Fix**: Uncheck 4.4/4.5 until the table is populated, or fill it with real evidence; resolve 3.4/3.5 before keeping status `implemented`.
- **Decision**: SKIPPED

### F4 — Discovery failures swallowed; raw exception messages persisted

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: MarketIngestionService.java:40-44, 58-59; HttpBlizzardAuctionProvider.java (exception.getMessage() in failures)
- **Detail**: `discover()` failure is silently ignored (no log, no attempt record, no operational state), contrary to the observability requirement. Raw `exception.getMessage()` is stored as the attempt error, while the plan asks for a "classification safe for logs".
- **Fix**: Log and record discovery failures; store only error codes plus sanitized/truncated messages.
- **Decision**: FIXED via Fix now (discovery failures logged; error messages truncated to 200 chars; exception class name instead of message)

### F5 — Umbral metadata cache service is not wired in

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Adherence
- **Location**: backend/src/main/java/com/x10/auction_house/market/service/UmbralMetadataCacheService.java
- **Detail**: Nothing references it; the API does not expose item metadata or attribution. Plan only requires it to be "available", so acceptable if a downstream slice consumes it.
- **Fix**: Note in the plan that consumption is deferred.
- **Decision**: SKIPPED

### F6 — Unbounded snapshot growth and unpaginated response

- **Severity**: 💡 OBSERVATION
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: V1__create_market_schema.sql; MarketSnapshotQueryService.java:36-56
- **Detail**: Every snapshot stores full row sets with no retention, and the endpoint returns all rows in one response. The plan defers retention, and the response shape follows api-spec.yaml, but both will grow costly (especially with F1).
- **Fix**: Track a retention policy and response size limits as a follow-up.
- **Decision**: SKIPPED
