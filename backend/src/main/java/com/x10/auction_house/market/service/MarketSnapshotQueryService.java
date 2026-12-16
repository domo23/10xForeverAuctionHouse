package com.x10.auction_house.market.service;

import com.x10.auction_house.market.api.MarketQueryException;
import com.x10.auction_house.market.api.MarketSnapshotResponse;
import com.x10.auction_house.market.domain.FreshnessClassifier.Classification;
import com.x10.auction_house.market.domain.Region;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.NormalizedCommodity;
import com.x10.auction_house.market.persistence.AuctionRowEntity;
import com.x10.auction_house.market.persistence.CommodityRowEntity;
import com.x10.auction_house.market.persistence.MarketSnapshotEntity;
import com.x10.auction_house.market.persistence.MarketSnapshotRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MarketSnapshotQueryService {
	private final MarketSnapshotRepository snapshotRepository;
	private final RefreshStateService refreshState;

	public MarketSnapshotQueryService(MarketSnapshotRepository snapshotRepository, RefreshStateService refreshState) {
		this.snapshotRepository = snapshotRepository;
		this.refreshState = refreshState;
	}

	@Transactional(readOnly = true)
	public MarketSnapshotResponse getSnapshot(Region region, long rulesetId, long houseId) {
		List<MarketSnapshotEntity> snapshots = snapshotRepository.findLatestByMarketKey(
				region, rulesetId, houseId, PageRequest.of(0, 1));
		if (snapshots.isEmpty()) {
			throw new MarketQueryException("UPSTREAM_UNAVAILABLE",
					"No successful market snapshot is available for the requested house", true, null);
		}

		MarketSnapshotEntity snapshot = snapshots.getFirst();
		Classification freshness = refreshState.classify(snapshot.getSourceLastModifiedAt(), Instant.now());
		return new MarketSnapshotResponse(
				snapshot.getHouse().getRegion().value(),
				snapshot.getHouse().getRulesetId(),
				snapshot.getHouse().getRulesetName(),
				snapshot.getHouse().getHouseId(),
				snapshot.getHouse().getHouseName(),
				snapshot.getSource(),
				snapshot.getFetchedAt(),
				snapshot.getSourceLastModifiedAt(),
				freshness.freshnessSeconds(),
				freshness.status(),
				snapshot.getAuctions().stream().map(MarketSnapshotQueryService::auction).toList(),
				snapshot.getCommodities().stream().map(MarketSnapshotQueryService::commodity).toList());
	}

	private static NormalizedAuction auction(AuctionRowEntity row) {
		return new NormalizedAuction(row.getAuctionId(), row.getItemId(), row.getVariantKey(), row.getQuantity(),
				row.getBuyoutCopper(), row.getBidCopper(), row.getTimeLeft(), row.getBonusLists());
	}

	private static NormalizedCommodity commodity(CommodityRowEntity row) {
		return new NormalizedCommodity(row.getAuctionId(), row.getItemId(), row.getQuantity(),
				row.getUnitPriceCopper(), row.getTimeLeft());
	}
}
