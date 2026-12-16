package com.x10.auction_house.market.provider.umbral;

import java.util.Map;

public record UmbralItemMetadata(
		UmbralItemKey key,
		String name,
		Map<String, Object> baseProperties,
		boolean resolved,
		String providerNote,
		UmbralAttribution attribution) {
	public UmbralItemMetadata {
		baseProperties = baseProperties == null ? Map.of() : Map.copyOf(baseProperties);
	}

	public static UmbralItemMetadata unresolved(UmbralItemKey key, UmbralAttribution attribution, String note) {
		return new UmbralItemMetadata(key, null, Map.of(), false, note, attribution);
	}
}
