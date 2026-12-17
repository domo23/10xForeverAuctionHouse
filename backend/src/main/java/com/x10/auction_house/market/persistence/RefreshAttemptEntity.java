package com.x10.auction_house.market.persistence;

import com.x10.auction_house.market.domain.RefreshOutcome;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "refresh_attempts")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshAttemptEntity {
	private static final int MAX_ERROR_MESSAGE = 200;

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
	@Getter(AccessLevel.PACKAGE)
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

	public RefreshAttemptEntity(DiscoveredHouseEntity house, Instant startedAt) {
		this.house = house;
		this.startedAt = startedAt;
		// IDENTITY inserts can happen during save(), before the terminal result is known.
		this.outcome = RefreshOutcome.FAILED.name();
	}

	public void complete(Instant completedAt, RefreshOutcome outcome, Integer providerStatus, String requestId,
			String errorCode, String errorMessage) {
		this.completedAt = completedAt;
		this.outcome = outcome.name();
		this.providerStatus = providerStatus;
		this.requestId = requestId;
		this.errorCode = errorCode;
		this.errorMessage = truncate(errorMessage);
	}

	private static String truncate(String message) {
		return message == null || message.length() <= MAX_ERROR_MESSAGE ? message : message.substring(0, MAX_ERROR_MESSAGE);
	}
}
