package com.x10.auction_house.market.persistence;

import com.x10.auction_house.market.domain.NormalizedCommodity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "commodity_rows")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommodityRowEntity {
	@Getter(AccessLevel.NONE)
	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "commodity_rows_seq")
	@SequenceGenerator(name = "commodity_rows_seq", sequenceName = "commodity_rows_id_seq", allocationSize = 50)
	private Long id;
	@Getter(AccessLevel.NONE)
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "snapshot_id", nullable = false)
	private MarketSnapshotEntity snapshot;
	@Column(name = "auction_id", nullable = false)
	private long auctionId;
	@Column(name = "item_id", nullable = false)
	private long itemId;
	@Column(nullable = false)
	private long quantity;
	@Column(name = "unit_price_copper", nullable = false)
	private long unitPriceCopper;
	@Column(name = "time_left")
	private String timeLeft;

	CommodityRowEntity(MarketSnapshotEntity snapshot, NormalizedCommodity row) {
		this.snapshot = snapshot;
		this.auctionId = row.auctionId();
		this.itemId = row.itemId();
		this.quantity = row.quantity();
		this.unitPriceCopper = row.unitPriceCopper();
		this.timeLeft = row.timeLeft();
	}
}
