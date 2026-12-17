# Establish Market Data Freshness Implementation Plan

## Overview

Build the first durable market-data foundation for WoW Forever. The backend will discover all available Forever auction houses, use Blizzard for auction data and Umbral for item metadata, detect upstream changes through conditional validators, persist normalized snapshots, and expose a public read contract with explicit source freshness.

The foundation follows the upstream approximately hourly publication cadence without pretending that application fetch time is source freshness. It is intentionally limited to the data path needed by later browse, search, item-analysis, and watchlist slices.

## Current State Analysis

The repository contains a Spring Boot 4.2 / Java 21 scaffold with JPA, PostgreSQL, Web MVC, validation, security, and Actuator dependencies, but no market provider client, scheduler, schema migration, market entity, repository, controller, or market-specific test (`backend/pom.xml`, `backend/src/main/java/com/x10/auction_house/AuctionHouseApplication.java:6-11`, `backend/src/main/resources/application.properties:1-23`).

The completed research verified the Blizzard OAuth and Forever auction routes, observed `Date`, `Last-Modified`, and cache headers, and found that the response has no JSON freshness timestamp (`context/changes/establish-market-data-freshness/research.md`). The research also verified Umbral's item, tooltip, and history contracts and their attribution/rate-limit requirements (`context/changes/establish-market-data-freshness/umbral-market.openapi.yaml`, `context/changes/establish-market-data-freshness/item-metadata-research.md`).

The application already has a normalized contract draft with `fetchedAt`, nullable `sourceLastModifiedAt`, nullable `freshnessSeconds`, and `FRESH`/`STALE`/`UNKNOWN` states (`context/changes/establish-market-data-freshness/api-spec.yaml:384-458`). The roadmap identifies this change as F-01 and requires it to unlock the public market-discovery slices (`context/foundation/roadmap.md:42-47,78-90`).

## Desired End State

The backend can discover all configured-region Forever rulesets and auction houses, probe each house once per minute with conditional validators, and perform a full normalized fetch only when the upstream indicates a changed response. Each successful snapshot records both provider source metadata and application fetch time; failed refreshes are recorded without replacing the last good snapshot.

The unauthenticated market endpoint returns the latest normalized snapshot for a selected region/ruleset/house, including listing rows, commodity rows, source age, freshness classification, and explicit upstream/error state. Item metadata needed by downstream discovery is available through a cached Umbral adapter, with provider attribution and unresolved IDs preserved rather than silently discarded.

### Key Discoveries:

- Blizzard auction responses expose provider headers but no JSON publication timestamp; fetch time alone is insufficient (`context/changes/establish-market-data-freshness/research.md:47-67`).
- Ruleset and auction-house IDs must be discovered from provider responses rather than hard-coded (`context/changes/establish-market-data-freshness/research.md:76-82`).
- The provider contract contains listing quantities, prices, time-left values, item IDs, and optional bonus-list IDs, while Umbral supplies item names and variants (`context/changes/establish-market-data-freshness/api-spec.yaml:190-285`, `context/changes/establish-market-data-freshness/item-metadata-research.md`).
- Fly runs one always-on Machine, so an in-process Spring scheduler is viable, but persistence must survive restarts (`fly.toml:9-21`, `docs/deployment-operations.md:31-33`).
- No migration mechanism exists yet; JPA is configured with `ddl-auto=none`, so schema changes must be explicit and repeatable (`backend/src/main/resources/application.properties:5-13`).

## What We're NOT Doing

- No React market dashboard or search UI.
- No authenticated endpoints, watchlists, thresholds, notifications, or WebSocket/SSE delivery.
- No advanced demand, price prediction, favorable/unfavorable business rules, or historical analytics.
- No automatic Umbral fallback for Blizzard auction data.
- No raw provider-payload archive or independent republishing API.
- No multi-region abstraction beyond the configured provider regions needed to discover houses.
- No hard-coded numeric house/ruleset catalog.

## Implementation Approach

Use explicit provider ports and adapters so the ingestion workflow is independent of Blizzard/Umbral response shapes. The Blizzard adapter owns OAuth, ruleset/house discovery, conditional auction requests, response-header capture, and normalization of auction/commodity rows. The Umbral adapter owns item metadata and tooltip lookup/cache, including attribution data and estimated-stat notes.

