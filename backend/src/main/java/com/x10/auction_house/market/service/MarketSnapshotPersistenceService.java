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
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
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
			attempt.complete(completedAt, RefreshOutcome.FAILED, failure.providerStatus(), failure.requestId(),
					failure.errorCode(), failure.errorMessage());
			MarketSnapshotEntity latest = snapshotRepository.findFirstByHouseIdOrderByFetchedAtDesc(house.getId())
					.orElse(null);
			operationalState.recordProbe(house, RefreshOutcome.FAILED, completedAt,
					currentFreshness(latest, completedAt), latest == null ? null : latest.getFetchedAt());
			return;
		}
		if (auctions.outcome() == RefreshOutcome.NOT_MODIFIED && commodities.outcome() == RefreshOutcome.NOT_MODIFIED) {
			updateValidators(house, auctions, commodities, completedAt);
			attempt.complete(completedAt, RefreshOutcome.NOT_MODIFIED, 304, null, null, null);
			MarketSnapshotEntity latest = snapshotRepository.findFirstByHouseIdOrderByFetchedAtDesc(house.getId())
					.orElse(null);
			operationalState.recordProbe(house, RefreshOutcome.NOT_MODIFIED, completedAt,
					currentFreshness(latest, completedAt), latest == null ? null : latest.getFetchedAt());
			return;
		}

		MarketSnapshotEntity previous = snapshotRepository.findFirstByHouseIdOrderByFetchedAtDesc(house.getId()).orElse(null);
		List<NormalizedAuction> auctionRows = rowsFrom(auctions, previous);
		List<NormalizedCommodity> commodityRows = commodityRowsFrom(commodities, previous);
		ProviderTimestamps timestamps = sourceTimestamps(auctions, commodities, previous);
		Classification classification = refreshState.classify(timestamps == null ? null : timestamps.sourceLastModifiedAt(),
				completedAt);
		MarketSnapshot snapshot = new MarketSnapshot(house.getRegion(), house.getRulesetId(), house.getRulesetName(),
				house.getHouseId(), house.getHouseName(), "blizzard", completedAt,
				timestamps == null ? null : timestamps.sourceLastModifiedAt(), classification.freshnessSeconds(),
				classification.status(), auctionRows, commodityRows);
		snapshotRepository.save(new MarketSnapshotEntity(house, snapshot));
		updateValidators(house, auctions, commodities, completedAt);
		attempt.complete(completedAt, RefreshOutcome.CHANGED, 200, null, null, null);
		operationalState.recordProbe(house, RefreshOutcome.CHANGED, completedAt, classification.status(), completedAt);
	}

	private FreshnessStatus currentFreshness(MarketSnapshotEntity snapshot, Instant now) {
		return snapshot == null ? FreshnessStatus.UNKNOWN
				: refreshState.classify(snapshot.getSourceLastModifiedAt(), now).status();
	}

	private void updateValidators(DiscoveredHouseEntity house, BlizzardFetchResult auctions,
			BlizzardFetchResult commodities, Instant readAt) {
		ProviderTimestamps source = sourceTimestamps(auctions, commodities, null);
		house.recordRead(readAt, source == null ? null : source.sourceLastModifiedAt());
		recordValidators(auctions, house::recordAuctionValidators);
		recordValidators(commodities, house::recordCommodityValidators);
		houseRepository.save(house);
	}

	private static void recordValidators(BlizzardFetchResult result, BiConsumer<String, String> recorder) {
		if (result.rows() != null && result.rows().metadata() != null) {
			recorder.accept(result.rows().metadata().etag(), result.rows().metadata().lastModifiedHeader());
		}
	}

	// Source time comes from the endpoint(s) that actually changed; a 304 carries no publication time.
	private static ProviderTimestamps sourceTimestamps(BlizzardFetchResult auctions, BlizzardFetchResult commodities,
			MarketSnapshotEntity previous) {
		ProviderTimestamps best = null;
		for (BlizzardFetchResult result : List.of(auctions, commodities)) {
			if (result.outcome() != RefreshOutcome.CHANGED || result.rows() == null || result.rows().metadata() == null) {
				continue;
			}
			ProviderTimestamps candidate = result.rows().metadata();
			if (best == null || (candidate.sourceLastModifiedAt() != null && (best.sourceLastModifiedAt() == null
					|| candidate.sourceLastModifiedAt().isAfter(best.sourceLastModifiedAt())))) {
				best = candidate;
			}
		}
		if (best != null) return best;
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
