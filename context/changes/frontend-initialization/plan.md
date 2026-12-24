# Frontend Initialization Implementation Plan

## Overview

Initialize the React/Vite frontend with shadcn/ui, Tailwind-compatible styling, and the supplied semantic theme, then replace the Vite starter screen with a single static auction-house dashboard. The change establishes the UI foundation and proves it against the product's public discovery flow without implementing backend calls, authentication, routing, or realtime behavior.

## Current State Analysis

The frontend is an untouched React 19 + TypeScript + Vite starter. `frontend/package.json:6-24` contains only React runtime dependencies and Vite/TypeScript/Oxlint tooling; there is no Tailwind, shadcn, icon, or class utility dependency. `frontend/src/main.tsx:1-10` imports `src/index.css` as the sole global stylesheet, while `frontend/src/App.tsx:1-30` and `frontend/src/App.css` implement only the Vite demo.

The supplied theme in `context/changes/frontend-initialization/global.css:1-65` defines semantic light and dark tokens, but it is not in the application import graph. `frontend/vite.config.ts:1-7`, `frontend/tsconfig.app.json:1-25`, and `frontend/tsconfig.node.json:1-25` do not define the shared `@/*` source alias required by the shadcn workflow.

The PRD makes a search-first auction-house dashboard the primary public entry point (`context/foundation/prd.md:32-38`, `80-85`). The selected stack serves the frontend from the Spring Boot application on Fly.io (`context/foundation/tech-stack.md:30-32`), so this initialization does not need a separate frontend deployment boundary.

## Desired End State

The frontend has a reproducible shadcn/ui foundation using the selected `base-nova` direction, with the supplied warm palette and a documented fallback to the current `base` equivalent if the installed CLI does not expose `base-nova`. Tailwind/shadcn configuration, Vite resolution, TypeScript resolution, and generated component aliases agree.

The Vite demo is replaced by one static, desktop-first auction dashboard showing a prominent search control, representative market summary cards, category selection, tabs, badges, and a dense auction table. The dashboard uses semantic theme tokens and core source-owned UI primitives; it contains no auth/watchlist controls because those integrations belong to later changes, and it uses no live API data.

### Key Discoveries:

- `frontend/package.json:6-24` - Build runs `tsc -b && vite build`; lint runs Oxlint, so generated code must satisfy strict TypeScript and the existing linter.
- `frontend/src/main.tsx:1-10` - The global stylesheet has one import point; application-owned theme CSS should replace the starter stylesheet rather than remain in the change folder.
- `frontend/src/index.css:1-63` and `frontend/src/App.css` - Starter root sizing, media-query dark mode, and Vite layout rules would conflict with the supplied shadcn tokens and must be removed or replaced.
- `frontend/vite.config.ts:1-7` and `frontend/tsconfig.app.json:1-25` - The `@/*` alias is not configured and must be a shared cross-tool contract.
- `context/changes/frontend-initialization/global.css:1-65` - The supplied theme already provides semantic surface, border, chart, and sidebar tokens for light and dark modes.
- `context/foundation/prd.md:32-38`, `80-85` - The initial visible slice should be a dashboard with search and basic market analysis, not a generic component gallery.

## What We're NOT Doing

- No Supabase authentication or sign-in flow.
- No watchlist creation, threshold configuration, or notification UI.
- No backend/API integration, live market fetches, WebSocket/SSE transport, or realtime state.
- No routing or multi-page navigation/sidebar architecture.
- No equipment-stat or enchant filtering behavior beyond any static visual placeholder required by the dashboard composition.
- No charts, dialogs, toast infrastructure, or broad component-kit generation.
- No full WCAG-AA commitment, mobile-first redesign, native push, or deployment changes.

## Implementation Approach

Follow the official shadcn/Vite existing-project setup: install the Tailwind Vite integration and shadcn-compatible utilities, register the Tailwind Vite plugin in `frontend/vite.config.ts`, import Tailwind in `frontend/src/index.css`, and add the shadcn CSS theme mapping that exposes the supplied semantic variables as utilities such as `bg-background`, `text-foreground`, and `border-border`. Configure the dark variant to match the chosen `.dark` strategy. Configure `@/*` consistently in Vite, TypeScript, and `components.json`; create the CLI configuration using `base-nova` or its current `base` equivalent; and keep generated primitives under the frontend source tree. Move the supplied CSS into the frontend's application-owned global stylesheet, remove starter theme/layout assumptions, and import the new foundation from `main.tsx`.

