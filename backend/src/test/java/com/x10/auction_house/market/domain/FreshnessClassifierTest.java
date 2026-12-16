package com.x10.auction_house.market.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class FreshnessClassifierTest {
	private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");
	private static final Duration TWO_HOURS = Duration.ofHours(2);

	@Test
	void sourceAtExactlyTwoHoursIsFresh() {
		var result = FreshnessClassifier.classify(NOW.minus(TWO_HOURS), NOW, TWO_HOURS);

		assertEquals(FreshnessStatus.FRESH, result.status());
		assertEquals(7200L, result.freshnessSeconds());
	}

	@Test
	void sourceOlderThanTwoHoursIsStale() {
		var result = FreshnessClassifier.classify(NOW.minusSeconds(7201), NOW, TWO_HOURS);

		assertEquals(FreshnessStatus.STALE, result.status());
		assertEquals(7201L, result.freshnessSeconds());
	}

	@Test
	void missingSourceTimeIsUnknown() {
		var result = FreshnessClassifier.classify(null, NOW, TWO_HOURS);

		assertEquals(FreshnessStatus.UNKNOWN, result.status());
		assertEquals(null, result.freshnessSeconds());
	}
}
