package com.x10.auction_house.market.service;

import com.x10.auction_house.market.api.MarketFilterMetadataResponse;
import com.x10.auction_house.market.api.MarketFilterMetadataResponse.Option;
import com.x10.auction_house.market.domain.MarketFilterDefinitions;
import com.x10.auction_house.market.persistence.ItemCategoryRepository;
import com.x10.auction_house.market.persistence.StatTypeRepository;
import java.util.List;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MarketFilterMetadataService {
	private final ItemCategoryRepository categoryRepository;
	private final StatTypeRepository statTypeRepository;

	@Transactional(readOnly = true)
	public MarketFilterMetadataResponse getMetadata() {
		return new MarketFilterMetadataResponse(
				categoryRepository.findDistinctLabelsOrderByLabel(),
				options(MarketFilterDefinitions.materialOptions()),
				options(MarketFilterDefinitions.bindTypeOptions()),
				options(MarketFilterDefinitions.qualityOptions()),
				normalizedStats());
	}

	private List<Option> normalizedStats() {
		var stats = new TreeMap<String, Option>();
		for (var raw : statTypeRepository.findAllByOrderByCodeAsc()) {
			var normalizedCode = MarketFilterDefinitions.normalizeStatCode(raw.getCode());
			var normalized = new Option(normalizedCode, MarketFilterDefinitions.normalizeStatCodeLabel(
					raw.getCode(), raw.getLabel()));
			stats.compute(normalizedCode, (code, existing) ->
					existing == null || raw.getCode().equals(code) ? normalized : existing);
		}
		return List.copyOf(stats.values());
	}

	private static List<Option> options(List<MarketFilterDefinitions.Option> definitions) {
		return definitions.stream().map(option -> new Option(option.code(), option.label())).toList();
	}
}