Generate only the core primitives needed to demonstrate the selected design system: Button, Input, Card, Badge, Select or Command, Table, and Tabs. Replace `App.tsx` with static representative auction data and a single dashboard composition that consumes those primitives and semantic tokens. Keep the implementation desktop-first with basic browser focus behavior and avoid inventing contracts for later backend or auth work.

## Critical Implementation Details

The supplied theme must be copied into an application-owned stylesheet before the starter CSS is removed; importing a file from `context/changes/frontend-initialization/` would make a change artifact part of the runtime source graph. The `.dark` tokens remain available as theme infrastructure, and dark mode is intentionally the default for this initialization via the root HTML class. This change must not add a theme toggle or system-preference state because theme interaction remains out of scope.

## Phase 1: Integrate Frontend Styling Foundation

### Overview

Install the selected styling and shadcn dependencies, establish the shared alias/configuration contract, and replace the Vite starter global styles with the supplied semantic theme and required Tailwind base setup.

### Changes Required:

#### 1. Frontend package and shadcn configuration

**File**: `frontend/package.json`, `frontend/package-lock.json`, `frontend/components.json`

**Intent**: Add the dependencies and CLI configuration required for source-owned shadcn components and Tailwind styling in the existing React/Vite project.

**Contract**: The manifest remains npm-managed and preserves the existing `build` and `lint` scripts; `components.json` records the selected `base-nova` direction, its `base` fallback when necessary, CSS-variable theming, the application stylesheet path, and aliases that resolve into `src`.

#### 2. Vite and TypeScript alias integration

**File**: `frontend/vite.config.ts`, `frontend/tsconfig.app.json`; update `frontend/tsconfig.node.json` only if `vite.config.ts` begins importing aliased source modules.

**Intent**: Make `@/...` imports resolve identically in the Vite runtime, application TypeScript build, and generated component source. The application alias belongs in `tsconfig.app.json`; `tsconfig.node.json` remains unchanged unless the Vite config itself imports aliased application modules.

**Contract**: The alias maps `@` to the frontend `src` directory and does not introduce a second incompatible path convention.

#### 3. Application-owned global theme

**File**: `frontend/src/index.css`, `frontend/src/main.tsx`

**Intent**: Replace starter color variables, root sizing, media-query theme behavior, and Vite-specific global rules with the supplied shadcn semantic tokens and Tailwind base imports.

**Contract**: `main.tsx` retains one global stylesheet import; the application stylesheet owns the Tailwind import, explicit semantic-token mappings required by generated shadcn components, light tokens, `.dark` token set, base element rules, and a root layout that does not constrain the dashboard to the Vite demo width. The mapping and dark-variant strategy are validated by the production build.

### Success Criteria:

#### Automated Verification:

- `frontend/package-lock.json` is updated consistently with the selected dependencies and `npm install` completes without dependency resolution errors.
- `components.json` contains the selected style direction, CSS-variable theme configuration, stylesheet path, and `@` aliases.
- `npm run build` from `frontend/` passes TypeScript checking and Vite bundling after the foundation changes.

#### Manual Verification:

- The frontend loads without the Vite starter CSS, and the supplied warm semantic tokens visibly control the page background, foreground, borders, and interactive surfaces.

**Implementation Note**: After completing this phase and its automated verification, pause for manual confirmation before proceeding to the next phase.

## Phase 2: Generate Dashboard UI Primitives

### Overview

Generate the minimal source-owned shadcn primitives and shared utility needed by the static dashboard, keeping the component surface limited to controls and data-display patterns that the first public flow needs.

### Changes Required:

#### 1. Shared class utility and generated primitives

**File**: `frontend/src/lib/utils.ts`, `frontend/src/components/ui/button.tsx`, `frontend/src/components/ui/input.tsx`, `frontend/src/components/ui/card.tsx`, `frontend/src/components/ui/badge.tsx`, `frontend/src/components/ui/select.tsx` or `frontend/src/components/ui/command.tsx`, `frontend/src/components/ui/table.tsx`, `frontend/src/components/ui/tabs.tsx`

**Intent**: Add the core component vocabulary needed to express search, category selection, summary metrics, status labels, tabbed views, and auction rows without embedding one-off styling in the page.

**Contract**: Components use the generated `cn`/class-merging utility and semantic CSS variables, expose typed React props, and remain independent of backend data fetching, authentication, and notification state.

#### 2. Dependency and lint compatibility

**File**: `frontend/package.json`, `frontend/package-lock.json`, `.oxlintrc.json` only if a generated-code rule requires an existing configuration adjustment

