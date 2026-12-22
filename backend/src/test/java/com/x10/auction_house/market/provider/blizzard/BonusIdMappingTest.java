package com.x10.auction_house.market.provider.blizzard;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class BonusIdMappingTest {

	@Test
	void singleBonusIsUsedAsIs() {
		assertEquals(13029, HttpBlizzardAuctionProvider.bonusIdOf(1, List.of(13029L)));
	}

	@Test
	void missingOrEmptyBonusIsZero() {
		assertEquals(0, HttpBlizzardAuctionProvider.bonusIdOf(1, List.of()));
		assertEquals(0, HttpBlizzardAuctionProvider.bonusIdOf(1, null));
	}

	@Test
	void multipleBonusesTakeTheFirst() {
		assertEquals(1, HttpBlizzardAuctionProvider.bonusIdOf(1, List.of(1L, 2L)));
	}
}
