package com.x10.auction_house.market.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.x10.auction_house.market.domain.FreshnessStatus;
import com.x10.auction_house.market.domain.MarketSnapshot;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.CommodityLevel;
import com.x10.auction_house.market.domain.Region;
import java.lang.reflect.Modifier;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class EntityAccessorsTest {
	@Test
	void entitiesRetainProtectedNoArgsConstructors() throws NoSuchMethodException {
		for (var entityType : List.of(
				DiscoveredHouseEntity.class, ItemMetadataCacheEntity.class, ItemVariantMetadataCacheEntity.class,
				MarketSnapshotEntity.class, RefreshAttemptEntity.class)) {
			assertEquals(Modifier.PROTECTED, entityType.getDeclaredConstructor().getModifiers());
		}
	}

	@Test
	void snapshotAccessorsPreserveValues() {
		var auction = new NormalizedAuction(1, 2, "variant", 3, 4L, 5L, "SHORT", List.of(6L));
		var commodity = new CommodityLevel(8, 10, 9, 2);
		var snapshot = new MarketSnapshot(Region.EU, 11, "ruleset", 12, "house", "source",
				Instant.EPOCH, null, 13L, FreshnessStatus.FRESH, List.of(auction), List.of(commodity));
		var entity = new MarketSnapshotEntity(null, snapshot);

		assertEquals("source", entity.getSource());
		assertEquals(Instant.EPOCH, entity.getFetchedAt());
		assertEquals(13L, entity.getFreshnessSeconds());
		assertEquals(FreshnessStatus.FRESH, entity.getFreshnessStatus());
	}
}
