---
date: 2026-12-21T18:20:00+01:00
researcher: Copilot CLI (for dominik-golebiowski_tme)
git_commit: b9311e6dd0b3a1116ecd72f26570e8ef3ffebe87
branch: enrich-market-items-with-metadata
repository: domo23/10xForverAuctionHouse
topic: "What exists in the codebase to join market rows with Umbral item metadata (S-07)?"
tags: [research, codebase, market, umbral, metadata-cache, snapshot-api]
status: partial
last_updated: 2026-12-21
last_updated_by: Copilot CLI
---

# Research: Enriching market items with metadata (S-07)

**Date**: 2026-12-21T18:20:00+01:00
**Git Commit**: b9311e6dd0b3a1116ecd72f26570e8ef3ffebe87
**Branch**: enrich-market-items-with-metadata

## Research Question

The change carries no intent text. The question was derived from the title and roadmap slice S-07 (`context/foundation/roadmap.md:122-134`): what does the backend already provide for Umbral metadata, where would a join attach to the market response, and what must change to make it bulk-friendly and failure-tolerant?

## Summary

- The Umbral adapter, cache tables, entities and `UmbralMetadataCacheService` exist, but no inspected caller uses the service. A grep for `UmbralMetadataCacheService` finds only its own file. The roadmap and archived impl-review F5 confirm that wiring is deferred to S-07.
- The cache service makes one provider call per missing key (`UmbralMetadataCacheService.java:27-47`) and saves unresolved results with no TTL or retry (`:51-55`). Both are noted as risks in `roadmap.md:133`.
- The snapshot response (`MarketSnapshotResponse.java:10-21`) has no metadata, attribution or item-link fields. Rows carry only `itemId` and `variantKey`, with no name or category.
- The Umbral OpenAPI spec lists a bulk endpoint `GET /api/forever/v1/items`, but only for one house and set/faction, with compact `fields`/`rows` arrays. The Java HTTP client exposes only the per-item and tooltip endpoints.
- Two risks are not yet resolved: the format of `variantKey` versus Umbral's `bkey` (see Open Questions), and the category taxonomy (item class/subclass are numeric IDs).

## Detailed Findings

### Existing Umbral adapter and cache

- `UmbralMetadataHttpClient` has two calls, `/api/forever/v1/item/{id}?region=` and `/item/{id}/tooltip?region=&bkey=` (`UmbralMetadataHttpClient.java:9-17`). It has no bulk, search or `house` parameter. The documented tooltip sample passes `house` (`item-metadata-research.md:194`).
- `HttpUmbralMetadataProvider.item` stores the whole JSON body as `baseProperties` and the `name` field only. It returns an `unresolved` record with the exception message on any `RuntimeException` (`HttpUmbralMetadataProvider.java:28-45`). The Umbral `item` object (`q`, `ilvl`, `req`, `cls`, `sub`, `inv`, `icon`) therefore sits nested in the properties map rather than in typed fields (`item-metadata-research.md:100-110`).
- `UmbralAttribution` holds text, URL and an `itemUrl(id)` template. Properties are configured in `application.properties:38-42`.
- Cache tables `item_metadata_cache` (unique region+item_id) and `item_variant_metadata_cache` (unique region+item_id+bonus_key) are in `V1__create_market_schema.sql:76-110`. Both have `resolved`, `provider_note` and `fetched_at` columns, so an expiry/retry policy is possible without a schema change. `fetched_at` is the only age field.
- `UmbralMetadataCacheService.items/variants` loop the single-key lookups (`:39-50`). Each miss is one HTTP call and one `save`. Both methods are `@Transactional` at the single-key level, and the provider call happens inside that transaction.

### Market snapshot read path

- `GET /api/market/snapshots` (`MarketSnapshotController.java:22-28`) returns the whole latest snapshot unpaginated through `MarketSnapshotQueryService.getSnapshot` (`:25-45`), which calls `rowRepository.findAuctions` and `findCommodityLevels`.
- Row records: `NormalizedAuction(auctionId, itemId, variantKey, quantity, buyoutCopper, bidCopper, timeLeft, bonusLists)` and `CommodityLevel(itemId, unitPriceCopper, quantity, listings)`. `variantKey` is `bonusLists.toString()` (e.g. `"[1, 2]"`), or null when there are none (`NormalizedAuction.java:20-22`).
- Existing endpoint tests are in `MarketSnapshotEndpointTest`. Fakes for providers are in `src/test/.../market/support` and an Umbral test directory exists.

### Prior decisions

- Archived research confirmed Blizzard Forever has no usable item-name or bonus endpoint, and that Umbral is the only verified source (`context/archive/2026-12-11-establish-market-data-freshness/item-metadata-research.md:15-24`).
- The archived impl-review F5 (SKIPPED) deferred wiring to a later slice (`reviews/impl-review.md:72-80`).
- The data-analysis archive found that the `item_id` indexes had no consumer then (`context/archive/2026-12-19-data-analysis-and-optimisation/research.md:52`). This is relevant to any item-keyed search access path.
- Umbral rate limit per the spec: 200 requests per minute per IP and endpoint, with a `Retry-After` header on 429 (`umbral-market.openapi.yaml:556-561`).

