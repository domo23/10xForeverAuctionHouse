package com.x10.auction_house.market.domain;

import java.time.Instant;
import java.util.List;

public record MarketSnapshot(
		Region region,
		long rulesetId,
		String rulesetName,
		long houseId,
		String houseName,
		String source,
		Instant fetchedAt,
		Instant sourceLastModifiedAt,
		Long freshnessSeconds,
		FreshnessStatus freshnessStatus,
		List<NormalizedAuction> auctions,
		List<NormalizedCommodity> commodities) {
	public MarketSnapshot {
		auctions = auctions == null ? List.of() : List.copyOf(auctions);
		commodities = commodities == null ? List.of() : List.copyOf(commodities);
	}
}
