package com.x10.auction_house.market.domain;

/** An item variant; {@code bonusId} 0 is the base item. */
public record VariantKey(int itemId, int bonusId) {
}
