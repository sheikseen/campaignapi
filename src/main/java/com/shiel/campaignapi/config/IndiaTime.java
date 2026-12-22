package com.shiel.campaignapi.config;

import java.time.LocalDateTime;
import java.time.ZoneId;

/** The server clock is UTC, but staff and members read these times as India time. */
public final class IndiaTime {

	private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

	private IndiaTime() {
	}

	public static LocalDateTime now() {
		return LocalDateTime.now(INDIA);
	}
}
