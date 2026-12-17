package com.x10.auction_house.market.provider.umbral;

import com.x10.auction_house.market.domain.Region;

public record UmbralVariantKey(Region region, long itemId, String bonusKey) {
	public UmbralVariantKey {
		bonusKey = bonusKey == null ? "" : bonusKey;
	}
}
