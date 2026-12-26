package com.x10.auction_house.market.api;

import com.x10.auction_house.market.service.MarketFilterMetadataService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MarketFilterMetadataController {
	private final MarketFilterMetadataService service;

	@GetMapping("/api/market/filters/metadata")
	public MarketFilterMetadataResponse getMetadata() {
		return service.getMetadata();
	}
}
