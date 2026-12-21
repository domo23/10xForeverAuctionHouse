package com.x10.auction_house.market.domain;

public record CommodityLevel(
		long itemId,
		long unitPriceCopper,
		long quantity,
		int listings) {
}
