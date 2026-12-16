package com.x10.auction_house.market.api;

public class MarketQueryException extends RuntimeException {
	private final String code;
	private final boolean retryable;
	private final Integer providerStatus;

	public MarketQueryException(String code, String message, boolean retryable, Integer providerStatus) {
		super(message);
		this.code = code;
		this.retryable = retryable;
		this.providerStatus = providerStatus;
	}

	public String code() { return code; }
	public boolean retryable() { return retryable; }
	public Integer providerStatus() { return providerStatus; }
}
