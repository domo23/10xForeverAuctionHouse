package com.x10.auction_house.market.persistence;

import java.util.Optional;
import java.util.List;
import com.x10.auction_house.market.domain.Region;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MarketSnapshotRepository extends JpaRepository<MarketSnapshotEntity, Long> {
	@Query("""
			select new com.x10.auction_house.market.persistence.SnapshotMeta(s.id, s.fetchedAt, s.sourceLastModifiedAt)
			from MarketSnapshotEntity s
			where s.house.id = :houseId
			order by s.fetchedAt desc
			limit 1
			""")
	Optional<SnapshotMeta> findLatestMetaByHouseId(@Param("houseId") Long houseId);

	// Rows load lazily inside the caller's transaction; removed in Phase 3.
	Optional<MarketSnapshotEntity> findFirstByHouseIdOrderByFetchedAtDesc(Long houseId);

	@EntityGraph(attributePaths = {"house"})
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

	// Child rows are removed by ON DELETE CASCADE.
	@Modifying(flushAutomatically = true)
	@Query("delete from MarketSnapshotEntity s where s.house.id = :houseId and s.id <> :keepId")
	int deleteByHouseIdAndIdNot(@Param("houseId") Long houseId, @Param("keepId") Long keepId);
}
