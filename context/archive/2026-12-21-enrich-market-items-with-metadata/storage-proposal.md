# Storage proposal: Umbral tooltip data

Source analysis: `umbral-tooltip-options-full.md` (32,622 tooltips).
Goal: filter by **stats, item type, required level, weapon DPS / damage / speed**; keep everything else retrievable without filtering.

## Findings

- **Granularity is the variant.** A tooltip is keyed by `(id, bkey)`. "Viking Sword of the Tiger" has different stats and damage than the base item. 26,180 of 32,622 tooltips have a `bkey`. Existing `item_variant_metadata_cache` already uses `(region, item_id, bonus_key)`.
- **Filterable fields are small and closed.**
  - Stats: 40 distinct names (Stamina, Intellect, Spell Power, resistances, ...).
  - Item type: `meta.cls` / `meta.sub` / `meta.inv` (stable numeric IDs).
  - `required_level`, weapon min/max damage, speed, dps: parsed from `Requires Level N`, `N - N Damage` / `Speed N`, `(N damage per second)`.
- **Parsing gotchas.**
  - Elemental weapon damage lines ("N - N Fire Damage"): 18 items.
  - One weapon has "Adds N damage per second".
  - Green and white `+N X` stats both exist; merge into one stat table.
  - `Armor` appears as a stat (21x) and as its own line; store armor in a column.
- **Long tail (not filtered).** Set bonuses, use/equip/proc effects, reagents, teaches, descriptions, class restrictions, skill requirements, unique flags, sell price, durability.
- **Tooltip `price` is Umbral's, not ours.** Ignore it; we use our own auction data.

## Schema: three tables

Hot typed table + normalized stats + cold blob. Do not put everything in JSONB.

```sql
-- 1. Hot: one row per item variant, typed columns for filtering
CREATE TABLE item_variants (
    item_id        INTEGER  NOT NULL,
    bonus_id       INTEGER  NOT NULL DEFAULT 0,       -- Umbral bkey (numeric, max 13099); 0 = base item
    suffix_name    VARCHAR(64),                       -- e.g. "of the Tiger"
    name           VARCHAR(512) NOT NULL,
    quality        SMALLINT NOT NULL,                 -- q 0..5
    icon           VARCHAR(128),
    item_level     SMALLINT,
    required_level SMALLINT,                          -- NULL = none
    item_class     SMALLINT NOT NULL,                 -- meta.cls  (2 weapon, 4 armor, ...)
    item_subclass  SMALLINT NOT NULL,                 -- meta.sub  (sword, mace, cloth, ...)
    inventory_type SMALLINT,                          -- meta.inv  (slot)
    binding        VARCHAR(16),
    armor          INTEGER,
    -- weapon-only, NULL otherwise
    weapon_speed   NUMERIC(4,2),
    weapon_min_dmg INTEGER,
    weapon_max_dmg INTEGER,
    weapon_dps     NUMERIC(6,2),
    crafted        BOOLEAN NOT NULL DEFAULT FALSE,
    source         VARCHAR(16),                       -- client | api (data quality)
    fetched_at     TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (item_id, bonus_id)
);
CREATE INDEX ix_iv_type   ON item_variants (item_class, item_subclass, inventory_type);
CREATE INDEX ix_iv_reqlvl ON item_variants (required_level);
CREATE INDEX ix_iv_dps    ON item_variants (weapon_dps)   WHERE weapon_dps IS NOT NULL;
CREATE INDEX ix_iv_speed  ON item_variants (weapon_speed) WHERE weapon_speed IS NOT NULL;

-- 2. Stats: one row per (variant, stat)
CREATE TABLE stat_types (
    id    SMALLINT PRIMARY KEY,
    code  VARCHAR(48) UNIQUE NOT NULL,   -- STAMINA, SPELL_POWER, FIRE_RESISTANCE, ...
    label VARCHAR(64) NOT NULL           -- original tooltip text
);
CREATE TABLE item_variant_stats (
    item_id     INTEGER NOT NULL,
    bonus_id    INTEGER NOT NULL,
    stat_id     SMALLINT NOT NULL REFERENCES stat_types(id),
    value       INTEGER NOT NULL,
    PRIMARY KEY (item_id, bonus_id, stat_id),
    FOREIGN KEY (item_id, bonus_id) REFERENCES item_variants ON DELETE CASCADE
);
CREATE INDEX ix_ivs_stat_value ON item_variant_stats (stat_id, value DESC);

-- 3. Cold: everything else, never filtered
CREATE TABLE item_variant_details (
    item_id     INTEGER NOT NULL,
    bonus_id    INTEGER NOT NULL,
    tooltip     JSONB NOT NULL,                -- original `lines` array, for rendering
    extras      JSONB NOT NULL DEFAULT '{}',   -- set, effects, reagents, teaches, class restrictions, durability, sell price, notes
    attribution_text VARCHAR(255),
    attribution_url  VARCHAR(1024),
    item_url         VARCHAR(1024),
    PRIMARY KEY (item_id, bonus_id),
    FOREIGN KEY (item_id, bonus_id) REFERENCES item_variants ON DELETE CASCADE
);
```

