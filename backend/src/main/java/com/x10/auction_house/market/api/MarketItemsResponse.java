package com.x10.auction_house.market.api;

import com.x10.auction_house.market.domain.FreshnessStatus;
import com.x10.auction_house.market.domain.ItemStat;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record MarketItemsResponse(
		String region,
		long rulesetId,
		String rulesetName,
		long houseId,
		String houseName,
		String source,
		Instant fetchedAt,
		Instant sourceLastModifiedAt,
		Long freshnessSeconds,
		FreshnessStatus freshnessStatus,
		int page,
		int size,
		long totalElements,
		long totalPages,
		boolean hasNext,
		List<String> categories,
		Attribution attribution,
		List<Item> items) {

	public record Attribution(String text, String url) {
	}

	public record Item(
			long auctionId,
			long itemId,
			int bonusId,
			long quantity,
			Long buyoutCopper,
			Long bidCopper,
			String timeLeft,
			Metadata metadata,
			BigDecimal weightedScore) {
	}

	public record Metadata(
			String name,
			String suffixName,
			int quality,
			String icon,
			Integer itemLevel,
			Integer requiredLevel,
			Category category,
			String binding,
			Integer armor,
			Weapon weapon,
			List<ItemStat> stats,
			String itemUrl) {
	}

	public record Category(int itemClass, int itemSubclass, Integer inventoryType, String label) {
	}

	public record Weapon(BigDecimal speed, Integer minDamage, Integer maxDamage, BigDecimal dps) {
	}
}
