package com.x10.auction_house.market.persistence;

import com.x10.auction_house.market.domain.DiscoveredHouse;
import com.x10.auction_house.market.domain.Region;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "discovered_houses", uniqueConstraints = @UniqueConstraint(
		name = "uq_discovered_house", columnNames = {"region", "ruleset_id", "house_id"}))
public class DiscoveredHouseEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private Region region;

	@Column(name = "ruleset_id", nullable = false)
	private long rulesetId;
	@Column(name = "ruleset_name")
	private String rulesetName;
	@Column(name = "house_id", nullable = false)
	private long houseId;
	@Column(name = "house_name")
	private String houseName;
	private String etag;
	@Column(name = "last_modified_header")
	private String lastModifiedHeader;
	@Column(name = "commodity_etag")
	private String commodityEtag;
	@Column(name = "commodity_last_modified_header")
	private String commodityLastModifiedHeader;
	@Column(name = "source_last_modified_at")
	private Instant sourceLastModifiedAt;
	@Column(name = "last_read_at")
	private Instant lastReadAt;

	protected DiscoveredHouseEntity() {
	}

	public DiscoveredHouseEntity(DiscoveredHouse house) {
		this.region = house.region();
		this.rulesetId = house.rulesetId();
		this.rulesetName = house.rulesetName();
		this.houseId = house.houseId();
		this.houseName = house.houseName();
	}

	public Long getId() { return id; }
	public Region getRegion() { return region; }
	public long getRulesetId() { return rulesetId; }
	public String getRulesetName() { return rulesetName; }
	public long getHouseId() { return houseId; }
	public String getHouseName() { return houseName; }
	public String getEtag() { return etag; }
	public String getLastModifiedHeader() { return lastModifiedHeader; }
	public String getCommodityEtag() { return commodityEtag; }
	public String getCommodityLastModifiedHeader() { return commodityLastModifiedHeader; }
	public Instant getSourceLastModifiedAt() { return sourceLastModifiedAt; }
	public Instant getLastReadAt() { return lastReadAt; }

	public void update(DiscoveredHouse house) {
		this.region = house.region();
		this.rulesetId = house.rulesetId();
		this.rulesetName = house.rulesetName();
		this.houseId = house.houseId();
		this.houseName = house.houseName();
	}

	public void recordRead(Instant fetchedAt, Instant sourceLastModifiedAt) {
		this.lastReadAt = fetchedAt;
		if (sourceLastModifiedAt != null) this.sourceLastModifiedAt = sourceLastModifiedAt;
	}

	public void recordAuctionValidators(String etag, String lastModifiedHeader) {
		if (etag != null) this.etag = etag;
		if (lastModifiedHeader != null) this.lastModifiedHeader = lastModifiedHeader;
	}

	public void recordCommodityValidators(String etag, String lastModifiedHeader) {
		if (etag != null) this.commodityEtag = etag;
		if (lastModifiedHeader != null) this.commodityLastModifiedHeader = lastModifiedHeader;
	}
}
