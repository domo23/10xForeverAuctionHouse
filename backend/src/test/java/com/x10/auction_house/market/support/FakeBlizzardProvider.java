package com.x10.auction_house.market.support;

import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.provider.blizzard.BlizzardAuctionProvider;
import com.x10.auction_house.market.provider.blizzard.BlizzardDiscovery;
import com.x10.auction_house.market.provider.blizzard.BlizzardFetchResult;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FakeBlizzardProvider implements BlizzardAuctionProvider {
	public record Call(long houseId, boolean commodity, Optional<String> etag, Optional<String> lastModified) {
	}

	public final List<DiscoveredHouse> houses = new ArrayList<>();
	public final List<Call> calls = new ArrayList<>();
	public final Map<Long, BlizzardFetchResult> auctionResults = new HashMap<>();
	public final Map<Long, BlizzardFetchResult> commodityResults = new HashMap<>();

	public void reset() {
		houses.clear();
		calls.clear();
		auctionResults.clear();
		commodityResults.clear();
	}

	@Override
	public BlizzardDiscovery discover() {
		return new BlizzardDiscovery(List.of(), houses);
	}

	@Override
	public BlizzardFetchResult fetchAuctions(DiscoveredHouse house, Optional<String> etag, Optional<String> lastModified) {
		calls.add(new Call(house.houseId(), false, etag, lastModified));
		return auctionResults.get(house.houseId());
	}

	@Override
	public BlizzardFetchResult fetchCommodities(DiscoveredHouse house, Optional<String> etag,
			Optional<String> lastModified) {
		calls.add(new Call(house.houseId(), true, etag, lastModified));
		return commodityResults.get(house.houseId());
	}
}
