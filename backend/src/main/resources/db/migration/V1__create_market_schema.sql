CREATE TABLE discovered_houses (
    id BIGSERIAL PRIMARY KEY,
    region VARCHAR(16) NOT NULL,
    ruleset_id BIGINT NOT NULL,
    ruleset_name VARCHAR(255),
    house_id BIGINT NOT NULL,
    house_name VARCHAR(255),
    etag VARCHAR(512),
    last_modified_header VARCHAR(255),
    source_last_modified_at TIMESTAMPTZ,
    last_read_at TIMESTAMPTZ,
    CONSTRAINT uq_discovered_house UNIQUE (region, ruleset_id, house_id)
);

CREATE INDEX ix_discovered_houses_region_ruleset_house
    ON discovered_houses (region, ruleset_id, house_id);

CREATE TABLE market_snapshots (
    id BIGSERIAL PRIMARY KEY,
    house_id BIGINT NOT NULL REFERENCES discovered_houses(id),
    source VARCHAR(64) NOT NULL,
    fetched_at TIMESTAMPTZ NOT NULL,
    source_last_modified_at TIMESTAMPTZ,
    freshness_seconds BIGINT,
    freshness_status VARCHAR(16) NOT NULL,
    CONSTRAINT uq_market_snapshot_house_fetched UNIQUE (house_id, fetched_at)
);

CREATE INDEX ix_market_snapshots_latest
    ON market_snapshots (house_id, fetched_at DESC);

CREATE TABLE auction_rows (
    id BIGSERIAL PRIMARY KEY,
    snapshot_id BIGINT NOT NULL REFERENCES market_snapshots(id) ON DELETE CASCADE,
    auction_id BIGINT NOT NULL,
    item_id BIGINT NOT NULL,
    variant_key VARCHAR(512),
    quantity BIGINT NOT NULL,
    buyout_copper BIGINT,
    bid_copper BIGINT,
    time_left VARCHAR(64),
    bonus_lists JSONB NOT NULL DEFAULT '[]'::jsonb
);

CREATE INDEX ix_auction_rows_snapshot ON auction_rows (snapshot_id);
CREATE INDEX ix_auction_rows_item ON auction_rows (item_id);

CREATE TABLE commodity_rows (
    id BIGSERIAL PRIMARY KEY,
    snapshot_id BIGINT NOT NULL REFERENCES market_snapshots(id) ON DELETE CASCADE,
    auction_id BIGINT NOT NULL,
    item_id BIGINT NOT NULL,
    quantity BIGINT NOT NULL,
    unit_price_copper BIGINT NOT NULL,
    time_left VARCHAR(64)
);

CREATE INDEX ix_commodity_rows_snapshot ON commodity_rows (snapshot_id);
CREATE INDEX ix_commodity_rows_item ON commodity_rows (item_id);

CREATE TABLE refresh_attempts (
    id BIGSERIAL PRIMARY KEY,
    house_id BIGINT NOT NULL REFERENCES discovered_houses(id),
    started_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    outcome VARCHAR(32) NOT NULL,
    provider_status INTEGER,
    request_id VARCHAR(255),
    error_code VARCHAR(255),
    error_message TEXT
);

CREATE INDEX ix_refresh_attempts_house_started
    ON refresh_attempts (house_id, started_at DESC);

CREATE TABLE item_metadata_cache (
    id BIGSERIAL PRIMARY KEY,
    region VARCHAR(16) NOT NULL,
    item_id BIGINT NOT NULL,
    name VARCHAR(512),
    properties JSONB NOT NULL DEFAULT '{}'::jsonb,
    resolved BOOLEAN NOT NULL,
    provider_note TEXT,
    attribution_text VARCHAR(255),
    attribution_url VARCHAR(1024),
    item_url VARCHAR(1024),
    fetched_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_item_metadata_cache UNIQUE (region, item_id)
);

CREATE INDEX ix_item_metadata_cache_item ON item_metadata_cache (item_id);

CREATE TABLE item_variant_metadata_cache (
    id BIGSERIAL PRIMARY KEY,
    region VARCHAR(16) NOT NULL,
    item_id BIGINT NOT NULL,
    bonus_key VARCHAR(512) NOT NULL,
    tooltip TEXT,
    properties JSONB NOT NULL DEFAULT '{}'::jsonb,
    resolved BOOLEAN NOT NULL,
    provider_note TEXT,
    attribution_text VARCHAR(255),
    attribution_url VARCHAR(1024),
    item_url VARCHAR(1024),
    fetched_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_item_variant_metadata_cache UNIQUE (region, item_id, bonus_key)
);

CREATE INDEX ix_item_variant_metadata_cache_item
    ON item_variant_metadata_cache (item_id);
