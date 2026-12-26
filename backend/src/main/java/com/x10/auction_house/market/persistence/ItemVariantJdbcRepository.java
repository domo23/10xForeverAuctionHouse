package com.x10.auction_house.market.persistence;

import com.x10.auction_house.market.domain.ItemStat;
import com.x10.auction_house.market.domain.ItemVariantRecord;
import com.x10.auction_house.market.domain.ItemVariantView;
import com.x10.auction_house.market.domain.MarketFilterDefinitions;
import com.x10.auction_house.market.domain.UmbralFetchStatus;
import com.x10.auction_house.market.domain.VariantKey;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class ItemVariantJdbcRepository {
	private final JdbcTemplate jdbc;

	// Replaces the variant, its details and all of its stats, so a re-fetch never leaves stale stats behind.
	@Transactional
	public void upsertVariant(ItemVariantRecord variant) {
		jdbc.update("""
				INSERT INTO item_variants
				    (item_id, bonus_id, suffix_name, name, quality, icon, item_level, required_level,
				     item_class, item_subclass, inventory_type, binding, armor,
				     weapon_speed, weapon_min_dmg, weapon_max_dmg, weapon_dps, crafted, source, fetched_at)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				ON CONFLICT (item_id, bonus_id) DO UPDATE SET
				    suffix_name = EXCLUDED.suffix_name, name = EXCLUDED.name, quality = EXCLUDED.quality,
				    icon = EXCLUDED.icon, item_level = EXCLUDED.item_level, required_level = EXCLUDED.required_level,
				    item_class = EXCLUDED.item_class, item_subclass = EXCLUDED.item_subclass,
				    inventory_type = EXCLUDED.inventory_type, binding = EXCLUDED.binding, armor = EXCLUDED.armor,
				    weapon_speed = EXCLUDED.weapon_speed, weapon_min_dmg = EXCLUDED.weapon_min_dmg,
				    weapon_max_dmg = EXCLUDED.weapon_max_dmg, weapon_dps = EXCLUDED.weapon_dps,
				    crafted = EXCLUDED.crafted, source = EXCLUDED.source, fetched_at = EXCLUDED.fetched_at
				""", variant.itemId(), variant.bonusId(), variant.suffixName(), variant.name(), variant.quality(),
				variant.icon(), variant.itemLevel(), variant.requiredLevel(), variant.itemClass(),
				variant.itemSubclass(), variant.inventoryType(), variant.binding(), variant.armor(),
				variant.weaponSpeed(), variant.weaponMinDamage(), variant.weaponMaxDamage(), variant.weaponDps(),
				variant.crafted(), variant.source(), Timestamp.from(variant.fetchedAt()));

		jdbc.update("""
				INSERT INTO item_variant_details
				    (item_id, bonus_id, tooltip, extras, attribution_text, attribution_url, item_url)
				VALUES (?, ?, ?::jsonb, ?::jsonb, ?, ?, ?)
				ON CONFLICT (item_id, bonus_id) DO UPDATE SET
				    tooltip = EXCLUDED.tooltip, extras = EXCLUDED.extras,
				    attribution_text = EXCLUDED.attribution_text, attribution_url = EXCLUDED.attribution_url,
				    item_url = EXCLUDED.item_url
				""", variant.itemId(), variant.bonusId(), variant.tooltipJson(),
				variant.extrasJson() == null ? "{}" : variant.extrasJson(), variant.attributionText(),
				variant.attributionUrl(), variant.itemUrl());

		jdbc.update("DELETE FROM item_variant_stats WHERE item_id = ? AND bonus_id = ?", variant.itemId(),
				variant.bonusId());
		for (var stat : MarketFilterDefinitions.normalizeStats(variant.stats())) {
			jdbc.update("""
					INSERT INTO stat_types (id, code, label)
					SELECT COALESCE(MAX(id), 0) + 1, ?, ? FROM stat_types
					ON CONFLICT (code) DO NOTHING
					""", stat.code(), stat.label());
			jdbc.update("""
					INSERT INTO item_variant_stats (item_id, bonus_id, stat_id, value)
					SELECT ?, ?, id, ? FROM stat_types WHERE code = ?
					ON CONFLICT (item_id, bonus_id, stat_id) DO UPDATE SET value = EXCLUDED.value
					""", variant.itemId(), variant.bonusId(), stat.value(), stat.code());
		}
	}

	public void recordState(int itemId, int bonusId, UmbralFetchStatus status, Integer httpStatus) {
		jdbc.update("""
				INSERT INTO umbral_fetch_state (item_id, bonus_id, status, http_status, attempted_at)
				VALUES (?, ?, ?, ?, ?)
				ON CONFLICT (item_id, bonus_id) DO UPDATE SET
				    status = EXCLUDED.status, http_status = EXCLUDED.http_status, attempted_at = EXCLUDED.attempted_at
				""", itemId, bonusId, status.name(), httpStatus, Timestamp.from(Instant.now()));
	}

	// Base pairs (bonus_id 0) first so every variant can be compared with its base tooltip.
	public List<VariantKey> findPendingPairs() {
		return jdbc.query("""
				WITH pairs AS (
				    SELECT DISTINCT item_id, bonus_id FROM auction_rows
				    UNION
				    SELECT DISTINCT item_id, 0 FROM auction_rows
				)
				SELECT p.item_id, p.bonus_id
				FROM pairs p
				LEFT JOIN umbral_fetch_state s ON s.item_id = p.item_id AND s.bonus_id = p.bonus_id
				WHERE s.item_id IS NULL
				ORDER BY (p.bonus_id <> 0), p.item_id, p.bonus_id
				""", (rs, row) -> new VariantKey(rs.getInt("item_id"), rs.getInt("bonus_id")));
	}

	public Optional<String> findResolvedBaseName(int itemId) {
		return jdbc.query("""
				SELECT v.name
				FROM item_variants v
				JOIN umbral_fetch_state s ON s.item_id = v.item_id AND s.bonus_id = v.bonus_id
				WHERE v.item_id = ? AND v.bonus_id = 0 AND s.status = 'RESOLVED'
				""", (rs, row) -> rs.getString("name"), itemId).stream().findFirst();
	}

	// Variants without a stored row are absent from the result; two queries cover any number of keys.
	public Map<VariantKey, ItemVariantView> findVariants(Collection<VariantKey> keys) {
		if (keys.isEmpty()) return Map.of();
		var itemIds = keys.stream().map(VariantKey::itemId).toArray(Integer[]::new);
		var bonusIds = keys.stream().map(VariantKey::bonusId).toArray(Integer[]::new);

		var statsByKey = new HashMap<VariantKey, List<ItemStat>>();
		jdbc.query(con -> {
			var ps = con.prepareStatement("""
					SELECT s.item_id, s.bonus_id, t.code, t.label, s.value
					FROM unnest(?, ?) AS k(item_id, bonus_id)
					JOIN item_variant_stats s ON s.item_id = k.item_id AND s.bonus_id = k.bonus_id
					JOIN stat_types t ON t.id = s.stat_id
					ORDER BY s.item_id, s.bonus_id, t.id
					""");
			ps.setArray(1, con.createArrayOf("integer", itemIds));
			ps.setArray(2, con.createArrayOf("integer", bonusIds));
			return ps;
		}, rs -> {
			statsByKey.computeIfAbsent(new VariantKey(rs.getInt("item_id"), rs.getInt("bonus_id")),
					key -> new ArrayList<>())
					.add(new ItemStat(rs.getString("code"), rs.getString("label"), rs.getInt("value")));
		});
		statsByKey.replaceAll((key, stats) -> MarketFilterDefinitions.normalizeStats(stats));

		var variants = new HashMap<VariantKey, ItemVariantView>();
		jdbc.query(con -> {
			var ps = con.prepareStatement("""
					SELECT v.*, c.label AS category_label, d.item_url
					FROM unnest(?, ?) AS k(item_id, bonus_id)
					JOIN item_variants v ON v.item_id = k.item_id AND v.bonus_id = k.bonus_id
					LEFT JOIN item_categories c ON c.item_class = v.item_class
					    AND c.item_subclass = v.item_subclass AND c.inventory_type = v.inventory_type
					LEFT JOIN item_variant_details d ON d.item_id = v.item_id AND d.bonus_id = v.bonus_id
					""");
			ps.setArray(1, con.createArrayOf("integer", itemIds));
			ps.setArray(2, con.createArrayOf("integer", bonusIds));
			return ps;
		}, rs -> {
			var key = new VariantKey(rs.getInt("item_id"), rs.getInt("bonus_id"));
			variants.put(key, view(rs, key, statsByKey.getOrDefault(key, List.of())));
		});
		return variants;
	}

	private static ItemVariantView view(ResultSet rs, VariantKey key, List<ItemStat> stats) throws SQLException {
		return new ItemVariantView(key.itemId(), key.bonusId(), rs.getString("suffix_name"), rs.getString("name"),
				rs.getInt("quality"), rs.getString("icon"), rs.getObject("item_level", Integer.class),
				rs.getObject("required_level", Integer.class), rs.getInt("item_class"), rs.getInt("item_subclass"),
				rs.getObject("inventory_type", Integer.class), rs.getString("category_label"),
				rs.getString("binding"), rs.getObject("armor", Integer.class), rs.getBigDecimal("weapon_speed"),
				rs.getObject("weapon_min_dmg", Integer.class), rs.getObject("weapon_max_dmg", Integer.class),
				rs.getBigDecimal("weapon_dps"), rs.getString("item_url"), stats);
	}

}
