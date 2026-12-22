package com.x10.auction_house.market.domain;

import java.math.BigDecimal;
import java.util.List;

/** Read model of a variant: hot columns, stats and category label, without the cold tooltip blob. */
public record ItemVariantView(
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
		String categoryLabel,
		String binding,
		Integer armor,
		BigDecimal weaponSpeed,
		Integer weaponMinDamage,
		Integer weaponMaxDamage,
		BigDecimal weaponDps,
		String itemUrl,
		List<ItemStat> stats) {
}
