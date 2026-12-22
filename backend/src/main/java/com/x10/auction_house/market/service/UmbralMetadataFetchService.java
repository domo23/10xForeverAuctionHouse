package com.x10.auction_house.market.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.x10.auction_house.market.config.MarketProperties;
import com.x10.auction_house.market.domain.ItemVariantRecord;
import com.x10.auction_house.market.domain.UmbralFetchStatus;
import com.x10.auction_house.market.domain.VariantKey;
import com.x10.auction_house.market.persistence.ItemVariantJdbcRepository;
import com.x10.auction_house.market.provider.umbral.UmbralMetadataHttpClient;
import com.x10.auction_house.market.provider.umbral.UmbralTooltipParser;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;

/**
 * Backfills Umbral tooltips for every item and variant found in the stored snapshots, within Umbral's rate limit.
 * State is written after each request, so a run can be interrupted and resumed.
 */
@Service
@Slf4j
public class UmbralMetadataFetchService {
	private static final Duration DEFAULT_RETRY_AFTER = Duration.ofSeconds(30);
	private static final Duration MAX_RETRY_AFTER = Duration.ofMinutes(5);
	private static final int MAX_CONSECUTIVE_RATE_LIMITS = 5;

	private final ItemVariantJdbcRepository repository;
	private final UmbralMetadataHttpClient client;
	private final UmbralTooltipParser parser;
	private final String region;
	private final MarketProperties.FetchProperties settings;
	private final Clock clock;
	private final Sleeper sleeper;
	private final AtomicBoolean running = new AtomicBoolean();

	@Autowired
	public UmbralMetadataFetchService(ItemVariantJdbcRepository repository, UmbralMetadataHttpClient client,
			ObjectMapper objectMapper, MarketProperties properties) {
		this(repository, client, new UmbralTooltipParser(objectMapper), properties.blizzard().region(),
				properties.umbral().fetch(), Clock.systemUTC(), duration -> Thread.sleep(duration));
	}

	UmbralMetadataFetchService(ItemVariantJdbcRepository repository, UmbralMetadataHttpClient client,
			UmbralTooltipParser parser, String region, MarketProperties.FetchProperties settings, Clock clock,
			Sleeper sleeper) {
		this.repository = repository;
		this.client = client;
		this.parser = parser;
		this.region = region;
		this.settings = settings;
		this.clock = clock;
		this.sleeper = sleeper;
	}

	@Scheduled(fixedDelayString = "${market.umbral.fetch.delay-ms:60000}",
			initialDelayString = "${market.umbral.fetch.initial-delay-ms:60000}")
	public void fetchMissingMetadata() {
		if (!settings.enabled()) {
			return;
		}
		if (!running.compareAndSet(false, true)) {
			log.debug("Umbral metadata fetch already running");
			return;
		}
		try {
			run();
		} catch (RateLimitedRunAbort exception) {
			log.warn("Umbral metadata fetch aborted: {}", exception.getMessage());
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			log.info("Umbral metadata fetch interrupted");
		} finally {
			running.set(false);
		}
	}

	private void run() throws InterruptedException {
		var pending = repository.findPendingPairs();
		if (pending.isEmpty()) {
			return;
		}
		log.info("Umbral metadata fetch started: {} pair(s) pending", pending.size());
		var limiter = new UmbralRequestRateLimiter(settings.requestsPerMinute(), clock, sleeper);
		var baseNames = new HashMap<Integer, String>();
		int resolved = 0;
		for (var pair : pending) {
			try {
				if (fetchPair(pair, limiter, baseNames)) {
					resolved++;
				}
			} catch (InterruptedException | RateLimitedRunAbort exception) {
				throw exception;
			} catch (RuntimeException exception) {
				log.warn("Umbral fetch of item={} bonus={} failed: {}: {}", pair.itemId(), pair.bonusId(),
						exception.getClass().getSimpleName(), exception.getMessage());
			}
		}
		log.info("Umbral metadata fetch finished: {} of {} pair(s) stored", resolved, pending.size());
	}

