package com.x10.auction_house.market.api;

import java.math.BigDecimal;
import java.util.List;

public record MarketSearchRequest(
		String region,
		long rulesetId,
		long houseId,
		int page,
		int size,
		String name,
		String category,
		Equipment equipment,
		Common common,
		List<StatGroup> statGroups,
		String primaryWeightedGroupId,
		SortDirection sortDirection) {

	public record Equipment(
			DecimalRange attackSpeed,
			IntegerRange weaponDamage,
			DecimalRange dps,
			List<String> materials) {
	}

	public record Common(
			LongRange priceCopper,
			IntegerRange itemLevel,
			IntegerRange requiredLevel,
			List<String> bindTypes,
			List<String> qualities) {
	}

	public record StatGroup(
			String id,
			StatGroupType type,
			List<StatCondition> conditions,
			BigDecimal minimumScore,
			BigDecimal maximumScore) {
	}

	public record StatCondition(String statCode, BigDecimal min, BigDecimal max, BigDecimal weight) {
	}

	public record DecimalRange(BigDecimal min, BigDecimal max) {
	}

	public record IntegerRange(Integer min, Integer max) {
	}

	public record LongRange(Long min, Long max) {
	}

	public enum StatGroupType {
		AND,
		NOT,
		WEIGHTED_SUM
	}

	public enum SortDirection {
		ASC,
		DESC
	}
}
