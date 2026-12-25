package com.x10.auction_house.market.api;

import com.x10.auction_house.market.domain.Region;
import com.x10.auction_house.market.service.MarketItemsQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public, paginated listing of the latest snapshot's auctions and item metadata. */
@RestController
@Validated
@RequiredArgsConstructor
public class MarketItemsController {
	private final MarketItemsQueryService queryService;

	@GetMapping("/api/market/items")
	public ResponseEntity<MarketItemsResponse> getItems(
			@RequestParam("region") @NotBlank String region,
			@RequestParam("rulesetId") @Min(1) long rulesetId,
			@RequestParam("houseId") @Min(1) long houseId,
			@RequestParam(value = "page", defaultValue = "0") @Min(0) int page,
			@RequestParam(value = "size", defaultValue = "50") @Min(1) @Max(200) int size,
			@RequestParam(value = "name", required = false) String name,
			@RequestParam(value = "category", required = false) String category) {
		return ResponseEntity.ok(queryService.getItems(parseRegion(region), rulesetId, houseId, page, size,
				optionalFilter(name), optionalFilter(category)));
	}

	private static String optionalFilter(String value) {
		if (value == null) return null;
		var trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

	private static Region parseRegion(String value) {
		try {
			return Region.valueOf(value.trim().toUpperCase());
		} catch (IllegalArgumentException exception) {
			throw new MarketQueryException("INVALID_REGION", "region must be one of: eu, us", false, null);
		}
	}
}
