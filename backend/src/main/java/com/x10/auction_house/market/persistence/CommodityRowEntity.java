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
import jakarta.persistence.Table;

@Entity
@Table(name = "commodity_rows")
public class CommodityRowEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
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

	protected CommodityRowEntity() {
	}

	CommodityRowEntity(MarketSnapshotEntity snapshot, NormalizedCommodity row) {
		this.snapshot = snapshot;
		this.auctionId = row.auctionId();
		this.itemId = row.itemId();
		this.quantity = row.quantity();
		this.unitPriceCopper = row.unitPriceCopper();
		this.timeLeft = row.timeLeft();
	}

	public long getAuctionId() { return auctionId; }
	public long getItemId() { return itemId; }
	public long getQuantity() { return quantity; }
	public long getUnitPriceCopper() { return unitPriceCopper; }
	public String getTimeLeft() { return timeLeft; }
}
