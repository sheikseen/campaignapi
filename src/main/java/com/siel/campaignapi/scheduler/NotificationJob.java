package com.siel.campaignapi.scheduler;

import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.springframework.stereotype.Component;


@Component
public class NotificationJob implements Job {

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        System.out.println("🔹 [Quartz] Job Executing...");

        String meetingTitle = context.getJobDetail().getJobDataMap().getString("place");
        System.out.println("🔹 [Quartz] Executing job for Meeting: " + meetingTitle);

        String message = "Your scheduled meeting at " + meetingTitle + " has started!";
        
        // Simulate sending push notification (you can call pushNotificationService)
        System.out.println("✅ [Quartz] Push notification sent for Meeting: " + meetingTitle);
    }
}
