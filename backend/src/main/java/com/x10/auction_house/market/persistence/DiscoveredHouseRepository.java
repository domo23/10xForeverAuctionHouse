package com.x10.auction_house.market.persistence;

import com.x10.auction_house.market.domain.Region;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DiscoveredHouseRepository extends JpaRepository<DiscoveredHouseEntity, Long> {
	Optional<DiscoveredHouseEntity> findByRegionAndRulesetIdAndHouseId(Region region, long rulesetId, long houseId);
	List<DiscoveredHouseEntity> findAllByOrderByRegionAscRulesetIdAscHouseIdAsc();
}
