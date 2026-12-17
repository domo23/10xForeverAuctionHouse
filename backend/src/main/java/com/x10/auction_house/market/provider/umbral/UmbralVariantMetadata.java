package com.x10.auction_house.market.provider.umbral;

import java.util.Map;

public record UmbralVariantMetadata(
		UmbralVariantKey key,
		String tooltip,
		Map<String, Object> properties,
		boolean resolved,
		String providerNote,
		UmbralAttribution attribution) {
	public UmbralVariantMetadata {
		properties = properties == null ? Map.of() : Map.copyOf(properties);
	}

	public static UmbralVariantMetadata unresolved(UmbralVariantKey key, UmbralAttribution attribution, String note) {
		return new UmbralVariantMetadata(key, null, Map.of(), false, note, attribution);
	}
}
