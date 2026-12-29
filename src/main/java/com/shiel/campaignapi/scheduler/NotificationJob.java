package com.shiel.campaignapi.scheduler;

import org.quartz.Job;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;

import com.shiel.campaignapi.service.MeetingSchedulerService;
import com.shiel.campaignapi.service.PushNotificationService;

/** Sends the weekly messages of one Zoom meeting: shortly before, and when it starts. A tap opens Zoom. */
public class NotificationJob implements Job {

	/** Set on the trigger that fires when the meeting starts. */
	public static final String LIVE = "live";

	private final PushNotificationService pushNotificationService;

	public NotificationJob(PushNotificationService pushNotificationService) {
		this.pushNotificationService = pushNotificationService;
	}

	@Override
	public void execute(JobExecutionContext context) {
		JobDataMap meeting = context.getMergedJobDataMap();
		String place = meeting.getString("place").trim();
		String link = meeting.getString("link");
		if (meeting.containsKey(LIVE)) {
			// The red circle emoji.
			pushNotificationService.announce("\uD83D\uDD34 " + place + " is live", "Tap to join live now", link,
					meeting.getInt("minutes"));
		} else {
			pushNotificationService.announce("Zoom meeting",
					place + " starts in " + MeetingSchedulerService.REMINDER_MINUTES + " minutes.", link,
					MeetingSchedulerService.REMINDER_MINUTES);
		}
	}
}