## Rationale

- **Stats as rows.** "Stamina >= 10 AND Intellect >= 5" is an indexed `GROUP BY ... HAVING` / `INTERSECT`. A new stat is a new `stat_types` row, no migration. 40 nullable columns would be sparse and rigid; JSONB GIN handles numeric ranges poorly.
- **Type, level, weapon fields as typed columns.** Single-valued, so B-tree ranges (`dps BETWEEN`, `required_level <= 40`) are cheapest. Numeric `cls/sub/inv` IDs avoid depending on tooltip strings; keep a small label lookup.
- **Cold table keeps the hot table narrow.** Full `lines` + effects are a few KB per item (~100 MB at ~32k rows). Filter queries scan only `item_variants`; the "full info" endpoint is one PK lookup. Keeping original `lines` lets the UI render a faithful tooltip.
- **Elemental weapon damage** (18 items) lives in `extras` for now; if it must be filterable, add `item_variant_bonus_damage(school, min, max)`.
- **Possible later additions:** required-skill / class-restriction tables, `unique` / `set_name` columns for set filtering.

## Relation to existing schema

- Replaces `item_metadata_cache` / `item_variant_metadata_cache` for Umbral data (their opaque `properties` JSONB can't be filtered efficiently).
- Join: `item_variants.bonus_id = auction_rows.bonus_id` with the same `item_id`; base item = `0`. This relies on `auction_rows.bonus_id` being a scalar `INTEGER NOT NULL DEFAULT 0` (see "Single-valued `bonus` column"). `bkey` is a single numeric ID (all 90 distinct values numeric, max 13099, 1:1 with suffix name, shared across items), not the stringified list from `NormalizedAuction.variantKeyOf`.
- Drop `region` from the key unless Umbral data differs per region.
- Ingestion: batch/periodic from `umbral-tooltips.jsonl`; idempotent upsert per variant (delete + reinsert its stats in one transaction).

## Next steps

1. Done: Umbral `bkey` equals `auction_rows.bonus` (e.g. item 3186 / bkey 12727), and `bonus` has at most one value per row; see `research.md`, "Verified: bonus vs bkey".
2. Flyway migration `V6__item_variants.sql`.
3. JSONL parser + upsert ingestion.

## Fast search: joining with live auctions

### Size budget (500 MB limit)

Estimates from `umbral-tooltips.jsonl` (32,622 variants):

| Object | Rows | Approx. size |
|---|---|---|
| `item_variants` + indexes | 32k | ~8-12 MB |
| `item_variant_stats` + index | ~130k | ~10-15 MB |
| `item_variant_details` (`lines` ~1 KB raw, 5.7 MB gzipped) | 32k | ~25-35 MB |
| Auction data (latest-only, V5 compact) | varies | existing budget |

Metadata totals roughly 50-60 MB, so it fits. Keep it small: no `region` in the key, `SMALLINT` ids where possible, and store Umbral's repeated attribution/terms text once as a constant, not per row.

### Do not materialize the join with auctions

Auction data changes about once per hour (the source refreshes hourly; the backend probes every minute, and most probes find nothing new). Snapshots are latest-only. A materialized view of the full join would still duplicate the largest table and eat the 500 MB, and a full `REFRESH` would rescan all houses on every new snapshot. Join at query time instead; it is cheap because the metadata side is small and indexed.

### Single-valued `bonus` column (type change `INTEGER[]` to `INTEGER`)

Verified on the local data: every `auction_rows.bonus` holds at most one value (see `research.md`, "Verified: bonus vs bkey"). So the array is unnecessary, and `bonus_id = ANY(auction_rows.bonus)` would not use a plain index well. Instead of keeping a separate resolved column next to the array:

- Drop `auction_rows.bonus` (`INTEGER[]`) and add `bonus_id INTEGER NOT NULL DEFAULT 0` in `V6` (`0` = no bonus, which matches the base item `bonus_id = 0`). The new column is named `bonus_id`, matching `item_variants.bonus_id`. There is no second bonus column on `auction_rows`, no lookup of known variants at ingest, and a 4-byte int replaces the array, which saves space.
- Migration: clear snapshots and reset house validators like V5 (rows are re-ingested), or if keeping data: add `bonus_id`, backfill `COALESCE(bonus[1], 0)`, drop `bonus`. Both are safe because there is at most one element.
- Ingest writes `bonusLists.get(0)`, or `0` when empty. If Blizzard ever sends more than one bonus ID, take the first and log a warning (multi-bonus lists have not been seen in the data).
- The join is a plain equi-join `a.bonus_id = v.bonus_id` on `(item_id, bonus_id)` against the `item_variants` primary key. A listing whose bonus has no stored variant simply has no match, and the fetcher picks up the pair.
- Index on the auction side: `auction_rows (snapshot_id, item_id, bonus_id)`.
- No GIN index is needed.

### Plain view as the query model

```sql
CREATE VIEW v_auction_search AS
SELECT a.snapshot_id, a.auction_id, a.item_id, a.bonus AS bonus_id, a.quantity,
       a.buyout_copper, a.bid_copper, a.time_left,
       v.name, v.suffix_name, v.quality, v.required_level,
       v.item_class, v.item_subclass, v.inventory_type,
       v.weapon_dps, v.weapon_speed, v.weapon_min_dmg, v.weapon_max_dmg, v.armor
FROM auction_rows a
JOIN item_variants v ON v.item_id = a.item_id AND v.bonus_id = a.bonus;
```

A plain view stores nothing and the planner inlines it, so it is only a convenience.

### Two-step search flow (small side first)

1. Filter metadata to candidate `(item_id, bonus_id)` using only small tables:

   ```sql
   SELECT v.item_id, v.bonus_id
   FROM item_variants v
   WHERE v.item_class = 2 AND v.item_subclass = 7
     AND v.required_level <= 40
     AND v.weapon_dps >= 15
     AND EXISTS (SELECT 1 FROM item_variant_stats s
                 WHERE s.item_id = v.item_id AND s.bonus_id = v.bonus_id
                   AND s.stat_id = :strength AND s.value >= 5);
   ```

   Repeat the `EXISTS` once per required stat.
2. Join the candidates to the latest snapshot of the selected house, aggregate (min unit price, total quantity per variant), then sort and paginate.

### Optional: small materialized rollup

Only if `EXPLAIN ANALYZE` shows the join is too slow, materialize the aggregate, never the rows:

```sql
CREATE MATERIALIZED VIEW mv_variant_market AS
SELECT snapshot_id, item_id, bonus_id,
       MIN(buyout_copper / NULLIF(quantity, 0)) AS min_unit_price,
       SUM(quantity) AS total_qty,
       COUNT(*) AS listings
FROM auction_rows
GROUP BY snapshot_id, item_id, bonus_id;
CREATE UNIQUE INDEX ON mv_variant_market (snapshot_id, item_id, bonus_id);
```

It is a fraction of `auction_rows` size and can be refreshed `CONCURRENTLY` after each ingest (needs the unique index). Limit it to the latest snapshot per house.

### Cache hot filters in the backend

Hot metadata columns are ~15 MB and change rarely. The backend can cache the candidate sets per filter combination and only hit Postgres for the auction join.

### Recommendation

1. Replace `auction_rows.bonus` with a scalar `bonus_id INTEGER NOT NULL DEFAULT 0` (V6).
2. Use the two-step query: metadata filter, then indexed join to the latest snapshot.
3. Skip materialized views until measured; then use only the small per-variant rollup, never a materialized full join.
4. Keep snapshots latest-only to stay within 500 MB.

## Filtering by price (from `auction_rows`)

Price lives on the big, hourly-changing, per-house side, so it cannot be added to `item_variants` (shared across houses, stale after each refresh). It is a filter on the join, not on the metadata.

### What "price" means

- Gear and weapons (the filterable items) are non-commodity: one `auction_rows` row per listing, with `buyout_copper` (nullable when bid-only) and `quantity`.
- Filter on `buyout_copper` for single items, or on unit price `buyout_copper / quantity` if stacks are possible. Decide once; the rollup below uses unit price.
- Commodities (`commodity_levels`, `unit_price_copper`) are reagents/consumables with no stats or weapon fields; price filtering there does not need the metadata join.

### Query shape: one SQL statement, let the planner order the join

```sql
SELECT a.item_id, a.bonus AS bonus_id, v.name, v.suffix_name,
       MIN(a.buyout_copper) AS min_buyout, COUNT(*) AS listings
FROM auction_rows a
JOIN item_variants v ON v.item_id = a.item_id AND v.bonus_id = a.bonus
WHERE a.snapshot_id = :snapshot
  AND a.buyout_copper BETWEEN :minPrice AND :maxPrice
  AND v.item_class = 2 AND v.item_subclass = 7
  AND v.required_level <= 40 AND v.weapon_dps >= 15
  AND EXISTS (SELECT 1 FROM item_variant_stats s
              WHERE s.item_id = v.item_id AND s.bonus_id = v.bonus_id
                AND s.stat_id = :strength AND s.value >= 5)
GROUP BY a.item_id, a.bonus, v.name, v.suffix_name
ORDER BY min_buyout
LIMIT 50;
```

This replaces the strict two-step flow: price, type and stat filters are combined, and Postgres picks the more selective side first. A snapshot holds only thousands of rows per house, so either order is fast with the right indexes.

### Indexes on `auction_rows`

```sql
-- variant join + price filter, index-only scan possible
CREATE INDEX ix_auction_rows_search
    ON auction_rows (snapshot_id, item_id, bonus_id) INCLUDE (buyout_copper, quantity);
-- price-first plans (cheapest listings of a snapshot)
CREATE INDEX ix_auction_rows_price
    ON auction_rows (snapshot_id, buyout_copper) WHERE buyout_copper IS NOT NULL;
```

Each index adds about 15-25 bytes/row; check the size budget against the real row count before adding both. The existing PK `(snapshot_id, auction_id)` stays.

### When to use the rollup

If per-listing filtering is too slow, or the UI shows one row per variant ("from 12g, 5 listed"), filter on the rollup instead:

```sql
SELECT r.item_id, r.bonus_id, r.min_unit_price, r.listings, v.name
FROM mv_variant_market r
JOIN item_variants v USING (item_id, bonus_id)
WHERE r.snapshot_id = :snapshot
  AND r.min_unit_price BETWEEN :minPrice AND :maxPrice
  AND v.item_class = 2 AND v.weapon_dps >= 15;
```

It is much smaller than `auction_rows`, so the price filter is cheap. The trade-off is that it filters on the cheapest listing per variant, not on every listing; use `auction_rows` when the user needs all listings in a price range.

### Notes

- Prices are per house/snapshot: always filter by `snapshot_id` (resolve the latest snapshot for the house first).
- Bid-only auctions (`buyout_copper IS NULL`): exclude them from the buyout filter, or add a separate `bid_copper` filter.
- Do not copy price into `item_variants` or the stats table; it is per house, so it would need a per-house copy of 32k+ rows and an update after every hourly refresh.

## Decision: price filter on min/max per variant (supersedes the per-listing query above)

Only the cheapest and most expensive listing of an item variant matter, so filter on a small per-variant summary instead of `auction_rows`. Use the summary as the primary search path; the per-listing queries above are only needed for a "show all listings" drill-down.

### Summary table written at ingest (not a materialized view)

```sql
CREATE TABLE variant_price_summary (
    snapshot_id BIGINT   NOT NULL REFERENCES market_snapshots(id) ON DELETE CASCADE,
    item_id     INTEGER  NOT NULL,
    bonus_id    INTEGER  NOT NULL DEFAULT 0,
    min_buyout  BIGINT   NOT NULL,
    max_buyout  BIGINT   NOT NULL,
    listings    INTEGER  NOT NULL,
    PRIMARY KEY (snapshot_id, item_id, bonus_id)
);
CREATE INDEX ix_vps_price ON variant_price_summary (snapshot_id, min_buyout);
```

- Filled from the same ingest that writes `auction_rows`:
  `INSERT ... SELECT snapshot_id, item_id, bonus_id, MIN(buyout_copper), MAX(buyout_copper), COUNT(*) FROM auction_rows WHERE snapshot_id = :new AND buyout_copper IS NOT NULL GROUP BY 1,2,3`.
- Why a table, not a `MATERIALIZED VIEW`: it is built incrementally per house snapshot, `ON DELETE CASCADE` removes old summaries with the snapshot, and no full `REFRESH` over all houses is needed.
- Size: one row per distinct variant listed in a house (a few thousand), about 50 bytes/row with PK, so well under 1-2 MB per house. Keep latest snapshot only, like `auction_rows`.
- If stacks of gear are possible, store unit price (`buyout_copper / quantity`) instead of the raw buyout; otherwise raw buyout is fine.

### Final search query

```sql
SELECT p.item_id, p.bonus_id, v.name, v.suffix_name,
       p.min_buyout, p.max_buyout, p.listings
FROM variant_price_summary p
JOIN item_variants v USING (item_id, bonus_id)
WHERE p.snapshot_id = :snapshot
  AND p.min_buyout <= :maxPrice AND p.max_buyout >= :minPrice   -- price range overlaps the filter
  AND v.item_class = 2 AND v.item_subclass = 7
  AND v.required_level <= 40 AND v.weapon_dps >= 15
  AND EXISTS (SELECT 1 FROM item_variant_stats s
              WHERE s.item_id = v.item_id AND s.bonus_id = v.bonus_id
                AND s.stat_id = :strength AND s.value >= 5)
ORDER BY p.min_buyout
LIMIT 50;
```

Overlap semantics matter: "price between X and Y" usually means a listing exists in that range; `min <= Y AND max >= X` is the cheap approximation (it can match a variant whose listings all fall outside the range but straddle it). If the UI means "cheapest price is within X..Y", use `p.min_buyout BETWEEN :minPrice AND :maxPrice`, which is exact and uses `ix_vps_price`. Pick one and keep it consistent.

### Refresh cadence

- The summary is rebuilt only when a house gets a new snapshot (about once per hour), not on the 1-minute probes that return "not modified". The write cost is negligible.
- Because data is stable for an hour, the backend can cache search results per `(snapshot_id, filters)` and invalidate on a new snapshot.
- A materialized view with `REFRESH ... CONCURRENTLY` would also be acceptable at this cadence, but a table keyed by `snapshot_id` is still preferred: it is incremental per house and cleans itself up with snapshot deletion.

### Consequences

- `auction_rows` needs no search indexes beyond its PK, which saves space against the 500 MB limit; the extra `ix_auction_rows_search` / `ix_auction_rows_price` indexes above become optional (only for listing drill-down).
- The scalar `auction_rows.bonus_id` is still needed to build the summary and for drill-down.
- Search touches only small tables (`variant_price_summary`, `item_variants`, `item_variant_stats`), so no materialized join is required.
