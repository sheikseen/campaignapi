package com.shiel.campaignapi.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Booking value from Booking.totalAmount, by booking date. This is not money received. */
public record RevenueReportDto(LocalDate from, LocalDate to, String groupBy, BigDecimal totalAmount, long bookings,
		List<Point> points) {

	/** period is yyyy-MM-dd or yyyy-MM. Periods without bookings are left out. */
	public record Point(String period, BigDecimal totalAmount, long bookings) {
	}
}
