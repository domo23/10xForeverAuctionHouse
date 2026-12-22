package com.x10.auction_house.market.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "market")
public record MarketProperties(
		BlizzardProperties blizzard,
		UmbralProperties umbral,
		PollingProperties polling,
		DiscoveryProperties discovery) {

	public record BlizzardProperties(
			String oauthTokenUrl,
			String clientId,
			String clientSecret,
			String region,
			String namespace,
			String locale,
			String baseUrl) {
	}

	public record UmbralProperties(
			String baseUrl,
			String userAgent,
			String attributionText,
			String attributionUrl,
			String itemUrlTemplate,
			FetchProperties fetch) {
	}

	public record FetchProperties(boolean enabled, int requestsPerMinute, int house) {
		public FetchProperties {
			if (requestsPerMinute <= 0) {
				throw new IllegalArgumentException("market.umbral.fetch.requests-per-minute must be positive");
			}
		}
	}

	public record PollingProperties(
			Duration probeInterval,
			Duration fullFetchFallback,
			Duration freshnessThreshold) {
		public PollingProperties {
			if (freshnessThreshold == null || freshnessThreshold.isNegative() || freshnessThreshold.isZero()) {
				throw new IllegalArgumentException("market.polling.freshness-threshold must be positive");
			}
		}
	}

	public record DiscoveryProperties(String rulesetKey, String houseScope) {
	}
}
