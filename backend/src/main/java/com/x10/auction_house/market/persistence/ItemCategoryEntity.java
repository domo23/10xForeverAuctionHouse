package com.x10.auction_house.market.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "item_categories")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemCategoryEntity {
	@EmbeddedId
	private ItemCategoryId id;

	@Column(length = 64)
	private String label;
}
