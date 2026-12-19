package com.x10.auction_house.market.service;

import com.x10.auction_house.market.api.MarketQueryException;
import com.x10.auction_house.market.api.MarketSnapshotResponse;
import com.x10.auction_house.market.domain.Region;
import com.x10.auction_house.market.persistence.MarketRowJdbcRepository;
import com.x10.auction_house.market.persistence.MarketSnapshotRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MarketSnapshotQueryService {
	private final MarketSnapshotRepository snapshotRepository;
	private final MarketRowJdbcRepository rowRepository;
	private final RefreshStateService refreshState;

	@Transactional(readOnly = true)
	public MarketSnapshotResponse getSnapshot(Region region, long rulesetId, long houseId) {
		var snapshots = snapshotRepository.findLatestByMarketKey(
				region, rulesetId, houseId, PageRequest.of(0, 1));
		if (snapshots.isEmpty()) {
			throw new MarketQueryException("UPSTREAM_UNAVAILABLE",
					"No successful market snapshot is available for the requested house", true, null);
		}

		var snapshot = snapshots.getFirst();
		var freshness = refreshState.classify(snapshot.getSourceLastModifiedAt(), Instant.now());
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
				rowRepository.findAuctions(snapshot.getId()),
				rowRepository.findCommodityLevels(snapshot.getId()));
	}
}
