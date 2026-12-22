package com.x10.auction_house.market.provider.blizzard;

import com.x10.auction_house.market.config.MarketProperties.BlizzardProperties;
import com.x10.auction_house.market.config.MarketProperties.DiscoveryProperties;
import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.domain.NormalizedAuction;
import com.x10.auction_house.market.domain.CommodityLevel;
import com.x10.auction_house.market.domain.ProviderTimestamps;
import com.x10.auction_house.market.domain.Region;
import com.x10.auction_house.market.provider.blizzard.dto.Auction;
import com.x10.auction_house.market.provider.blizzard.dto.AuctionHouseRef;
import com.x10.auction_house.market.provider.blizzard.dto.Commodity;
import com.x10.auction_house.market.provider.blizzard.dto.RulesetRef;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.function.Predicate;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientResponseException;

@Slf4j
@RequiredArgsConstructor
public class HttpBlizzardAuctionProvider implements BlizzardAuctionProvider {

	private final BlizzardAuctionHttpClient httpClient;
	private final BlizzardProperties properties;
	private final DiscoveryProperties discoveryProperties;

	@Override
	public BlizzardDiscovery discover() {
		try {
			var index = httpClient.rulesets(properties.namespace(), properties.locale()).getBody();
			var rulesets = new ArrayList<BlizzardRuleset>();
			var houses = new ArrayList<DiscoveredHouse>();
			for (var ref : index == null ? List.<RulesetRef>of() : orEmpty(index.rulesets())) {
				var id = required(ref.id(), "id");
				var ruleset = httpClient.ruleset(id, properties.namespace(), properties.locale()).getBody();
				var name = ruleset == null ? null : ruleset.name();
				rulesets.add(new BlizzardRuleset(id, name, ruleset == null || ruleset.status() == null ? null : ruleset.status().type()));
				if (includeRuleset(id, name)) {
					var houseIndex = httpClient.houses(id, properties.namespace(), properties.locale()).getBody();
					for (var house : houseIndex == null ? List.<AuctionHouseRef>of() : orEmpty(houseIndex.auctions())) {
						var houseId = required(house.id(), "id");
						if (includeHouse(houseId)) {
							houses.add(new DiscoveredHouse(region(), id, name, houseId, house.name()));
						}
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
			DiscoveredHouse house, Optional<String> lastModified) {
		return fetch(() -> httpClient.auctions(house.rulesetId(), house.houseId(),
				lastModified.orElse(null), properties.namespace(), properties.locale()),
				body -> parseAuctions(body.auctions()), body -> List.of());
	}

	@Override
	public BlizzardFetchResult fetchCommodities(
			DiscoveredHouse house, Optional<String> lastModified) {
		return fetch(() -> httpClient.commodities(house.rulesetId(), house.houseId(),
				lastModified.orElse(null), properties.namespace(), properties.locale()),
				body -> List.of(), body -> parseCommodities(body.auctions()));
	}

	private <T> BlizzardFetchResult fetch(
			Supplier<ResponseEntity<T>> request,
			Function<T, List<NormalizedAuction>> auctionMapper,
			Function<T, List<CommodityLevel>> commodityMapper) {
		try {
			var response = request.get();
			if (response.getStatusCode().value() == 304) {
				return BlizzardFetchResult.notModified(rows(response.getHeaders(), List.of(), List.of()));
			}
			if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
				return BlizzardFetchResult.failed(true, response.getStatusCode().value(), "EMPTY_RESPONSE",
						"Blizzard returned no auction payload");
			}
			var body = response.getBody();
			return BlizzardFetchResult.changed(
					rows(response.getHeaders(), auctionMapper.apply(body), commodityMapper.apply(body)));
		} catch (RestClientResponseException exception) {
			var status = exception.getStatusCode().value();
			return BlizzardFetchResult.failed(status == 408 || status == 429 || status >= 500, status,
					"PROVIDER_HTTP_ERROR", exception.getStatusText());
		} catch (RuntimeException exception) {
			return BlizzardFetchResult.failed(true, null, "MALFORMED_RESPONSE", exception.getMessage());
		}
	}

	private static BlizzardRows rows(HttpHeaders headers, List<NormalizedAuction> auctions,
			List<CommodityLevel> commodities) {
		var lastModified = parseDate(headers.getFirst(HttpHeaders.LAST_MODIFIED));
		return new BlizzardRows(auctions, commodities, new ProviderTimestamps(
				Instant.now(), lastModified, headers.getFirst(HttpHeaders.DATE), headers.getFirst(HttpHeaders.CACHE_CONTROL),
				headers.getFirst(HttpHeaders.LAST_MODIFIED)));
	}

	private static List<NormalizedAuction> parseAuctions(List<Auction> rows) {
		var result = new ArrayList<NormalizedAuction>();
		int multiBonus = 0;
		Long firstMultiBonusAuction = null;
		for (var row : orEmpty(rows)) {
			var item = required(row.item(), "item");
			var auctionId = required(row.id(), "id");
			if (item.bonusLists() != null && item.bonusLists().size() > 1) {
				multiBonus++;
				if (firstMultiBonusAuction == null) firstMultiBonusAuction = auctionId;
			}
			result.add(new NormalizedAuction(auctionId, required(item.id(), "item.id"),
					required(row.quantity(), "quantity"), row.buyout(), row.bid(), row.timeLeft(),
					bonusIdOf(item.bonusLists())));
		}
		if (multiBonus > 0) {
			log.warn("{} auction(s) have more than one bonus list (first: auction {}); using the first bonus of each",
					multiBonus, firstMultiBonusAuction);
		}
		return result;
	}

	// The first bonus is the variant; 0 when the item has none or the value is unusable.
	static int bonusIdOf(List<Long> bonusLists) {
		if (bonusLists == null || bonusLists.isEmpty()) return 0;
		var first = bonusLists.getFirst();
		return first == null || first < 0 || first > Integer.MAX_VALUE ? 0 : first.intValue();
	}

	// Listings with the same item and unit price collapse into one level.
	private static List<CommodityLevel> parseCommodities(List<Commodity> rows) {
		record LevelKey(long itemId, long unitPriceCopper) {
		}
		var quantities = new LinkedHashMap<LevelKey, long[]>();
		for (var row : orEmpty(rows)) {
			var key = new LevelKey(required(required(row.item(), "item").id(), "item.id"),
					required(row.unitPrice(), "unit_price"));
			var level = quantities.computeIfAbsent(key, ignored -> new long[2]);
			level[0] += required(row.quantity(), "quantity");
			level[1]++;
		}
		var result = new ArrayList<CommodityLevel>(quantities.size());
		quantities.forEach((key, level) -> result.add(
				new CommodityLevel(key.itemId(), key.unitPriceCopper(), level[0], (int) level[1])));
		return result;
	}

	private Region region() {
		return Region.valueOf(properties.region().toUpperCase());
	}

	// ruleset-key: "all" or comma-separated ruleset ids / name fragments.
	private boolean includeRuleset(long id, String name) {
		return matchesAny(discoveryProperties.rulesetKey(), token -> String.valueOf(id).equals(token)
				|| (name != null && name.toLowerCase().contains(token.toLowerCase())));
	}

	// house-scope: "all" or comma-separated house ids.
	private boolean includeHouse(long houseId) {
		return matchesAny(discoveryProperties.houseScope(), token -> String.valueOf(houseId).equals(token));
	}

	private static boolean matchesAny(String setting, Predicate<String> matcher) {
		if (setting == null || setting.isBlank() || "all".equalsIgnoreCase(setting.trim())) {
			return true;
		}
		return Arrays.stream(setting.split(",")).map(String::trim).filter(token -> !token.isEmpty())
				.anyMatch(matcher);
	}

	private static <T> List<T> orEmpty(List<T> list) {
		return list == null ? List.of() : list;
	}

	private static <T> T required(T value, String field) {
		if (value == null) {
			throw new IllegalArgumentException("Missing field: " + field);
		}
		return value;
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
