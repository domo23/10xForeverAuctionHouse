package com.x10.auction_house.market.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class MarketApiExceptionHandler {
	@ExceptionHandler(MarketQueryException.class)
	ResponseEntity<MarketErrorResponse> handleMarketQuery(MarketQueryException exception, HttpServletRequest request) {
		return ResponseEntity.status(exception.code().equals("UPSTREAM_UNAVAILABLE")
				? HttpStatus.BAD_GATEWAY : HttpStatus.BAD_REQUEST)
				.body(error(exception, request));
	}

	@ExceptionHandler({
			ConstraintViolationException.class,
			MissingServletRequestParameterException.class,
			MethodArgumentTypeMismatchException.class})
	ResponseEntity<MarketErrorResponse> handleValidation(Exception exception, HttpServletRequest request) {
		return ResponseEntity.badRequest().body(new MarketErrorResponse(
				"INVALID_QUERY", "region, rulesetId, and houseId are required and must be valid", false,
				null, requestId(request)));
	}

	private static MarketErrorResponse error(MarketQueryException exception, HttpServletRequest request) {
		return new MarketErrorResponse(exception.code(), exception.getMessage(), exception.retryable(),
				exception.providerStatus(), requestId(request));
	}

	private static String requestId(HttpServletRequest request) {
		String requestId = request.getHeader("X-Request-Id");
		return requestId == null || requestId.isBlank() ? UUID.randomUUID().toString() : requestId;
	}
}
