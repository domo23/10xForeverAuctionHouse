package com.x10.auction_house.market.provider.umbral;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.x10.auction_house.market.config.MarketProperties.UmbralProperties;
import java.io.IOException;

public class HttpUmbralMetadataProvider implements UmbralMetadataProvider {
	private final UmbralMetadataHttpClient httpClient;
	private final ObjectMapper objectMapper;
	private final UmbralAttribution attribution;

	public HttpUmbralMetadataProvider(
			UmbralMetadataHttpClient httpClient, ObjectMapper objectMapper, UmbralProperties properties) {
		this.httpClient = httpClient;
		this.objectMapper = objectMapper;
		this.attribution = new UmbralAttribution(properties.attributionText(), properties.attributionUrl(),
				properties.itemUrlTemplate());
	}

	@Override
	public UmbralItemMetadata item(UmbralItemKey key) {
		try {
			var body = parse(httpClient.item(key.itemId(), key.region().value()));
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
			var body = parse(httpClient.variant(key.itemId(), key.region().value(), key.bonusKey()));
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
		var value = node.get(field);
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
