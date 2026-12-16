package com.x10.auction_house.market.provider.blizzard;

import com.x10.auction_house.market.domain.DiscoveredHouse;
import java.util.Optional;

public interface BlizzardAuctionProvider {
	BlizzardDiscovery discover();

	BlizzardFetchResult fetchAuctions(DiscoveredHouse house, Optional<String> etag, Optional<String> lastModified);

	BlizzardFetchResult fetchCommodities(DiscoveredHouse house, Optional<String> etag, Optional<String> lastModified);
}
