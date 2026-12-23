package com.shiel.campaignapi.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

import com.shiel.campaignapi.entity.Attendee.ReceivedVia;
import com.shiel.campaignapi.entity.Booking;

/** Counts are people, not bookings. */
public record AttendanceDto(Long eventId, String title, String place, Date startDate, Date endDate, int booked,
		int checkedIn, int notCheckedIn, List<Participant> participants) {

	/**
	 * dependentId is null and relation is SELF for the person who booked. amount is the camp fee for this person.
	 * checkedInBy and received are null when not recorded, or when a manager looks at someone else's check-in.
	 */
	public record Participant(Long bookingId, String bookingNo, Long dependentId, String name, String phone,
			String place, Integer age, String gender, String relation, Booking.BookingStatus bookingStatus,
			LocalDateTime checkedInAt, BigDecimal amount, Integer checkedInBy, String checkedInByName,
			BigDecimal received, ReceivedVia receivedVia, boolean firstCamp, boolean needsRoom) {
	}
}
