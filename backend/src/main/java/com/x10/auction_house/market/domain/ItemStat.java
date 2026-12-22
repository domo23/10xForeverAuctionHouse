package com.x10.auction_house.market.domain;

/** A stat of a variant: {@code code} is the stable key (e.g. SPELL_POWER), {@code label} the tooltip text. */
public record ItemStat(String code, String label, int value) {
}
