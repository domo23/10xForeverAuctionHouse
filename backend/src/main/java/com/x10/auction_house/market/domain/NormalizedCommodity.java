package com.x10.auction_house.market.domain;

public record NormalizedCommodity(
		long auctionId,
		long itemId,
		long quantity,
		long unitPriceCopper,
		String timeLeft) {
}
