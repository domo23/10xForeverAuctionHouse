package com.x10.auction_house.market.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.x10.auction_house.market.domain.FreshnessStatus;
import com.x10.auction_house.market.domain.MarketSnapshot;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.NormalizedCommodity;
import com.x10.auction_house.market.domain.Region;
import java.lang.reflect.Modifier;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class EntityAccessorsTest {
	@Test
	void entitiesRetainProtectedNoArgsConstructors() throws NoSuchMethodException {
		for (Class<?> entityType : List.of(AuctionRowEntity.class, CommodityRowEntity.class,
				DiscoveredHouseEntity.class, ItemMetadataCacheEntity.class, ItemVariantMetadataCacheEntity.class,
				MarketSnapshotEntity.class, RefreshAttemptEntity.class)) {
			assertEquals(Modifier.PROTECTED, entityType.getDeclaredConstructor().getModifiers());
		}
	}

	@Test
	void snapshotAccessorsPreserveValuesAndProtectCollections() {
		var auction = new NormalizedAuction(1, 2, "variant", 3, 4L, 5L, "SHORT", List.of(6L));
		var commodity = new NormalizedCommodity(7, 8, 9, 10, "LONG");
		var snapshot = new MarketSnapshot(Region.EU, 11, "ruleset", 12, "house", "source",
				Instant.EPOCH, null, 13L, FreshnessStatus.FRESH, List.of(auction), List.of(commodity));
		var entity = new MarketSnapshotEntity(null, snapshot);

		assertEquals("source", entity.getSource());
		assertEquals(Instant.EPOCH, entity.getFetchedAt());
		assertEquals(13L, entity.getFreshnessSeconds());
		assertEquals(FreshnessStatus.FRESH, entity.getFreshnessStatus());
		assertEquals(1, entity.getAuctions().getFirst().getAuctionId());
		assertEquals(List.of(6L), entity.getAuctions().getFirst().getBonusLists());
		assertEquals(10, entity.getCommodities().getFirst().getUnitPriceCopper());
		assertThrows(UnsupportedOperationException.class, () -> entity.getAuctions().clear());
		assertThrows(UnsupportedOperationException.class, () -> entity.getCommodities().clear());
		assertThrows(UnsupportedOperationException.class, () -> entity.getAuctions().getFirst().getBonusLists().clear());
	}

	@Test
	void uninitializedAuctionHasEmptyBonusLists() {
		assertEquals(List.of(), new AuctionRowEntity().getBonusLists());
	}
}
