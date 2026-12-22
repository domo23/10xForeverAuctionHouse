package com.x10.auction_house.market.provider.umbral;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;

public interface UmbralMetadataHttpClient {
	@GetExchange("/api/forever/v1/item/{id}")
	String item(
			@PathVariable("id") long itemId,
			@RequestParam("region") String region);

	@GetExchange("/api/forever/v1/item/{id}/tooltip")
	String variant(
			@PathVariable("id") long itemId,
			@RequestParam("region") String region,
			@RequestParam("bkey") String bonusKey);

	/** Tooltip of one variant; an empty {@code bonusKey} returns the base item. */
	@GetExchange("/api/forever/v1/item/{id}/tooltip")
	String tooltip(
			@PathVariable("id") long itemId,
			@RequestParam("region") String region,
			@RequestParam("house") int house,
			@RequestParam("bkey") String bonusKey);
}
