package com.x10.auction_house.market.service;

import java.time.Duration;

@FunctionalInterface
interface Sleeper {
	void sleep(Duration duration) throws InterruptedException;
}
