package com.x10.auction_house.market.provider.blizzard.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RulesetStatus(String type, String name) {
}
