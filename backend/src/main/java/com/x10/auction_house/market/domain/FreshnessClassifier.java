package com.x10.auction_house.market.domain;

import java.time.Duration;
import java.time.Instant;

public final class FreshnessClassifier {
	private FreshnessClassifier() {
	}

	public static Classification classify(Instant sourceLastModifiedAt, Instant now, Duration threshold) {
		if (sourceLastModifiedAt == null || now == null) {
			return new Classification(FreshnessStatus.UNKNOWN, null);
		}
		long seconds = Math.max(0, Duration.between(sourceLastModifiedAt, now).getSeconds());
		return new Classification(seconds <= threshold.toSeconds() ? FreshnessStatus.FRESH : FreshnessStatus.STALE, seconds);
	}

	public record Classification(FreshnessStatus status, Long freshnessSeconds) {
	}
}
