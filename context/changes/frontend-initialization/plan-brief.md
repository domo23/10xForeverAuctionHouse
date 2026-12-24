# Frontend Initialization — Plan Brief

> Full plan: `context/changes/frontend-initialization/plan.md`
> Research: `context/changes/frontend-initialization/research.md`

## What & Why

This plan turns the untouched React/Vite starter into the frontend foundation for 10xForeverAuctionHouse. It adopts shadcn/ui with the supplied semantic warm palette and replaces the generic Vite demo with a static auction-house dashboard so future market, watchlist, and notification work starts from a product-shaped UI.

The change deliberately stops before backend, auth, realtime, and live-data integration. Its purpose is to establish a stable styling and component contract and prove it against the PRD's public search-first entry flow.

## Starting Point

`frontend/` currently contains React 19, TypeScript, Vite, and Oxlint, but no Tailwind, shadcn, icon, or class utility dependencies. `src/main.tsx` imports the starter global stylesheet, and `App.tsx` renders only the Vite demo. The supplied shadcn theme exists under the change folder but is not connected to the application.

## Desired End State

The frontend has an application-owned shadcn/Tailwind foundation with consistent `@/*` aliases in Vite, TypeScript, and component generation. The warm semantic theme is active, with `.dark` tokens retained as infrastructure while theme selection remains system-only.

The Vite demo is replaced by one static desktop-first auction dashboard showing search, category selection, summary metrics, tabs, badges, and a dense auction table using representative local data. No control claims to perform auth, watchlist, API, or realtime work.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) | Source |
| --- | --- | --- | --- |
| Component library | shadcn/ui source-owned components | The supplied theme and the need for token-level customization fit generated local components better than a packaged alternative. | Research / Plan |
| Style direction | `base-nova` with current `base` equivalent fallback | Preserves the intended current shadcn direction while keeping the setup executable if the CLI label differs. | Plan |
| Theme behavior | System preference only | Uses the supplied light/dark token model without adding theme state or a toggle to this foundation change. | Plan |
| Initial surface | One static dashboard page | Proves the PRD's search-first public flow without introducing routing or backend contracts. | Research / Plan |
| Primitive scope | Button, Input, Card, Badge, Select/Command, Table, Tabs | Covers the required dashboard controls and dense market display without generating unused infrastructure. | Plan |
| Auth boundary | No auth/watchlist UI | Keeps Supabase and personal monitoring contracts in their dedicated later changes. | Plan |
| Responsive floor | Desktop-first with basic focus visibility | Matches the current MVP guardrails while preserving usable keyboard interaction. | Plan |

## Scope

**In scope:**

- Tailwind/shadcn dependency and CLI configuration.
- `@/*` alias configuration across Vite, TypeScript, and generated components.
- Application-owned global semantic theme based on the supplied CSS.
- Core source-owned UI primitives for dashboard controls and data display.
- A single static auction dashboard with representative market data.
- Type-check, Oxlint, production build, and manual smoke verification.

**Out of scope:**

- Supabase authentication, sign-in, watchlists, thresholds, and notifications.
- Backend/API, live market data, WebSocket/SSE, routing, and deployment changes.
- Equipment stat/enchant filtering behavior, charts, dialogs, toasts, and broad component kits.
- Mobile-first redesign and full WCAG-AA compliance.

## Architecture / Approach

The application keeps one global CSS import from `src/main.tsx`. Tailwind/shadcn configuration and the `@/*` alias establish a shared source contract; generated primitives live under `src/components/ui` and use `src/lib/utils.ts`. `App.tsx` composes those primitives around local representative auction data, with no network or authentication boundary.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Integrate frontend styling foundation | Dependencies, aliases, shadcn configuration, and application-owned theme | CLI/style naming or conflicting starter CSS |
| 2. Generate dashboard UI primitives | Minimal typed source-owned component set | Generated code must satisfy strict TypeScript and Oxlint |
| 3. Build static auction dashboard | Product-shaped search-first dashboard with representative data | Static controls must not imply unimplemented behavior |
| 4. Verify the initialized frontend | Build/lint and browser smoke confirmation | Visual/runtime issues may only appear after bundling |

**Prerequisites:** Existing `frontend/` scaffold, supplied theme CSS, npm access, and the selected React/Vite stack.

**Estimated effort:** ~1-2 implementation sessions across 4 phases.

## Open Risks & Assumptions

- The installed shadcn CLI may name the selected style `base` rather than `base-nova`; use the current equivalent and record the actual value.
- The supplied theme tokens are treated as the intended palette; no product-level color redesign is included.
- Representative dashboard values are illustrative and must be labeled or structured so they are not mistaken for live Blizzard data.
- The repository's frontend has no test runner, so build, lint, type-check, and manual browser checks are the verification boundary.

## Success Criteria (Summary)

- A clean frontend install can resolve the configured shadcn/Tailwind dependencies and build the application.
- The browser shows a static auction-house dashboard with the selected semantic palette and core controls instead of the Vite demo.
- The initialized UI foundation is ready for later market, auth, watchlist, and realtime slices without claiming those capabilities are implemented.
