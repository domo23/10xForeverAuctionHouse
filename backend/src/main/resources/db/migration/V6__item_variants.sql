-- Umbral tooltip metadata: one hot row per (item, bonus) variant, normalized stats, cold tooltip details.
CREATE TABLE item_variants (
    item_id INTEGER NOT NULL,
    -- Umbral bkey; 0 = base item
    bonus_id INTEGER NOT NULL DEFAULT 0,
    suffix_name VARCHAR(64),
    name VARCHAR(512) NOT NULL,
    quality SMALLINT NOT NULL,
    icon VARCHAR(128),
    item_level SMALLINT,
    required_level SMALLINT,
    item_class SMALLINT NOT NULL,
    item_subclass SMALLINT NOT NULL,
    inventory_type SMALLINT,
    binding VARCHAR(16),
    armor INTEGER,
    -- weapon-only, NULL otherwise
    weapon_speed NUMERIC(4,2),
    weapon_min_dmg INTEGER,
    weapon_max_dmg INTEGER,
    weapon_dps NUMERIC(6,2),
    crafted BOOLEAN NOT NULL DEFAULT FALSE,
    -- client | api
    source VARCHAR(16),
    fetched_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (item_id, bonus_id)
);
CREATE INDEX ix_iv_type ON item_variants (item_class, item_subclass, inventory_type);
CREATE INDEX ix_iv_reqlvl ON item_variants (required_level);
CREATE INDEX ix_iv_dps ON item_variants (weapon_dps) WHERE weapon_dps IS NOT NULL;
CREATE INDEX ix_iv_speed ON item_variants (weapon_speed) WHERE weapon_speed IS NOT NULL;

CREATE TABLE stat_types (
    id SMALLINT PRIMARY KEY,
    code VARCHAR(48) UNIQUE NOT NULL,
    -- original tooltip text
    label VARCHAR(64) NOT NULL
);

CREATE TABLE item_variant_stats (
    item_id INTEGER NOT NULL,
    bonus_id INTEGER NOT NULL,
    stat_id SMALLINT NOT NULL REFERENCES stat_types(id),
    value INTEGER NOT NULL,
    PRIMARY KEY (item_id, bonus_id, stat_id),
    FOREIGN KEY (item_id, bonus_id) REFERENCES item_variants ON DELETE CASCADE
);
CREATE INDEX ix_ivs_stat_value ON item_variant_stats (stat_id, value DESC);

CREATE TABLE item_variant_details (
    item_id INTEGER NOT NULL,
    bonus_id INTEGER NOT NULL,
    -- original tooltip `lines` array
    tooltip JSONB NOT NULL,
    -- set, effects, reagents, teaches, class restrictions, durability, sell price, notes
    extras JSONB NOT NULL DEFAULT '{}',
    attribution_text VARCHAR(255),
    attribution_url VARCHAR(1024),
    item_url VARCHAR(1024),
    PRIMARY KEY (item_id, bonus_id),
    FOREIGN KEY (item_id, bonus_id) REFERENCES item_variants ON DELETE CASCADE
);

-- Labels (tooltip slot + type text) seeded once from the Umbral sample; unseen combinations have no row, hence no label.
CREATE TABLE item_categories (
    item_class SMALLINT NOT NULL,
    item_subclass SMALLINT NOT NULL,
    inventory_type SMALLINT NOT NULL,
    label VARCHAR(64),
    PRIMARY KEY (item_class, item_subclass, inventory_type)
);

