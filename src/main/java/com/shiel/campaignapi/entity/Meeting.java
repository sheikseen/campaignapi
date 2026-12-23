 package com.shiel.campaignapi.entity;

import java.io.Serializable;
import java.util.Date;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;


import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Table(name = "meeting")
@Entity
public class Meeting implements Serializable {
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "meetingid", nullable = false)
	private Long meetingId;

	@Column(name = "title", nullable = false)
	private String title;

	@Column(name = "place", nullable = false)
	private String place;

	@Column(name = "description", nullable = false)
	private String description;

	@Column(name = "day", nullable = false)
	private String day;

	@Column(name = "map")
	private String map;

	@Column(name = "category", nullable = true)
	private Category category;
	
	@Column(name = "image")
	private String image;

	/** Whether the app reminds every phone. Null on meetings from before this column, which count as off. */
	@Column(name = "reminder")
	private Boolean reminder;

	@CreationTimestamp
	@Column(updatable = false, name = "createdat")
	private Date createdAt;

	@UpdateTimestamp
	@Column(name = "updatedat")
	private Date updatedAt;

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

	public Long getMeetingId() {
		return meetingId;
	}

	public void setMeetingId(Long meetingId) {
		this.meetingId = meetingId;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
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

	public String getMap() {
		return map;
	}

	public void setMap(String map) {
		this.map = map;
	}

	public String getImage() {
		return image;
	}

	public void setImage(String image) {
		this.image = image;
	}
	
	

	public Category getCategory() {
		return category;
	}

	public void setCategory(Category category) {
		this.category = category;
	}

	

	public Meeting(Long meetingId, String title, String place, String description, String day, String map,
			Category category, String image, Date createdAt, Date updatedAt) {
		super();
		this.meetingId = meetingId;
		this.title = title;
		this.place = place;
		this.description = description;
		this.day = day;
		this.map = map;
		this.category = category;
		this.image = image;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
	}

	public Meeting() {
	}

	public enum Category{
		SHIEL,
		LEADERS,
		OTHERS
		
	}
	
}
