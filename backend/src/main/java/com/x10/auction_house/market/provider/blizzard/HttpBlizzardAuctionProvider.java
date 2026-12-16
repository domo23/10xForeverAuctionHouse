package com.x10.auction_house.market.provider.blizzard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.x10.auction_house.market.config.MarketProperties.BlizzardProperties;
import com.x10.auction_house.market.config.MarketProperties.DiscoveryProperties;
import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.NormalizedCommodity;
import com.x10.auction_house.market.domain.ProviderTimestamps;
import com.x10.auction_house.market.domain.Region;
import java.io.IOException;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

public class HttpBlizzardAuctionProvider implements BlizzardAuctionProvider {
	private final RestClient client;
	private final ObjectMapper objectMapper;
	private final BlizzardOAuthClient oauthClient;
	private final BlizzardProperties properties;
	private final DiscoveryProperties discoveryProperties;

	public HttpBlizzardAuctionProvider(
			RestClient.Builder builder,
			ObjectMapper objectMapper,
			BlizzardOAuthClient oauthClient,
			BlizzardProperties properties,
			DiscoveryProperties discoveryProperties) {
		this.client = builder.baseUrl(properties.baseUrl()).build();
		this.objectMapper = objectMapper;
		this.oauthClient = oauthClient;
		this.properties = properties;
		this.discoveryProperties = discoveryProperties;
	}

	@Override
	public BlizzardDiscovery discover() {
		String token = oauthClient.accessToken();
		try {
			ResponseEntity<JsonNode> index = exchange("/data/wow/ruleset/index", token, null, null);
			List<BlizzardRuleset> rulesets = new ArrayList<>();
			List<DiscoveredHouse> houses = new ArrayList<>();
			for (JsonNode ref : children(index.getBody(), "rulesets")) {
				long id = requiredLong(ref, "id");
				ResponseEntity<JsonNode> rulesetResponse = exchange("/data/wow/ruleset/" + id, token, null, null);
				JsonNode ruleset = rulesetResponse.getBody();
				String name = text(ruleset, "name");
				rulesets.add(new BlizzardRuleset(id, name, text(ruleset, "status")));
				if (includeRuleset(name)) {
					ResponseEntity<JsonNode> houseResponse = exchange(
							"/data/wow/ruleset/" + id + "/auctions/", token, null, null);
					for (JsonNode house : children(houseResponse.getBody(), "auctions")) {
						houses.add(new DiscoveredHouse(region(), id, name, requiredLong(house, "id"),
								text(house, "name")));
					}
				}
			}
			return new BlizzardDiscovery(rulesets, houses);
		} catch (RuntimeException exception) {
			throw new BlizzardProviderException("DISCOVERY_FAILED", exception.getMessage(), exception);
		}
	}

	@Override
	public BlizzardFetchResult fetchAuctions(
			DiscoveredHouse house, Optional<String> etag, Optional<String> lastModified) {
		return fetch(house, "", etag, lastModified, false);
	}

	@Override
	public BlizzardFetchResult fetchCommodities(
			DiscoveredHouse house, Optional<String> etag, Optional<String> lastModified) {
		return fetch(house, "/commodities", etag, lastModified, true);
	}

