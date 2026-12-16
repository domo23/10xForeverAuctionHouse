package com.x10.auction_house.market.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "refresh_attempts")
public class RefreshAttemptEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "house_id", nullable = false)
	private DiscoveredHouseEntity house;
	@Column(name = "started_at", nullable = false)
	private Instant startedAt;
	@Column(name = "completed_at")
	private Instant completedAt;
	@Column(nullable = false, length = 32)
	private String outcome;
	@Column(name = "provider_status")
	private Integer providerStatus;
	@Column(name = "request_id")
	private String requestId;
	@Column(name = "error_code")
	private String errorCode;
	@Column(name = "error_message")
	private String errorMessage;

	protected RefreshAttemptEntity() {
	}

	public RefreshAttemptEntity(DiscoveredHouseEntity house, Instant startedAt) {
		this.house = house;
		this.startedAt = startedAt;
	}

	public void complete(Instant completedAt, String outcome, Integer providerStatus, String requestId,
			String errorCode, String errorMessage) {
		this.completedAt = completedAt;
		this.outcome = outcome;
		this.providerStatus = providerStatus;
		this.requestId = requestId;
		this.errorCode = errorCode;
		this.errorMessage = errorMessage;
	}
}
