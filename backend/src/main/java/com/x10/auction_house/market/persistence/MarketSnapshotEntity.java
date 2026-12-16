package com.x10.auction_house.market.persistence;

import com.x10.auction_house.market.domain.FreshnessStatus;
import com.x10.auction_house.market.domain.MarketSnapshot;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "market_snapshots")
public class MarketSnapshotEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "house_id", nullable = false)
	private DiscoveredHouseEntity house;
	@Column(nullable = false, length = 64)
	private String source;
	@Column(name = "fetched_at", nullable = false)
	private Instant fetchedAt;
	@Column(name = "source_last_modified_at")
	private Instant sourceLastModifiedAt;
	@Column(name = "freshness_seconds")
	private Long freshnessSeconds;
	@Enumerated(EnumType.STRING)
	@Column(name = "freshness_status", nullable = false, length = 16)
	private FreshnessStatus freshnessStatus;

	@OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<AuctionRowEntity> auctions = new ArrayList<>();
	@OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<CommodityRowEntity> commodities = new ArrayList<>();

	protected MarketSnapshotEntity() {
	}

	public MarketSnapshotEntity(DiscoveredHouseEntity house, MarketSnapshot snapshot) {
		this.house = house;
		this.source = snapshot.source();
		this.fetchedAt = snapshot.fetchedAt();
		this.sourceLastModifiedAt = snapshot.sourceLastModifiedAt();
		this.freshnessSeconds = snapshot.freshnessSeconds();
		this.freshnessStatus = snapshot.freshnessStatus();
		snapshot.auctions().forEach(row -> auctions.add(new AuctionRowEntity(this, row)));
		snapshot.commodities().forEach(row -> commodities.add(new CommodityRowEntity(this, row)));
	}

	public Long getId() { return id; }
	public DiscoveredHouseEntity getHouse() { return house; }
	public String getSource() { return source; }
	public Instant getFetchedAt() { return fetchedAt; }
	public Instant getSourceLastModifiedAt() { return sourceLastModifiedAt; }
	public Long getFreshnessSeconds() { return freshnessSeconds; }
	public FreshnessStatus getFreshnessStatus() { return freshnessStatus; }
	public List<AuctionRowEntity> getAuctions() { return List.copyOf(auctions); }
	public List<CommodityRowEntity> getCommodities() { return List.copyOf(commodities); }
}
