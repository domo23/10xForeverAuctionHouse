package com.x10.auction_house.market.provider.blizzard;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class BonusIdMappingTest {

	@Test
	void singleBonusIsUsedAsIs() {
		assertEquals(13029, HttpBlizzardAuctionProvider.bonusIdOf(List.of(13029L)));
	}

	@Test
	void missingOrEmptyBonusIsZero() {
		assertEquals(0, HttpBlizzardAuctionProvider.bonusIdOf(List.of()));
		assertEquals(0, HttpBlizzardAuctionProvider.bonusIdOf(null));
	}

	@Test
	void multipleBonusesTakeTheFirst() {
		assertEquals(1, HttpBlizzardAuctionProvider.bonusIdOf(List.of(1L, 2L)));
	}

	@Test
	void unusableFirstBonusIsZeroInsteadOfFailing() {
		assertEquals(0, HttpBlizzardAuctionProvider.bonusIdOf(List.of(Integer.MAX_VALUE + 1L)));
		assertEquals(0, HttpBlizzardAuctionProvider.bonusIdOf(Arrays.asList((Long) null)));
	}
}
