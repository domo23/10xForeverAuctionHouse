package com.x10.auction_house.market.persistence;

import com.x10.auction_house.market.domain.NormalizedAuction;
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
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "auction_rows")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuctionRowEntity {
	@Getter(AccessLevel.NONE)
	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "auction_rows_seq")
	@SequenceGenerator(name = "auction_rows_seq", sequenceName = "auction_rows_id_seq", allocationSize = 50)
	private Long id;
	@Getter(AccessLevel.NONE)
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "snapshot_id", nullable = false)
	private MarketSnapshotEntity snapshot;
	@Column(name = "auction_id", nullable = false)
	private long auctionId;
	@Column(name = "item_id", nullable = false)
	private long itemId;
	@Column(name = "variant_key")
	private String variantKey;
	@Column(nullable = false)
	private long quantity;
	@Column(name = "buyout_copper")
	private Long buyoutCopper;
	@Column(name = "bid_copper")
	private Long bidCopper;
	@Column(name = "time_left")
	private String timeLeft;
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "bonus_lists", nullable = false, columnDefinition = "jsonb")
	private List<Long> bonusLists;

	AuctionRowEntity(MarketSnapshotEntity snapshot, NormalizedAuction row) {
		this.snapshot = snapshot;
		this.auctionId = row.auctionId();
		this.itemId = row.itemId();
		this.variantKey = row.variantKey();
		this.quantity = row.quantity();
		this.buyoutCopper = row.buyoutCopper();
		this.bidCopper = row.bidCopper();
		this.timeLeft = row.timeLeft();
		this.bonusLists = row.bonusLists();
	}

	public List<Long> getBonusLists() { return bonusLists == null ? List.of() : List.copyOf(bonusLists); }
}
