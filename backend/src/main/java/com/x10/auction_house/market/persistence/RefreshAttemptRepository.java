package com.x10.auction_house.market.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshAttemptRepository extends JpaRepository<RefreshAttemptEntity, Long> {
}
