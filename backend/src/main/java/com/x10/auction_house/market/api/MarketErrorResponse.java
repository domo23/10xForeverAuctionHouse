package com.x10.auction_house.market.api;

public record MarketErrorResponse(
		String code,
		String message,
		boolean retryable,
		Integer providerStatus,
		String requestId) {
	public MarketErrorResponse(String code, String message, boolean retryable) {
		this(code, message, retryable, null, null);
	}
}
