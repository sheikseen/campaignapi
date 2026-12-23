package com.shiel.campaignapi.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.shiel.campaignapi.entity.Event;

import jakarta.validation.constraints.Digits;

public class EventDto implements Serializable {
 static final long serialVersionUID = 1L;
	private Long eventId;
	private String title;
	private String description;
	private String place;
	private String map;
	private String image;
	/** Only read. It is changed with /admin/events/{id}/reminder. */
	private boolean reminder;

	public boolean isReminder() {
		return reminder;
	}

	public void setReminder(boolean reminder) {
		this.reminder = reminder;
	}

	/** Null in an update keeps the current value, because older versions of the mobile app do not send it. */
	private Boolean roomsAvailable;

	public Boolean getRoomsAvailable() {
		return roomsAvailable;
	}

	public void setRoomsAvailable(Boolean roomsAvailable) {
		this.roomsAvailable = roomsAvailable;
	}

	private int seats;

	@Digits(integer = 10, fraction = 2, message = "Amount has exceeded the allowed precision")
	private BigDecimal adultAmount;

	@Digits(integer = 10, fraction = 2, message = "Amount has exceeded the allowed precision")
	private BigDecimal childAmount;

	private Date startDate;
	private Date endDate;
	private Event.EventStatus status;
	private int seatsBooked;

	public Long getEventId() {
		return eventId;
	}

	public void setEventId(Long eventId) {
		this.eventId = eventId;
	}

	public BigDecimal getAdultAmount() {
		return adultAmount;
	}

	public void setAdultAmount(BigDecimal adultAmount) {
		this.adultAmount = adultAmount;
	}

	public BigDecimal getChildAmount() {
		return childAmount;
	}

	public void setChildAmount(BigDecimal childAmount) {
		this.childAmount = childAmount;
	}


	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public Date getStartDate() {
		return startDate;
	}

	public void setStartDate(Date startDate) {
		this.startDate = startDate;
	}

	public Date getEndDate() {
		return endDate;
	}

	public void setEndDate(Date endDate) {
		this.endDate = endDate;
	}

	public String getPlace() {
		return place;
	}

	public void setPlace(String place) {
		this.place = place;
	}

	public int getSeats() {
		return seats;
	}

	public void setSeats(int seats) {
		this.seats = seats;
	}

	public int getSeatsBooked() {
		return seatsBooked;
	}

	public EventDto setSeatsBooked(int seatsBooked) {
		this.seatsBooked = seatsBooked;
		return this;
	}

	public Event.EventStatus getStatus() {
		return status;
	}

	public EventDto setStatus(Event.EventStatus status) {
		this.status = status;
		return this;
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

	/** Whether the event can be booked. The app decides this from status, so status keeps its own values. */
	public enum Availability {
		OPEN, FULL, CLOSED, UPCOMING
	}

	public int getSeatsLeft() {
		return Math.max(0, seats - seatsBooked);
	}

	public boolean getIsFull() {
		return getSeatsLeft() == 0;
	}

	public Availability getAvailability() {
		if (status == Event.EventStatus.CANCELLED || status == Event.EventStatus.COMPLETED
				|| (endDate != null && endDate.before(new Date()))) {
			return Availability.CLOSED;
		}
		if (getIsFull()) {
			return Availability.FULL;
		}
		return status == Event.EventStatus.STARTED ? Availability.OPEN : Availability.UPCOMING;
	}

	public EventDto() {
	}

}
