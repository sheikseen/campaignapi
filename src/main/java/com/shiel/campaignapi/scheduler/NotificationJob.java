package com.shiel.campaignapi.scheduler;

import org.quartz.Job;
import org.quartz.JobExecutionContext;

import com.shiel.campaignapi.service.MeetingSchedulerService;
import com.shiel.campaignapi.service.PushNotificationService;

/** Sends the weekly reminder of one Zoom meeting. */
public class NotificationJob implements Job {

	private final PushNotificationService pushNotificationService;

	public NotificationJob(PushNotificationService pushNotificationService) {
		this.pushNotificationService = pushNotificationService;
	}

	@Override
	public void execute(JobExecutionContext context) {
		String place = context.getMergedJobDataMap().getString("place");
		pushNotificationService.sendNotification("Zoom meeting",
				place + " starts in " + MeetingSchedulerService.REMINDER_MINUTES + " minutes.");
	}
}
