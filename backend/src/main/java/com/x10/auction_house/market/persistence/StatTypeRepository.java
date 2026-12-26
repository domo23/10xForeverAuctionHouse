package com.x10.auction_house.market.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StatTypeRepository extends JpaRepository<StatTypeEntity, Short> {
	List<StatTypeEntity> findAllByOrderByCodeAsc();
}
