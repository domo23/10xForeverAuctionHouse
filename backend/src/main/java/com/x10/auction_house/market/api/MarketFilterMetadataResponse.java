package com.x10.auction_house.market.api;

import java.util.List;

public record MarketFilterMetadataResponse(
		List<String> categories,
		List<Option> materials,
		List<Option> bindTypes,
		List<Option> qualities,
		List<Option> stats) {

	public record Option(String code, String label) {
	}
}
