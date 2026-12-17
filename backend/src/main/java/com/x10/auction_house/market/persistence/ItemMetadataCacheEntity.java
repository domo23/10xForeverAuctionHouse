package com.x10.auction_house.market.persistence;

import com.x10.auction_house.market.provider.umbral.UmbralItemMetadata;
import com.x10.auction_house.market.provider.umbral.UmbralAttribution;
import com.x10.auction_house.market.provider.umbral.UmbralItemKey;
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
import java.util.Map;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "item_metadata_cache", uniqueConstraints = @UniqueConstraint(
		name = "uq_item_metadata_cache", columnNames = {"region", "item_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemMetadataCacheEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@Column(nullable = false, length = 16)
	private String region;
	@Column(name = "item_id", nullable = false)
	private long itemId;
	private String name;
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private Map<String, Object> properties;
	@Column(nullable = false)
	private boolean resolved;
	@Column(name = "provider_note")
	private String providerNote;
	@Column(name = "attribution_text")
	private String attributionText;
	@Column(name = "attribution_url")
	private String attributionUrl;
	@Column(name = "item_url")
	private String itemUrl;
	@Column(name = "fetched_at", nullable = false)
	private Instant fetchedAt;

	public ItemMetadataCacheEntity(UmbralItemMetadata metadata, Instant fetchedAt) {
		this.region = metadata.key().region().value();
		this.itemId = metadata.key().itemId();
		this.name = metadata.name();
		this.properties = metadata.baseProperties();
		this.resolved = metadata.resolved();
		this.providerNote = metadata.providerNote();
		this.attributionText = metadata.attribution() == null ? null : metadata.attribution().text();
		this.attributionUrl = metadata.attribution() == null ? null : metadata.attribution().url();
		this.itemUrl = metadata.attribution() == null ? null : metadata.attribution().itemUrl(itemId);
		this.fetchedAt = fetchedAt;
	}

	public UmbralItemMetadata toMetadata() {
		return new UmbralItemMetadata(new UmbralItemKey(com.x10.auction_house.market.domain.Region.valueOf(region.toUpperCase()),
				itemId), name, properties, resolved, providerNote,
				new UmbralAttribution(attributionText, attributionUrl,
						itemUrl == null ? "" : itemUrl.replace(Long.toString(itemId), "{id}")));
	}
}
