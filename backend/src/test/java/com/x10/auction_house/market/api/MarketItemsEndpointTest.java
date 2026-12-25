package com.x10.auction_house.market.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.domain.ItemStat;
import com.x10.auction_house.market.domain.ItemVariantRecord;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.ProviderTimestamps;
import com.x10.auction_house.market.domain.Region;
import com.x10.auction_house.market.persistence.ItemVariantJdbcRepository;
import com.x10.auction_house.market.provider.blizzard.BlizzardFetchResult;
import com.x10.auction_house.market.provider.blizzard.BlizzardRows;
import com.x10.auction_house.market.service.MarketIngestionService;
import com.x10.auction_house.market.support.FakeBlizzardProvider;
import com.x10.auction_house.market.support.FakeProviderConfiguration;
import com.x10.auction_house.market.support.TestPostgres;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"market.polling.probe-interval-ms=3600000"})
@AutoConfigureMockMvc
@Import(FakeProviderConfiguration.class)
class MarketItemsEndpointTest {
	private static final DiscoveredHouse HOUSE = new DiscoveredHouse(Region.EU, 10, "Forever", 1, "House One");
	private static final String URL = "/api/market/items?region=eu&rulesetId=10&houseId=1";

	@Autowired MockMvc mvc;
	@Autowired MarketIngestionService ingestion;
	@Autowired FakeBlizzardProvider provider;
	@Autowired ItemVariantJdbcRepository variants;
	@Autowired JdbcTemplate jdbc;

	@DynamicPropertySource
	static void database(DynamicPropertyRegistry registry) {
		TestPostgres.register(registry);
	}

	@BeforeEach
	void clean() {
		jdbc.execute("TRUNCATE auction_rows, commodity_levels, market_snapshots, discovered_houses CASCADE");
		jdbc.update("DELETE FROM item_variants");
		provider.reset();
		provider.houses.add(HOUSE);
	}

	@Test
	void joinsMetadataAndFallsBackToBaseItem() throws Exception {
		variants.upsertVariant(variant(862, 13029, "Viking Sword of the Tiger", "of the Tiger"));
		variants.upsertVariant(variant(862, 0, "Viking Sword", null));
		seed(List.of(auction(1, 862, 13029), auction(2, 862, 5), auction(3, 999, 0)));

		mvc.perform(get(URL))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.houseName").value("House One"))
				.andExpect(jsonPath("$.attribution.text").exists())
				.andExpect(jsonPath("$.attribution.url").exists())
				.andExpect(jsonPath("$.freshnessStatus").value("FRESH"))
				.andExpect(jsonPath("$.fetchedAt").exists())
				.andExpect(jsonPath("$.sourceLastModifiedAt").exists())
				.andExpect(jsonPath("$.items.length()").value(3))
				.andExpect(jsonPath("$.items[0].auctionId").value(1))
				.andExpect(jsonPath("$.items[0].bonusId").value(13029))
				.andExpect(jsonPath("$.items[0].metadata.name").value("Viking Sword of the Tiger"))
				.andExpect(jsonPath("$.items[0].metadata.suffixName").value("of the Tiger"))
				.andExpect(jsonPath("$.items[0].metadata.category.itemClass").value(2))
				.andExpect(jsonPath("$.items[0].metadata.category.label").value("Two-Hand Sword"))
				.andExpect(jsonPath("$.items[0].metadata.weapon.minDamage").value(20))
				.andExpect(jsonPath("$.items[0].metadata.stats[0].code").value("STAMINA"))
				.andExpect(jsonPath("$.items[0].metadata.itemUrl").value("https://umbralmarket.com/forever/item/862"))
				.andExpect(jsonPath("$.items[1].metadata.name").value("Viking Sword"))
				.andExpect(jsonPath("$.items[2].metadata").value(org.hamcrest.Matchers.nullValue()));
	}

