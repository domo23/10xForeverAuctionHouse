package com.x10.auction_house.market.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "stat_types")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StatTypeEntity {
	@Id
	private short id;

	@Column(nullable = false, unique = true, length = 48)
	private String code;

	@Column(nullable = false, length = 64)
	private String label;
}
