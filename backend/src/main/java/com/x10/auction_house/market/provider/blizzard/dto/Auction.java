package com.x10.auction_house.market.provider.blizzard.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Auction(
		Long id,
		ItemRef item,
		Long buyout,
		Long bid,
		Long quantity,
		@JsonProperty("time_left") String timeLeft) {
}
