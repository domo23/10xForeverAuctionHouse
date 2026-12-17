package com.x10.auction_house.market.api;

import com.x10.auction_house.market.domain.FreshnessStatus;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.NormalizedCommodity;
import java.time.Instant;
import java.util.List;

public record MarketSnapshotResponse(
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
		List<NormalizedAuction> auctions,
		List<NormalizedCommodity> commodities) {
}
