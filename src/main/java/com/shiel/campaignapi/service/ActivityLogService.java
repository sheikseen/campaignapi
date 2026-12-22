package com.shiel.campaignapi.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.shiel.campaignapi.config.CurrentUser;
import com.shiel.campaignapi.entity.ActivityLog;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.repository.ActivityLogRepository;

@Service
public class ActivityLogService {
	private static final Logger logger = LoggerFactory.getLogger(ActivityLogService.class);
	private static final int MAX_DETAILS = 255;

	private final ActivityLogRepository activityLogRepository;

	public ActivityLogService(ActivityLogRepository activityLogRepository) {
		this.activityLogRepository = activityLogRepository;
	}

	/** Call it after the change succeeded. Members changing their own booking or profile are not logged. */
	public void record(ActivityLog.Action action, Number recordId, String details) {
		if (!CurrentUser.isStaff()) {
			return;
		}
		try {
			User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
			String text = details != null && details.length() > MAX_DETAILS ? details.substring(0, MAX_DETAILS) : details;
			activityLogRepository.save(new ActivityLog(user.getUserId(), user.getFullName(), action,
					recordId == null ? null : recordId.longValue(), text));
		} catch (Exception e) {
			// The change itself is already saved, so it must not be reported as failed.
			logger.error("Activity {} on record {} was not logged", action, recordId, e);
		}
	}
}
