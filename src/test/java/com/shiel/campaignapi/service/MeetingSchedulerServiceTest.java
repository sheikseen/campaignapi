package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Date;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.Trigger;
import org.quartz.TriggerKey;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.boot.autoconfigure.quartz.QuartzAutoConfiguration;

import com.shiel.campaignapi.entity.ZoomMeetings;

/** Uses the same Quartz setup as the app, with a mocked sender. */
class MeetingSchedulerServiceTest {
	private static final String LINK = "https://us06web.zoom.us/j/1";
	private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
	private final PushNotificationService push = mock(PushNotificationService.class);
	private AnnotationConfigApplicationContext context;

	@BeforeEach
	void start() {
		context = new AnnotationConfigApplicationContext();
		context.registerBean(PushNotificationService.class, () -> push);
		context.register(QuartzAutoConfiguration.class, MeetingSchedulerService.class);
		context.refresh();
	}

	@AfterEach
	void stop() {
		context.close();
	}

	@Test
	void remindsEveryWeekAQuarterBefore() throws Exception {
		refresh(meeting("Sunday", LocalTime.of(19, 30)));
		ZonedDateTime first = at(trigger().getNextFireTime());
		assertEquals(DayOfWeek.SUNDAY, first.getDayOfWeek());
		assertEquals(LocalTime.of(19, 15), first.toLocalTime());
		assertEquals(first.plusWeeks(1), at(trigger().getFireTimeAfter(trigger().getNextFireTime())));
	}

	@Test
	void aMeetingJustAfterMidnightIsRemindedTheDayBefore() throws Exception {
		refresh(meeting("Monday", LocalTime.of(0, 5)));
		ZonedDateTime first = at(trigger().getNextFireTime());
		assertEquals(DayOfWeek.SUNDAY, first.getDayOfWeek());
		assertEquals(LocalTime.of(23, 50), first.toLocalTime());
	}

	@Test
	void followsEditsAndTheSwitch() throws Exception {
		ZoomMeetings meeting = meeting("Sunday", LocalTime.of(19, 30));
		refresh(meeting);
		meeting.setDay("Friday");
		refresh(meeting);
		assertEquals(DayOfWeek.FRIDAY, at(trigger().getNextFireTime()).getDayOfWeek());
		meeting.setActive(false);
		refresh(meeting);
		assertNull(trigger());
		assertNull(scheduler().getTrigger(TriggerKey.triggerKey("live_1")));
	}

	@Test
	void anUnknownDayIsLoggedAndNotThrown() throws Exception {
		refresh(meeting("Every Sunday", LocalTime.of(19, 30)));
		assertNull(trigger());
	}

	@Test
	void staysQuietUntilTheReminderIsSwitchedOn() throws Exception {
		ZoomMeetings meeting = meeting("Sunday", LocalTime.of(19, 30));
		meeting.setReminder(false);
		refresh(meeting);
		assertNull(trigger());
	}

	@Test
	void theJobReallySends() throws Exception {
		refresh(meeting("Sunday", LocalTime.of(19, 30)));
		scheduler().triggerJob(JobKey.jobKey("meeting_1"));
		verify(push, timeout(5000)).announce("Zoom meeting", "Kottayam starts in 15 minutes.", LINK, 15);
	}

	@Test
	void saysWhenTheMeetingIsLive() throws Exception {
		refresh(meeting("Sunday", LocalTime.of(19, 30)));
		Trigger live = scheduler().getTrigger(TriggerKey.triggerKey("live_1"));
		assertEquals(DayOfWeek.SUNDAY, at(live.getNextFireTime()).getDayOfWeek());
		assertEquals(LocalTime.of(19, 30), at(live.getNextFireTime()).toLocalTime());

		scheduler().triggerJob(JobKey.jobKey("meeting_1"), live.getJobDataMap());
		verify(push, timeout(5000)).announce("\uD83D\uDD34 Kottayam is live", "Tap to join live now", LINK, 90);
	}

	private void refresh(ZoomMeetings meeting) {
		context.getBean(MeetingSchedulerService.class).refreshReminder(meeting);
	}

	private Scheduler scheduler() {
		return context.getBean(Scheduler.class);
	}

	private Trigger trigger() throws Exception {
		return scheduler().getTrigger(TriggerKey.triggerKey("trigger_1"));
	}

	private static ZonedDateTime at(Date date) {
		return date.toInstant().atZone(INDIA);
	}

	private static ZoomMeetings meeting(String day, LocalTime time) {
		ZoomMeetings meeting = new ZoomMeetings();
		meeting.setMeetingId(1);
		meeting.setPlace("Kottayam");
		meeting.setDay(day);
		meeting.setTime(time);
		meeting.setTimeZone(INDIA.getId());
		meeting.setZoomLink(LINK);
		meeting.setLengthMinutes(90);
		meeting.setReminder(true);
		return meeting;
	}
}
