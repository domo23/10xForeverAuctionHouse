package com.x10.auction_house.market.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Spaces requests evenly: at most {@code requestsPerMinute} per minute from a single caller. */
class UmbralRequestRateLimiter {
	private final Duration interval;
	private final Clock clock;
	private final Sleeper sleeper;
	private Instant nextAllowed;

	UmbralRequestRateLimiter(int requestsPerMinute, Clock clock, Sleeper sleeper) {
		this.interval = Duration.ofMillis(Math.ceilDiv(60_000L, requestsPerMinute));
		this.clock = clock;
		this.sleeper = sleeper;
	}

	void acquire() throws InterruptedException {
		var now = clock.instant();
		if (nextAllowed != null && now.isBefore(nextAllowed)) {
			sleeper.sleep(Duration.between(now, nextAllowed));
			now = clock.instant();
		}
		nextAllowed = now.plus(interval);
	}
}
