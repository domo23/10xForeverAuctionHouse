package com.x10.auction_house.market.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EqualsAndHashCode
public class ItemCategoryId implements Serializable {
	@Column(name = "item_class", nullable = false)
	private short itemClass;
	@Column(name = "item_subclass", nullable = false)
	private short itemSubclass;
	@Column(name = "inventory_type", nullable = false)
	private short inventoryType;
}
