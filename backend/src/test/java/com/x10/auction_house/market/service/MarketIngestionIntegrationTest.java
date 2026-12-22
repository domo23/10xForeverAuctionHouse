package com.x10.auction_house.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.domain.FreshnessStatus;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.CommodityLevel;
import com.x10.auction_house.market.domain.ProviderTimestamps;
import com.x10.auction_house.market.domain.Region;
import com.x10.auction_house.market.persistence.MarketSnapshotRepository;
import com.x10.auction_house.market.provider.blizzard.BlizzardFetchResult;
import com.x10.auction_house.market.provider.blizzard.BlizzardRows;
import com.x10.auction_house.market.support.FakeBlizzardProvider;
import com.x10.auction_house.market.support.FakeProviderConfiguration;
import com.x10.auction_house.market.support.TestPostgres;
import javax.sql.DataSource;
import net.ttddyy.dsproxy.QueryInfo;
import net.ttddyy.dsproxy.listener.QueryExecutionListener;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;

@SpringBootTest(properties = "market.polling.probe-interval-ms=3600000")
@Import({FakeProviderConfiguration.class, MarketIngestionIntegrationTest.SqlCaptureConfiguration.class})
class MarketIngestionIntegrationTest {
	private static final DiscoveredHouse HOUSE_1 = new DiscoveredHouse(Region.EU, 10, "Forever", 1, "House One");
	private static final DiscoveredHouse HOUSE_2 = new DiscoveredHouse(Region.EU, 10, "Forever", 2, "House Two");

	@Autowired MarketIngestionService ingestion;
	@Autowired FakeBlizzardProvider provider;
	@Autowired MarketSnapshotRepository snapshots;
	@Autowired MarketSnapshotQueryService queryService;
	@Autowired JdbcTemplate jdbc;

	static final List<String> EXECUTED_SQL = new CopyOnWriteArrayList<>();

	@TestConfiguration
	static class SqlCaptureConfiguration {
		@Bean
		static BeanPostProcessor sqlCapturingDataSource() {
			return new BeanPostProcessor() {
				@Override
				public Object postProcessAfterInitialization(Object bean, String beanName) {
					if (!(bean instanceof DataSource dataSource)) return bean;
					return ProxyDataSourceBuilder.create(dataSource).listener(new QueryExecutionListener() {
						@Override
						public void beforeQuery(net.ttddyy.dsproxy.ExecutionInfo info, List<QueryInfo> queries) {
						}

						@Override
						public void afterQuery(net.ttddyy.dsproxy.ExecutionInfo info, List<QueryInfo> queries) {
							queries.forEach(q -> EXECUTED_SQL.add(q.getQuery()));
						}
					}).build();
				}
			};
		}
	}

	@DynamicPropertySource
	static void database(DynamicPropertyRegistry registry) {
		TestPostgres.register(registry);
	}

	@BeforeEach
	void clean() {
		jdbc.execute("TRUNCATE refresh_attempts, auction_rows, commodity_levels, market_snapshots, discovered_houses CASCADE");
		provider.reset();
		provider.houses.add(HOUSE_1);
	}

