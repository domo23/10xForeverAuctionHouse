# Research: WoW Forever market data API

**Date:** 2026-12-14  
**Change:** `establish-market-data-freshness`

## Scope

This document records research findings, live verification, risks, and decisions. The endpoint catalog, schemas, examples, and application contract are maintained in:

- [`api-spec.yaml`](./api-spec.yaml) — Blizzard provider and internal market API
- [`umbral-market.openapi.yaml`](./umbral-market.openapi.yaml) — required Umbral Market API subset

## Executive finding

Two integration paths are available:

1. **Blizzard Battle.net API** is the preferred authoritative source. OAuth and the WoW Forever auction routes work with the configured client, but freshness is not sufficient for the product target in the observed sample.
2. **Umbral Market** is a documented, unauthenticated community API with item metadata, bonus variants, tooltips, prices, and history. It also reflects approximately hourly Blizzard publication.

The one-minute freshness requirement is dropped: Blizzard provides fresh market data approximately once per hour, so the product contract follows the upstream publication cadence rather than promising a minute-level SLA.

## Authentication and provider constraints

Blizzard uses OAuth client credentials at `https://oauth.battle.net/token`. Tokens are sent as Bearer credentials to the regional API. Blizzard documents limits of 36,000 requests/hour and 100 requests/second; credentials must remain server-side.

Umbral requires no key or account. It requires a named `User-Agent`, visible `Data by Umbral Market` attribution, item links, and a maximum of 200 requests/minute per IP and endpoint. It recommends approximately one request per house per hour and prohibits selling or republishing the data as an independent feed/API.

See the OpenAPI files for exact request parameters, response schemas, and error contracts.

## Live Blizzard verification

The configured client was tested locally without printing or persisting secret values:

- OAuth token request: HTTP 200; bearer token and expiry returned.
- EU Forever namespace: `dynamic-forever-eu`; locale: `en_GB`.
- Ruleset index: HTTP 200; rulesets 1 (PvP), 15 (Roleplay PvP), 3 (Roleplay), and 2 (Normal).
- Each tested ruleset exposed fifteen auction-house mappings.
- Ruleset 15, house 110 returned HTTP 200 with 174,500 auction records.
- Its commodity endpoint returned HTTP 200 with 128,213 commodity records.
- Auction payloads contained item IDs, optional bonus-list IDs, quantity, buyout, and time-left data.
- Commodity payloads contained item IDs, quantity, unit price, and time-left data.

The exact verified payload shapes and samples are captured in `api-spec.yaml`; they are not duplicated here.

## Freshness evidence

The tested Blizzard house response had:

```text
Date: Fri, 11 Dec 2026 13:10:34 GMT
Last-Modified: Fri, 11 Dec 2026 12:37:22 GMT
Cache-Control: public, max-age=86400
```

The response was approximately 33 minutes old and contained no JSON freshness timestamp. The observed `max-age=86400` also means an intermediary may legally serve a response for up to 24 hours.

Implications:

- fetch time alone cannot establish data freshness;
- the adapter must retain and evaluate upstream freshness headers;
- stale or unknown data must be marked explicitly;
- a more frequent polling loop cannot compensate for an hourly or cached upstream snapshot.

## Item and bonus metadata

Blizzard's generic item route returned 404 for a traded Forever item during live testing. Blizzard media was available but supplied only media assets, not names, descriptions, or stats. No working Blizzard Forever bonus-ID expansion route was found.

Umbral provides the usable metadata path:

- `/item/{id}` for base item metadata and market variants;
- `prices[].bkey` for the bonus-list variant key;
- `prices[].sfx` for the suffix name;
- `/item/{id}/tooltip?...&bkey={bkey}` for rendered description/stat lines.

The provider marks computed or estimated tooltip values in `notes`. The complete contract and samples are in `umbral-market.openapi.yaml`.

## Open risks and decisions

- Treat ruleset and house IDs as provider data; do not hard-code numeric mappings.
- Preserve unresolved item and bonus IDs rather than dropping market listings.
- Keep provider timestamps and headers with every imported snapshot.
- Use bulk Umbral endpoints for house scans and history instead of per-item loops.
- Review Blizzard API terms before retaining raw data or serving historical snapshots.
- Decide whether to use Umbral as a clearly attributed fallback; both providers should be evaluated against the hourly upstream publication cadence.

## Recommended next validation

Run a time-series probe over multiple publication cycles for every target house. Record HTTP status, `Date`, `Last-Modified`, `ETag`, `Cache-Control`, response size, and fetch time. Compare source age—not fetch age—with the expected hourly publication cadence before implementing S-01.

## Sources

- [Blizzard API getting started](https://community.developer.battle.net/api/pages/content/documentation/guides/getting-started.json)
- [Blizzard WoW game-data API](https://community.developer.battle.net/api/pages/content/documentation/world-of-warcraft/game-data-apis.json)
- [Observed Blizzard Forever client](https://github.com/Pinta365/blizzard_api/blob/fbd12aa9411d4498c87fb96e63b2be6a9ba5b65a/src/wow_forever/auction_house.ts)
- [Umbral Market OpenAPI](https://umbralmarket.com/forever/openapi.json)
- [Umbral Market developer requirements](https://umbralmarket.com/forever/developers.txt)
- [Blizzard Developer API Terms](https://www.blizzard.com/en-us/legal/a2989b50-5f16-43b1-abec-2ae17cc09dd6/blizzard-developer-api-terms-of-use)
