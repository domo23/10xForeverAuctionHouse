CREATE INDEX ix_auction_rows_snapshot_buyout
    ON auction_rows (snapshot_id, buyout_copper, auction_id);

CREATE INDEX ix_iv_quality ON item_variants (quality);
CREATE INDEX ix_iv_item_level ON item_variants (item_level);
CREATE INDEX ix_iv_binding ON item_variants (binding);
CREATE INDEX ix_iv_weapon_damage
    ON item_variants (weapon_min_dmg, weapon_max_dmg)
    WHERE weapon_min_dmg IS NOT NULL AND weapon_max_dmg IS NOT NULL;
