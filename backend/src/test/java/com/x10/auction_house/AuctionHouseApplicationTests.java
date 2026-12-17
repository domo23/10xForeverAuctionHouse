package com.x10.auction_house;

import org.junit.jupiter.api.Test;
import com.x10.auction_house.market.support.TestPostgres;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
class AuctionHouseApplicationTests {

	@DynamicPropertySource
	static void database(DynamicPropertyRegistry registry) {
		TestPostgres.register(registry);
	}

	@Test
	void contextLoads() {
	}

}