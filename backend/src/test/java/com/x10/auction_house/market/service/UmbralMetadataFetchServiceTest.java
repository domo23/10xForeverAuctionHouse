package com.x10.auction_house.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.x10.auction_house.market.config.MarketProperties.FetchProperties;
import com.x10.auction_house.market.domain.VariantKey;
import com.x10.auction_house.market.persistence.ItemVariantJdbcRepository;
import com.x10.auction_house.market.provider.umbral.UmbralMetadataHttpClient;
import com.x10.auction_house.market.provider.umbral.UmbralTooltipParser;
import com.x10.auction_house.market.support.FakeProviderConfiguration;
import com.x10.auction_house.market.support.TestPostgres;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

@SpringBootTest(properties = "market.polling.probe-interval-ms=3600000")
@Import(FakeProviderConfiguration.class)
class UmbralMetadataFetchServiceTest {
	@Autowired ItemVariantJdbcRepository repository;
	@Autowired JdbcTemplate jdbc;

	private final FakeClient client = new FakeClient();
	private final FakeTime time = new FakeTime();
	private UmbralMetadataFetchService service;

	@DynamicPropertySource
	static void database(DynamicPropertyRegistry registry) {
		TestPostgres.register(registry);
	}

	@BeforeEach
	void setUp() {
		jdbc.execute("TRUNCATE auction_rows, market_snapshots, discovered_houses CASCADE");
		jdbc.update("DELETE FROM item_variants");
		jdbc.update("DELETE FROM umbral_fetch_state");
		jdbc.update("INSERT INTO discovered_houses (id, region, ruleset_id, house_id) VALUES (1, 'eu', 2, 111)");
		jdbc.update("""
				INSERT INTO market_snapshots (id, house_id, source, fetched_at, freshness_status)
				VALUES (1, 1, 'test', now(), 'FRESH')""");
		service = new UmbralMetadataFetchService(repository, client, new UmbralTooltipParser(new ObjectMapper()),
				"eu", new FetchProperties(true, 120, 111), time, time);
	}

	@Test
	void resolvesMissingPairsBaseFirstAtTheConfiguredRate() {
		listing(1, 100, 5);
		listing(2, 200, 0);
		client.answer(100, "", tooltip(100, "", "Viking Sword"));
		client.answer(200, "", tooltip(200, "", "Ring"));
		client.answer(100, "5", tooltip(100, "5", "Viking Sword of the Tiger"));

		service.fetchMissingMetadata();

		assertEquals(List.of("100/", "200/", "100/5"), client.calls);
		assertEquals(3, count("item_variants"));
		assertEquals(3, count("umbral_fetch_state WHERE status = 'RESOLVED'"));
		assertEquals("of the Tiger", repository.findVariants(List.of(new VariantKey(100, 5)))
				.get(new VariantKey(100, 5)).suffixName());
		assertEquals(List.of(Duration.ofMillis(500), Duration.ofMillis(500)), time.sleeps);
		assertEquals(List.of(111, 111, 111), client.houses);
	}

	@Test
	void notFoundIsFailedAndNeverReselected() {
		listing(1, 100, 0);
		client.fail(100, "", HttpStatus.NOT_FOUND);

		service.fetchMissingMetadata();
		service.fetchMissingMetadata();

		assertEquals(List.of("100/"), client.calls);
		assertEquals(1, count("umbral_fetch_state WHERE status = 'FAILED' AND http_status = 404"));
		assertEquals(0, count("item_variants"));
	}

	@Test
	void variantWithTheBaseNameIsNotAVariant() {
		listing(1, 100, 99999);
		client.answer(100, "", tooltip(100, "", "Jazeraint Cloak"));
		client.answer(100, "99999", tooltip(100, "99999", "Jazeraint Cloak"));

		service.fetchMissingMetadata();
		service.fetchMissingMetadata();

		assertEquals(List.of("100/", "100/99999"), client.calls);
		assertEquals(1, count("umbral_fetch_state WHERE bonus_id = 99999 AND status = 'NOT_A_VARIANT'"));
		assertEquals(1, count("item_variants"));
	}

	@Test
	void serverErrorLeavesPairUnrecordedAndReselected() {
		listing(1, 100, 0);
		client.fail(100, "", HttpStatus.BAD_GATEWAY);

		service.fetchMissingMetadata();
		assertEquals(0, count("umbral_fetch_state"));

		client.clear(100, "");
		client.answer(100, "", tooltip(100, "", "Ring"));
		service.fetchMissingMetadata();

		assertEquals(List.of("100/", "100/"), client.calls);
		assertEquals(1, count("umbral_fetch_state WHERE status = 'RESOLVED'"));
	}

	@Test
	void failingRequestDoesNotAbortOthersAndVariantsOfUnresolvedBaseAreSkipped() {
		listing(1, 100, 5);
		listing(2, 200, 0);
		client.fail(100, "", HttpStatus.INTERNAL_SERVER_ERROR);
		client.answer(200, "", tooltip(200, "", "Ring"));

		service.fetchMissingMetadata();

		assertEquals(List.of("100/", "200/"), client.calls);
		assertEquals(1, count("umbral_fetch_state"));
		assertEquals(1, count("item_variants"));
	}

