package com.x10.auction_house.market.domain;

public enum Region {
	EU("eu"), US("us");

	private final String value;

	Region(String value) {
		this.value = value;
	}

	public String value() {
		return value;
	}
}
