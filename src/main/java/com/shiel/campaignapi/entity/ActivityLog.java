package com.shiel.campaignapi.entity;

import java.time.LocalDateTime;

import com.shiel.campaignapi.config.IndiaTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** What staff changed. The name is stored too, so an entry stays readable when the account changes. */
@Entity
@Table(name = "activity_log")
public class ActivityLog {

	/** Stored as text, because a database enum column would refuse actions added later. */
	public enum Action {
		EVENT_ADDED, EVENT_UPDATED, EVENT_DELETED, BOOKING_STATUS_CHANGED, BOOKING_CANCELLED, BOOKING_RESTORED,
		BOOKING_CHECKED_IN, BOOKING_CHECK_IN_UNDONE, BOOKING_PAYMENT_CHANGED, BOOKING_ADDED, BOOKING_ROOM_CHANGED,
		BOOKING_FAMILY_CHANGED, USER_ADDED, USER_FOLLOWED_UP, USER_UPDATED, USER_ROLE_CHANGED, USER_PASSWORD_RESET, USER_DEACTIVATED, BOOK_ADDED,
		BOOK_UPDATED, BOOK_DELETED, MEETING_ADDED, MEETING_UPDATED, MEETING_DELETED, MEETING_ATTENDANCE_SAVED, MEETING_ATTENDANCE_DELETED,
		MEETING_PERSON_ADDED, MEETING_PERSON_UPDATED, MEETING_PERSON_JOINED, ZOOM_ADDED, ZOOM_UPDATED,
		ZOOM_DELETED, ZOOM_SWITCHED_ON, ZOOM_SWITCHED_OFF, SOCIAL_LINK_ADDED, SOCIAL_LINK_UPDATED,
		SOCIAL_LINK_DELETED, VIDEO_ADDED, VIDEO_UPDATED, VIDEO_DELETED, VIDEO_PLAYLIST_ADDED, VIDEO_PLAYLIST_UPDATED,
		VIDEO_PLAYLIST_DELETED, VIDEO_CHANNEL_ADDED, VIDEO_CHANNEL_UPDATED, VIDEO_CHANNEL_DELETED,
		ARTICLE_UPDATED, PRAYER_APPROVED, PRAYER_REJECTED, PRAYER_UPDATED, PRAYER_THANKS_APPROVED, PRAYER_KEPT,
		PRAYER_EMERGENCY_ON, PRAYER_EMERGENCY_OFF, PRAYER_DELETED, QUESTION_ANSWERED, QUESTION_DELETED
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "activityid", nullable = false)
	private Long activityId;

	@Column(name = "userid", nullable = false)
	private Integer userId;

	@Column(name = "username", nullable = false)
	private String userName;

	@Column(name = "action", nullable = false, length = 50)
	private String action;

	@Column(name = "recordid")
	private Long recordId;

	@Column(name = "details")
	private String details;

	@Column(name = "createdat", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	protected ActivityLog() {
	}

	public ActivityLog(Integer userId, String userName, Action action, Long recordId, String details) {
		this.userId = userId;
		this.userName = userName;
		this.action = action.name();
		this.recordId = recordId;
		this.details = details;
		this.createdAt = IndiaTime.now();
	}

	public Long getActivityId() {
		return activityId;
	}

	public Integer getUserId() {
		return userId;
	}

	public String getUserName() {
		return userName;
	}

	public String getAction() {
		return action;
	}

	public Long getRecordId() {
		return recordId;
	}

	public String getDetails() {
		return details;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}
}
