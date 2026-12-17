package com.x10.auction_house.market.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class FakeProviderConfiguration {
	@Bean
	@Primary
	public FakeBlizzardProvider fakeBlizzardProvider() {
		return new FakeBlizzardProvider();
	}
}
