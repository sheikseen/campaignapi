package com.shiel.campaignapi.entity;

import java.io.Serializable;
import java.time.LocalTime;
import java.util.Date;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "zoom_meetings")
public class ZoomMeetings implements Serializable {
	private static final long serialVersionUID = 1L;
	private static final int DEFAULT_LENGTH = 60;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "meetingid", nullable = false)
	private Integer meetingId;

	@Column(name = "place", nullable = false)
	private String place;

	@Column(name = "description", nullable = true)
	private String description;

	@Column(name = "day", nullable = false)
	private String day;

	@Column(name = "zoomid", nullable = false)
	private String zoomId;

	@Column(name = "zoomlink", nullable = false)
	private String zoomLink;

	@Column(name = "time", nullable = false)
	private LocalTime time;

	@Column(name = "time_zone", nullable = false)
	private String timeZone;

	@Column(name = "district", nullable = true)
	private String district;

	/** Null on meetings from before this column, which count as active. */
	@Column(name = "active")
	private Boolean active;

	/** Whether the app reminds every phone. Null on meetings from before this column, which count as off. */
	@Column(name = "reminder")
	private Boolean reminder;

	/** Whether the app shows it as live while it is on. Null on meetings from before this column, which count as off. */
	@Column(name = "showlive")
	private Boolean showLive;

	/** Null on meetings from before this column. */
	@Column(name = "lengthminutes")
	private Integer lengthMinutes;

	@CreationTimestamp
	@Column(updatable = false, name = "createdat")
	private Date createdAt;

	@UpdateTimestamp
	@Column(name = "updatedat")
	private Date updatedAt;

	public boolean isShowLive() {
		return Boolean.TRUE.equals(showLive);
	}

	public void setShowLive(boolean showLive) {
		this.showLive = showLive;
	}

	public int getLengthMinutes() {
		return lengthMinutes == null ? DEFAULT_LENGTH : lengthMinutes;
	}

	public void setLengthMinutes(int lengthMinutes) {
		this.lengthMinutes = lengthMinutes;
	}

	public boolean isReminder() {
		return Boolean.TRUE.equals(reminder);
	}

	public void setReminder(boolean reminder) {
		this.reminder = reminder;
	}

	public Date getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Date createdAt) {
		this.createdAt = createdAt;
	}

	public Date getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Date updatedAt) {
		this.updatedAt = updatedAt;
	}

	public boolean isActive() {
		return active == null || active;
	}

	public void setActive(boolean active) {
		this.active = active;
	}

	public ZoomMeetings() {

	}

	public Integer getMeetingId() {
		return meetingId;
	}

	public void setMeetingId(Integer meetingId) {
		this.meetingId = meetingId;
	}

	public String getPlace() {
		return place;
	}

	public void setPlace(String place) {
		this.place = place;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getDay() {
		return day;
	}

	public void setDay(String day) {
		this.day = day;
	}

	public String getZoomId() {
		return zoomId;
	}

	public void setZoomId(String zoomId) {
		this.zoomId = zoomId;
	}

	public String getZoomLink() {
		return zoomLink;
	}

	public void setZoomLink(String zoomLink) {
		this.zoomLink = zoomLink;
	}

	public LocalTime getTime() {
		return time;
	}

	public void setTime(LocalTime time) {
		this.time = time;
	}

	
	public String getTimeZone() {
		return timeZone;
	}

	public void setTimeZone(String timeZone) {
		this.timeZone = timeZone;
	}

	public String getDistrict() {
		return district;
	}

	public void setDistrict(String district) {
		this.district = district;
	}


	public ZoomMeetings(Integer meetingId, String place, String description, String day, String zoomId, String zoomLink,
			LocalTime time, String timeZone, String district, Date createdAt, Date updatedAt) {
		super();
		this.meetingId = meetingId;
		this.place = place;
		this.description = description;
		this.day = day;
		this.zoomId = zoomId;
		this.zoomLink = zoomLink;
		this.time = time;
		this.timeZone = timeZone;
		this.district = district;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
	}

}
