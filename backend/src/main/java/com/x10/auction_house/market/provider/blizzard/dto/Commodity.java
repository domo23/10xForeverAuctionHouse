package com.x10.auction_house.market.provider.blizzard.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Commodity(
		Long id,
		ItemRef item,
		Long quantity,
		@JsonProperty("unit_price") Long unitPrice,
		@JsonProperty("time_left") String timeLeft) {
}
