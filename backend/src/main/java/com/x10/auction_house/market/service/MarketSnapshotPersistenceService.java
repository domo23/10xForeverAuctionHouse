package com.x10.auction_house.market.service;

import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.domain.FreshnessClassifier.Classification;
import com.x10.auction_house.market.domain.FreshnessStatus;
import com.x10.auction_house.market.domain.MarketSnapshot;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.NormalizedCommodity;
import com.x10.auction_house.market.domain.ProviderTimestamps;
import com.x10.auction_house.market.domain.RefreshOutcome;
import com.x10.auction_house.market.persistence.AuctionRowEntity;
import com.x10.auction_house.market.persistence.CommodityRowEntity;
import com.x10.auction_house.market.persistence.DiscoveredHouseEntity;
import com.x10.auction_house.market.persistence.DiscoveredHouseRepository;
import com.x10.auction_house.market.persistence.MarketSnapshotEntity;
import com.x10.auction_house.market.persistence.MarketSnapshotRepository;
import com.x10.auction_house.market.persistence.RefreshAttemptEntity;
import com.x10.auction_house.market.persistence.RefreshAttemptRepository;
import com.x10.auction_house.market.provider.blizzard.BlizzardFetchResult;
import com.x10.auction_house.market.provider.blizzard.BlizzardRows;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class MarketSnapshotPersistenceService {
	private final DiscoveredHouseRepository houseRepository;
	private final MarketSnapshotRepository snapshotRepository;
	private final RefreshAttemptRepository attemptRepository;
	private final RefreshStateService refreshState;
	private final MarketOperationalState operationalState;

	public MarketSnapshotPersistenceService(
			DiscoveredHouseRepository houseRepository,
			MarketSnapshotRepository snapshotRepository,
			RefreshAttemptRepository attemptRepository,
			RefreshStateService refreshState,
			MarketOperationalState operationalState) {
		this.houseRepository = houseRepository;
		this.snapshotRepository = snapshotRepository;
		this.attemptRepository = attemptRepository;
		this.refreshState = refreshState;
		this.operationalState = operationalState;
	}

	@Transactional
	public DiscoveredHouseEntity upsertHouse(DiscoveredHouse house) {
		DiscoveredHouseEntity entity = houseRepository
				.findByRegionAndRulesetIdAndHouseId(house.region(), house.rulesetId(), house.houseId())
				.orElseGet(() -> new DiscoveredHouseEntity(house));
		entity.update(house);
		return houseRepository.save(entity);
	}

	@Transactional
	public void recordResult(DiscoveredHouseEntity house, BlizzardFetchResult auctions, BlizzardFetchResult commodities,
			Instant startedAt) {
		house = houseRepository.getReferenceById(house.getId());
		RefreshAttemptEntity attempt = new RefreshAttemptEntity(house, startedAt);
		attemptRepository.save(attempt);
		Instant completedAt = Instant.now();
		if (auctions.outcome() == RefreshOutcome.FAILED || commodities.outcome() == RefreshOutcome.FAILED) {
			BlizzardFetchResult failure = auctions.outcome() == RefreshOutcome.FAILED ? auctions : commodities;
			attempt.complete(completedAt, RefreshOutcome.FAILED.name(), failure.providerStatus(), failure.requestId(),
					failure.errorCode(), failure.errorMessage());
			MarketSnapshotEntity latest = snapshotRepository.findFirstByHouseIdOrderByFetchedAtDesc(house.getId())
					.orElse(null);
			operationalState.recordProbe(house, RefreshOutcome.FAILED, completedAt,
					currentFreshness(latest, completedAt), latest == null ? null : latest.getFetchedAt());
			return;
		}
		if (auctions.outcome() == RefreshOutcome.NOT_MODIFIED && commodities.outcome() == RefreshOutcome.NOT_MODIFIED) {
			updateValidators(house, auctions.rows(), commodities.rows(), completedAt);
			attempt.complete(completedAt, RefreshOutcome.NOT_MODIFIED.name(), 304, null, null, null);
			MarketSnapshotEntity latest = snapshotRepository.findFirstByHouseIdOrderByFetchedAtDesc(house.getId())
					.orElse(null);
			operationalState.recordProbe(house, RefreshOutcome.NOT_MODIFIED, completedAt,
					currentFreshness(latest, completedAt), latest == null ? null : latest.getFetchedAt());
			return;
		}

		MarketSnapshotEntity previous = snapshotRepository.findFirstByHouseIdOrderByFetchedAtDesc(house.getId()).orElse(null);
		List<NormalizedAuction> auctionRows = rowsFrom(auctions, previous);
		List<NormalizedCommodity> commodityRows = commodityRowsFrom(commodities, previous);
		ProviderTimestamps timestamps = firstTimestamps(auctions, commodities, previous);
		Classification classification = refreshState.classify(timestamps == null ? null : timestamps.sourceLastModifiedAt(),
				completedAt);
		MarketSnapshot snapshot = new MarketSnapshot(house.getRegion(), house.getRulesetId(), house.getRulesetName(),
				house.getHouseId(), house.getHouseName(), "blizzard", completedAt,
				timestamps == null ? null : timestamps.sourceLastModifiedAt(), classification.freshnessSeconds(),
				classification.status(), auctionRows, commodityRows);
		snapshotRepository.save(new MarketSnapshotEntity(house, snapshot));
		updateValidators(house, timestamps, completedAt);
		attempt.complete(completedAt, RefreshOutcome.CHANGED.name(), 200, null, null, null);
		operationalState.recordProbe(house, RefreshOutcome.CHANGED, completedAt, classification.status(), completedAt);
	}

	private FreshnessStatus currentFreshness(MarketSnapshotEntity snapshot, Instant now) {
		return snapshot == null ? FreshnessStatus.UNKNOWN
				: refreshState.classify(snapshot.getSourceLastModifiedAt(), now).status();
	}

	private void updateValidators(DiscoveredHouseEntity house, BlizzardRows auctions, BlizzardRows commodities,
			Instant readAt) {
		updateValidators(house, firstTimestamps(auctions, commodities, null), readAt);
	}

	private void updateValidators(DiscoveredHouseEntity house, ProviderTimestamps timestamps, Instant readAt) {
		if (timestamps != null) {
			house.recordRead(readAt, timestamps.etag(), timestamps.lastModifiedHeader(), timestamps.sourceLastModifiedAt());
		} else {
			house.recordRead(readAt, null, null, null);
		}
		houseRepository.save(house);
	}

	private static ProviderTimestamps firstTimestamps(BlizzardFetchResult auctions, BlizzardFetchResult commodities,
			MarketSnapshotEntity previous) {
		return firstTimestamps(auctions.rows(), commodities.rows(), previous);
	}

	private static ProviderTimestamps firstTimestamps(BlizzardRows auctions, BlizzardRows commodities,
			MarketSnapshotEntity previous) {
		if (auctions != null && auctions.metadata() != null) return auctions.metadata();
		if (commodities != null && commodities.metadata() != null) return commodities.metadata();
		if (previous == null) return null;
		return new ProviderTimestamps(previous.getFetchedAt(), previous.getSourceLastModifiedAt(), null, null, null, null);
	}

	private static List<NormalizedAuction> rowsFrom(BlizzardFetchResult result, MarketSnapshotEntity previous) {
		if (result.outcome() == RefreshOutcome.CHANGED && result.rows() != null) return result.rows().auctions();
		if (previous == null) return List.of();
		List<NormalizedAuction> rows = new ArrayList<>();
		for (AuctionRowEntity row : previous.getAuctions()) {
			rows.add(new NormalizedAuction(row.getAuctionId(), row.getItemId(), row.getVariantKey(), row.getQuantity(),
					row.getBuyoutCopper(), row.getBidCopper(), row.getTimeLeft(), row.getBonusLists()));
		}
		return rows;
	}

	private static List<NormalizedCommodity> commodityRowsFrom(BlizzardFetchResult result, MarketSnapshotEntity previous) {
		if (result.outcome() == RefreshOutcome.CHANGED && result.rows() != null) return result.rows().commodities();
		if (previous == null) return List.of();
		List<NormalizedCommodity> rows = new ArrayList<>();
		for (CommodityRowEntity row : previous.getCommodities()) {
			rows.add(new NormalizedCommodity(row.getAuctionId(), row.getItemId(), row.getQuantity(),
					row.getUnitPriceCopper(), row.getTimeLeft()));
		}
		return rows;
	}
}
