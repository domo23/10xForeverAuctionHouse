package com.x10.auction_house.market.provider.blizzard;

import com.x10.auction_house.market.config.MarketProperties.BlizzardProperties;
import java.util.Objects;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

public class BlizzardOAuthClient {
	private final RestClient client;
	private final BlizzardProperties properties;

	public BlizzardOAuthClient(RestClient.Builder builder, BlizzardProperties properties) {
		this.client = builder.baseUrl(properties.oauthTokenUrl()).build();
		this.properties = properties;
	}

	public String accessToken() {
		if (properties.clientId() == null || properties.clientId().isBlank()
				|| properties.clientSecret() == null || properties.clientSecret().isBlank()) {
			throw new BlizzardOAuthException("Blizzard credentials are not configured");
		}
		TokenResponse response = client.post()
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.headers(headers -> headers.setBasicAuth(properties.clientId(), properties.clientSecret()))
				.body("grant_type=client_credentials")
				.retrieve()
				.body(TokenResponse.class);
		if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
			throw new BlizzardOAuthException("Blizzard OAuth response did not contain an access token");
		}
		return response.accessToken();
	}

	public record TokenResponse(String access_token, String token_type, long expires_in) {
		String accessToken() {
			return access_token;
		}
	}

	public static class BlizzardOAuthException extends RuntimeException {
		public BlizzardOAuthException(String message) {
			super(Objects.requireNonNull(message));
		}
	}
}
