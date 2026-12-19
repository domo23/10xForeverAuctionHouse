package com.x10.auction_house.market.domain;

import java.util.List;

public record NormalizedAuction(
		long auctionId,
		long itemId,
		String variantKey,
		long quantity,
		Long buyoutCopper,
		Long bidCopper,
		String timeLeft,
		List<Long> bonusLists) {
	public NormalizedAuction {
		bonusLists = bonusLists == null ? List.of() : List.copyOf(bonusLists);
	}

	public static String variantKeyOf(List<Long> bonusLists) {
		return bonusLists == null || bonusLists.isEmpty() ? null : bonusLists.toString();
	}
}