	private boolean fetchPair(VariantKey pair, UmbralRequestRateLimiter limiter, Map<Integer, String> baseNames)
			throws InterruptedException {
		var base = pair.bonusId() == 0;
		String baseName = null;
		if (!base) {
			baseName = baseNames.get(pair.itemId());
			if (baseName == null) {
				baseName = repository.findResolvedBaseName(pair.itemId()).orElse(null);
			}
			if (baseName == null) {
				return false;
			}
			baseNames.put(pair.itemId(), baseName);
		}

		var body = request(pair, limiter);
		if (body == null) {
			return false;
		}
		ItemVariantRecord variant;
		try {
			variant = parser.parse(body, baseName, clock.instant());
		} catch (RuntimeException exception) {
			log.warn("Umbral tooltip item={} bonus={} cannot be parsed, recording FAILED: {}: {}", pair.itemId(),
					pair.bonusId(), exception.getClass().getSimpleName(), exception.getMessage());
			repository.recordState(pair.itemId(), pair.bonusId(), UmbralFetchStatus.FAILED, 200);
			return false;
		}
		if (!base && variant.name().equals(baseName)) {
			repository.recordState(pair.itemId(), pair.bonusId(), UmbralFetchStatus.NOT_A_VARIANT, 200);
			return false;
		}
		repository.upsertVariant(variant);
		repository.recordState(pair.itemId(), pair.bonusId(), UmbralFetchStatus.RESOLVED, 200);
		if (base) {
			baseNames.put(pair.itemId(), variant.name());
		}
		return true;
	}

	// Returns the body, or null when the pair is settled as FAILED or should be retried in a later run.
	private String request(VariantKey pair, UmbralRequestRateLimiter limiter) throws InterruptedException {
		int rateLimits = 0;
		while (true) {
			limiter.acquire();
			try {
				return client.tooltip(pair.itemId(), region, settings.house(),
						pair.bonusId() == 0 ? "" : Integer.toString(pair.bonusId()));
			} catch (RestClientResponseException exception) {
				var status = exception.getStatusCode();
				if (status.value() == 429) {
					if (++rateLimits > MAX_CONSECUTIVE_RATE_LIMITS) {
						throw new RateLimitedRunAbort("Umbral still answered 429 after " + MAX_CONSECUTIVE_RATE_LIMITS
								+ " pauses for item=" + pair.itemId() + " bonus=" + pair.bonusId());
					}
					var pause = retryAfter(exception);
					log.warn("Umbral rate limit hit, pausing {}", pause);
					sleeper.sleep(pause);
				} else if (status.value() == 400 || status.value() == 404) {
					repository.recordState(pair.itemId(), pair.bonusId(), UmbralFetchStatus.FAILED, status.value());
					return null;
				} else {
					log.warn("Umbral tooltip item={} bonus={} answered {}", pair.itemId(), pair.bonusId(), status);
					return null;
				}
			} catch (RuntimeException exception) {
				log.warn("Umbral tooltip item={} bonus={} not fetched: {}: {}", pair.itemId(), pair.bonusId(),
						exception.getClass().getSimpleName(), exception.getMessage());
				return null;
			}
		}
	}

	private static Duration retryAfter(RestClientResponseException exception) {
		var header = exception.getResponseHeaders() == null ? null
				: exception.getResponseHeaders().getFirst("Retry-After");
		try {
			var pause = header == null ? DEFAULT_RETRY_AFTER
					: Duration.ofSeconds(Math.max(1, Long.parseLong(header.trim())));
			return pause.compareTo(MAX_RETRY_AFTER) > 0 ? MAX_RETRY_AFTER : pause;
		} catch (NumberFormatException | ArithmeticException notSeconds) {
			return DEFAULT_RETRY_AFTER;
		}
	}

	private static final class RateLimitedRunAbort extends RuntimeException {
		RateLimitedRunAbort(String message) {
			super(message);
		}
	}
}
