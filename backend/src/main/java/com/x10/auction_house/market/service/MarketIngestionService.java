package com.x10.auction_house.market.service;

import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.persistence.DiscoveredHouseEntity;
import com.x10.auction_house.market.provider.blizzard.BlizzardAuctionProvider;
import com.x10.auction_house.market.provider.blizzard.BlizzardDiscovery;
import com.x10.auction_house.market.provider.blizzard.BlizzardFetchResult;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class MarketIngestionService {
	private final BlizzardAuctionProvider provider;
	private final MarketSnapshotPersistenceService persistence;
	private final RefreshStateService refreshState;

	@EventListener(ApplicationReadyEvent.class)
	public void refreshOnStartup() {
		refreshAllHouses();
	}

	@Scheduled(fixedDelayString = "${market.polling.probe-interval-ms:60000}")
	public synchronized void refreshAllHouses() {
		BlizzardDiscovery discovery;
		try {
			discovery = provider.discover();
		} catch (RuntimeException exception) {
			log.warn("Market house discovery failed: {}", exception.getClass().getSimpleName());
			return;
		}
		for (DiscoveredHouse house : discovery.houses()) {
			refreshHouse(house);
		}
	}

	void refreshHouse(DiscoveredHouse house) {
		DiscoveredHouseEntity persistedHouse = persistence.upsertHouse(house);
		RefreshStateService.Validators auctionValidators = refreshState.auctionValidators(persistedHouse);
		RefreshStateService.Validators commodityValidators = refreshState.commodityValidators(persistedHouse);
		Instant startedAt = Instant.now();
		BlizzardFetchResult auctions;
		BlizzardFetchResult commodities;
		try {
			auctions = provider.fetchAuctions(house, auctionValidators.etag(), auctionValidators.lastModified());
			commodities = provider.fetchCommodities(house, commodityValidators.etag(),
					commodityValidators.lastModified());
		} catch (RuntimeException exception) {
			BlizzardFetchResult failure = BlizzardFetchResult.failed(true, null, "PROVIDER_EXCEPTION",
					exception.getClass().getSimpleName());
			persistence.recordResult(persistedHouse, failure, failure, startedAt);
			return;
		}
		if (auctions == null) auctions = BlizzardFetchResult.failed(true, null, "EMPTY_RESULT", "Auction result was null");
		if (commodities == null) commodities = BlizzardFetchResult.failed(true, null, "EMPTY_RESULT",
				"Commodity result was null");
		persistence.recordResult(persistedHouse, auctions, commodities, startedAt);
	}
}
