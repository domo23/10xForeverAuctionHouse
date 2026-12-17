package com.x10.auction_house.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.x10.auction_house.market.api.MarketSnapshotResponse;
import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.domain.FreshnessStatus;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.NormalizedCommodity;
import com.x10.auction_house.market.domain.ProviderTimestamps;
import com.x10.auction_house.market.domain.Region;
import com.x10.auction_house.market.persistence.MarketSnapshotRepository;
import com.x10.auction_house.market.provider.blizzard.BlizzardFetchResult;
import com.x10.auction_house.market.provider.blizzard.BlizzardRows;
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
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;

@SpringBootTest(properties = "market.polling.probe-interval-ms=3600000")
@Import(FakeProviderConfiguration.class)
class MarketIngestionIntegrationTest {
	private static final DiscoveredHouse HOUSE_1 = new DiscoveredHouse(Region.EU, 10, "Forever", 1, "House One");
	private static final DiscoveredHouse HOUSE_2 = new DiscoveredHouse(Region.EU, 10, "Forever", 2, "House Two");

	@Autowired MarketIngestionService ingestion;
	@Autowired FakeBlizzardProvider provider;
	@Autowired MarketSnapshotRepository snapshots;
	@Autowired MarketSnapshotQueryService queryService;
	@Autowired JdbcTemplate jdbc;

	@DynamicPropertySource
	static void database(DynamicPropertyRegistry registry) {
		TestPostgres.register(registry);
	}

	@BeforeEach
	void clean() {
		jdbc.execute("TRUNCATE refresh_attempts, auction_rows, commodity_rows, market_snapshots, discovered_houses CASCADE");
		provider.reset();
		provider.houses.add(HOUSE_1);
	}

	@Test
	void changedFetchCreatesOneSnapshotAndNotModifiedCreatesNone() {
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), "\"a1\"", Instant.now().minus(30, ChronoUnit.MINUTES)));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), "\"c1\"", Instant.now().minus(30, ChronoUnit.MINUTES)));

		ingestion.refreshAllHouses();

		assertEquals(1, snapshots.count());
		assertEquals(1, count("auction_rows"));
		assertEquals(1, count("commodity_rows"));

		provider.calls.clear();
		provider.auctionResults.put(1L, BlizzardFetchResult.notModified(null));
		provider.commodityResults.put(1L, BlizzardFetchResult.notModified(null));

		ingestion.refreshAllHouses();

		assertEquals(1, snapshots.count());
		assertEquals(2, count("refresh_attempts"));
		assertEquals("a1", stripQuotes(provider.calls.get(0).etag().orElseThrow()));
		assertEquals("c1", stripQuotes(provider.calls.get(1).etag().orElseThrow()));
	}

	@Test
	void everyDiscoveredHouseIsProbed() {
		provider.houses.add(HOUSE_2);
		for (long id : new long[] {1, 2}) {
			provider.auctionResults.put(id, BlizzardFetchResult.notModified(null));
			provider.commodityResults.put(id, BlizzardFetchResult.notModified(null));
		}

		ingestion.refreshAllHouses();

		assertEquals(4, provider.calls.size());
		assertEquals(2, count("refresh_attempts"));
		assertEquals(0, snapshots.count());
	}

	@Test
	void failedRefreshKeepsLastGoodSnapshotAndAppendsAttempt() {
		Instant source = Instant.now().minus(10, ChronoUnit.MINUTES);
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), "\"a1\"", source));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), "\"c1\"", source));
		ingestion.refreshAllHouses();

		provider.auctionResults.put(1L, BlizzardFetchResult.failed(true, 503, "PROVIDER_HTTP_ERROR", "unavailable"));
		provider.commodityResults.put(1L, BlizzardFetchResult.notModified(null));
		ingestion.refreshAllHouses();

		assertEquals(1, snapshots.count());
		assertEquals(2, count("refresh_attempts"));
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM refresh_attempts WHERE outcome = 'FAILED'", Integer.class));
		MarketSnapshotResponse latest = query().getSnapshot(Region.EU, 10, 1);
		assertEquals(FreshnessStatus.FRESH, latest.freshnessStatus());
		assertEquals(1, latest.auctions().size());
	}

	@Test
	void commodityOnlyChangeKeepsPreviousAuctionRowsAndUsesChangedSourceTime() {
		Instant first = Instant.now().minus(90, ChronoUnit.MINUTES);
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), "\"a1\"", first));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), "\"c1\"", first));
		ingestion.refreshAllHouses();

		Instant second = Instant.now().minus(5, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.SECONDS);
		provider.auctionResults.put(1L, BlizzardFetchResult.notModified(null));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), "\"c2\"", second));
		ingestion.refreshAllHouses();

		assertEquals(2, snapshots.count());
		MarketSnapshotResponse latest = query().getSnapshot(Region.EU, 10, 1);
		assertEquals(1, latest.auctions().size());
		assertEquals(second, latest.sourceLastModifiedAt());
		assertEquals(FreshnessStatus.FRESH, latest.freshnessStatus());
	}

	@Test
	void latestSnapshotIsReadBackFromDatabaseRows() {
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), "\"a1\"", Instant.now()));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), "\"c1\"", Instant.now()));
		ingestion.refreshAllHouses();

		MarketSnapshotResponse reloaded = query().getSnapshot(Region.EU, 10, 1);

		assertEquals("House One", reloaded.houseName());
		assertEquals(1, reloaded.auctions().size());
		assertEquals(1, reloaded.commodities().size());
	}

	@Test
	void missingSourceTimeIsUnknownAndOldSourceIsStale() {
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), "\"a1\"", null));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), "\"c1\"", null));
		ingestion.refreshAllHouses();
		MarketSnapshotResponse unknown = query().getSnapshot(Region.EU, 10, 1);
		assertEquals(FreshnessStatus.UNKNOWN, unknown.freshnessStatus());
		assertNull(unknown.freshnessSeconds());

		Instant old = Instant.now().minus(3, ChronoUnit.HOURS);
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), "\"a2\"", old));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), "\"c2\"", old));
		ingestion.refreshAllHouses();
		MarketSnapshotResponse stale = query().getSnapshot(Region.EU, 10, 1);
		assertEquals(FreshnessStatus.STALE, stale.freshnessStatus());
		assertTrue(stale.freshnessSeconds() >= 3 * 3600);
	}

	private MarketSnapshotQueryService query() {
		return queryService;
	}

	private int count(String table) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
	}

	private static String stripQuotes(String value) {
		return value.replace("\"", "");
	}

	private static List<NormalizedAuction> auctionRows() {
		return List.of(new NormalizedAuction(100, 2589, null, 5, 1000L, null, "LONG", List.of()));
	}

	private static List<NormalizedCommodity> commodityRows() {
		return List.of(new NormalizedCommodity(200, 2589, 20, 50, "LONG"));
	}

	private static BlizzardFetchResult changed(List<NormalizedAuction> auctions, List<NormalizedCommodity> commodities,
			String etag, Instant sourceLastModified) {
		String header = sourceLastModified == null ? null : sourceLastModified.toString();
		return BlizzardFetchResult.changed(new BlizzardRows(auctions, commodities,
				new ProviderTimestamps(Instant.now(), sourceLastModified, null, null, etag, header)));
	}
}