Persist discovered houses, refresh attempts, snapshot metadata, normalized listing/commodity rows, and cached item metadata in PostgreSQL through an explicit migration. A minute-level scheduler sends conditional requests with `ETag`/`Last-Modified` validators where available; `304 Not Modified` advances probe state without creating a snapshot, while a changed `200` response starts a full fetch and transactionally stores the new normalized snapshot. Missing validators or provider behavior that cannot support safe conditional probing falls back to the configured hourly full-fetch path rather than issuing repeated full downloads.

The read API follows the existing `api-spec.yaml` shape: a successful response may be `FRESH` or `STALE` when a last-good snapshot exists, while `UNKNOWN` is used when source age cannot be established. If no snapshot has ever succeeded, the endpoint returns the documented upstream-unavailable error instead of a success-shaped empty result.

## Critical Implementation Details

### Timing & lifecycle

The scheduler must not replace a last-good snapshot before the full response has been validated and its normalized rows have been persisted successfully. A failed probe or full fetch records the attempt and leaves the previous snapshot addressable, with freshness calculated from provider source time rather than the failed attempt's fetch time.

### Performance constraints

All discovered houses are in scope, but full response bodies must only be downloaded after a conditional request indicates a change. Store listing rows under a snapshot and index the house/snapshot/item lookup paths needed by later browsing; do not make per-item provider calls during a house scan.

### Debug & observability

Every refresh attempt must retain provider status, request/fetch time, validator values, source `Date`/`Last-Modified` values, response outcome, and an error classification safe for logs. This is required to compare upstream source age across multiple publication cycles and to distinguish provider staleness from application outage.

## Phase 1: Define Provider, Configuration, and Normalized Contracts

### Overview

Establish the provider boundaries and application contracts that all later phases depend on. Keep credentials server-side, make region/namespace/locale and polling policy configurable, and align Java records/enums with the existing OpenAPI contract.

### Changes Required:

#### 1. Provider configuration and scheduling policy

**File**: `backend/src/main/resources/application.properties`; new configuration/records under `backend/src/main/java/com/x10/auction_house/market/config/`

**Intent**: Add typed settings for Blizzard OAuth, region/namespace/locale, Umbral base URL and user agent, minute probe cadence, hourly full-fetch fallback, freshness threshold, and the discovered-house scope. Keep secrets environment-backed and provide safe local defaults only where the existing scaffold already does so.

**Contract**: Configuration must represent `FRESH` through 2 hours, `STALE` after 2 hours, `UNKNOWN` when source age is unavailable, and must not expose client secrets or provider credentials to frontend responses.

#### 2. Blizzard auction provider port and adapter contract

**File**: New classes under `backend/src/main/java/com/x10/auction_house/market/provider/blizzard/`

**Intent**: Define a provider-facing interface for ruleset discovery, auction-house discovery, conditional auction/commodity retrieval, and response metadata capture. Implement the server-side OAuth client and preserve provider IDs, validators, response headers, and raw item/bonus identifiers during normalization.

**Contract**: The adapter returns a provider-neutral discovery result and a conditional-fetch result that distinguishes `NOT_MODIFIED`, `CHANGED`, and `FAILED`; a changed result contains auction/commodity rows plus source/read metadata, while failures carry retryability and provider status without fabricating data.

#### 3. Umbral item metadata adapter contract

**File**: New classes under `backend/src/main/java/com/x10/auction_house/market/provider/umbral/`

**Intent**: Add the item metadata and tooltip client used to resolve names, base properties, bonus variants, and provider notes without coupling auction ingestion to Umbral response arrays.

**Contract**: Metadata is keyed by `(region, itemId)` and variant/tooltips by `(region, itemId, bonusKey)`; unresolved metadata remains represented as unresolved IDs, and any API-facing item metadata retains the required Umbral attribution/link fields.

#### 4. Normalized market and freshness contracts

**File**: New domain records/enums under `backend/src/main/java/com/x10/auction_house/market/domain/`

**Intent**: Model market snapshots, auction rows, commodity rows, discovered houses, provider timestamps, fetch timestamps, freshness state, and refresh outcomes in the application vocabulary.

