package com.x10.auction_house.market.service;

import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.domain.FreshnessStatus;
import com.x10.auction_house.market.domain.MarketSnapshot;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.NormalizedCommodity;
import com.x10.auction_house.market.domain.ProviderTimestamps;
import com.x10.auction_house.market.domain.RefreshOutcome;
import com.x10.auction_house.market.persistence.DiscoveredHouseEntity;
import com.x10.auction_house.market.persistence.DiscoveredHouseRepository;
import com.x10.auction_house.market.persistence.MarketSnapshotEntity;
import com.x10.auction_house.market.persistence.MarketSnapshotRepository;
import com.x10.auction_house.market.persistence.RefreshAttemptEntity;
import com.x10.auction_house.market.persistence.SnapshotMeta;
import com.x10.auction_house.market.persistence.RefreshAttemptRepository;
import com.x10.auction_house.market.provider.blizzard.BlizzardFetchResult;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class MarketSnapshotPersistenceService {
	private final DiscoveredHouseRepository houseRepository;
	private final MarketSnapshotRepository snapshotRepository;
	private final RefreshAttemptRepository attemptRepository;
	private final RefreshStateService refreshState;
	private final MarketOperationalState operationalState;

	@Transactional
	public DiscoveredHouseEntity upsertHouse(DiscoveredHouse house) {
		var entity = houseRepository
				.findByRegionAndRulesetIdAndHouseId(house.region(), house.rulesetId(), house.houseId())
				.orElseGet(() -> new DiscoveredHouseEntity(house));
		entity.update(house);
		var saved = houseRepository.save(entity);
		log.debug("DB save discovered_houses: id={} region={} ruleset={} house={} ('{}') - reason: upsert on discovery",
				saved.getId(), house.region(), house.rulesetId(), house.houseId(), house.houseName());
		return saved;
	}

	@Transactional
	public void recordResult(DiscoveredHouseEntity house, BlizzardFetchResult auctions, BlizzardFetchResult commodities,
			Instant startedAt) {
		house = houseRepository.getReferenceById(house.getId());
		var attempt = new RefreshAttemptEntity(house, startedAt);
		attemptRepository.save(attempt);
		log.debug("DB save refresh_attempts: house={} startedAt={} - reason: every refresh cycle is recorded "
				+ "(auctions={}, commodities={})", house.getId(), startedAt, auctions.outcome(), commodities.outcome());
		var completedAt = Instant.now();
		if (auctions.outcome() == RefreshOutcome.FAILED || commodities.outcome() == RefreshOutcome.FAILED) {
			var failure = auctions.outcome() == RefreshOutcome.FAILED ? auctions : commodities;
			attempt.complete(completedAt, RefreshOutcome.FAILED, failure.providerStatus(), failure.requestId(),
					failure.errorCode(), failure.errorMessage());
			log.debug("DB save refresh_attempts (complete): house={} outcome=FAILED status={} code={} msg={} - "
					+ "reason: fetch failed; NO snapshot saved, previous data kept; rowsLoaded=0", house.getId(),
					failure.providerStatus(), failure.errorCode(), failure.errorMessage());
			var latest = snapshotRepository.findLatestMetaByHouseId(house.getId()).orElse(null);
			operationalState.recordProbe(house, RefreshOutcome.FAILED, completedAt,
					currentFreshness(latest, completedAt), latest == null ? null : latest.fetchedAt());
			return;
		}
		if (auctions.outcome() == RefreshOutcome.NOT_MODIFIED && commodities.outcome() == RefreshOutcome.NOT_MODIFIED) {
			updateValidators(house, auctions, commodities, completedAt);
			attempt.complete(completedAt, RefreshOutcome.NOT_MODIFIED, 304, null, null, null);
			log.debug("DB save discovered_houses (validators/last_read_at) + refresh_attempts: house={} "
					+ "outcome=NOT_MODIFIED - reason: both endpoints returned 304; NO snapshot saved; rowsLoaded=0", house.getId());
			var latest = snapshotRepository.findLatestMetaByHouseId(house.getId()).orElse(null);
			operationalState.recordProbe(house, RefreshOutcome.NOT_MODIFIED, completedAt,
					currentFreshness(latest, completedAt), latest == null ? null : latest.fetchedAt());
			return;
		}

		var previous = snapshotRepository.findFirstByHouseIdOrderByFetchedAtDesc(house.getId()).orElse(null);
		var auctionRows = rowsFrom(auctions, previous);
		var commodityRows = commodityRowsFrom(commodities, previous);
		var timestamps = sourceTimestamps(auctions, commodities, previous);
		var rowsLoaded = previous == null ? 0
				: (auctions.outcome() == RefreshOutcome.CHANGED ? 0 : auctionRows.size())
						+ (commodities.outcome() == RefreshOutcome.CHANGED ? 0 : commodityRows.size());
		log.debug("Change detected for house={}: auctions={} (rows={}), commodities={} (rows={}), previousSnapshot={} "
				+ "rowsLoaded={}", house.getId(), auctions.outcome(), auctionRows.size(), commodities.outcome(),
				commodityRows.size(), previous == null ? "none" : previous.getId(), rowsLoaded);
		var classification = refreshState.classify(timestamps == null ? null : timestamps.sourceLastModifiedAt(),
				completedAt);
		var snapshot = new MarketSnapshot(house.getRegion(), house.getRulesetId(), house.getRulesetName(),
				house.getHouseId(), house.getHouseName(), "blizzard", completedAt,
				timestamps == null ? null : timestamps.sourceLastModifiedAt(), classification.freshnessSeconds(),
				classification.status(), auctionRows, commodityRows);
		var savedSnapshot = snapshotRepository.save(new MarketSnapshotEntity(house, snapshot));
		log.debug("DB save market_snapshots id={} + auction_rows={} + commodity_rows={}: house={} fetchedAt={} "
				+ "sourceLastModified={} freshness={} - reason: at least one endpoint returned new data "
				+ "(unchanged endpoint rows are copied from previous snapshot)", savedSnapshot.getId(),
				auctionRows.size(), commodityRows.size(), house.getId(), completedAt,
				snapshot.sourceLastModifiedAt(), classification.status());
		var removed = snapshotRepository.deleteByHouseIdAndIdNot(house.getId(), savedSnapshot.getId());
		log.debug("DB delete market_snapshots: house={} removed={} - reason: retention keeps only the latest snapshot",
				house.getId(), removed);
		updateValidators(house, auctions, commodities, completedAt);
		attempt.complete(completedAt, RefreshOutcome.CHANGED, 200, null, null, null);
		operationalState.recordProbe(house, RefreshOutcome.CHANGED, completedAt, classification.status(), completedAt);
	}

	private FreshnessStatus currentFreshness(SnapshotMeta snapshot, Instant now) {
		return snapshot == null ? FreshnessStatus.UNKNOWN
				: refreshState.classify(snapshot.sourceLastModifiedAt(), now).status();
	}

	private void updateValidators(DiscoveredHouseEntity house, BlizzardFetchResult auctions,
			BlizzardFetchResult commodities, Instant readAt) {
		var source = sourceTimestamps(auctions, commodities, null);
		house.recordRead(readAt, source == null ? null : source.sourceLastModifiedAt());
		recordValidators(auctions, house::recordAuctionValidators);
		recordValidators(commodities, house::recordCommodityValidators);
		houseRepository.save(house);
		log.debug("DB save discovered_houses validators: house={} auctionLastModified={} commodityLastModified={} "
				+ "lastReadAt={}", house.getId(), house.getLastModifiedHeader(), house.getCommodityLastModifiedHeader(),
				readAt);
	}

	private static void recordValidators(BlizzardFetchResult result, Consumer<String> recorder) {
		if (result.rows() != null && result.rows().metadata() != null) {
			recorder.accept(result.rows().metadata().lastModifiedHeader());
		}
	}

	// Source time comes from the endpoint(s) that actually changed; a 304 carries no publication time.
	private static ProviderTimestamps sourceTimestamps(BlizzardFetchResult auctions, BlizzardFetchResult commodities,
			MarketSnapshotEntity previous) {
		ProviderTimestamps best = null;
		for (var result : List.of(auctions, commodities)) {
			if (result.outcome() != RefreshOutcome.CHANGED || result.rows() == null || result.rows().metadata() == null) {
				continue;
			}
			var candidate = result.rows().metadata();
			if (best == null || (candidate.sourceLastModifiedAt() != null && (best.sourceLastModifiedAt() == null
					|| candidate.sourceLastModifiedAt().isAfter(best.sourceLastModifiedAt())))) {
				best = candidate;
			}
		}
		if (best != null) return best;
		if (previous == null) return null;
		return new ProviderTimestamps(previous.getFetchedAt(), previous.getSourceLastModifiedAt(), null, null, null);
	}

	private static List<NormalizedAuction> rowsFrom(BlizzardFetchResult result, MarketSnapshotEntity previous) {
		if (result.outcome() == RefreshOutcome.CHANGED && result.rows() != null) return result.rows().auctions();
		if (previous == null) return List.of();
		var rows = new ArrayList<NormalizedAuction>();
		for (var row : previous.getAuctions()) {
			rows.add(new NormalizedAuction(row.getAuctionId(), row.getItemId(), row.getVariantKey(), row.getQuantity(),
					row.getBuyoutCopper(), row.getBidCopper(), row.getTimeLeft(), row.getBonusLists()));
		}
		return rows;
	}

	private static List<NormalizedCommodity> commodityRowsFrom(BlizzardFetchResult result, MarketSnapshotEntity previous) {
		if (result.outcome() == RefreshOutcome.CHANGED && result.rows() != null) return result.rows().commodities();
		if (previous == null) return List.of();
		var rows = new ArrayList<NormalizedCommodity>();
		for (var row : previous.getCommodities()) {
			rows.add(new NormalizedCommodity(row.getAuctionId(), row.getItemId(), row.getQuantity(),
					row.getUnitPriceCopper(), row.getTimeLeft()));
		}
		return rows;
	}
}
