<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: Frontend Initialization

- **Plan**: context/changes/frontend-initialization/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2, 3, 4
- **Date**: 2026-12-24
- **Verdict**: APPROVED
- **Findings**: 0 critical 1 warning 0 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | PASS |
| Architecture | WARNING |
| Pattern Consistency | PASS |
| Success Criteria | PASS |

## Verification

- `cd frontend && npm run lint` — PASS, with no warnings.
- `cd frontend && npm run build` — PASS.
- `git diff --check 0f3eecd^..HEAD` — FAIL on trailing whitespace in pre-existing research metadata; no implementation source files were reported.

## Findings

### F1 — Hardcoded dark mode required a plan clarification

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Adherence
- **Location**: frontend/index.html:2
- **Detail**: The implementation adds `class="dark"` to the root `<html>` element. The original plan described system-only behavior, so the implementation and plan disagreed about the intended default theme.
- **Fix**: Clarify in the plan that dark mode is intentionally the default while theme interaction remains out of scope.
- **Decision**: FIXED — updated the plan to make dark mode the intentional default.

### F2 — Tabs are presentational but behave like interactive controls

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Architecture
- **Location**: frontend/src/components/ui/tabs.tsx:5-43; frontend/src/App.tsx:198-264
- **Detail**: `Tabs` ignores `defaultValue`, `TabsTrigger` never updates active state, and `TabsContent` renders every panel simultaneously. The dashboard therefore shows category tabs that do not switch content and can mislead users about the available filtering surface.
- **Fix**: Add a small controlled/uncontrolled active-tab state to the source-owned tabs primitive and render only the matching `TabsContent`, while keeping the data static.
  - Strength: Preserves the planned static dashboard while making the visible tabs truthful and usable.
  - Tradeoff: Requires a focused primitive API change and a few call-site updates.
  - Confidence: HIGH — the current primitive explicitly accepts no tab state and renders all content.
  - Blind spot: No browser interaction trace was captured during this review.
- **Decision**: SKIPPED

### F3 — New Fast Refresh warnings remain in generated primitives

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Pattern Consistency
- **Location**: frontend/src/components/ui/button.tsx:47; frontend/src/components/ui/badge.tsx:34
- **Detail**: The initial implementation emitted `react(only-export-components)` warnings because each module exported both a component and its `cva` variant helper. Phase 3 explicitly required no new warnings or errors caused by the dashboard; the warnings have now been removed.
- **Fix**: Move `buttonVariants` and `badgeVariants` into separate utility modules, then import them into the component modules so each component file exports only the component.
- **Decision**: FIXED — split variant exports into dedicated modules.
