package com.shiel.campaignapi.service;

import org.quartz.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.shiel.campaignapi.entity.ZoomMeetings;
import com.shiel.campaignapi.scheduler.NotificationJob;

import java.time.*;
import java.util.Date;
import java.util.TimeZone;

import javax.annotation.PostConstruct;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class MeetingSchedulerService {

	public static final int REMINDER_MINUTES = 15;

	@Autowired
	private Scheduler scheduler;

	/** Off by default, so that a test server does not message real phones. */
	@Value("${ZOOM_REMINDERS_ENABLED:false}")
	private boolean remindersEnabled;

	private static final Logger logger = LoggerFactory.getLogger(MeetingSchedulerService.class);

	// Method to calculate the next meeting time
	public ZonedDateTime getNextMeetingTime(String day, LocalTime time, String timeZone) {

		// Get the current time in the specified time zone
		ZoneId zoneId = ZoneId.of(timeZone);
		ZonedDateTime now = ZonedDateTime.now(zoneId);

		// Get the target day of the week
		int currentDayOfWeek = now.getDayOfWeek().getValue(); // 1=Monday, 7=Sunday
		int targetDayOfWeek = getDayOfWeek(day);

		// Calculate days until the next meeting
		long daysUntilNextMeeting = (targetDayOfWeek - currentDayOfWeek + 7) % 7;
		LocalDate nextMeetingDate = now.toLocalDate().plusDays(daysUntilNextMeeting);

		ZonedDateTime nextMeeting = ZonedDateTime.of(nextMeetingDate, time, zoneId);

		if (now.isAfter(nextMeeting)) {
			nextMeeting = nextMeeting.plusWeeks(1);
		}

		return nextMeeting;
	}

	private int getDayOfWeek(String dayOfWeek) {
		switch (dayOfWeek.toLowerCase()) {
		case "monday":
			return 1;
		case "tuesday":
			return 2;
		case "wednesday":
			return 3;
		case "thursday":
			return 4;
		case "friday":
			return 5;
		case "saturday":
			return 6;
		case "sunday":
			return 7;
		default:
			throw new IllegalArgumentException("Invalid day of the week: " + dayOfWeek);
		}
	}

	/** Sets the weekly reminder to match the meeting, or removes it when the meeting is switched off. */
	public void refreshReminder(ZoomMeetings meeting) {
		Integer meetingId = meeting.getMeetingId();
		try {
			cancelReminder(meetingId);
			if (!remindersEnabled || !meeting.isActive()) {
				return;
			}
			ZonedDateTime reminder = getNextMeetingTime(meeting.getDay(), meeting.getTime(), meeting.getTimeZone())
					.minusMinutes(REMINDER_MINUTES);
			JobDetail job = JobBuilder.newJob(NotificationJob.class)
					.withIdentity("meeting_" + meetingId)
					.usingJobData("place", meeting.getPlace())
					.build();
			// Sunday is 7 in java.time and 1 in Quartz.
			Trigger trigger = TriggerBuilder.newTrigger()
					.withIdentity("trigger_" + meetingId)
					.withSchedule(CronScheduleBuilder
							.weeklyOnDayAndHourAndMinute(reminder.getDayOfWeek().getValue() % 7 + 1, reminder.getHour(),
									reminder.getMinute())
							.inTimeZone(TimeZone.getTimeZone(reminder.getZone())))
					.build();
			Date next = scheduler.scheduleJob(job, trigger);
			logger.info("Next reminder for Zoom meeting {}: {}", meetingId, next.toInstant());
		} catch (SchedulerException | RuntimeException e) {
			// Old meetings can have a day the scheduler does not understand. The meeting itself is saved.
			logger.error("The reminder for Zoom meeting {} could not be set", meetingId, e);
		}
	}

	public void cancelReminder(Integer meetingId) throws SchedulerException {
		scheduler.deleteJob(JobKey.jobKey("meeting_" + meetingId));
	}

	@PostConstruct
    public void startScheduler() {
        try {
            if (!scheduler.isStarted()) {
                scheduler.start();  // 🔹 Force start Quartz
                System.out.println("✅ Quartz Scheduler Started Successfully!");
            }
        } catch (SchedulerException e) {
            e.printStackTrace();
            System.err.println("❌ Failed to start Quartz Scheduler: " + e.getMessage());
        }
    }
}