**Intent**: Keep generated component dependencies compatible with React 19, strict TypeScript settings, and the repository's Oxlint command.

**Contract**: No new lint suppression or broad configuration relaxation is added to hide unused imports, invalid hooks, or type errors; any required adjustment is narrowly scoped to the generated component pattern.

### Success Criteria:

#### Automated Verification:

- Every generated UI module is included by the application TypeScript project and has no unused-local or unused-parameter errors.
- `npm run lint` from `frontend/` passes without broad rule suppression.
- `npm run build` from `frontend/` passes with all generated primitives type-checking and bundling successfully.

#### Manual Verification:

- A small local render or the dashboard implementation can import each selected primitive through the configured `@/` alias without runtime resolution errors.

**Implementation Note**: After completing this phase and its automated verification, pause for manual confirmation before proceeding to the next phase.

## Phase 3: Build Static Auction Dashboard

### Overview

Replace the Vite demonstration surface with one product-shaped dashboard that proves the component foundation against the PRD's public search-and-browse entry point.

### Changes Required:

#### 1. Dashboard composition and representative data

**File**: `frontend/src/App.tsx`

**Intent**: Build a single static dashboard with product identity, prominent search input, category selection, market summary cards, tabs, status badges, and a dense auction table populated by representative local data.

**Contract**: The page is self-contained and deterministic; controls may display their selected state but do not call an API, persist data, alter authentication state, or claim that displayed values are live. Labels and metrics must remain clearly illustrative until real market contracts exist.

#### 2. Remove starter-specific component styling

**File**: `frontend/src/App.css` and any starter-only imports/assets referenced solely by the Vite demo

**Intent**: Remove obsolete Vite demo styling and imports so starter assets and layout rules cannot override the semantic design-system surface.

**Contract**: `App.tsx` no longer imports `App.css` or the Vite starter image assets; unrelated public assets remain untouched unless they are demonstrably unused and part of the starter cleanup.

### Success Criteria:

#### Automated Verification:

- `npm run build` from `frontend/` passes with the dashboard composition and representative data.
- `npm run lint` from `frontend/` passes with no new warnings or errors caused by the dashboard.

#### Manual Verification:

- Opening the app shows the auction-house dashboard rather than the Vite demo.
- The page visibly includes search, category selection, summary metrics, tabs, badges, and auction rows using the supplied semantic palette.
- The layout remains usable at the repository's desktop target width, and native focus indication remains visible when keyboarding through controls.
- No dashboard control implies working authentication, watchlists, live data, or realtime notifications.

**Implementation Note**: After completing this phase and its automated verification, pause for manual confirmation before proceeding to the final verification phase.

## Phase 4: Verify the Initialized Frontend

### Overview

Run the repository's frontend checks together and perform a final smoke review of the static dashboard, ensuring the initialization is ready for later feature slices without claiming unimplemented behavior.

### Changes Required:

#### 1. Final frontend verification

**File**: `frontend/` (verification only; no planned source change)

**Intent**: Confirm that dependency installation, type checking, bundling, linting, and the visible dashboard surface work together from a clean frontend command sequence.

**Contract**: The verification sequence uses the repository-defined commands: `npm run lint` and `npm run build` from `frontend/`; failures are fixed in the relevant phase rather than hidden by changing the acceptance commands.

#### 2. Initialization documentation

**File**: `frontend/README.md` only if the generated shadcn setup introduces non-obvious local commands or project conventions not discoverable from `package.json`

**Intent**: Document only setup details that future contributors need to run or extend the initialized frontend.

**Contract**: Documentation stays scoped to the actual initialized commands and alias/component conventions; it does not duplicate the product PRD or describe future auth/realtime behavior as implemented.

### Success Criteria:

#### Automated Verification:

- `npm run lint` from `frontend/` passes.
- `npm run build` from `frontend/` passes.
- The final working tree contains the expected frontend configuration, stylesheet, primitive, and dashboard files with no accidental edits under `context/archive/`.

#### Manual Verification:

- A fresh browser load shows the static auction dashboard with no console errors, no Vite demo content, and consistent semantic styling.
- Keyboard navigation can reach the visible controls and browser focus remains apparent.
- The dashboard's static nature is clear and no later-scope auth, watchlist, notification, or live-data behavior is represented as complete.

## Testing Strategy

### Unit Tests:

No test runner is configured for the frontend. Component behavior in this initialization is limited to generated primitives and static rendering, so validation uses TypeScript, Oxlint, and the production Vite build rather than introducing a new test framework.

### Integration Tests:

No backend integration is in scope. The build is the integration check for the Vite entry point, CSS import graph, alias resolution, generated components, and static dashboard composition.

