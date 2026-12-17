package com.x10.auction_house.market.provider.blizzard;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;

public interface BlizzardAuctionHttpClient {
	@GetExchange("/data/wow/ruleset/index")
	ResponseEntity<String> rulesets(
			@RequestParam("namespace") String namespace,
			@RequestParam("locale") String locale);

	@GetExchange("/data/wow/ruleset/{id}")
	ResponseEntity<String> ruleset(
			@PathVariable("id") long id,
			@RequestParam("namespace") String namespace,
			@RequestParam("locale") String locale);

	@GetExchange("/data/wow/ruleset/{id}/auctions/")
	ResponseEntity<String> houses(
			@PathVariable("id") long id,
			@RequestParam("namespace") String namespace,
			@RequestParam("locale") String locale);

	@GetExchange("/data/wow/ruleset/{rulesetId}/auctions/{houseId}")
	ResponseEntity<String> auctions(
			@PathVariable("rulesetId") long rulesetId,
			@PathVariable("houseId") long houseId,
			@RequestHeader(name = HttpHeaders.IF_NONE_MATCH, required = false) String etag,
			@RequestHeader(name = HttpHeaders.IF_MODIFIED_SINCE, required = false) String lastModified,
			@RequestParam("namespace") String namespace,
			@RequestParam("locale") String locale);

	@GetExchange("/data/wow/ruleset/{rulesetId}/auctions/{houseId}/commodities")
	ResponseEntity<String> commodities(
			@PathVariable("rulesetId") long rulesetId,
			@PathVariable("houseId") long houseId,
			@RequestHeader(name = HttpHeaders.IF_NONE_MATCH, required = false) String etag,
			@RequestHeader(name = HttpHeaders.IF_MODIFIED_SINCE, required = false) String lastModified,
			@RequestParam("namespace") String namespace,
			@RequestParam("locale") String locale);
}
