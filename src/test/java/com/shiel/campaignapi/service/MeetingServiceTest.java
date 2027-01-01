package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.entity.Meeting;
import com.shiel.campaignapi.repository.MeetingAttendanceRepository;
import com.shiel.campaignapi.repository.MeetingRepository;
import com.shiel.campaignapi.repository.MeetingVisitRepository;

class MeetingServiceTest {
	private final MeetingRepository meetings = mock(MeetingRepository.class);
	private final PushNotificationService push = mock(PushNotificationService.class);
	private final MeetingAttendanceRepository attendance = mock(MeetingAttendanceRepository.class);
	private final MeetingService service = new MeetingService(meetings, push, attendance,
			mock(MeetingVisitRepository.class));

	/** The same cases as in the dashboard's utils.test.ts. */
	@Test
	void readsTheWeekdayAndWeekOfMonth() {
		assertTrue(MeetingService.meetsOn("Every 1st Saturday", LocalDate.of(2026, 12, 5)));
		assertFalse(MeetingService.meetsOn("Every 1st Saturday", LocalDate.of(2026, 12, 12)));
		assertTrue(MeetingService.meetsOn("2nd and 4th Friday", LocalDate.of(2026, 12, 25)));
		assertTrue(MeetingService.meetsOn("Every last Sunday", LocalDate.of(2026, 12, 27)));
		assertFalse(MeetingService.meetsOn("Every last Sunday", LocalDate.of(2026, 12, 20)));
		assertTrue(MeetingService.meetsOn("tuesday", LocalDate.of(2026, 12, 22)));
		assertTrue(MeetingService.meetsOn("Daily", LocalDate.of(2026, 12, 23)));
		assertFalse(MeetingService.meetsOn("To be announced", LocalDate.of(2026, 12, 22)));
	}

	@Test
	void remindsOnlyOfSwitchedOnMeetingsOnThatDate() {
		when(meetings.findAll()).thenReturn(List.of(meeting("Angamaly ", "Every 1st Saturday", true),
				meeting("Kollam", "Every 2nd Saturday", true), meeting("Off", "Every 1st Saturday", false)));

		service.remindOf(LocalDate.of(2026, 12, 5));

		verify(push).announce("Angamaly meeting tomorrow", "Hall\nStarts at 9 Am");
		verifyNoMoreInteractions(push);
	}

	@Test
	void refusesAReminderWithoutAReadableDay() {
		Meeting monthly = meeting("Arms", "Every Month", false);
		when(meetings.findById("1")).thenReturn(Optional.of(monthly));
		assertThrows(ResponseStatusException.class, () -> service.setReminder(1L, true));
		assertFalse(monthly.isReminder());

		monthly.setDay("Every 5th Saturday");
		service.setReminder(1L, true);
		assertTrue(monthly.isReminder());
	}

	private static Meeting meeting(String title, String day, boolean reminder) {
		Meeting meeting = new Meeting();
		meeting.setTitle(title);
		meeting.setPlace("Hall");
		meeting.setDescription("Starts at 9 Am");
		meeting.setDay(day);
		meeting.setReminder(reminder);
		return meeting;
	}
}
