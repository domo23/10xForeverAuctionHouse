package com.x10.auction_house.market.provider.blizzard.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuctionHouseSnapshot(Long id, String name, Ruleset ruleset, List<Auction> auctions, Link commodities) {
}
