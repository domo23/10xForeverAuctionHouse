package com.x10.auction_house.market.api;

import com.x10.auction_house.market.domain.Region;
import com.x10.auction_house.market.service.MarketSnapshotQueryService;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
public class MarketSnapshotController {
	private final MarketSnapshotQueryService queryService;

	public MarketSnapshotController(MarketSnapshotQueryService queryService) {
		this.queryService = queryService;
	}

	@GetMapping("/api/market/snapshots")
	public ResponseEntity<MarketSnapshotResponse> getSnapshot(
			@RequestParam("region") @NotBlank String region,
			@RequestParam("rulesetId") @Min(1) long rulesetId,
			@RequestParam("houseId") @Min(1) long houseId) {
		return ResponseEntity.ok(queryService.getSnapshot(parseRegion(region), rulesetId, houseId));
	}

	private static Region parseRegion(String value) {
		try {
			return Region.valueOf(value.trim().toUpperCase());
		} catch (IllegalArgumentException exception) {
			throw new MarketQueryException("INVALID_REGION", "region must be one of: eu, us", false, null);
		}
	}
}
