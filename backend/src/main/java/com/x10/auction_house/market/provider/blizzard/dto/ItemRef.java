package com.x10.auction_house.market.provider.blizzard.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ItemRef(Long id, @JsonProperty("bonus_lists") List<Long> bonusLists) {
}
