package com.x10.auction_house.market.provider.umbral;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.x10.auction_house.market.config.MarketProperties;
import com.x10.auction_house.market.config.MarketProperties.UmbralProperties;
import com.x10.auction_house.market.domain.Region;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

class UmbralHttpProviderFixtureTest {
	private HttpServer server;
	private ExecutorService executor;
	private HttpUmbralMetadataProvider provider;

	@BeforeEach
	void setUp() throws IOException {
		server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
		server.createContext("/", this::handle);
		executor = Executors.newSingleThreadExecutor();
		server.setExecutor(executor);
		server.start();
		var baseUrl = "http://localhost:" + server.getAddress().getPort();
		var httpClient = HttpServiceProxyFactory
				.builderFor(RestClientAdapter.create(RestClient.builder().baseUrl(baseUrl)
						.defaultHeader("User-Agent", "auction-house-test/1.0")
						.defaultHeader("Accept", "application/json")
						.build()))
				.build()
				.createClient(UmbralMetadataHttpClient.class);
		provider = new HttpUmbralMetadataProvider(httpClient, new ObjectMapper(),
				new UmbralProperties(baseUrl, "auction-house-test/1.0", "Auction House", "https://example.test",
						"https://example.test/items/{id}", new MarketProperties.FetchProperties(false, 120, 111)));
	}

	@AfterEach
	void tearDown() {
		server.stop(0);
		executor.shutdownNow();
	}

	@Test
	void successfulAndFailedMetadataResponsesRemainAttributable() {
		var item = provider.item(new UmbralItemKey(Region.EU, 19019));
		assertTrue(item.resolved(), item.providerNote());
		assertEquals("Thunderfury", item.name());
		assertEquals("Auction House", item.attribution().text());

		var variant = provider.variant(new UmbralVariantKey(Region.EU, 19019, "[1,2]"));
		assertTrue(variant.resolved());
		assertEquals("tooltip", variant.tooltip());

		var failed = provider.item(new UmbralItemKey(Region.EU, 404));
		assertFalse(failed.resolved());
		assertEquals("Auction House", failed.attribution().text());
	}

	private void handle(HttpExchange exchange) throws IOException {
		var path = exchange.getRequestURI().getPath();
		if (path.endsWith("/item/19019")) {
			respond(exchange, 200, "{\"name\":\"Thunderfury\",\"quality\":\"legendary\"}");
		} else if (path.endsWith("/item/19019/tooltip")) {
			respond(exchange, 200, "{\"tooltip\":\"tooltip\"}");
		} else {
			respond(exchange, 404, "{\"error\":\"missing\"}");
		}
	}

	private static void respond(HttpExchange exchange, int status, String body) throws IOException {
		exchange.getResponseHeaders().set("Content-Type", "application/json");
		byte[] payload = body.getBytes(StandardCharsets.UTF_8);
		exchange.sendResponseHeaders(status, payload.length);
		try (OutputStream output = exchange.getResponseBody()) {
			output.write(payload);
		}
	}
}
