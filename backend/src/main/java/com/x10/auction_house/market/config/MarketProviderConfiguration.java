package com.x10.auction_house.market.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.x10.auction_house.market.provider.blizzard.BlizzardAuctionHttpClient;
import com.x10.auction_house.market.provider.blizzard.BlizzardAuctionProvider;
import com.x10.auction_house.market.provider.blizzard.HttpBlizzardAuctionProvider;
import com.x10.auction_house.market.provider.umbral.HttpUmbralMetadataProvider;
import com.x10.auction_house.market.provider.umbral.UmbralMetadataHttpClient;
import com.x10.auction_house.market.provider.umbral.UmbralMetadataProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.Duration;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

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
	ClientRegistrationRepository blizzardClientRegistrationRepository(MarketProperties properties) {
		var blizzard = properties.blizzard();
		if (blizzard.clientId() == null || blizzard.clientId().isBlank()
				|| blizzard.clientSecret() == null || blizzard.clientSecret().isBlank()) {
			return registrationId -> null;
		}
		var registration = ClientRegistration.withRegistrationId("blizzard")
				.clientId(blizzard.clientId())
				.clientSecret(blizzard.clientSecret())
				.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
				.authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
				.tokenUri(blizzard.oauthTokenUrl())
				.build();
		return new InMemoryClientRegistrationRepository(registration);
	}

	@Bean
	OAuth2AuthorizedClientService oauth2AuthorizedClientService(
			ClientRegistrationRepository registrations) {
		return new InMemoryOAuth2AuthorizedClientService(registrations);
	}

	@Bean
	OAuth2AuthorizedClientManager oauth2AuthorizedClientManager(
			ClientRegistrationRepository registrations,
			OAuth2AuthorizedClientService authorizedClients) {
		var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, authorizedClients);
		manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
				.clientCredentials()
				.build());
		return manager;
	}

	@Bean
	BlizzardAuctionHttpClient blizzardAuctionHttpClient(
			RestClient.Builder builder, MarketProperties properties, OAuth2AuthorizedClientManager manager) {
		var restClient = builder.clone()
				.baseUrl(properties.blizzard().baseUrl())
				.requestInterceptor((request, body, execution) -> {
					var authorizedClient = manager.authorize(OAuth2AuthorizeRequest
							.withClientRegistrationId("blizzard")
							.principal("auction-house")
							.build());
					if (authorizedClient == null) {
						throw new IllegalStateException("Could not authorize Blizzard API client");
					}
					request.getHeaders().setBearerAuth(authorizedClient.getAccessToken().getTokenValue());
					return execution.execute(request, body);
				})
				.build();
		return proxy(restClient, BlizzardAuctionHttpClient.class);
	}

	@Bean
	BlizzardAuctionProvider blizzardAuctionProvider(
			BlizzardAuctionHttpClient httpClient,
			MarketProperties properties) {
		return new HttpBlizzardAuctionProvider(httpClient, properties.blizzard(),
				properties.discovery());
	}

	@Bean
	UmbralMetadataHttpClient umbralMetadataHttpClient(
			RestClient.Builder builder, MarketProperties properties) {
		var requestFactory = new JdkClientHttpRequestFactory();
		requestFactory.setReadTimeout(Duration.ofSeconds(30));
		var restClient = builder.clone().baseUrl(properties.umbral().baseUrl())
				.requestFactory(requestFactory)
				.defaultHeader("User-Agent", properties.umbral().userAgent())
				.defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
				.build();
		return proxy(restClient, UmbralMetadataHttpClient.class);
	}

	@Bean
	UmbralMetadataProvider umbralMetadataProvider(
			UmbralMetadataHttpClient httpClient,
			ObjectMapper objectMapper,
			MarketProperties properties) {
		return new HttpUmbralMetadataProvider(httpClient, objectMapper, properties.umbral());
	}

	private static <T> T proxy(RestClient restClient, Class<T> serviceType) {
		return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
				.build()
				.createClient(serviceType);
	}
}
