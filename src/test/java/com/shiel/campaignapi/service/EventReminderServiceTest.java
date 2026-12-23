package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.entity.Booking;
import com.shiel.campaignapi.entity.Booking.BookingStatus;
import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.Event.EventStatus;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.repository.BookingRepository;
import com.shiel.campaignapi.repository.EventRepository;

class EventReminderServiceTest {
	private final EventRepository events = mock(EventRepository.class);
	private final BookingRepository bookings = mock(BookingRepository.class);
	private final PushNotificationService push = mock(PushNotificationService.class);
	private final EventReminderService service = new EventReminderService(events, bookings, push);

	@Test
	void remindsThePeopleWhoBookedAnEventOnThatDayInIndia() {
		Event camp = event(1L, "Youth Camp ", EventStatus.STARTED);
		Event cancelled = event(2L, "Off", EventStatus.CANCELLED);
		// 8 January in India starts at 18:30 on the 7th in UTC.
		when(events.findByStartDateGreaterThanEqualAndStartDateLessThan(Date.from(Instant.parse("2027-01-07T18:30:00Z")),
				Date.from(Instant.parse("2027-01-08T18:30:00Z")))).thenReturn(List.of(camp, cancelled));
		when(bookings.findByEventIdAndBookingStatusIn(any(), eq(List.of(BookingStatus.CONFIRMED, BookingStatus.DEPENDENT))))
				.thenReturn(List.of(bookingOf(7), bookingOf(8)));

		service.remindOf(LocalDate.of(2027, 1, 8));

		verify(push).announceTo(Set.of("7", "8"), "Youth Camp starts tomorrow", "9:00 AM, Munnar");
		verifyNoMoreInteractions(push);
	}

	@Test
	void remindsEveryoneOnceWhenThatIsSwitchedOn() {
		Event prayer = event(1L, "New Year Prayer", EventStatus.CREATED);
		prayer.setReminder(true);
		when(events.findByStartDateGreaterThanEqualAndStartDateLessThan(any(), any())).thenReturn(List.of(prayer));

		service.remindOf(LocalDate.of(2027, 1, 8));

		verify(push).announce("New Year Prayer starts tomorrow", "9:00 AM, Munnar");
		verifyNoMoreInteractions(push);
	}

	@Test
	void refusesTheSwitchWhenTheReminderTimeHasPassed() {
		Event event = event(1L, "Prayer", EventStatus.STARTED);
		when(events.findById("1")).thenReturn(Optional.of(event));
		event.setStartDate(Date.from(Instant.now()));
		assertThrows(ResponseStatusException.class, () -> service.setReminder(1L, true));
		assertFalse(event.isReminder());

		event.setStartDate(Date.from(Instant.now().plus(Duration.ofDays(3))));
		service.setReminder(1L, true);
		assertTrue(event.isReminder());
	}

	private static Event event(Long id, String title, EventStatus status) {
		Event event = new Event();
		event.setEventId(id);
		event.setTitle(title);
		event.setPlace("Munnar");
		event.setStatus(status);
		event.setStartDate(Date.from(Instant.parse("2027-01-08T03:30:00Z")));
		return event;
	}

	private static Booking bookingOf(int userId) {
		User user = new User();
		user.setUserId(userId);
		Booking booking = new Booking();
		booking.setUserId(user);
		return booking;
	}
}
