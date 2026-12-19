package com.x10.auction_house.market.provider.blizzard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.x10.auction_house.market.config.MarketProperties.BlizzardProperties;
import com.x10.auction_house.market.config.MarketProperties.DiscoveryProperties;
import com.x10.auction_house.market.domain.CommodityLevel;
import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.domain.RefreshOutcome;
import com.x10.auction_house.market.domain.Region;
import com.x10.auction_house.market.domain.FreshnessClassifier;
import com.x10.auction_house.market.domain.FreshnessStatus;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

class BlizzardHttpProviderFixtureTest {
	private static final String LAST_MODIFIED = "Wed, 16 Dec 2026 10:00:00 GMT";

	private HttpServer server;
	private ExecutorService executor;
	private AtomicInteger auctionCycle;
	private AtomicInteger tokenRequests;
	private AtomicReference<String> receivedIfModifiedSince;
	private AtomicReference<String> receivedAuthorization;
	private HttpBlizzardAuctionProvider provider;

	@BeforeEach
	void setUp() throws IOException {
		auctionCycle = new AtomicInteger();
		tokenRequests = new AtomicInteger();
		receivedIfModifiedSince = new AtomicReference<>();
		receivedAuthorization = new AtomicReference<>();
		server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
		server.createContext("/", this::handle);
		executor = Executors.newSingleThreadExecutor();
		server.setExecutor(executor);
		server.start();

		var baseUrl = "http://localhost:" + server.getAddress().getPort();
		var properties = new BlizzardProperties(
				baseUrl + "/oauth/token", "fixture-client", "fixture-secret", "eu",
				"dynamic-eu", "en_US", baseUrl);
		var registration = ClientRegistration.withRegistrationId("blizzard")
				.clientId(properties.clientId())
				.clientSecret(properties.clientSecret())
				.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
				.authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
				.tokenUri(properties.oauthTokenUrl())
				.build();
		var registrations = new InMemoryClientRegistrationRepository(registration);
		var authorizedClients = new InMemoryOAuth2AuthorizedClientService(registrations);
		var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, authorizedClients);
		manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
				.clientCredentials()
				.build());
		var auctionHttpClient = HttpServiceProxyFactory
				.builderFor(RestClientAdapter.create(RestClient.builder()
						.baseUrl(baseUrl)
						.requestInterceptor((request, body, execution) -> {
							var authorizedClient = manager.authorize(OAuth2AuthorizeRequest
									.withClientRegistrationId("blizzard")
									.principal("auction-house")
									.build());
							request.getHeaders().setBearerAuth(authorizedClient.getAccessToken().getTokenValue());
							receivedAuthorization.set(request.getHeaders().getFirst("Authorization"));
							return execution.execute(request, body);
						})
						.build()))
				.build()
				.createClient(BlizzardAuctionHttpClient.class);
		provider = new HttpBlizzardAuctionProvider(auctionHttpClient, properties,
				new DiscoveryProperties("classic", "all"));
	}

	@AfterEach
	void tearDown() {
		server.stop(0);
		executor.shutdownNow();
	}

	@Test
	void discoveryAndConditionalCyclesExposeProviderEvidence() {
		var discovery = provider.discover();
		assertEquals("Bearer fixture-token", receivedAuthorization.get());
		assertEquals(1, tokenRequests.get());
		var house = discovery.houses().getFirst();

		var first = provider.fetchAuctions(house, Optional.empty());
		assertEquals(RefreshOutcome.CHANGED, first.outcome());
		assertEquals(LAST_MODIFIED, first.rows().metadata().lastModifiedHeader());
		assertEquals(1, first.rows().auctions().size());

		var unchanged = provider.fetchAuctions(
				house, Optional.of(LAST_MODIFIED));
		assertEquals(RefreshOutcome.NOT_MODIFIED, unchanged.outcome());
		assertEquals(LAST_MODIFIED, receivedIfModifiedSince.get());

		var changed = provider.fetchAuctions(
				house, Optional.of(LAST_MODIFIED));
		assertEquals(RefreshOutcome.CHANGED, changed.outcome());
		assertEquals(2, changed.rows().auctions().getFirst().quantity());
		assertEquals(1, tokenRequests.get());
	}

	@Test
	void commodityListingsWithSameItemAndPriceCollapseIntoOneLevel() {
		var house = provider.discover().houses().getFirst();

		var result = provider.fetchCommodities(house, Optional.empty());

		assertEquals(RefreshOutcome.CHANGED, result.outcome());
		var levels = result.rows().commodities();
		assertEquals(2, levels.size());
		assertEquals(new CommodityLevel(19019, 50, 10, 1), levels.get(0));
		assertEquals(new CommodityLevel(19019, 60, 25, 2), levels.get(1));
	}

	@Test
	void rateLimitAndMalformedPayloadsBecomeRetryableFailures() {
		var rateLimited = new DiscoveredHouse(Region.EU, 1, "Classic", 429, "Rate limited");
		var rateLimit = provider.fetchAuctions(rateLimited, Optional.empty());
		assertEquals(RefreshOutcome.FAILED, rateLimit.outcome());
		assertEquals(429, rateLimit.providerStatus());
		assertTrue(rateLimit.retryable());

		var malformed = new DiscoveredHouse(Region.EU, 1, "Classic", 500, "Malformed");
		var malformedResult = provider.fetchAuctions(malformed, Optional.empty());
		assertEquals(RefreshOutcome.FAILED, malformedResult.outcome());
		assertEquals("MALFORMED_RESPONSE", malformedResult.errorCode());
	}

	@Test
	void sourceHeadersRemainDistinctFromFetchTime() {
		var stale = new DiscoveredHouse(Region.EU, 1, "Classic", 501, "Stale");
		var staleResult = provider.fetchAuctions(stale, Optional.empty());
		assertEquals("Wed, 16 Dec 2026 07:00:00 GMT", staleResult.rows().metadata().lastModifiedHeader());
		assertEquals(FreshnessStatus.STALE,
				FreshnessClassifier.classify(staleResult.rows().metadata().sourceLastModifiedAt(),
						java.time.Instant.parse("2026-12-16T10:00:01Z"), java.time.Duration.ofHours(2)).status());

		var missing = new DiscoveredHouse(Region.EU, 1, "Classic", 502, "Missing headers");
		var missingResult = provider.fetchAuctions(missing, Optional.empty());
		assertEquals(null, missingResult.rows().metadata().sourceLastModifiedAt());
		assertEquals(FreshnessStatus.UNKNOWN,
				FreshnessClassifier.classify(null, java.time.Instant.parse("2026-12-16T10:00:01Z"),
						java.time.Duration.ofHours(2)).status());
	}

	private void handle(HttpExchange exchange) throws IOException {
		var path = exchange.getRequestURI().getPath();
		if ("/oauth/token".equals(path)) {
			tokenRequests.incrementAndGet();
			respond(exchange, 200, "{\"access_token\":\"fixture-token\",\"token_type\":\"bearer\",\"expires_in\":3600}");
			return;
		}
		if ("/data/wow/ruleset/index".equals(path)) {
			respond(exchange, 200, "{\"rulesets\":[{\"id\":1}]}");
			return;
		}
		if ("/data/wow/ruleset/1".equals(path)) {
			respond(exchange, 200, "{\"name\":\"Classic Era\",\"status\":{\"type\":\"UP\",\"name\":\"Up\"}}");
			return;
		}
		if ("/data/wow/ruleset/1/auctions/".equals(path)) {
			respond(exchange, 200, "{\"auctions\":[{\"id\":123,\"name\":\"Fixture House\"}]}");
			return;
		}
		if (path.endsWith("/auctions/123/commodities")) {
			respond(exchange, 200, "{\"auctions\":["
					+ "{\"id\":1,\"item\":{\"id\":19019},\"quantity\":10,\"unit_price\":50,\"time_left\":\"LONG\"},"
					+ "{\"id\":2,\"item\":{\"id\":19019},\"quantity\":20,\"unit_price\":60,\"time_left\":\"SHORT\"},"
					+ "{\"id\":3,\"item\":{\"id\":19019},\"quantity\":5,\"unit_price\":60,\"time_left\":\"LONG\"}]}",
					LAST_MODIFIED);
			return;
		}
		if (path.endsWith("/auctions/123")) {
			receivedIfModifiedSince.set(exchange.getRequestHeaders().getFirst("If-Modified-Since"));
			var cycle = auctionCycle.getAndIncrement();
			if (cycle == 1) {
				respond(exchange, 304, "", LAST_MODIFIED);
			} else if (cycle == 2) {
				respond(exchange, 200, auctionPayload(2), LAST_MODIFIED);
			} else {
				respond(exchange, 200, auctionPayload(1), LAST_MODIFIED);
			}
			return;
		}
		if (path.endsWith("/auctions/429")) {
			respond(exchange, 429, "{\"error\":\"slow down\"}");
			return;
		}
		if (path.endsWith("/auctions/500")) {
			respond(exchange, 200, "{\"auctions\":[");
			return;
		}
		if (path.endsWith("/auctions/501")) {
			respond(exchange, 200, auctionPayload(1), "Wed, 16 Dec 2026 07:00:00 GMT");
			return;
		}
		if (path.endsWith("/auctions/502")) {
			respond(exchange, 200, auctionPayload(1), null);
			return;
		}
		respond(exchange, 404, "{\"error\":\"not found\"}");
	}

	private static String auctionPayload(int quantity) {
		return "{\"auctions\":[{\"id\":9001,\"item\":{\"id\":19019,\"bonus_lists\":[]},"
				+ "\"quantity\":" + quantity + ",\"buyout\":100,\"bid\":90,\"time_left\":\"LONG\"}]}";
	}

	private static void respond(HttpExchange exchange, int status, String body) throws IOException {
		respond(exchange, status, body, null);
	}

	private static void respond(HttpExchange exchange, int status, String body, String lastModified)
			throws IOException {
		exchange.getResponseHeaders().set("Content-Type", "application/json");
		exchange.getResponseHeaders().set("Date", LAST_MODIFIED);
		exchange.getResponseHeaders().set("Cache-Control", "max-age=60");
		if (lastModified != null) {
			exchange.getResponseHeaders().set("Last-Modified", lastModified);
		}
		byte[] payload = body.getBytes(StandardCharsets.UTF_8);
		exchange.sendResponseHeaders(status, status == 304 ? -1 : payload.length);
		if (status != 304) {
			try (OutputStream output = exchange.getResponseBody()) {
				output.write(payload);
			}
		} else {
			exchange.close();
		}
	}
}