**Contract**: The normalized snapshot includes region, ruleset ID/name, house ID/name, source, `fetchedAt`, nullable `sourceLastModifiedAt`, nullable `freshnessSeconds`, `freshnessStatus`, normalized auction rows, and normalized commodity rows as specified in `context/changes/establish-market-data-freshness/api-spec.yaml:384-423`.

### Success Criteria:

#### Automated Verification:

- `./mvnw -q -DskipTests compile` succeeds with the provider configuration and domain contracts.
- Contract-focused tests verify freshness classification at exactly 2 hours, after 2 hours, and with missing source time.
- Provider adapter tests verify `NOT_MODIFIED`, changed `200`, missing-validator, OAuth failure, and malformed-response outcomes without real network calls.

#### Manual Verification:

- Configuration review confirms Blizzard credentials are environment-only and Umbral requests identify the consuming application with the required attribution metadata.
- A reviewer can trace every normalized contract field to `api-spec.yaml` or the documented provider response.

**Implementation Note**: After completing this phase and all automated verification passes, pause for manual confirmation before proceeding to Phase 2.

## Phase 2: Persist Snapshots and Implement Conditional Ingestion

### Overview

Create the durable PostgreSQL model and ingestion workflow. Discover all houses, probe them conditionally each minute, perform full fetches only on change, enrich/cache item metadata through Umbral, and retain the last successful snapshot across refresh failures.

### Changes Required:

#### 1. Database migration and persistence model

**File**: `backend/pom.xml` (add the `flyway-core` and `flyway-database-postgresql` dependencies); `backend/src/main/resources/application.properties` (add a Flyway-specific direct, non-pooled datasource URL); new migration under `backend/src/main/resources/db/migration/`; new JPA entities/repositories under `backend/src/main/java/com/x10/auction_house/market/persistence/`

