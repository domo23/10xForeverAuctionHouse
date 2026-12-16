package com.x10.auction_house.market.persistence;

import java.util.Optional;
import java.util.List;
import com.x10.auction_house.market.domain.Region;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MarketSnapshotRepository extends JpaRepository<MarketSnapshotEntity, Long> {
	@EntityGraph(attributePaths = {"auctions", "commodities", "house"})
	Optional<MarketSnapshotEntity> findFirstByHouseIdOrderByFetchedAtDesc(Long houseId);

	@EntityGraph(attributePaths = {"auctions", "commodities", "house"})
	@Query("""
			select s from MarketSnapshotEntity s
			where s.house.region = :region
			  and s.house.rulesetId = :rulesetId
			  and s.house.houseId = :houseId
			order by s.fetchedAt desc
			""")
	List<MarketSnapshotEntity> findLatestByMarketKey(
			@Param("region") Region region, @Param("rulesetId") long rulesetId, @Param("houseId") long houseId,
			org.springframework.data.domain.Pageable pageable);
}
