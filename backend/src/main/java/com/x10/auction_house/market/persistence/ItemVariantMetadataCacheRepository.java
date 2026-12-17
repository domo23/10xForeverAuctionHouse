package com.x10.auction_house.market.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemVariantMetadataCacheRepository extends JpaRepository<ItemVariantMetadataCacheEntity, Long> {
	Optional<ItemVariantMetadataCacheEntity> findByRegionAndItemIdAndBonusKey(String region, long itemId, String bonusKey);
}
