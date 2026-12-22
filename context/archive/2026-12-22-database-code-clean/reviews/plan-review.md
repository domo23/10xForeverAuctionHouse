<!-- PLAN-REVIEW-REPORT -->
# Plan Review: Database Code Clean

- **Plan**: context/changes/database-code-clean/plan.md
- **Mode**: Quick
- **Date**: 2026-12-22
- **Verdict**: REVISE
- **Findings**: 0 critical, 2 warnings, 0 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| End-State Alignment | PASS |
| Lean Execution | PASS |
| Architectural Fitness | PASS |
| Blind Spots | WARNING |
| Plan Completeness | WARNING |

## Grounding
8/8 paths ✓, Progress↔Phase ✓

## Findings

### F1 — Migration ordering claim is wrong for rolling deploys

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Blind Spots
- **Location**: Migration Notes / Phase 3
- **Detail**: "Ordering is safe in either direction" ignores an old instance still writing refresh_attempts while the new instance's Flyway drops the table.
- **Fix**: Ship phases 1–2 first; apply V7 only after no old instance runs.
- **Decision**: ACCEPTED

### F2 — PMD bound to validate lacks compiled classes

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Plan Completeness
- **Location**: Phase 4
- **Detail**: Type-resolution rules are unreliable before compilation; UnusedAssignment decision and PMD version unspecified.
- **Fix**: Bind to process-test-classes, pin PMD 7.x, drop UnusedAssignment.
- **Decision**: SKIPPED
