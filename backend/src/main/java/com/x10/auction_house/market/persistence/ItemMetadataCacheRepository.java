package com.x10.auction_house.market.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemMetadataCacheRepository extends JpaRepository<ItemMetadataCacheEntity, Long> {
	Optional<ItemMetadataCacheEntity> findByRegionAndItemId(String region, long itemId);
}
