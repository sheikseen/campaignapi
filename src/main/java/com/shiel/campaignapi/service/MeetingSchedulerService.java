package com.shiel.campaignapi.service;

import org.quartz.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.siel.campaignapi.scheduler.NotificationJob;

import java.time.*;
import java.util.Date;

import javax.annotation.PostConstruct;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class MeetingSchedulerService {

	@Autowired
	private Scheduler scheduler;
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

	// Method to schedule notifications
	public void scheduleMeetingNotification(Integer meetingId, String place, ZonedDateTime nextMeetingTime)
			throws SchedulerException {
		ZonedDateTime utcTime = nextMeetingTime.withZoneSameInstant(ZoneId.of("UTC"));
		
		logger.info("🔹 Scheduling notification for Meeting ID: {}, Place: {}, Time: {}", meetingId, place, utcTime);
		
		System.out.println("🔹 Current UTC Time: " + ZonedDateTime.now(ZoneId.of("UTC")));
		System.out.println("🔹 Job Trigger Time: " + utcTime);

		if (utcTime.isBefore(ZonedDateTime.now(ZoneId.of("UTC")))) {
		    System.err.println("❌ Job trigger time is in the past! Quartz will ignore this job.");
		}

		JobDetail jobDetail = JobBuilder.newJob(NotificationJob.class)
				.withIdentity("meeting_" + meetingId)
				.usingJobData("place", place)
				.build();

		Trigger trigger = TriggerBuilder.newTrigger()
				.withIdentity("trigger_" + meetingId)
				  .startAt(Date.from(utcTime.toInstant()))
				.withSchedule(SimpleScheduleBuilder.simpleSchedule()
						.withMisfireHandlingInstructionFireNow())
				.build();

		scheduler.scheduleJob(jobDetail, trigger);
		logger.info("✅ Quartz job scheduled successfully for Meeting ID: {}", meetingId);
	}
	
	public void cancelMeetingNotification(Integer meetingId) throws SchedulerException {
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
