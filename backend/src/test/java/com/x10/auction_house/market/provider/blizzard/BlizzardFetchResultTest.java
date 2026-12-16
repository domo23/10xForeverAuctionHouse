package com.x10.auction_house.market.provider.blizzard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.x10.auction_house.market.domain.RefreshOutcome;
import org.junit.jupiter.api.Test;

class BlizzardFetchResultTest {
	@Test
	void notModifiedCarriesTheConditionalOutcome() {
		var result = BlizzardFetchResult.notModified(null);

		assertEquals(RefreshOutcome.NOT_MODIFIED, result.outcome());
		assertEquals(304, result.providerStatus());
		assertNull(result.errorCode());
	}

	@Test
	void changedCarriesRowsAndSuccessStatus() {
		var rows = new BlizzardRows(java.util.List.of(), java.util.List.of(), null);
		var result = BlizzardFetchResult.changed(rows);

		assertEquals(RefreshOutcome.CHANGED, result.outcome());
		assertEquals(rows, result.rows());
		assertEquals(200, result.providerStatus());
	}

	@Test
	void failuresPreserveRetryabilityAndProviderStatus() {
		var result = BlizzardFetchResult.failed(true, 429, "RATE_LIMITED", "retry later");

		assertEquals(RefreshOutcome.FAILED, result.outcome());
		assertEquals(429, result.providerStatus());
		assertEquals("RATE_LIMITED", result.errorCode());
		assertEquals("retry later", result.errorMessage());
	}
}
