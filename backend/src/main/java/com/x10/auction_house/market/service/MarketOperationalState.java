package com.x10.auction_house.market.service;

import com.x10.auction_house.market.domain.FreshnessStatus;
import com.x10.auction_house.market.domain.RefreshOutcome;
import com.x10.auction_house.market.persistence.DiscoveredHouseEntity;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class MarketOperationalState {
	private final Map<MarketIdentity, State> states = new ConcurrentHashMap<>();

	public void recordProbe(DiscoveredHouseEntity house, RefreshOutcome outcome, Instant completedAt,
			FreshnessStatus freshnessStatus, Instant latestSuccessfulRefreshAt) {
		states.put(new MarketIdentity(house.getRegion().value(), house.getRulesetId(), house.getHouseId()),
				new State(house.getRegion().value(), house.getRulesetId(), house.getRulesetName(),
						house.getHouseId(), house.getHouseName(), completedAt, outcomeLabel(outcome),
						outcome != RefreshOutcome.FAILED, freshnessStatus,
						latestSuccessfulRefreshAt));
	}

	private static String outcomeLabel(RefreshOutcome outcome) {
		return switch (outcome) {
			case CHANGED -> "FULL_FETCH_SUCCESS";
			case NOT_MODIFIED -> "NO_CHANGE";
			case FAILED -> "FAILURE";
		};
	}

	public List<Map<String, Object>> details() {
		List<Map<String, Object>> details = new ArrayList<>();
		states.values().stream()
				.sorted(Comparator.comparing(State::region)
						.thenComparingLong(State::rulesetId)
						.thenComparingLong(State::houseId))
				.forEach(state -> {
					Map<String, Object> detail = new LinkedHashMap<>();
					detail.put("region", state.region());
					detail.put("rulesetId", state.rulesetId());
					detail.put("rulesetName", state.rulesetName());
					detail.put("houseId", state.houseId());
					detail.put("houseName", state.houseName());
					detail.put("lastProbeAt", state.lastProbeAt());
					detail.put("lastProbeOutcome", state.lastProbeOutcome());
					detail.put("probeSuccessful", state.probeSuccessful());
					detail.put("latestSuccessfulRefreshAt", state.latestSuccessfulRefreshAt());
					detail.put("freshnessStatus", state.freshnessStatus());
					details.add(detail);
				});
		return List.copyOf(details);
	}

	private record MarketIdentity(String region, long rulesetId, long houseId) {
	}

	private record State(
			String region,
			long rulesetId,
			String rulesetName,
			long houseId,
			String houseName,
			Instant lastProbeAt,
			String lastProbeOutcome,
			boolean probeSuccessful,
			FreshnessStatus freshnessStatus,
			Instant latestSuccessfulRefreshAt) {
	}
}
