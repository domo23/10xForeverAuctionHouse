package com.x10.auction_house.market.provider.blizzard;

import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.CommodityLevel;
import com.x10.auction_house.market.domain.ProviderTimestamps;
import java.util.List;

public record BlizzardRows(
		List<NormalizedAuction> auctions,
		List<CommodityLevel> commodities,
		ProviderTimestamps metadata) {
	public BlizzardRows {
		auctions = auctions == null ? List.of() : List.copyOf(auctions);
		commodities = commodities == null ? List.of() : List.copyOf(commodities);
	}
}
