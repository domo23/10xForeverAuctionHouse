package com.x10.auction_house.market.domain;

/** {@code bonusId} is the auction's single bonus; 0 means none. */
public record NormalizedAuction(
		long auctionId,
		long itemId,
		long quantity,
		Long buyoutCopper,
		Long bidCopper,
		String timeLeft,
		int bonusId) {
}
