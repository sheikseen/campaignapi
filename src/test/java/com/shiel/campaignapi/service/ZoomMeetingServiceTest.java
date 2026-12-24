package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.shiel.campaignapi.dto.LiveMeeting;
import com.shiel.campaignapi.dto.ZoomMeetingDto;
import com.shiel.campaignapi.entity.ZoomMeetings;
import com.shiel.campaignapi.repository.ZoomMeetingRepository;

class ZoomMeetingServiceTest {
	private final ZoomMeetingRepository repository = mock(ZoomMeetingRepository.class);
	private final ZoomMeetingService service = new ZoomMeetingService(repository, mock(MeetingSchedulerService.class));

	private static ZoomMeetings meeting(String day, String time, String zone, boolean showLive) {
		ZoomMeetings meeting = new ZoomMeetings(1, "Place", null, day, "1", "https://zoom.us/j/1",
				LocalTime.parse(time), zone, null, null, null);
		meeting.setShowLive(showLive);
		return meeting;
	}

	private List<LiveMeeting> at(String now, ZoomMeetings... meetings) {
		when(repository.findAll()).thenReturn(List.of(meetings));
		return service.findLiveMeetings(Instant.parse(now));
	}

	@Test
	void countsFromTheServersTimeInTheZoneOfTheMeeting() {
		// Sunday 20:30 in India is 15:00 UTC.
		ZoomMeetings sunday = meeting("Sunday", "20:30", "Asia/Kolkata", true);
		LiveMeeting before = at("2026-12-27T14:50:00Z", sunday).get(0);
		assertEquals(600, before.startsInSeconds());
		assertEquals(600 + 3600, before.endsInSeconds());
		assertEquals(Instant.parse("2026-12-27T15:00:00Z"), before.startsAt());
		assertEquals(-1800, at("2026-12-27T15:30:00Z", sunday).get(0).startsInSeconds());
		// Over: the next one is in a week, which is too far ahead.
		assertTrue(at("2026-12-27T16:00:00Z", sunday).isEmpty());
	}

	@Test
	void aMeetingStaysOnAfterMidnight() {
		ZoomMeetings late = meeting("saturday", "23:30", "Asia/Kolkata", true);
		late.setLengthMinutes(90);
		// 00:45 on Sunday in India.
		LiveMeeting live = at("2026-12-26T19:15:00Z", late).get(0);
		assertEquals(-75 * 60, live.startsInSeconds());
		assertEquals(15 * 60, live.endsInSeconds());
	}

	@Test
	void leavesOutMeetingsThatAreNotChosenOffOrBroken() {
		ZoomMeetings off = meeting("Sunday", "20:30", "Asia/Kolkata", true);
		off.setActive(false);
		assertTrue(at("2026-12-27T15:10:00Z", off, meeting("Sunday", "20:30", "Asia/Kolkata", false),
				meeting("Every day", "20:30", "Asia/Kolkata", true), meeting("Sunday", "20:30", "Nowhere", true))
				.isEmpty());
	}

	@Test
	void refusesAnImpossibleLength() {
		ZoomMeetingDto dto = new ZoomMeetingDto();
		dto.setLengthMinutes(0);
		assertThrows(IllegalArgumentException.class, () -> service.saveMeeting(dto));
		assertThrows(IllegalArgumentException.class, () -> service.updateMeeting(dto));
	}
}
