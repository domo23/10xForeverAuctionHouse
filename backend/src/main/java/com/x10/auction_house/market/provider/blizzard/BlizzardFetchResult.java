package com.x10.auction_house.market.provider.blizzard;

import com.x10.auction_house.market.domain.RefreshOutcome;

public record BlizzardFetchResult(
		RefreshOutcome outcome,
		BlizzardRows rows,
		boolean retryable,
		Integer providerStatus,
		String requestId,
		String errorCode,
		String errorMessage) {
	public static BlizzardFetchResult notModified(BlizzardRows rows) {
		return new BlizzardFetchResult(RefreshOutcome.NOT_MODIFIED, rows, false, 304, null, null, null);
	}

	public static BlizzardFetchResult changed(BlizzardRows rows) {
		return new BlizzardFetchResult(RefreshOutcome.CHANGED, rows, false, 200, null, null, null);
	}

	public static BlizzardFetchResult failed(boolean retryable, Integer status, String code, String message) {
		return new BlizzardFetchResult(RefreshOutcome.FAILED, null, retryable, status, null, code, message);
	}
}