	@Test
	void rateLimitPausesForRetryAfterThenRepeatsTheSameRequest() {
		listing(1, 100, 0);
		client.fail(100, "", HttpStatus.TOO_MANY_REQUESTS, "7");
		client.answer(100, "", tooltip(100, "", "Ring"));

		service.fetchMissingMetadata();

		assertEquals(List.of("100/", "100/"), client.calls);
		assertEquals(List.of(Duration.ofSeconds(7)), time.sleeps.subList(0, 1));
		assertEquals(1, count("umbral_fetch_state WHERE status = 'RESOLVED'"));
	}

	@Test
	void permanentRateLimitCapsThePauseAbortsTheRunAndLeavesNoState() {
		listing(1, 100, 0);
		listing(2, 200, 0);
		client.fail(100, "", HttpStatus.TOO_MANY_REQUESTS, "999999999");
		client.answer(200, "", tooltip(200, "", "Ring"));

		service.fetchMissingMetadata();

		assertEquals(6, client.calls.size());
		assertTrue(client.calls.stream().allMatch("100/"::equals));
		assertEquals(5, time.sleeps.stream().filter(Duration.ofMinutes(5)::equals).count());
		assertEquals(0, count("umbral_fetch_state"));

		client.clear(100, "");
		client.answer(100, "", tooltip(100, "", "Sword"));
		service.fetchMissingMetadata();

		assertEquals(2, count("umbral_fetch_state WHERE status = 'RESOLVED'"));
	}

	@Test
	void unparsableTooltipIsRecordedFailedAndNeverReselected() {
		listing(1, 100, 0);
		listing(2, 200, 0);
		client.answer(100, "", "{\"id\":100,\"bkey\":\"\",\"name\":\"Broken\",\"meta\":{\"ilvl\":\"abc\"},\"lines\":\"oops\"}");
		client.answer(200, "", tooltip(200, "", "Ring"));

		service.fetchMissingMetadata();
		client.calls.clear();
		service.fetchMissingMetadata();

		assertEquals(1, count("umbral_fetch_state WHERE status = 'FAILED' AND item_id = 100"));
		assertEquals(1, count("umbral_fetch_state WHERE status = 'RESOLVED' AND item_id = 200"));
		assertTrue(client.calls.isEmpty());
	}

	@Test
	void alreadyResolvedPairsAreNotFetchedAgain() {
		listing(1, 100, 5);
		client.answer(100, "", tooltip(100, "", "Viking Sword"));
		client.answer(100, "5", tooltip(100, "5", "Viking Sword of the Tiger"));
		service.fetchMissingMetadata();
		client.calls.clear();

		service.fetchMissingMetadata();

		assertTrue(client.calls.isEmpty());
	}

	private void listing(long auctionId, int itemId, int bonusId) {
		jdbc.update("""
				INSERT INTO auction_rows (snapshot_id, auction_id, item_id, quantity, bonus_id)
				VALUES (1, ?, ?, 1, ?)""", auctionId, itemId, bonusId);
	}

	private int count(String tableAndWhere) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + tableAndWhere, Integer.class);
	}

	private static String tooltip(int id, String bkey, String name) {
		return """
				{"id":%d,"bkey":"%s","name":"%s","q":2,"icon":"i","meta":{"ilvl":10,"binding":null,"cls":4,"sub":0,"inv":11},
				 "lines":[{"t":"Requires Level 5"},{"t":"+3 Stamina","c":"g"}],"src":"client","crafted":false}
				""".formatted(id, bkey, name);
	}

	private static final class FakeClient implements UmbralMetadataHttpClient {
		final List<String> calls = new ArrayList<>();
		final List<Integer> houses = new ArrayList<>();
		private final Map<String, Deque<Object>> responses = new HashMap<>();

		void clear(int itemId, String bkey) {
			responses.remove(itemId + "/" + bkey);
		}

		void answer(int itemId, String bkey, String body) {
			responses.computeIfAbsent(itemId + "/" + bkey, k -> new ArrayDeque<>()).add(body);
		}

		void fail(int itemId, String bkey, HttpStatus status) {
			fail(itemId, bkey, status, null);
		}

		void fail(int itemId, String bkey, HttpStatus status, String retryAfter) {
			var headers = new HttpHeaders();
			if (retryAfter != null) headers.set("Retry-After", retryAfter);
			var error = status.is4xxClientError()
					? HttpClientErrorException.create(status, status.getReasonPhrase(), headers, new byte[0],
							StandardCharsets.UTF_8)
					: HttpServerErrorException.create(status, status.getReasonPhrase(), headers, new byte[0],
							StandardCharsets.UTF_8);
			responses.computeIfAbsent(itemId + "/" + bkey, k -> new ArrayDeque<>()).add(error);
		}

		@Override
		public String tooltip(long itemId, String region, int house, String bonusKey) {
			var key = itemId + "/" + bonusKey;
			calls.add(key);
			houses.add(house);
			var queue = responses.get(key);
			var next = queue == null ? null : queue.size() > 1 ? queue.poll() : queue.peek();
			if (next instanceof RuntimeException exception) throw exception;
			if (next == null) throw new IllegalStateException("No fake answer for " + key);
			return (String) next;
		}

		@Override
		public String item(long itemId, String region) {
			throw new UnsupportedOperationException();
		}

		@Override
		public String variant(long itemId, String region, String bonusKey) {
			throw new UnsupportedOperationException();
		}
	}

	private static final class FakeTime extends Clock implements Sleeper {
		final List<Duration> sleeps = new ArrayList<>();
		private Instant now = Instant.parse("2026-01-01T00:00:00Z");

		@Override
		public void sleep(Duration duration) {
			sleeps.add(duration);
			now = now.plus(duration);
		}

		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}
	}
}
