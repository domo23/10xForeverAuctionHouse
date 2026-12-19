package com.x10.auction_house.market.persistence;

import java.time.Instant;

public record SnapshotMeta(Long id, Instant fetchedAt, Instant sourceLastModifiedAt) {
}
