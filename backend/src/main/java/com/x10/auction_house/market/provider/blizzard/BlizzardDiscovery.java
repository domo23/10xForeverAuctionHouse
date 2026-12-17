package com.x10.auction_house.market.provider.blizzard;

import com.x10.auction_house.market.domain.DiscoveredHouse;
import java.util.List;

public record BlizzardDiscovery(List<BlizzardRuleset> rulesets, List<DiscoveredHouse> houses) {
	public BlizzardDiscovery {
		rulesets = rulesets == null ? List.of() : List.copyOf(rulesets);
		houses = houses == null ? List.of() : List.copyOf(houses);
	}
}
