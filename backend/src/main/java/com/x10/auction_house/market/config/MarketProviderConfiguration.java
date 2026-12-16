package com.x10.auction_house.market.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.x10.auction_house.market.provider.blizzard.BlizzardAuctionProvider;
import com.x10.auction_house.market.provider.blizzard.BlizzardOAuthClient;
import com.x10.auction_house.market.provider.blizzard.HttpBlizzardAuctionProvider;
import com.x10.auction_house.market.provider.umbral.HttpUmbralMetadataProvider;
import com.x10.auction_house.market.provider.umbral.UmbralMetadataProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class MarketProviderConfiguration {
	@Bean
	RestClient.Builder restClientBuilder() {
		return RestClient.builder();
	}

	@Bean
	ObjectMapper objectMapper() {
		return new ObjectMapper();
	}

	@Bean
	BlizzardOAuthClient blizzardOAuthClient(RestClient.Builder builder, MarketProperties properties) {
		return new BlizzardOAuthClient(builder, properties.blizzard());
	}

	@Bean
	BlizzardAuctionProvider blizzardAuctionProvider(
			RestClient.Builder builder,
			ObjectMapper objectMapper,
			BlizzardOAuthClient oauthClient,
			MarketProperties properties) {
		return new HttpBlizzardAuctionProvider(builder, objectMapper, oauthClient, properties.blizzard(),
				properties.discovery());
	}

	@Bean
	UmbralMetadataProvider umbralMetadataProvider(
			RestClient.Builder builder,
			ObjectMapper objectMapper,
			MarketProperties properties) {
		return new HttpUmbralMetadataProvider(builder, objectMapper, properties.umbral());
	}
}
