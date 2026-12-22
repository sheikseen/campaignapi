package com.shiel.campaignapi.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Date;

import org.junit.jupiter.api.Test;

import com.shiel.campaignapi.dto.EventDto.Availability;
import com.shiel.campaignapi.entity.Event.EventStatus;

class EventDtoTest {

	private static Availability availability(EventStatus status, int booked, long endsIn) {
		EventDto event = new EventDto();
		event.setStatus(status);
		event.setSeats(10);
		event.setSeatsBooked(booked);
		event.setEndDate(new Date(System.currentTimeMillis() + endsIn));
		return event.getAvailability();
	}

	@Test
	void availabilityFollowsStatusSeatsAndDate() {
		assertEquals(Availability.OPEN, availability(EventStatus.STARTED, 9, 60_000));
		assertEquals(Availability.UPCOMING, availability(EventStatus.CREATED, 0, 60_000));
		assertEquals(Availability.FULL, availability(EventStatus.STARTED, 10, 60_000));
		assertEquals(Availability.CLOSED, availability(EventStatus.STARTED, 0, -60_000));
		assertEquals(Availability.CLOSED, availability(EventStatus.CANCELLED, 10, 60_000));
		assertEquals(Availability.CLOSED, availability(EventStatus.COMPLETED, 0, 60_000));
	}
}