**Intent**: Add Flyway as the migration tool (Spring Boot's convention-over-configuration default, consistent with the `db/migration/` path already used here), since the scaffold currently has neither Flyway nor Liquibase. Configure Flyway to run migrations over a separate direct (non-pooled, port 5432) Supabase connection string rather than the existing transaction-mode pooler URL (port 6543): Supavisor's transaction mode does not support the session-level advisory locks Flyway uses to serialize migrations. Runtime JPA traffic keeps using the existing pooled URL. Add explicit schema for discovered houses, snapshots, auction rows, commodity rows, refresh attempts, and cached item metadata. Use foreign keys and indexes that support latest-snapshot lookup by region/ruleset/house and item-based retrieval.

**Contract**: A snapshot owns its normalized rows; refresh attempts are append-only operational evidence; provider validators and source/read timestamps are persisted per house; item metadata cache keys include region and item/variant identity; no successful snapshot is deleted or overwritten by a failed attempt; Flyway's datasource is a direct (non-pooled) connection, distinct from the pooled runtime JPA datasource.

#### 2. Discovery and refresh orchestration

**File**: New services under `backend/src/main/java/com/x10/auction_house/market/service/`; new or existing scheduling configuration under `backend/src/main/java/com/x10/auction_house/market/config/` (or `AuctionHouseApplication`) adding `@EnableScheduling`

**Intent**: Implement startup/refresh discovery from Blizzard rulesets and auction-house mappings, then schedule all discovered houses for conditional probing. Coordinate one full fetch per changed house and persist the result transactionally. `@EnableScheduling` must be added explicitly, since no class in the scaffold currently enables it and `@Scheduled` methods are silently never invoked without it.

**Contract**: The orchestration handles all discovered houses, not a hard-coded numeric list; `304` produces no new snapshot; changed `200` produces one complete snapshot; provider failure records the attempt and preserves the prior snapshot; no item-level provider loop is used during a house scan.

#### 3. Validator and freshness state handling

**File**: New refresh-state components under `backend/src/main/java/com/x10/auction_house/market/service/`

**Intent**: Store and reuse the latest validators, calculate source age from `Last-Modified` or equivalent provider publication metadata, and classify the last-good snapshot as `FRESH`, `STALE`, or `UNKNOWN`.

**Contract**: `fetchedAt` is the application read time and never substitutes for source age; absent or invalid source time yields `UNKNOWN`; a failed refresh cannot make a snapshot `FRESH`; conditional-request failures do not clear usable last-good data.

#### 4. Umbral metadata caching and attribution

**File**: New metadata service/repository classes under `backend/src/main/java/com/x10/auction_house/market/`

**Intent**: Resolve and cache item metadata only when needed, use bulk/provider-supported paths rather than per-listing calls, and preserve provider notes for estimated tooltip values.

**Contract**: Metadata failures do not discard market rows; unresolved item IDs and bonus keys remain attached to rows; displayed metadata can provide the Umbral item URL and `Data by Umbral Market` attribution required by the provider terms.

### Success Criteria:

#### Automated Verification:

- The migration applies against PostgreSQL with `spring.jpa.hibernate.ddl-auto=none` and creates all required constraints/indexes.
- Repository tests verify latest-snapshot selection, snapshot row ownership, validator persistence, metadata cache keys, and last-good retention after failed refreshes.
- Scheduler/service tests verify all discovered houses are probed, `304` avoids a full fetch, changed `200` creates a snapshot, and failed refreshes append an attempt without replacing the last-good snapshot.
- A persistence integration test reloads the latest snapshot after a simulated application restart.

#### Manual Verification:

- Against a provider test/staging configuration, an operator can observe a conditional probe, a no-change result, and a changed full fetch without seeing full payload downloads on every minute tick.
- A forced provider failure leaves the prior snapshot readable and marks its state stale or unknown rather than presenting it as newly refreshed.

**Implementation Note**: After completing this phase and all automated verification passes, pause for manual confirmation before proceeding to Phase 3.

## Phase 3: Expose the Market Read Path and Operational State

### Overview

Expose the minimal unauthenticated market snapshot endpoint required by later public browsing. Return the last-good normalized snapshot with source freshness and explicit upstream state, and return a structured unavailable error when no snapshot exists.

### Changes Required:

#### 1. Market snapshot query service

**File**: New query service under `backend/src/main/java/com/x10/auction_house/market/service/`

**Intent**: Read the newest successful snapshot for a requested region/ruleset/house and map persisted rows and freshness metadata into the normalized API response.

**Contract**: Query parameters match the existing `api-spec.yaml` contract; the service returns a snapshot with `FRESH`, `STALE`, or `UNKNOWN` status and never returns an empty success object for an uninitialized house.

#### 2. Public market controller and error mapping

**File**: New controller and response types under `backend/src/main/java/com/x10/auction_house/market/api/`; `backend/src/main/java/com/x10/auction_house/SecurityConfig.java`

**Intent**: Add the public `GET /api/market/snapshots` route and structured upstream-unavailable/error responses while keeping provider credentials and raw upstream errors server-side. Update `SecurityConfig` with an explicit `permitAll` matcher for the new route, since its current filter chain requires authentication for all of `/api/**`.

**Contract**: A last-good snapshot returns HTTP 200 even when its freshness status is `STALE` or `UNKNOWN`; no successful snapshot returns the documented upstream-unavailable response; validation and provider errors map to the error schema in `api-spec.yaml`; the `permitAll` matcher for `GET /api/market/snapshots` is added ahead of the existing `/api/**` catch-all so the new route is reachable without a JWT while every other `/api/**` route remains authenticated.

#### 3. Health/operational signal

**File**: Existing Actuator configuration and new market health/info component under `backend/src/main/java/com/x10/auction_house/market/`

**Intent**: Make the latest successful refresh time, last probe outcome, and current freshness state inspectable in logs or an Actuator-compatible health/detail surface without exposing secrets or raw payloads.

**Contract**: Operational output distinguishes probe success, full-fetch success, no-change, and failure, and includes the affected region/ruleset/house identity.

### Success Criteria:

#### Automated Verification:

- MVC tests verify successful fresh/stale/unknown responses, no-snapshot upstream-unavailable behavior, query validation, and structured error bodies.
- Security tests verify the market read endpoint is public while provider credentials are never serialized.
- The full backend test suite passes: `./mvnw test`.

#### Manual Verification:

- Calling the endpoint for a populated house returns normalized listing/commodity data, source age, fetch time, and freshness status that agree with the stored refresh evidence.
- Calling the endpoint during an upstream outage still returns the last-good snapshot with an explicit stale/unknown state; an uninitialized house returns a clear unavailable error.

**Implementation Note**: After completing this phase and all automated verification passes, pause for manual confirmation before proceeding to Phase 4.

## Phase 4: Verify Hourly Upstream Freshness and Failure Behavior

### Overview

Prove the end-to-end path against controlled provider responses and a repeatable live verification procedure. The verification must compare provider source timestamps across multiple publication cycles, not merely assert that the application fetched every minute.

### Changes Required:

#### 1. Controlled provider fixtures and integration coverage

**File**: Backend test fixtures and integration tests under `backend/src/test/java/com/x10/auction_house/market/`

**Intent**: Add deterministic HTTP fixtures for OAuth, discovery, conditional `304`, changed snapshots, stale headers, missing headers, rate limits, malformed payloads, and Umbral metadata failures.

**Contract**: Tests cover the complete state transition from discovery through persistence and API response without requiring live secrets or network access.

#### 2. Multi-cycle live freshness verification procedure

**File**: `context/changes/establish-market-data-freshness/research.md` or a new verification note alongside the change

**Intent**: Record a repeatable operator procedure that samples each discovered house over multiple upstream publication cycles and captures HTTP status, `Date`, `Last-Modified`, `ETag`, `Cache-Control`, response size, fetch time, and resulting source age/status.

**Contract**: The evidence distinguishes provider publication age from application fetch age, documents conditional-request behavior, and records any house/provider that lacks usable validators or source timestamps.

### Success Criteria:

#### Automated Verification:

- Provider, persistence, scheduler, controller, and security tests pass with `./mvnw test`.
- The verification fixtures demonstrate that conditional no-change cycles do not create snapshots and changed cycles do create exactly one persisted snapshot.
- A test proves missing source metadata produces `UNKNOWN`, while a source older than 2 hours produces `STALE`.

#### Manual Verification:

- A live multi-cycle probe shows the application does not promise fresher data than the upstream publication; source timestamps are recorded separately from fetch timestamps.
- All discovered houses are included in the verification report, and any missing validator/source-time behavior is visible rather than silently treated as fresh.

**Implementation Note**: This phase is complete only after both the automated checks and the manual multi-cycle evidence are reviewed.

## Required Repository Checks

Before merging or deploying this change, all repository checks must pass:

- `cd backend && ./mvnw test`
- `cd frontend && npm run lint && npm run build`
- `docker build --target backend .`
- `fly config validate`

## Testing Strategy

### Unit Tests:

- Freshness classification at the 2-hour boundary, after the boundary, future/invalid source timestamps, and missing source metadata.
- Blizzard and Umbral response mapping, including nullable prices, bonus lists, compact Umbral rows, provider errors, and malformed payloads.
- Conditional result handling for `304`, changed `200`, unsupported validators, rate limits, and authentication failures.
- Last-good snapshot retention and refresh-attempt error classification.

### Integration Tests:

- PostgreSQL migration and repository behavior with snapshot/listing relationships and indexes.
- Scheduled ingestion from discovered houses through conditional probe, full normalization, persistence, and public read response.
- MVC/security behavior for public reads and structured unavailable/error responses.

### Manual Testing Steps:

1. Configure non-secret Blizzard credentials and a named Umbral user agent in a local or controlled environment.
2. Discover all houses and verify each house has a persisted validator/probe record.
3. Observe a conditional no-change response, then a changed full fetch, and compare persisted `sourceLastModifiedAt` with `fetchedAt`.
4. Simulate or induce an upstream failure and verify the last-good snapshot remains readable with explicit stale/unknown state.
5. Run the multi-cycle probe procedure and record source timestamps, cache headers, response sizes, and observed freshness per house.

## Performance Considerations

The minute-level loop is acceptable only as a conditional probe. Full payload downloads, normalization, metadata requests, and database writes occur on change, not on every tick. Use bulk house/item endpoints and database indexes for `(region, ruleset_id, house_id, snapshot_id)` and item lookup; avoid one provider request per listing.

All-discovered-house coverage increases the number of conditional requests and stored rows. The plan therefore records per-house attempts and supports retention/cleanup policy as a follow-up rather than silently deleting evidence during this foundation.

## Migration Notes

Add an explicit PostgreSQL migration and a migration dependency/tool because the scaffold uses `spring.jpa.hibernate.ddl-auto=none`. The migration must be forward-compatible with the later browse/search slices and must not depend on existing application tables, which do not yet exist. Rollback is an application-image rollback plus a forward-compatible database strategy; do not rely on image rollback to undo schema changes.

## References

- Research: `context/changes/establish-market-data-freshness/research.md`
- Provider contract: `context/changes/establish-market-data-freshness/api-spec.yaml`
- Umbral contract: `context/changes/establish-market-data-freshness/umbral-market.openapi.yaml`
- Item metadata research: `context/changes/establish-market-data-freshness/item-metadata-research.md`
- Roadmap item: `context/foundation/roadmap.md:42-47,78-90`
- Spring scaffold configuration: `backend/pom.xml`, `backend/src/main/resources/application.properties`
- Deployment lifecycle: `fly.toml`, `docs/deployment-operations.md`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles.

### Phase 1: Define Provider, Configuration, and Normalized Contracts

#### Automated

- [x] 1.1 `./mvnw -q -DskipTests compile` succeeds with the provider configuration and domain contracts. — 27f92a2
- [x] 1.2 Contract-focused tests verify freshness classification at exactly 2 hours, after 2 hours, and with missing source time. — 27f92a2
- [x] 1.3 Provider adapter tests verify `NOT_MODIFIED`, changed `200`, missing-validator, OAuth failure, and malformed-response outcomes without real network calls. — 27f92a2

#### Manual

- [x] 1.4 Configuration review confirms Blizzard credentials are environment-only and Umbral requests identify the consuming application with the required attribution metadata. — 27f92a2
- [x] 1.5 A reviewer can trace every normalized contract field to `api-spec.yaml` or the documented provider response. — 27f92a2

### Phase 2: Persist Snapshots and Implement Conditional Ingestion

#### Automated

- [x] 2.1 The migration applies against PostgreSQL with `spring.jpa.hibernate.ddl-auto=none` and creates all required constraints/indexes. — 063b824
- [x] 2.2 Repository tests verify latest-snapshot selection, snapshot row ownership, validator persistence, metadata cache keys, and last-good retention after failed refreshes. — 063b824
- [x] 2.3 Scheduler/service tests verify all discovered houses are probed, `304` avoids a full fetch, changed `200` creates a snapshot, and failed refreshes append an attempt without replacing the last-good snapshot. — 063b824
- [x] 2.4 A persistence integration test reloads the latest snapshot after a simulated application restart. — 063b824

#### Manual

- [x] 2.5 Against a provider test/staging configuration, an operator can observe a conditional probe, a no-change result, and a changed full fetch without seeing full payload downloads on every minute tick. — 063b824
- [x] 2.6 A forced provider failure leaves the prior snapshot readable and marks its state stale or unknown rather than presenting it as newly refreshed. — 063b824

### Phase 3: Expose the Market Read Path and Operational State

#### Automated

- [x] 3.1 MVC tests verify successful fresh/stale/unknown responses, no-snapshot upstream-unavailable behavior, query validation, and structured error bodies. — ac26b13
- [x] 3.2 Security tests verify the market read endpoint is public while provider credentials are never serialized. — ac26b13
- [x] 3.3 The full backend test suite passes: `./mvnw test`. — ac26b13

#### Manual

- [x] 3.4 Calling the endpoint for a populated house returns normalized listing/commodity data, source age, fetch time, and freshness status that agree with the stored refresh evidence.
- [x] 3.5 Calling the endpoint during an upstream outage still returns the last-good snapshot with an explicit stale/unknown state; an uninitialized house returns a clear unavailable error. — accepted without live outage test; endpoint is temporary and will be removed when search (S-01) is built.

### Phase 4: Verify Hourly Upstream Freshness and Failure Behavior

#### Automated

- [x] 4.1 Provider, persistence, scheduler, controller, and security tests pass with `./mvnw test`. — 5e3f66c
- [x] 4.2 The verification fixtures demonstrate that conditional no-change cycles do not create snapshots and changed cycles do create exactly one persisted snapshot. — 5e3f66c
- [x] 4.3 A test proves missing source metadata produces `UNKNOWN`, while a source older than 2 hours produces `STALE`. — 5e3f66c

#### Manual

- [x] 4.4 A live multi-cycle probe shows the application does not promise fresher data than the upstream publication; source timestamps are recorded separately from fetch timestamps. — 5e3f66c
- [x] 4.5 All discovered houses are included in the verification report, and any missing validator/source-time behavior is visible rather than silently treated as fresh. — 5e3f66c
