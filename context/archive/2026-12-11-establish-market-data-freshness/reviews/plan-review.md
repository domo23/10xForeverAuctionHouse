<!-- PLAN-REVIEW-REPORT -->
# Plan Review: Establish Market Data Freshness

- **Plan**: context/changes/establish-market-data-freshness/plan.md
- **Mode**: Quick (document-only)
- **Date**: 2026-12-16
- **Verdict**: SOUND (after fixes; REVISE before triage)
- **Findings**: 2 critical, 2 warnings, 0 observations — all fixed during triage

## Verdicts (pre-triage)

| Dimension | Verdict |
|-----------|---------|
| End-State Alignment | PASS |
| Lean Execution | PASS |
| Architectural Fitness | PASS |
| Blind Spots | FAIL |
| Plan Completeness | WARNING |

## Grounding
7/7 paths ✓ (backend/pom.xml, AuctionHouseApplication.java, application.properties, api-spec.yaml:384-458, roadmap.md:42-47,78-90, fly.toml:9-21, docs/deployment-operations.md:31-33), 2/2 symbols ✓ (ddl-auto=none, SecurityConfig.authorizeHttpRequests), brief↔plan ✓

## Findings

### F1 — Public endpoint contradicts existing SecurityConfig default

- **Severity**: ❌ CRITICAL
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Blind Spots
- **Location**: Phase 3 — "Public market controller and error mapping"
- **Detail**: `SecurityConfig.java:18` requires auth for all `/api/**` routes; Phase 3 promised a public endpoint without listing `SecurityConfig.java` as a file to change.
- **Fix**: Add `SecurityConfig.java` to Phase 3.2's file list with an explicit `permitAll` matcher for the new route ahead of the `/api/**` catch-all.
- **Decision**: FIXED (applied to plan)

### F2 — Scheduler enablement never mentioned

- **Severity**: ❌ CRITICAL
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Blind Spots
- **Location**: Phase 2 — "Discovery and refresh orchestration"
- **Detail**: No class has `@EnableScheduling`; without it `@Scheduled` methods never fire, silently breaking the minute-level probe.
- **Fix**: Add `@EnableScheduling` to Phase 2.2's file list.
- **Decision**: FIXED (applied to plan)

### F3 — Migration tool/dependency promised but not scheduled as a file change

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Completeness
- **Location**: Migration Notes / Phase 2.1
- **Detail**: Migration Notes promises a migration tool/dependency; Phase 2.1's file list omitted `backend/pom.xml`.
- **Fix**: Add `backend/pom.xml` to Phase 2.1's file list, naming Flyway as the chosen tool.
- **Decision**: FIXED (applied to plan; Flyway selected)

### F4 — Supabase transaction-mode pooler may not support migration tooling

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Blind Spots
- **Location**: Phase 2.1 — "Database migration and persistence model"
- **Detail**: The configured Supabase datasource is a transaction-mode pooler (port 6543), which doesn't support the session-level advisory locks Flyway uses to serialize migrations.
- **Fix A ⭐ Recommended**: Run Flyway over a separate direct (non-pooled, port 5432) connection string; keep the pooled URL for runtime JPA traffic.
- **Fix B**: Keep the pooled URL and disable Flyway's locking mechanism.
- **Decision**: FIXED (applied Fix A — direct connection for Flyway, pooled URL retained for runtime JPA)

## Triage Summary

Fixed: F1, F2, F3, F4 (4)
Skipped / Accepted / Dismissed: none

► Verdict after fixes: SOUND
