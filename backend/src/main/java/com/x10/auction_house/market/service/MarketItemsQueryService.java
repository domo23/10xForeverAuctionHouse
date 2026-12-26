package com.x10.auction_house.market.service;

import com.x10.auction_house.market.api.MarketItemsResponse;
import com.x10.auction_house.market.api.MarketQueryException;
import com.x10.auction_house.market.config.MarketProperties;
import com.x10.auction_house.market.domain.ItemVariantView;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.Region;
import com.x10.auction_house.market.domain.VariantKey;
import com.x10.auction_house.market.persistence.ItemVariantJdbcRepository;
import com.x10.auction_house.market.persistence.MarketRowJdbcRepository;
import com.x10.auction_house.market.persistence.MarketSnapshotRepository;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MarketItemsQueryService {
	private final MarketSnapshotRepository snapshotRepository;
	private final MarketRowJdbcRepository rowRepository;
	private final ItemVariantJdbcRepository variantRepository;
	private final RefreshStateService refreshState;
	private final MarketProperties properties;

	@Transactional(readOnly = true)
	public MarketItemsResponse getItems(Region region, long rulesetId, long houseId, int page, int size,
			String name, String category) {
		var snapshots = snapshotRepository.findLatestByMarketKey(
				region, rulesetId, houseId, PageRequest.of(0, 1));
		if (snapshots.isEmpty()) {
			throw new MarketQueryException("UPSTREAM_UNAVAILABLE",
					"No successful market snapshot is available for the requested house", true, null);
		}

		var snapshot = snapshots.getFirst();
		var freshness = refreshState.classify(snapshot.getSourceLastModifiedAt(), Instant.now());
		var total = rowRepository.countAuctions(snapshot.getId(), name, category);
		var totalPages = (total + size - 1) / size;
		var auctions = rowRepository.findAuctionsPage(snapshot.getId(), name, category, size, (long) page * size);

		// Exact variants plus base items (bonus 0) for the fallback, in one batched lookup for the page.
		var keys = new HashSet<VariantKey>();
		for (var auction : auctions) {
			keys.add(new VariantKey((int) auction.itemId(), auction.bonusId()));
			keys.add(new VariantKey((int) auction.itemId(), 0));
		}
		var variants = variantRepository.findVariants(keys);

		var items = auctions.stream().map(auction -> {
			var view = variants.get(new VariantKey((int) auction.itemId(), auction.bonusId()));
			if (view == null) view = variants.get(new VariantKey((int) auction.itemId(), 0));
			return item(auction, view);
		}).toList();

		var umbral = properties.umbral();
		return new MarketItemsResponse(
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
				page, size, total, totalPages,
				(page + 1L) * size < total,
				rowRepository.findCategories(snapshot.getId()),
				new MarketItemsResponse.Attribution(umbral.attributionText(), umbral.attributionUrl()),
				items);
	}

	private static MarketItemsResponse.Item item(NormalizedAuction auction, ItemVariantView view) {
		return new MarketItemsResponse.Item(auction.auctionId(), auction.itemId(), auction.bonusId(),
				auction.quantity(), auction.buyoutCopper(), auction.bidCopper(), auction.timeLeft(),
				view == null ? null : metadata(view), null);
	}

	private static MarketItemsResponse.Metadata metadata(ItemVariantView view) {
		var weapon = view.weaponDps() == null && view.weaponSpeed() == null ? null
				: new MarketItemsResponse.Weapon(view.weaponSpeed(), view.weaponMinDamage(),
						view.weaponMaxDamage(), view.weaponDps());
		return new MarketItemsResponse.Metadata(view.name(), view.suffixName(), view.quality(), view.icon(),
				view.itemLevel(), view.requiredLevel(),
				new MarketItemsResponse.Category(view.itemClass(), view.itemSubclass(), view.inventoryType(),
						view.categoryLabel()),
				view.binding(), view.armor(), weapon, List.copyOf(view.stats()), view.itemUrl());
	}
}