	@Test
	void paginatesInAuctionIdOrder() throws Exception {
		var auctions = new ArrayList<NormalizedAuction>();
		for (long id = 5; id >= 1; id--) auctions.add(auction(id, 999, 0));
		seed(auctions);

		mvc.perform(get(URL + "&page=0&size=2"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(2))
				.andExpect(jsonPath("$.totalElements").value(5))
				.andExpect(jsonPath("$.totalPages").value(3))
				.andExpect(jsonPath("$.hasNext").value(true))
				.andExpect(jsonPath("$.items[0].auctionId").value(1))
				.andExpect(jsonPath("$.items[1].auctionId").value(2));
		mvc.perform(get(URL + "&page=2&size=2"))
				.andExpect(jsonPath("$.items.length()").value(1))
				.andExpect(jsonPath("$.hasNext").value(false))
				.andExpect(jsonPath("$.items[0].auctionId").value(5));
		mvc.perform(get(URL + "&page=3&size=2"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items.length()").value(0))
				.andExpect(jsonPath("$.totalElements").value(5))
				.andExpect(jsonPath("$.hasNext").value(false));
	}

	@Test
	void searchesByNameFiltersByCategoryAndOrdersBuyoutsDeterministically() throws Exception {
		variants.upsertVariant(variant(862, 0, "Viking Sword", null));
		variants.upsertVariant(variant(1000, 0, "Viking Shield", null));
		seed(List.of(
				auction(40, 862, 0, 500L),
				auction(10, 862, 0, 500L),
				auction(30, 862, 0, null),
				auction(20, 1000, 0, 100L)));

		mvc.perform(get(URL).queryParam("name", "VIKING SWORD").queryParam("category", "two-hand sword")
				.queryParam("size", "10"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(3))
				.andExpect(jsonPath("$.categories[0]").value("Two-Hand Sword"))
				.andExpect(jsonPath("$.items[0].auctionId").value(10))
				.andExpect(jsonPath("$.items[1].auctionId").value(40))
				.andExpect(jsonPath("$.items[2].auctionId").value(30));
	}

	@Test
	void emptyFiltersBehaveAsUnfilteredAndUnknownSearchReturnsEmptyPage() throws Exception {
		seed(List.of(auction(1, 999, 0, 100L)));

		mvc.perform(get(URL + "&name=&category=&size=1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.items.length()").value(1));
		mvc.perform(get(URL + "&name=missing"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(0))
				.andExpect(jsonPath("$.totalPages").value(0))
				.andExpect(jsonPath("$.hasNext").value(false))
				.andExpect(jsonPath("$.items.length()").value(0));
	}

	@Test
	void exposesLastGoodSnapshotWhenSourceIsStale() throws Exception {
		seed(List.of(auction(1, 999, 0, 100L)));
		jdbc.update("UPDATE market_snapshots SET source_last_modified_at = ?",
				Timestamp.from(Instant.now().minusSeconds(3 * 60 * 60)));

		mvc.perform(get(URL))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.freshnessStatus").value("STALE"))
				.andExpect(jsonPath("$.fetchedAt").exists())
				.andExpect(jsonPath("$.sourceLastModifiedAt").exists())
				.andExpect(jsonPath("$.items[0].auctionId").value(1));
	}

	@Test
	void invalidQueriesReturnBadRequests() throws Exception {
		mvc.perform(get(URL + "&size=201")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_QUERY"));
		mvc.perform(get(URL + "&size=0")).andExpect(status().isBadRequest());
		mvc.perform(get(URL + "&page=-1")).andExpect(status().isBadRequest());
		mvc.perform(get("/api/market/items?region=xx&rulesetId=10&houseId=1"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REGION"));
	}

	@Test
	void missingSnapshotReturnsStructuredUpstreamUnavailable() throws Exception {
		mvc.perform(get(URL)).andExpect(status().isBadGateway())
				.andExpect(jsonPath("$.code").value("UPSTREAM_UNAVAILABLE"))
				.andExpect(jsonPath("$.retryable").value(true));
	}

	private static NormalizedAuction auction(long id, long itemId, int bonusId) {
		return auction(id, itemId, bonusId, null);
	}

	private static NormalizedAuction auction(long id, long itemId, int bonusId, Long buyoutCopper) {
		return new NormalizedAuction(id, itemId, 1, buyoutCopper, null, "LONG", bonusId);
	}

	private void seed(List<NormalizedAuction> auctions) {
		var now = Instant.now();
		provider.auctionResults.put(1L, BlizzardFetchResult.changed(new BlizzardRows(auctions, List.of(),
				new ProviderTimestamps(now, now, null, null, now.toString()))));
		provider.commodityResults.put(1L, BlizzardFetchResult.changed(new BlizzardRows(List.of(), List.of(),
				new ProviderTimestamps(now, now, null, null, now.toString()))));
		ingestion.refreshAllHouses();
	}

	private static ItemVariantRecord variant(int itemId, int bonusId, String name, String suffix) {
		return new ItemVariantRecord(itemId, bonusId, suffix, name, 2, "inv_sword_01", 20, 15, 2, 8, 17, "BoE",
				null, new BigDecimal("3.50"), 20, 30, new BigDecimal("7.10"), false, "api",
				Instant.parse("2026-01-01T00:00:00Z"), List.of(new ItemStat("STAMINA", "Stamina", 5)),
				"[{\"t\":\"Item Level 20\"}]", "{}", "Data by Umbral Market", "https://umbralmarket.com/forever",
				"https://umbralmarket.com/forever/item/" + itemId);
	}
}