	@Test
	void changedFetchCreatesOneSnapshotAndNotModifiedCreatesNone() {
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), Instant.now().minus(30, ChronoUnit.MINUTES)));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), Instant.now().minus(30, ChronoUnit.MINUTES)));

		ingestion.refreshAllHouses();

		assertEquals(1, snapshots.count());
		assertEquals(1, count("auction_rows"));
		assertEquals(1, count("commodity_levels"));

		provider.calls.clear();
		provider.auctionResults.put(1L, BlizzardFetchResult.notModified(null));
		provider.commodityResults.put(1L, BlizzardFetchResult.notModified(null));

		ingestion.refreshAllHouses();

		assertEquals(1, snapshots.count());
		assertEquals(2, count("refresh_attempts"));
		assertTrue(provider.calls.get(0).lastModified().isPresent());
		assertTrue(provider.calls.get(1).lastModified().isPresent());
	}

	@Test
	void notModifiedAndFailedProbesDoNotReadRowTables() {
		var source = Instant.now().minus(10, ChronoUnit.MINUTES);
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), source));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), source));
		ingestion.refreshAllHouses();
		assertEquals(1, count("auction_rows"));
		assertEquals(1, count("commodity_levels"));

		EXECUTED_SQL.clear();
		provider.auctionResults.put(1L, BlizzardFetchResult.notModified(null));
		provider.commodityResults.put(1L, BlizzardFetchResult.notModified(null));
		ingestion.refreshAllHouses();
		assertNoRowTableSelects();

		EXECUTED_SQL.clear();
		provider.auctionResults.put(1L, BlizzardFetchResult.failed(true, 503, "PROVIDER_HTTP_ERROR", "unavailable"));
		ingestion.refreshAllHouses();
		assertNoRowTableSelects();
	}

	// Only statements starting with SELECT read rows into the app; INSERT ... SELECT stays inside Postgres.
	private static void assertNoRowTableSelects() {
		assertTrue(EXECUTED_SQL.stream().anyMatch(sql -> sql.toLowerCase().contains("market_snapshots")),
				"expected the probe to query market_snapshots: " + EXECUTED_SQL);
		var offenders = EXECUTED_SQL.stream().map(String::toLowerCase)
				.filter(sql -> sql.trim().startsWith("select") && (sql.contains("auction_rows") || sql.contains("commodity_rows")
						|| sql.contains("commodity_levels")))
				.toList();
		assertTrue(offenders.isEmpty(), "probe read row tables: " + offenders);
	}

	@Test
	void everyDiscoveredHouseIsProbed() {
		provider.houses.add(HOUSE_2);
		for (var id : new long[] {1, 2}) {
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
		var source = Instant.now().minus(10, ChronoUnit.MINUTES);
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), source));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), source));
		ingestion.refreshAllHouses();

		provider.auctionResults.put(1L, BlizzardFetchResult.failed(true, 503, "PROVIDER_HTTP_ERROR", "unavailable"));
		provider.commodityResults.put(1L, BlizzardFetchResult.notModified(null));
		ingestion.refreshAllHouses();

		assertEquals(1, snapshots.count());
		assertEquals(2, count("refresh_attempts"));
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM refresh_attempts WHERE outcome = 'FAILED'", Integer.class));
		var latest = query().getSnapshot(Region.EU, 10, 1);
		assertEquals(FreshnessStatus.FRESH, latest.freshnessStatus());
		assertEquals(1, latest.auctions().size());
	}

	@Test
	void commodityOnlyChangeKeepsPreviousAuctionRowsAndUsesChangedSourceTime() {
		var first = Instant.now().minus(90, ChronoUnit.MINUTES);
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), first));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), first));
		ingestion.refreshAllHouses();

		var second = Instant.now().minus(5, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.SECONDS);
		EXECUTED_SQL.clear();
		provider.auctionResults.put(1L, BlizzardFetchResult.notModified(null));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), second));
		ingestion.refreshAllHouses();

		assertEquals(1, snapshots.count());
		assertNoRowTableSelects();
		assertTrue(EXECUTED_SQL.stream().map(String::toLowerCase).anyMatch(
				sql -> sql.trim().startsWith("insert into auction_rows") && sql.contains("select")),
				"expected server-side INSERT ... SELECT copy of auctions: " + EXECUTED_SQL);
		var latest = query().getSnapshot(Region.EU, 10, 1);
		assertEquals(1, latest.auctions().size());
		assertEquals(second, latest.sourceLastModifiedAt());
		assertEquals(FreshnessStatus.FRESH, latest.freshnessStatus());
	}

	@Test
	void copiedSnapshotKeepsBonusId() {
		var first = Instant.now().minus(90, ChronoUnit.MINUTES);
		var withBonus = List.of(
				new NormalizedAuction(100, 2589, 5, 1000L, null, "LONG", 0),
				new NormalizedAuction(101, 2589, 1, 2000L, null, "LONG", 13029));
		provider.auctionResults.put(1L, changed(withBonus, List.of(), first));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), first));
		ingestion.refreshAllHouses();

		provider.auctionResults.put(1L, BlizzardFetchResult.notModified(null));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), Instant.now().minus(5, ChronoUnit.MINUTES)));
		ingestion.refreshAllHouses();

		var latest = query().getSnapshot(Region.EU, 10, 1).auctions().stream()
				.collect(java.util.stream.Collectors.toMap(NormalizedAuction::auctionId, NormalizedAuction::bonusId));
		assertEquals(java.util.Map.of(100L, 0, 101L, 13029), latest);
	}

	@Test
	void auctionOnlyChangeCopiesCommodityLevelsServerSide() {
		var first = Instant.now().minus(90, ChronoUnit.MINUTES);
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), first));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), first));
		ingestion.refreshAllHouses();

		EXECUTED_SQL.clear();
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), Instant.now().minus(5, ChronoUnit.MINUTES)));
		provider.commodityResults.put(1L, BlizzardFetchResult.notModified(null));
		ingestion.refreshAllHouses();

		assertEquals(1, snapshots.count());
		assertNoRowTableSelects();
		assertTrue(EXECUTED_SQL.stream().map(String::toLowerCase).anyMatch(
				sql -> sql.trim().startsWith("insert into commodity_levels") && sql.contains("select")),
				"expected server-side INSERT ... SELECT copy of commodity levels: " + EXECUTED_SQL);
		assertEquals(1, count("commodity_levels"));
		assertEquals(1, count("auction_rows"));
	}

	@Test
	void latestSnapshotIsReadBackFromDatabaseRows() {
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), Instant.now()));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), Instant.now()));
		ingestion.refreshAllHouses();

		var reloaded = query().getSnapshot(Region.EU, 10, 1);

		assertEquals("House One", reloaded.houseName());
		assertEquals(1, reloaded.auctions().size());
		assertEquals(1, reloaded.commodities().size());
	}

	@Test
	void duplicateAuctionIdInOneSnapshotKeepsFirstRow() {
		var source = Instant.now().minus(10, ChronoUnit.MINUTES);
		var duplicated = List.of(
				new NormalizedAuction(100, 2589, 5, 1000L, 440L, "LONG", 0),
				new NormalizedAuction(100, 2589, 5, 1000L, 540L, "LONG", 0),
				new NormalizedAuction(101, 2589, 1, 2000L, null, "VERY_LONG", 13029));
		provider.auctionResults.put(1L, changed(duplicated, List.of(), source));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), source));

		ingestion.refreshAllHouses();

		assertEquals(2, count("auction_rows"));
		var rows = query().getSnapshot(Region.EU, 10, 1).auctions().stream()
				.collect(java.util.stream.Collectors.toMap(NormalizedAuction::auctionId, row -> row));
		assertEquals(440L, rows.get(100L).bidCopper());
		assertEquals("LONG", rows.get(100L).timeLeft());
		assertEquals(0, rows.get(100L).bonusId());
		assertEquals(13029, rows.get(101L).bonusId());
		assertEquals(1, count("auction_rows WHERE auction_id = 101 AND bonus_id = 13029"));
		assertEquals(1, count("auction_rows WHERE auction_id = 100 AND bonus_id = 0"));
		assertEquals("VERY_LONG", rows.get(101L).timeLeft());
	}

	@Test
	void missingSourceTimeIsUnknownAndOldSourceIsStale() {
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), null));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), null));
		ingestion.refreshAllHouses();
		var unknown = query().getSnapshot(Region.EU, 10, 1);
		assertEquals(FreshnessStatus.UNKNOWN, unknown.freshnessStatus());
		assertNull(unknown.freshnessSeconds());

		var old = Instant.now().minus(3, ChronoUnit.HOURS);
		provider.auctionResults.put(1L, changed(auctionRows(), List.of(), old));
		provider.commodityResults.put(1L, changed(List.of(), commodityRows(), old));
		ingestion.refreshAllHouses();
		var stale = query().getSnapshot(Region.EU, 10, 1);
		assertEquals(FreshnessStatus.STALE, stale.freshnessStatus());
		assertTrue(stale.freshnessSeconds() >= 3 * 3600);
	}

	private MarketSnapshotQueryService query() {
		return queryService;
	}

	private int count(String table) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
	}

	private static List<NormalizedAuction> auctionRows() {
		return List.of(new NormalizedAuction(100, 2589, 5, 1000L, null, "LONG", 0));
	}

	private static List<CommodityLevel> commodityRows() {
		return List.of(new CommodityLevel(2589, 50, 20, 3));
	}

	private static BlizzardFetchResult changed(List<NormalizedAuction> auctions, List<CommodityLevel> commodities,
			Instant sourceLastModified) {
		var header = sourceLastModified == null ? null : sourceLastModified.toString();
		return BlizzardFetchResult.changed(new BlizzardRows(auctions, commodities,
				new ProviderTimestamps(Instant.now(), sourceLastModified, null, null, header)));
	}
}
