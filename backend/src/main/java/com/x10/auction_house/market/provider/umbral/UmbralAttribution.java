package com.x10.auction_house.market.provider.umbral;

public record UmbralAttribution(String text, String url, String itemUrlTemplate) {
	public String itemUrl(long itemId) {
		return itemUrlTemplate.replace("{id}", Long.toString(itemId));
	}
}
