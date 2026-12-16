package com.x10.auction_house.market.api;

import com.x10.auction_house.market.service.MarketOperationalState;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

@Component
public class MarketOperationalInfoContributor implements InfoContributor {
	private final MarketOperationalState operationalState;

	public MarketOperationalInfoContributor(MarketOperationalState operationalState) {
		this.operationalState = operationalState;
	}

	@Override
	public void contribute(Info.Builder builder) {
		builder.withDetail("market", operationalState.details());
	}
}
