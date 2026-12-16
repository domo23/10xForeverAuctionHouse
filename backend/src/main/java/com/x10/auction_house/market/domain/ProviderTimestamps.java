package com.x10.auction_house.market.domain;

import java.time.Instant;

public record ProviderTimestamps(
		Instant fetchedAt,
		Instant sourceLastModifiedAt,
		String dateHeader,
		String cacheControl,
		String etag,
		String lastModifiedHeader) {
}
