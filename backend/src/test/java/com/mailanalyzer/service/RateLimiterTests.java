package com.mailanalyzer.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterTests {

	private Instant now = Instant.parse("2026-01-01T00:00:00Z");

	private final RateLimiter limiter = new RateLimiter(2, Duration.ofMinutes(1), new Clock() {
		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}
	});

	@Test
	void countsPerKeyAndStartsOverAfterTheWindow() {
		assertTrue(limiter.tryAcquire("a"));
		assertTrue(limiter.tryAcquire("a"));
		assertFalse(limiter.tryAcquire("a"));
		assertTrue(limiter.tryAcquire("b"));

		now = now.plusSeconds(60);
		assertTrue(limiter.tryAcquire("a"));
	}
}