### Manual Testing Steps:

1. Start the frontend with `npm run dev` from `frontend/` and open the local URL.
2. Confirm the Vite demo is gone and the dashboard shows search, category, summary, tabs, badges, and auction rows.
3. Use keyboard navigation to verify focus visibility on the static controls.
4. Resize to a narrower desktop window and confirm the desktop-first layout remains usable without claiming mobile support.
5. Inspect the browser console for stylesheet, alias, or runtime component errors.

## Performance Considerations

The dashboard uses a small in-memory representative data set and source-owned primitives, so no runtime performance optimization or caching design is required. Avoid adding charting, data-fetching, or broad component dependencies that would increase the initial surface without supporting this static proving slice.

## Migration Notes

There are no database, API, authentication, or deployment migrations. The only migration is replacing the disposable Vite starter CSS and page with the application-owned frontend foundation.

## References

- Related research: `context/changes/frontend-initialization/research.md`
- Product requirements: `context/foundation/prd.md:32-44`, `context/foundation/prd.md:80-115`
- Stack decision: `context/foundation/tech-stack.md:2-6`, `context/foundation/tech-stack.md:30-32`
- Current entry point: `frontend/src/main.tsx:1-10`
- Current starter surface: `frontend/src/App.tsx:1-30`, `frontend/src/index.css:1-63`, `frontend/src/App.css`
- shadcn Vite installation: https://ui.shadcn.com/docs/installation/vite
- shadcn CLI/components configuration: https://ui.shadcn.com/docs/cli and https://ui.shadcn.com/docs/components-json

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles.

### Phase 1: Integrate Frontend Styling Foundation

#### Automated

- [x] 1.1 `frontend/package-lock.json` is updated consistently with the selected dependencies and `npm install` completes without dependency resolution errors. — 0f3eecd
- [x] 1.2 `components.json` contains the selected style direction, CSS-variable theme configuration, stylesheet path, and `@` aliases. — 0f3eecd
- [x] 1.3 `npm run build` from `frontend/` passes TypeScript checking and Vite bundling after the foundation changes. — 0f3eecd

#### Manual

- [x] 1.4 The frontend loads without the Vite starter CSS, and the supplied warm semantic tokens visibly control the page background, foreground, borders, and interactive surfaces. — 0f3eecd

### Phase 2: Generate Dashboard UI Primitives

#### Automated

- [x] 2.1 Every generated UI module is included by the application TypeScript project and has no unused-local or unused-parameter errors. — b497fc9
- [x] 2.2 `npm run lint` from `frontend/` passes without broad rule suppression. — b497fc9
- [x] 2.3 `npm run build` from `frontend/` passes with all generated primitives type-checking and bundling successfully. — b497fc9

#### Manual

- [x] 2.4 A small local render or the dashboard implementation can import each selected primitive through the configured `@/` alias without runtime resolution errors. — b497fc9

### Phase 3: Build Static Auction Dashboard

#### Automated

- [x] 3.1 `npm run build` from `frontend/` passes with the dashboard composition and representative data. — 5d62cb0
- [x] 3.2 `npm run lint` from `frontend/` passes with no new warnings or errors caused by the dashboard. — 5d62cb0

#### Manual

- [x] 3.3 Opening the app shows the auction-house dashboard rather than the Vite demo. — 5d62cb0
- [x] 3.4 The page visibly includes search, category selection, summary metrics, tabs, badges, and auction rows using the supplied semantic palette. — 5d62cb0
- [x] 3.5 The layout remains usable at the repository's desktop target width, and native focus indication remains visible when keyboarding through controls. — 5d62cb0
- [x] 3.6 No dashboard control implies working authentication, watchlists, live data, or realtime notifications. — 5d62cb0

### Phase 4: Verify the Initialized Frontend

#### Automated

- [x] 4.1 `npm run lint` from `frontend/` passes. — e411165
- [x] 4.2 `npm run build` from `frontend/` passes. — e411165
- [x] 4.3 The final working tree contains the expected frontend configuration, stylesheet, primitive, and dashboard files with no accidental edits under `context/archive/`. — e411165

#### Manual

- [x] 4.4 A fresh browser load shows the static auction dashboard with no console errors, no Vite demo content, and consistent semantic styling. — e411165
- [x] 4.5 Keyboard navigation can reach the visible controls and browser focus remains apparent. — e411165
- [x] 4.6 The dashboard's static nature is clear and no later-scope auth, watchlist, notification, or live-data behavior is represented as complete. — e411165
