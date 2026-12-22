package com.x10.auction_house.market.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Everything stored for one variant: hot columns, stats and the cold tooltip details. */
public record ItemVariantRecord(
		int itemId,
		int bonusId,
		String suffixName,
		String name,
		int quality,
		String icon,
		Integer itemLevel,
		Integer requiredLevel,
		int itemClass,
		int itemSubclass,
		Integer inventoryType,
		String binding,
		Integer armor,
		BigDecimal weaponSpeed,
		Integer weaponMinDamage,
		Integer weaponMaxDamage,
		BigDecimal weaponDps,
		boolean crafted,
		String source,
		Instant fetchedAt,
		List<ItemStat> stats,
		String tooltipJson,
		String extrasJson,
		String attributionText,
		String attributionUrl,
		String itemUrl) {
}
