package com.x10.auction_house.market.api;

import java.util.List;

public record MarketErrorResponse(
		String code,
		String message,
		boolean retryable,
		Integer providerStatus,
		String requestId,
		List<FieldError> errors) {
	public MarketErrorResponse(String code, String message, boolean retryable) {
		this(code, message, retryable, null, null, List.of());
	}

	public MarketErrorResponse(String code, String message, boolean retryable, Integer providerStatus,
			String requestId) {
		this(code, message, retryable, providerStatus, requestId, List.of());
	}

	public record FieldError(String field, String code, String message) {
	}
}