	private BlizzardFetchResult fetch(
			DiscoveredHouse house, String suffix, Optional<String> etag, Optional<String> lastModified, boolean commodity) {
		try {
			ResponseEntity<JsonNode> response = exchange(
					"/data/wow/ruleset/" + house.rulesetId() + "/auctions/" + house.houseId() + suffix,
					oauthClient.accessToken(), etag.orElse(null), lastModified.orElse(null));
			if (response.getStatusCode().value() == 304) {
				return BlizzardFetchResult.notModified(rows(response, List.of(), List.of()));
			}
			if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
				return BlizzardFetchResult.failed(true, response.getStatusCode().value(), "EMPTY_RESPONSE",
						"Blizzard returned no auction payload");
			}
			List<NormalizedAuction> auctions = commodity ? List.of() : parseAuctions(response.getBody());
			List<NormalizedCommodity> commodities = commodity ? parseCommodities(response.getBody()) : List.of();
			return BlizzardFetchResult.changed(rows(response, auctions, commodities));
		} catch (RestClientResponseException exception) {
			int status = exception.getStatusCode().value();
			return BlizzardFetchResult.failed(status == 408 || status == 429 || status >= 500, status,
					"PROVIDER_HTTP_ERROR", exception.getStatusText());
		} catch (RuntimeException exception) {
			return BlizzardFetchResult.failed(true, null, "MALFORMED_RESPONSE", exception.getMessage());
		}
	}

	private ResponseEntity<JsonNode> exchange(String path, String token, String etag, String lastModified) {
		return client.get().uri(uri -> uri.path(path).queryParam("namespace", properties.namespace())
				.queryParam("locale", properties.locale()).build())
				.headers(headers -> {
					headers.setBearerAuth(token);
					if (etag != null && !etag.isBlank()) {
						headers.setIfNoneMatch(etag);
					}
					if (lastModified != null && !lastModified.isBlank()) {
						headers.set(HttpHeaders.IF_MODIFIED_SINCE, lastModified);
					}
				})
				.exchange((request, response) -> {
					JsonNode body = response.getBody() == null ? null : objectMapper.readTree(response.getBody());
					return new ResponseEntity<>(body, response.getHeaders(), response.getStatusCode());
				});
	}

	private static BlizzardRows rows(ResponseEntity<JsonNode> response, List<NormalizedAuction> auctions,
			List<NormalizedCommodity> commodities) {
		HttpHeaders headers = response.getHeaders();
		Instant lastModified = parseDate(headers.getFirst(HttpHeaders.LAST_MODIFIED));
		return new BlizzardRows(auctions, commodities, new ProviderTimestamps(
				Instant.now(), lastModified, headers.getFirst(HttpHeaders.DATE), headers.getFirst(HttpHeaders.CACHE_CONTROL),
				headers.getFirst(HttpHeaders.ETAG), headers.getFirst(HttpHeaders.LAST_MODIFIED)));
	}

	private static List<NormalizedAuction> parseAuctions(JsonNode body) {
		List<NormalizedAuction> result = new ArrayList<>();
		for (JsonNode row : children(body, "auctions")) {
			JsonNode item = row.path("item");
			List<Long> bonuses = new ArrayList<>();
			for (JsonNode bonus : item.path("bonus_lists")) {
				bonuses.add(bonus.asLong());
			}
			String variant = bonuses.isEmpty() ? null : bonuses.toString();
			result.add(new NormalizedAuction(requiredLong(row, "id"), requiredLong(item, "id"), variant,
					requiredLong(row, "quantity"), nullableLong(row, "buyout"), nullableLong(row, "bid"),
					text(row, "time_left"), bonuses));
		}
		return result;
	}

	private static List<NormalizedCommodity> parseCommodities(JsonNode body) {
		List<NormalizedCommodity> result = new ArrayList<>();
		for (JsonNode row : children(body, "auctions")) {
			result.add(new NormalizedCommodity(requiredLong(row, "id"), requiredLong(row.path("item"), "id"),
					requiredLong(row, "quantity"), requiredLong(row, "unit_price"), text(row, "time_left")));
		}
		return result;
	}

	private Region region() {
		return Region.valueOf(properties.region().toUpperCase());
	}

	private boolean includeRuleset(String name) {
		if ("all".equalsIgnoreCase(discoveryProperties.houseScope())) {
			return true;
		}
		return name != null && discoveryProperties.rulesetKey() != null
				&& name.toLowerCase().contains(discoveryProperties.rulesetKey().toLowerCase());
	}

	private static List<JsonNode> children(JsonNode node, String field) {
		List<JsonNode> result = new ArrayList<>();
		if (node != null && node.path(field).isArray()) {
			node.path(field).forEach(result::add);
		}
		return result;
	}

	private static String text(JsonNode node, String field) {
		JsonNode value = node == null ? null : node.get(field);
		return value == null || value.isNull() ? null : value.asText();
	}

	private static long requiredLong(JsonNode node, String field) {
		JsonNode value = node == null ? null : node.get(field);
		if (value == null || !value.canConvertToLong()) {
			throw new IllegalArgumentException("Missing numeric field: " + field);
		}
		return value.asLong();
	}

	private static Long nullableLong(JsonNode node, String field) {
		JsonNode value = node == null ? null : node.get(field);
		return value == null || value.isNull() ? null : value.asLong();
	}

	private static Instant parseDate(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
		} catch (RuntimeException exception) {
			return null;
		}
	}

	public static class BlizzardProviderException extends RuntimeException {
		public BlizzardProviderException(String code, String message, Throwable cause) {
			super(code + ": " + message, cause);
		}
	}
}
