package com.x10.auction_house.market.api;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.x10.auction_house.market.domain.CommodityLevel;
import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.ProviderTimestamps;
import com.x10.auction_house.market.domain.Region;
import com.x10.auction_house.market.provider.blizzard.BlizzardFetchResult;
import com.x10.auction_house.market.provider.blizzard.BlizzardRows;
import com.x10.auction_house.market.service.MarketIngestionService;
import com.x10.auction_house.market.support.FakeBlizzardProvider;
import com.x10.auction_house.market.support.FakeProviderConfiguration;
import com.x10.auction_house.market.support.TestPostgres;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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

@SpringBootTest(properties = {"market.polling.probe-interval-ms=3600000",
		"market.blizzard.client-secret=super-secret-value"})
@AutoConfigureMockMvc
@Import(FakeProviderConfiguration.class)
class MarketSnapshotEndpointTest {
	private static final DiscoveredHouse HOUSE = new DiscoveredHouse(Region.EU, 10, "Forever", 1, "House One");
	private static final String URL = "/api/market/snapshots?region=eu&rulesetId=10&houseId=1";

	@Autowired MockMvc mvc;
	@Autowired MarketIngestionService ingestion;
	@Autowired FakeBlizzardProvider provider;
	@Autowired JdbcTemplate jdbc;

	@DynamicPropertySource
	static void database(DynamicPropertyRegistry registry) {
		TestPostgres.register(registry);
	}

	@BeforeEach
	void clean() {
		jdbc.execute("TRUNCATE refresh_attempts, auction_rows, commodity_levels, market_snapshots, discovered_houses CASCADE");
		provider.reset();
		provider.houses.add(HOUSE);
	}

	@Test
	void freshSnapshotIsPublicAndCarriesSourceAndFetchTimes() throws Exception {
		seed(Instant.now().minus(10, ChronoUnit.MINUTES));

		var body = mvc.perform(get(URL))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.freshnessStatus").value("FRESH"))
				.andExpect(jsonPath("$.houseName").value("House One"))
				.andExpect(jsonPath("$.fetchedAt").exists())
				.andExpect(jsonPath("$.sourceLastModifiedAt").exists())
				.andExpect(jsonPath("$.auctions.length()").value(1))
				.andExpect(jsonPath("$.commodities.length()").value(1))
				.andExpect(jsonPath("$.commodities[0].itemId").value(2589))
				.andExpect(jsonPath("$.commodities[0].unitPriceCopper").value(50))
				.andExpect(jsonPath("$.commodities[0].quantity").value(20))
				.andExpect(jsonPath("$.commodities[0].listings").value(3))
				.andExpect(jsonPath("$.commodities[0].auctionId").doesNotExist())
				.andReturn().getResponse().getContentAsString();

		assertFalse(body.contains("super-secret-value"));
	}

	@Test
	void oldSourceIsStaleButStillReturnedWith200() throws Exception {
		seed(Instant.now().minus(3, ChronoUnit.HOURS));

		mvc.perform(get(URL)).andExpect(status().isOk()).andExpect(jsonPath("$.freshnessStatus").value("STALE"));
	}

	@Test
	void missingSourceTimeIsUnknown() throws Exception {
		seed(null);

		mvc.perform(get(URL)).andExpect(status().isOk())
				.andExpect(jsonPath("$.freshnessStatus").value("UNKNOWN"))
				.andExpect(jsonPath("$.freshnessSeconds").doesNotExist());
	}

	@Test
	void uninitializedHouseReturnsStructuredUpstreamUnavailable() throws Exception {
		mvc.perform(get(URL)).andExpect(status().isBadGateway())
				.andExpect(jsonPath("$.code").value("UPSTREAM_UNAVAILABLE"))
				.andExpect(jsonPath("$.retryable").value(true))
				.andExpect(jsonPath("$.requestId").exists());
	}

	@Test
	void invalidQueriesReturnStructuredBadRequests() throws Exception {
		mvc.perform(get("/api/market/snapshots?region=xx&rulesetId=10&houseId=1"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REGION"));
		mvc.perform(get("/api/market/snapshots?region=eu&rulesetId=0&houseId=1"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_QUERY"));
		mvc.perform(get("/api/market/snapshots?region=eu&rulesetId=10"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_QUERY"));
	}

	@Test
	void otherApiRoutesStillRequireAuthentication() throws Exception {
		mvc.perform(get("/api/market/other")).andExpect(status().isUnauthorized());
	}

	private void seed(Instant sourceLastModified) {
		var auctions = List.of(new NormalizedAuction(100, 2589, null, 5, 1000L, null, "LONG", List.of()));
		var header = sourceLastModified == null ? null : sourceLastModified.toString();
		provider.auctionResults.put(1L, BlizzardFetchResult.changed(new BlizzardRows(auctions, List.of(),
				new ProviderTimestamps(Instant.now(), sourceLastModified, null, null, header))));
		provider.commodityResults.put(1L, BlizzardFetchResult.changed(new BlizzardRows(List.of(),
				List.of(new CommodityLevel(2589, 50, 20, 3)),
				new ProviderTimestamps(Instant.now(), sourceLastModified, null, null, header))));
		ingestion.refreshAllHouses();
	}
}