INSERT INTO item_categories (item_class, item_subclass, inventory_type, label) VALUES
(1, 0, 18, 'Bag'),
(1, 1, 18, 'Bag Soul Bag'),
(1, 2, 18, 'Bag Herb Bag'),
(1, 3, 18, 'Bag Enchanting Bag'),
(1, 11, 18, 'Bag Reagent Bag'),
(2, 0, 13, 'One-Hand Axe'),
(2, 0, 21, 'Main Hand Axe'),
(2, 1, 17, 'Two-Hand Axe'),
(2, 2, 15, 'Ranged Bow'),
(2, 3, 26, 'Ranged Gun'),
(2, 4, 13, 'One-Hand Mace'),
(2, 4, 21, 'Main Hand Mace'),
(2, 5, 17, 'Two-Hand Mace'),
(2, 6, 17, 'Two-Hand Polearm'),
(2, 7, 13, 'One-Hand Sword'),
(2, 7, 21, 'Main Hand Sword'),
(2, 8, 17, 'Two-Hand Sword'),
(2, 10, 17, 'Two-Hand Staff'),
(2, 13, 13, 'One-Hand Fist Weapon'),
(2, 13, 21, 'Main Hand Fist Weapon'),
(2, 13, 22, 'Off Hand Fist Weapon'),
(2, 15, 13, 'One-Hand Dagger'),
(2, 15, 21, 'Main Hand Dagger'),
(2, 16, 25, 'Thrown'),
(2, 18, 26, 'Ranged Crossbow'),
(2, 19, 26, 'Ranged Wand'),
(2, 20, 17, 'Two-Hand Fishing Pole'),
(4, 0, 2, 'Miscellaneous Neck'),
(4, 0, 4, 'Miscellaneous Shirt'),
(4, 0, 11, 'Miscellaneous Finger'),
(4, 0, 12, 'Miscellaneous Trinket'),
(4, 0, 19, 'Miscellaneous Tabard'),
(4, 0, 20, 'Miscellaneous Chest'),
(4, 0, 23, 'Miscellaneous Held In Off-hand'),
(4, 1, 1, 'Head Cloth'),
(4, 1, 3, 'Shoulder Cloth'),
(4, 1, 5, 'Chest Cloth'),
(4, 1, 6, 'Waist Cloth'),
(4, 1, 7, 'Legs Cloth'),
(4, 1, 8, 'Feet Cloth'),
(4, 1, 9, 'Wrist Cloth'),
(4, 1, 10, 'Hands Cloth'),
(4, 1, 16, 'Back Cloth'),
(4, 1, 20, 'Chest Cloth'),
(4, 2, 1, 'Head Leather'),
(4, 2, 3, 'Shoulder Leather'),
(4, 2, 5, 'Chest Leather'),
(4, 2, 6, 'Waist Leather'),
(4, 2, 7, 'Legs Leather'),
(4, 2, 8, 'Feet Leather'),
(4, 2, 9, 'Wrist Leather'),
(4, 2, 10, 'Hands Leather'),
(4, 2, 20, 'Chest Leather'),
(4, 3, 1, 'Head Mail'),
(4, 3, 3, 'Shoulder Mail'),
(4, 3, 5, 'Chest Mail'),
(4, 3, 6, 'Waist Mail'),
(4, 3, 7, 'Legs Mail'),
(4, 3, 8, 'Feet Mail'),
(4, 3, 9, 'Wrist Mail'),
(4, 3, 10, 'Hands Mail'),
(4, 4, 1, 'Head Plate'),
(4, 4, 3, 'Shoulder Plate'),
(4, 4, 5, 'Chest Plate'),
(4, 4, 6, 'Waist Plate'),
(4, 4, 7, 'Legs Plate'),
(4, 4, 8, 'Feet Plate'),
(4, 4, 9, 'Wrist Plate'),
(4, 4, 10, 'Hands Plate'),
(4, 6, 14, 'Off Hand Shield'),
(4, 7, 28, 'Relic Libram'),
(4, 8, 28, 'Relic Idol'),
(4, 9, 28, 'Relic Totem'),
(11, 2, 18, 'Bag Quiver'),
(11, 3, 18, 'Bag Ammo Pouch');

CREATE TABLE umbral_fetch_state (
    item_id INTEGER NOT NULL,
    bonus_id INTEGER NOT NULL DEFAULT 0,
    -- RESOLVED, NOT_A_VARIANT or FAILED
    status VARCHAR(16) NOT NULL CHECK (status IN ('RESOLVED', 'NOT_A_VARIANT', 'FAILED')),
    http_status SMALLINT,
    attempted_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (item_id, bonus_id)
);

-- Snapshot rows are a latest-only, re-ingestable cache: no backfill, the scalar bonus_id is written at the next ingest.
DELETE FROM market_snapshots;

ALTER TABLE auction_rows DROP COLUMN bonus;
-- 0 = no bonus (the base item)
ALTER TABLE auction_rows ADD COLUMN bonus_id INTEGER NOT NULL DEFAULT 0;

-- Without snapshots and validators every house is re-fetched in full instead of answered with 304.
UPDATE discovered_houses
SET last_modified_header = NULL,
    commodity_last_modified_header = NULL,
    source_last_modified_at = NULL,
    last_read_at = NULL;

-- Rollback (use in a new migration; data is re-ingested by the next probe):
--
-- DELETE FROM market_snapshots;
-- ALTER TABLE auction_rows DROP COLUMN bonus_id;
-- -- NULL when the auction has no bonus lists
-- ALTER TABLE auction_rows ADD COLUMN bonus INTEGER[];
-- DROP TABLE umbral_fetch_state;
-- DROP TABLE item_categories;
-- DROP TABLE item_variant_details;
-- DROP TABLE item_variant_stats;
-- DROP TABLE stat_types;
-- DROP TABLE item_variants;
--
-- UPDATE discovered_houses
-- SET last_modified_header = NULL, commodity_last_modified_header = NULL,
--     source_last_modified_at = NULL, last_read_at = NULL;