## Verified: bonus vs bkey (2026-12-22)

Compared the local `auction_rows` (927,477 rows, Docker `auction-house-postgres`) with the 32,622 stored Umbral tooltips (`umbral-tooltips.jsonl`, 6,442 items, all HTTP 200).

- `auction_rows.bonus` is `INTEGER[]`. Every row with a bonus has exactly one element, e.g. `{12727}`. Umbral's `bkey` is a single number, or `""` for the base item.
- `item_id` equals Umbral's `itemId` (same key space).
- Distinct `(item_id, bonus)` pairs: 26,180 equal a fetched `bkey` (194,960 rows). That is every fetched `bkey`, so all of them exist as `bonus` values. 4,821 pairs have no bonus and match the base tooltip (`bkey ""`, 671,558 rows). 18,485 pairs (60,959 rows) have a `bonus` with no fetched tooltip, because the tooltips came only from the EU set B alliance bulk list (house 111).
- Live probe of 25 random unmatched pairs against `/api/forever/v1/item/{id}/tooltip?region=eu&house=111&bkey={bonus}`: all returned HTTP 200 with a suffixed name and the requested `bkey` echoed (e.g. 9898/12721 `Jazeraint Cloak of the Monkey`, 862/13002 `Runed Ring of Arcane Resistance`).
- **Caveat:** Umbral also returns 200 for an invalid `bkey` (item 9898, `bkey=99999` returns the base name `Jazeraint Cloak`). A 200 does not prove the `bkey` is a real variant. Treat a response as a variant only if its name differs from the base name, or if the `bkey` is listed by the bulk `/items` response.
- Limits: only 25 of 18,485 unmatched pairs were probed. Bulk `/items` covers one house, so it cannot confirm `bonus` values seen in other houses.

## Code References

- `backend/src/main/java/com/x10/auction_house/market/service/UmbralMetadataCacheService.java:27-55` - per-key cache with no TTL
- `backend/src/main/java/com/x10/auction_house/market/provider/umbral/HttpUmbralMetadataProvider.java:28-60` - failure is converted into an unresolved record
- `backend/src/main/java/com/x10/auction_house/market/provider/umbral/UmbralMetadataHttpClient.java:9-17` - only per-item endpoints
- `backend/src/main/java/com/x10/auction_house/market/api/MarketSnapshotResponse.java:10-21` - response shape to extend
- `backend/src/main/java/com/x10/auction_house/market/service/MarketSnapshotQueryService.java:25-45` - assembly point
- `backend/src/main/java/com/x10/auction_house/market/domain/NormalizedAuction.java:20-22` - `variantKey` format
- `backend/src/main/resources/db/migration/V1__create_market_schema.sql:76-110` - cache tables
- `context/archive/2026-12-11-establish-market-data-freshness/umbral-market.openapi.yaml:59-82` - bulk endpoint

## Architecture Insights

- Packages follow `market/{api,config,domain,persistence,provider,service}`; providers sit behind interfaces with fakes in tests.
- Attribution is configuration-driven and attached to cache rows, so the "required attribution and item link" can come from `UmbralAttribution` rather than new config.
- Snapshot rows are a latest-only, re-ingestable cache (`V5` migration), so enrichment should be a read-time join or a separate cache, not stored in the row tables, unless planning decides otherwise.

## Historical Context (from prior changes)

- `context/archive/2026-12-11-establish-market-data-freshness/` - delivered the adapter, cache and Umbral spec.
- `context/archive/2026-12-19-data-analysis-and-optimisation/research.md` - the storage/read-path baseline.
- `context/foundation/roadmap.md:91` - states that S-07 owns the join.

## Related Research

No other `research.md` exists under `context/changes/`.

## Open Questions

1. **Variant key mapping (partly resolved, see Verified: bonus vs bkey).** `variantKey` is a stringified list of bonus IDs, while Umbral's `bkey` is a single value. For single-bonus auctions the bonus ID equals the `bkey`. Multi-bonus lists do not occur in the local data (verified), so `auction_rows.bonus` becomes a scalar `INTEGER` (see `storage-proposal.md`).
2. **Bulk path.** `/items` returns data per house (set/faction), not per item ID set, so it may not cover items absent from Umbral's scanned houses. Its `fields` list was not inspected. Coverage versus the item volume in a snapshot is unmeasured.
3. **Category taxonomy.** Umbral gives numeric `cls`/`sub`/`inv`. No ID-to-name table was found in the repo, so category names need a source or a static mapping.
4. **Expiry/retry policy** for unresolved entries (roadmap unknown, owner: team).
5. **Response shape.** Whether to embed metadata in the snapshot response (unpaginated, large) or expose a separate batch lookup endpoint is a design choice for `/10x-plan`.
6. Not inspected: existing Umbral tests in `src/test/.../provider/umbral`, and the frontend (it has no consumer of this data yet as far as the file list shows).
