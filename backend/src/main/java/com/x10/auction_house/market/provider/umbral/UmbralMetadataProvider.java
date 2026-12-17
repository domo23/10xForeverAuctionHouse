package com.x10.auction_house.market.provider.umbral;

public interface UmbralMetadataProvider {
	UmbralItemMetadata item(UmbralItemKey key);

	UmbralVariantMetadata variant(UmbralVariantKey key);
}
