# Research: item descriptions and bonus IDs

**Date:** 2026-12-11  
**Change:** `establish-market-data-freshness`

## Finding

Blizzard documents a generic item endpoint, but the live `static-forever-eu` namespace does not provide item descriptions reliably:

```http
GET https://eu.api.blizzard.com/data/wow/item/{itemId}
    ?namespace=static-forever-eu&locale=en_GB
```

For item `14290`, this returned HTTP 404 (`BLZWEBAPI00000404`). The same item is present in auction data.

Blizzard's media endpoint does work:

```http
GET /data/wow/media/item/{itemId}
    ?namespace=static-forever-eu&locale=en_GB
```

It returns `_links`, `id`, and `assets`, but no item name, description, stats, or bonus interpretation.

No working Blizzard Forever bonus lookup was found. These probes returned 404:

```http
GET /data/wow/item/bonus/{bonusId}
GET /data/wow/item/{itemId}/variant/{bonusId}
```

The auction payload's `item.bonus_lists` therefore cannot currently be expanded through a verified Blizzard Forever endpoint.

## Working community API

Umbral Market documents and serves WoW Forever item metadata:

```text
Base URL: https://umbralmarket.com/api/forever/v1
```

### Search an item ID by name

```http
GET /search?q=arachnidian+footpads&limit=10
```

Use this when only a name is known. The response includes item IDs, names, quality, and item-page URLs.

### Get base item metadata and variants

```http
GET /item/{itemId}?region=eu
```

Sample response for item `14290`:

```json
{
  "region": "eu",
  "item": {
    "id": 14290,
    "name": "Arachnidian Footpads",
    "q": 2,
    "ilvl": 51,
    "req": 46,
    "cls": 4,
    "sub": 1,
    "inv": 8,
    "icon": "inv_boots_05"
  },
  "prices": [
    {
      "set": "A",
      "label": "PvP",
      "faction": "alliance",
      "house": 110,
      "bkey": "12720",
      "sfx": "of the Owl",
      "minp": 19895,
      "mkt": 19895,
      "med": 19895,
      "qty": 4,
      "n": 4
    }
  ],
  "tsm": {
    "sold_per_day": 2.431,
    "sale_rate": 0.286,
    "avg_sale": 10100,
    "market": 13413,
    "historical": 12415
  }
}
```

The relevant fields are:

| Field | Meaning |
| --- | --- |
| `item.id` | Base Blizzard Forever item ID |
| `item.name` | Base item name |
| `item.q` | Quality, 0–7 |
| `item.ilvl` | Item level |
| `item.req` | Required level |
| `item.cls`, `item.sub` | Item class and subclass IDs |
| `item.inv` | Inventory/equipment slot ID |
| `item.icon` | WoW icon name |
| `prices[].bkey` | Bonus-list key for a variant |
| `prices[].sfx` | Variant suffix, such as `of the Owl` |

Umbral's documentation calls `bkey` the bonus-list key. A blank `bkey`/`sfx` represents the plain item.

### Get a tooltip for the base item or a bonus variant

```http
GET /item/{itemId}/tooltip?region=eu&house={houseId}&bkey={bonusKey}
```

Base item sample:

```json
{
  "name": "Arachnidian Footpads",
  "q": 2,
  "icon": "inv_boots_05",
  "lines": [
    {"t": "Item Level 51", "c": "y"},
    {"t": "Binds when equipped"},
    {"t": "Feet", "r": "Cloth"},
    {"t": "46 Armor"},
    {"t": "Durability 35 / 35"},
    {"t": "Requires Level 46"},
    {"k": "money", "t": "Sell Price:", "m": 7725}
  ],
  "price": null,
  "notes": [
    "Estimated from the WoW Forever client data, stats can be a few points off"
  ]
}
```

Bonus variant sample for `bkey=12745`:

```json
{
  "name": "Arachnidian Footpads of the Sorcerer",
  "lines": [
    {"t": "Item Level 51", "c": "y"},
    {"t": "Binds when equipped"},
    {"t": "Feet", "r": "Cloth"},
    {"t": "46 Armor"},
    {"t": "+12 Intellect", "c": "g"},
    {"t": "+7 Stamina", "c": "g"},
    {"t": "+6 Spell Power", "c": "g"},
    {"t": "Durability 35 / 35"},
    {"t": "Requires Level 46"},
    {"k": "money", "t": "Sell Price:", "m": 7725}
  ],
  "notes": [
    "Suffix values computed from the client's stat budget",
    "Estimated from the WoW Forever client data, stats can be a few points off"
  ]
}
```

`lines[]` is intentionally line-oriented because it represents the game's tooltip. The backend should preserve the raw lines and optionally parse known stat lines into structured values.

## Recommended integration

1. Use Blizzard auction records as the authoritative source for listing IDs, quantities, prices, item IDs, and raw `bonus_lists`.
2. Resolve names and base item metadata through Umbral `/item/{id}` or `/search`.
3. Resolve a variant description through `/item/{id}/tooltip?...&bkey={bonusId}`.
4. Cache metadata by `(region, itemId)` and tooltips by `(region, itemId, bkey)`.
5. Mark tooltip stats as estimated and retain the provider's `notes`.
6. Preserve unresolved variants instead of dropping auctions when metadata is unavailable.

## Data quality and terms

Umbral states that:

- Blizzard Forever item IDs and the game's/Wowhead's Forever database IDs are shared.
- some Forever items are not available through Blizzard's own item endpoint.
- item names should be linked to `https://umbralmarket.com/forever/item/{id}`.
- displayed prices require visible `Data by Umbral Market` attribution.
- the provider must not be used to sell or republish the data as an independent price feed/API.

Sources:

- [Blizzard WoW game-data API reference](https://community.developer.battle.net/api/pages/content/documentation/world-of-warcraft/game-data-apis.json)
- [Umbral Market developer documentation](https://umbralmarket.com/forever/developers.txt)
- [Umbral item endpoint](https://umbralmarket.com/api/forever/v1/item/14290?region=eu)
- [Umbral tooltip endpoint](https://umbralmarket.com/api/forever/v1/item/14290/tooltip?region=eu&house=110&bkey=12745)
