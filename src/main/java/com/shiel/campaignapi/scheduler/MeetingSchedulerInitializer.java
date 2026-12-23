package com.shiel.campaignapi.scheduler;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.shiel.campaignapi.repository.ZoomMeetingRepository;
import com.shiel.campaignapi.service.MeetingSchedulerService;

/** Reminders are kept in memory, so they are set again at every start. */
@Component
public class MeetingSchedulerInitializer implements CommandLineRunner {

	private final ZoomMeetingRepository zoomMeetingRepository;
	private final MeetingSchedulerService meetingSchedulerService;

	public MeetingSchedulerInitializer(ZoomMeetingRepository zoomMeetingRepository,
			MeetingSchedulerService meetingSchedulerService) {
		this.zoomMeetingRepository = zoomMeetingRepository;
		this.meetingSchedulerService = meetingSchedulerService;
	}

	@Override
	public void run(String... args) {
		zoomMeetingRepository.findAll().forEach(meetingSchedulerService::refreshReminder);
	}
}
