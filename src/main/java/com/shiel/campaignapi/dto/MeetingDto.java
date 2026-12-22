package com.shiel.campaignapi.dto;

import com.shiel.campaignapi.entity.Meeting;

public class MeetingDto {

	private Long meetingId;
	private String title;
	private String place;
	private String description;
	private String day;
	private String map;
	private String image;
	private Meeting.Category category;

	public MeetingDto() {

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

	public Meeting.Category getCategory() {
		return category;
	}

	public void setCategory(Meeting.Category category) {
		this.category = category;
	}

	
}
