package com.x10.auction_house.market.provider.umbral;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.x10.auction_house.market.config.MarketProperties.UmbralProperties;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

public class HttpUmbralMetadataProvider implements UmbralMetadataProvider {
	private final RestClient client;
	private final ObjectMapper objectMapper;
	private final UmbralAttribution attribution;

	public HttpUmbralMetadataProvider(RestClient.Builder builder, ObjectMapper objectMapper, UmbralProperties properties) {
		this.client = builder.baseUrl(properties.baseUrl())
				.defaultHeader("User-Agent", properties.userAgent())
				.defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
				.build();
		this.objectMapper = objectMapper;
		this.attribution = new UmbralAttribution(properties.attributionText(), properties.attributionUrl(),
				properties.itemUrlTemplate());
	}

	@Override
	public UmbralItemMetadata item(UmbralItemKey key) {
		try {
			String payload = client.get().uri(uri -> uri.path("/api/forever/v1/item/{id}")
					.queryParam("region", key.region().value()).build(key.itemId())).retrieve().body(String.class);
			JsonNode body = parse(payload);
			if (body == null || body.isNull()) {
				return UmbralItemMetadata.unresolved(key, attribution, "Empty Umbral response");
			}
			return new UmbralItemMetadata(key, text(body, "name"), objectMapper.convertValue(body,
					new TypeReference<java.util.Map<String, Object>>() { }), true, null, attribution);
		} catch (RuntimeException exception) {
			return UmbralItemMetadata.unresolved(key, attribution, exception.getMessage());
		}
	}

	@Override
	public UmbralVariantMetadata variant(UmbralVariantKey key) {
		try {
			String payload = client.get().uri(uri -> uri.path("/api/forever/v1/item/{id}/tooltip")
					.queryParam("region", key.region().value()).queryParam("bkey", key.bonusKey())
					.build(key.itemId())).retrieve().body(String.class);
			JsonNode body = parse(payload);
			if (body == null || body.isNull()) {
				return UmbralVariantMetadata.unresolved(key, attribution, "Empty Umbral response");
			}
			return new UmbralVariantMetadata(key, text(body, "tooltip"), objectMapper.convertValue(body,
					new TypeReference<java.util.Map<String, Object>>() { }), true, null, attribution);
		} catch (RuntimeException exception) {
			return UmbralVariantMetadata.unresolved(key, attribution, exception.getMessage());
		}
	}

	private static String text(JsonNode node, String field) {
		JsonNode value = node.get(field);
		return value == null || value.isNull() ? null : value.asText();
	}

	private JsonNode parse(String payload) {
		if (payload == null || payload.isBlank()) {
			return null;
		}
		try {
			return objectMapper.readTree(payload);
		} catch (IOException exception) {
			throw new IllegalArgumentException("Malformed Umbral response", exception);
		}
	}
}
