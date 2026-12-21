-- Snapshot rows are a latest-only, re-ingestable cache: drop and recreate them compactly, no backfill.
DELETE FROM market_snapshots;

DROP TABLE auction_rows;
DROP TABLE commodity_rows;

CREATE TABLE auction_rows (
    snapshot_id BIGINT NOT NULL REFERENCES market_snapshots(id) ON DELETE CASCADE,
    auction_id BIGINT NOT NULL,
    item_id INTEGER NOT NULL,
    quantity INTEGER NOT NULL,
    buyout_copper BIGINT,
    bid_copper BIGINT,
    -- 0 SHORT, 1 MEDIUM, 2 LONG, 3 VERY_LONG
    time_left SMALLINT,
    -- NULL when the auction has no bonus lists
    bonus INTEGER[],
    PRIMARY KEY (snapshot_id, auction_id)
);

CREATE TABLE commodity_levels (
    snapshot_id BIGINT NOT NULL REFERENCES market_snapshots(id) ON DELETE CASCADE,
    item_id INTEGER NOT NULL,
    unit_price_copper BIGINT NOT NULL,
    quantity INTEGER NOT NULL,
    listings INTEGER NOT NULL,
    PRIMARY KEY (snapshot_id, item_id, unit_price_copper)
);

-- Without snapshots and validators every house is re-fetched in full instead of answered with 304.
UPDATE discovered_houses
SET last_modified_header = NULL,
    commodity_last_modified_header = NULL,
    source_last_modified_at = NULL,
    last_read_at = NULL;

-- Rollback (use in a new migration; data is re-ingested by the next probe):
--
-- DELETE FROM market_snapshots;
-- DROP TABLE commodity_levels;
-- DROP TABLE auction_rows;
--
-- CREATE TABLE auction_rows (
--     id BIGSERIAL PRIMARY KEY,
--     snapshot_id BIGINT NOT NULL REFERENCES market_snapshots(id) ON DELETE CASCADE,
--     auction_id BIGINT NOT NULL,
--     item_id BIGINT NOT NULL,
--     variant_key VARCHAR(512),
--     quantity BIGINT NOT NULL,
--     buyout_copper BIGINT,
--     bid_copper BIGINT,
--     time_left VARCHAR(64),
--     bonus_lists JSONB NOT NULL DEFAULT '[]'::jsonb
-- );
-- CREATE INDEX ix_auction_rows_snapshot ON auction_rows (snapshot_id);
-- CREATE INDEX ix_auction_rows_item ON auction_rows (item_id);
--
-- CREATE TABLE commodity_rows (
--     id BIGSERIAL PRIMARY KEY,
--     snapshot_id BIGINT NOT NULL REFERENCES market_snapshots(id) ON DELETE CASCADE,
--     auction_id BIGINT NOT NULL,
--     item_id BIGINT NOT NULL,
--     quantity BIGINT NOT NULL,
--     unit_price_copper BIGINT NOT NULL,
--     time_left VARCHAR(64)
-- );
-- CREATE INDEX ix_commodity_rows_snapshot ON commodity_rows (snapshot_id);
-- CREATE INDEX ix_commodity_rows_item ON commodity_rows (item_id);
--
-- ALTER SEQUENCE auction_rows_id_seq INCREMENT BY 50;
-- ALTER SEQUENCE commodity_rows_id_seq INCREMENT BY 50;
--
-- UPDATE discovered_houses
-- SET last_modified_header = NULL, commodity_last_modified_header = NULL,
--     source_last_modified_at = NULL, last_read_at = NULL;
