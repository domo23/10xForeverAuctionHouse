<!-- PLAN-REVIEW-REPORT -->
# Plan Review: Data analysis and optimisation

- **Plan**: context/changes/data-analysis-and-optimisation/plan.md
- **Mode**: Deep
- **Date**: 2026-12-19
- **Verdict**: REVISE → SOUND after fixes
- **Findings**: 2 critical, 3 warnings, 1 observation

## Grounding
Paths ✓, symbols ✓, brief↔plan ✓, Progress↔Phase ✓

## Findings

### F1 — Phase 2 breaks API before Phase 3 contract change
- **Severity**: ❌ CRITICAL · **Impact**: 🔎 MEDIUM · **Dimension**: Architectural Fitness
- **Fix**: Move API response contract into Phase 2.
- **Decision**: FIXED

### F2 — Rollback contradicts destructive V5
- **Severity**: ❌ CRITICAL · **Impact**: 🔎 MEDIUM · **Dimension**: Blind Spots
- **Fix**: Keep recreate-old-tables SQL with V5; rollback via forward migration.
- **Decision**: FIXED

### F3 — Phase 1 CHANGED path needs entity, plan specifies projection only
- **Severity**: ⚠️ WARNING · **Impact**: 🔎 MEDIUM · **Dimension**: Plan Completeness
- **Fix**: Separate no-graph entity lookup for CHANGED until Phase 3.
- **Decision**: FIXED

### F4 — Hibernate Statistics guard is vacuous after JDBC move
- **Severity**: ⚠️ WARNING · **Impact**: 🔎 MEDIUM · **Dimension**: Blind Spots
- **Fix**: SQL capture at DataSource level from Phase 1.
- **Decision**: FIXED

### F5 — Undecided schema details
- **Severity**: ⚠️ WARNING · **Impact**: 🏃 LOW · **Dimension**: Plan Completeness
- **Fix**: Decided auction_id bigint, time_left smallint code, derive variantKey from bonus, first duplicate wins.
- **Decision**: FIXED

### F6 — Empty window / rolling deploy
- **Severity**: 👁 OBSERVATION · **Impact**: 🏃 LOW · **Dimension**: Blind Spots
- **Fix**: Document empty-state GET; stop-then-start deploy.
- **Decision**: FIXED
