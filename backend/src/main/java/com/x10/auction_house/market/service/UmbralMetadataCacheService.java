package com.x10.auction_house.market.service;

import com.x10.auction_house.market.provider.umbral.UmbralItemKey;
import com.x10.auction_house.market.provider.umbral.UmbralItemMetadata;
import com.x10.auction_house.market.provider.umbral.UmbralMetadataProvider;
import com.x10.auction_house.market.provider.umbral.UmbralVariantKey;
import com.x10.auction_house.market.provider.umbral.UmbralVariantMetadata;
import com.x10.auction_house.market.persistence.ItemMetadataCacheEntity;
import com.x10.auction_house.market.persistence.ItemMetadataCacheRepository;
import com.x10.auction_house.market.persistence.ItemVariantMetadataCacheEntity;
import com.x10.auction_house.market.persistence.ItemVariantMetadataCacheRepository;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class UmbralMetadataCacheService {
	private final UmbralMetadataProvider provider;
	private final ItemMetadataCacheRepository itemRepository;
	private final ItemVariantMetadataCacheRepository variantRepository;

	public UmbralMetadataCacheService(
			UmbralMetadataProvider provider,
			ItemMetadataCacheRepository itemRepository,
			ItemVariantMetadataCacheRepository variantRepository) {
		this.provider = provider;
		this.itemRepository = itemRepository;
		this.variantRepository = variantRepository;
	}

	@Transactional
	public UmbralItemMetadata item(UmbralItemKey key) {
		return itemRepository.findByRegionAndItemId(key.region().value(), key.itemId())
				.map(ItemMetadataCacheEntity::toMetadata)
				.orElseGet(() -> cacheItem(key));
	}

	@Transactional
	public UmbralVariantMetadata variant(UmbralVariantKey key) {
		return variantRepository.findByRegionAndItemIdAndBonusKey(key.region().value(), key.itemId(), key.bonusKey())
				.map(ItemVariantMetadataCacheEntity::toMetadata)
				.orElseGet(() -> cacheVariant(key));
	}

	public Map<UmbralItemKey, UmbralItemMetadata> items(Collection<UmbralItemKey> keys) {
		Map<UmbralItemKey, UmbralItemMetadata> result = new LinkedHashMap<>();
		keys.stream().distinct().forEach(key -> result.put(key, item(key)));
		return result;
	}

	public Map<UmbralVariantKey, UmbralVariantMetadata> variants(Collection<UmbralVariantKey> keys) {
		Map<UmbralVariantKey, UmbralVariantMetadata> result = new LinkedHashMap<>();
		keys.stream().distinct().forEach(key -> result.put(key, variant(key)));
		return result;
	}

	private UmbralItemMetadata cacheItem(UmbralItemKey key) {
		UmbralItemMetadata metadata = provider.item(key);
		itemRepository.save(new ItemMetadataCacheEntity(metadata, Instant.now()));
		return metadata;
	}

	private UmbralVariantMetadata cacheVariant(UmbralVariantKey key) {
		UmbralVariantMetadata metadata = provider.variant(key);
		variantRepository.save(new ItemVariantMetadataCacheEntity(metadata, Instant.now()));
		return metadata;
	}
}
