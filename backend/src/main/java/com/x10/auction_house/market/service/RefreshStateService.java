package com.x10.auction_house.market.service;

import com.x10.auction_house.market.domain.FreshnessClassifier;
import com.x10.auction_house.market.domain.FreshnessStatus;
import com.x10.auction_house.market.persistence.DiscoveredHouseEntity;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class RefreshStateService {
	private final Duration freshnessThreshold;

	public RefreshStateService(com.x10.auction_house.market.config.MarketProperties properties) {
		this.freshnessThreshold = properties.polling().freshnessThreshold();
	}

	public Validators auctionValidators(DiscoveredHouseEntity house) {
		return new Validators(Optional.ofNullable(house.getEtag()), Optional.ofNullable(house.getLastModifiedHeader()));
	}

	public Validators commodityValidators(DiscoveredHouseEntity house) {
		return new Validators(Optional.ofNullable(house.getCommodityEtag()),
				Optional.ofNullable(house.getCommodityLastModifiedHeader()));
	}

	public FreshnessClassifier.Classification classify(Instant sourceLastModifiedAt, Instant now) {
		return FreshnessClassifier.classify(sourceLastModifiedAt, now, freshnessThreshold);
	}

	public FreshnessStatus failedRefreshStatus(FreshnessStatus priorStatus) {
		return priorStatus == FreshnessStatus.FRESH ? FreshnessStatus.STALE : priorStatus;
	}

	public record Validators(Optional<String> etag, Optional<String> lastModified) {
	}
}
