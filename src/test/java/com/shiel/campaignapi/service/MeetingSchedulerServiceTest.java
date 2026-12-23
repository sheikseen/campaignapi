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
import org.springframework.core.env.MapPropertySource;
import org.springframework.boot.autoconfigure.quartz.QuartzAutoConfiguration;

import com.shiel.campaignapi.entity.ZoomMeetings;

/** Uses the same Quartz setup as the app, with a mocked sender. */
class MeetingSchedulerServiceTest {
	private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
	private final PushNotificationService push = mock(PushNotificationService.class);
	private AnnotationConfigApplicationContext context;

	@BeforeEach
	void start() {
		start(true);
	}

	private void start(boolean enabled) {
		context = new AnnotationConfigApplicationContext();
		context.getEnvironment().getPropertySources()
				.addFirst(new MapPropertySource("test", java.util.Map.of("ZOOM_REMINDERS_ENABLED", enabled)));
		context.registerBean(PushNotificationService.class, () -> push);
		context.register(org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration.class,
				QuartzAutoConfiguration.class, MeetingSchedulerService.class);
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
	}

	@Test
	void anUnknownDayIsLoggedAndNotThrown() throws Exception {
		refresh(meeting("Every Sunday", LocalTime.of(19, 30)));
		assertNull(trigger());
	}

	@Test
	void staysQuietUnlessSwitchedOn() throws Exception {
		context.close();
		start(false);
		refresh(meeting("Sunday", LocalTime.of(19, 30)));
		assertNull(trigger());
	}

	@Test
	void theJobReallySends() throws Exception {
		refresh(meeting("Sunday", LocalTime.of(19, 30)));
		scheduler().triggerJob(JobKey.jobKey("meeting_1"));
		verify(push, timeout(5000)).sendNotification("Zoom meeting", "Kottayam starts in 15 minutes.");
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
		return meeting;
	}
}
