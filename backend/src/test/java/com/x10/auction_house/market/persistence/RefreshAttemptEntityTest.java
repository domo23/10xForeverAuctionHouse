package com.x10.auction_house.market.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.x10.auction_house.market.domain.RefreshOutcome;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class RefreshAttemptEntityTest {
	@Test
	void newAttemptHasPersistableFallbackOutcomeBeforeCompletion() {
		var attempt = new RefreshAttemptEntity(null, Instant.EPOCH);

		assertEquals(RefreshOutcome.FAILED.name(), attempt.getOutcome());
	}
}
