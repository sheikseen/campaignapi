
package com.shiel.campaignapi.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity(name = "event")
public class Event implements Serializable {
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "eventid", nullable = false)
	private Long eventId;

	@Column(name = "title", nullable = false)
	private String title;

	@Column(name = "description", nullable = false)
	private String description;

	@Column(name = "place", nullable = false)
	private String place;

	@Column(name = "seats", nullable = false)
	private int seats;

	@Column(name = "adultamount", nullable = true)
	private BigDecimal adultAmount;

	@Column(name = "childamount", nullable = true)
	private BigDecimal childAmount;

	@Column(name = "startdate", nullable = true)
	private Date startDate;

	@Column(name = "enddate", nullable = true)
	private Date endDate;

	@Column(name = "status", nullable = true)
	private EventStatus status;

	@Column(name = "seatsbooked", nullable = true)
	private int seatsBooked;
	
	@Column(name = "map")
	private String map;

	@Column(name = "image")
	private String image;

	/** Whether every phone is reminded, instead of only the people who booked. Null on older events counts as off. */
	@Column(name = "reminder")
	private Boolean reminder;

	/** Whether people can ask for a room when they book. Null on older events counts as no. */
	@Column(name = "roomsavailable")
	private Boolean roomsAvailable;

	public boolean isRoomsAvailable() {
		return Boolean.TRUE.equals(roomsAvailable);
	}

	public void setRoomsAvailable(boolean roomsAvailable) {
		this.roomsAvailable = roomsAvailable;
	}

	public boolean isReminder() {
		return Boolean.TRUE.equals(reminder);
	}

	public void setReminder(boolean reminder) {
		this.reminder = reminder;
	}

	@CreationTimestamp
	@Column(updatable = false, name = "createdat")
	private Date createdAt;

	@UpdateTimestamp
	@Column(name = "updatedat")
	private Date updatedAt;

	public Event() {
	}

	public Long getEventId() {
		return eventId;
	}

	public void setEventId(Long eventId) {
		this.eventId = eventId;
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

	public int getSeatsBooked() {
		return seatsBooked;
	}

	public Event setSeatsBooked(int seatsBooked) {
		this.seatsBooked = seatsBooked;
		return this;
	}

	public EventStatus getStatus() {
		return status;
	}

	public Event setStatus(EventStatus status) {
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

	public Event(Long eventId, String title, String description, Date startDate, Date endDate, String place,
			BigDecimal adultAmount, BigDecimal childAmount, int seats, int seatsBooked, EventStatus status,String map,String image) {
		this.eventId = eventId;
		this.title = title;
		this.description = description;
		this.startDate = startDate;
		this.endDate = endDate;
		this.place = place;
		this.adultAmount = adultAmount;
		this.childAmount = childAmount;
		this.seats = seats;
		this.seatsBooked = seatsBooked;
		this.status = status;
		this.map = map;
		this.image = image;
	}

	/** Under 6 is free, 6 to 12 pays the child amount, everyone else the adult amount. */
	public BigDecimal feeForAge(int age) {
		BigDecimal fee = age < 6 ? BigDecimal.ZERO : age <= 12 ? childAmount : adultAmount;
		return fee == null ? BigDecimal.ZERO : fee;
	}

	/**
	 * A finished camp keeps its list of people, for everyone and also for admins. The end date counts too, because
	 * the status changes only once an hour.
	 */
	public void requireNotOver() {
		if (status == EventStatus.COMPLETED || (endDate != null && endDate.before(new Date()))) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This camp is over, so nobody can be removed from it.");
		}
	}

	public enum EventStatus {
		CREATED, STARTED, CANCELLED, COMPLETED
	}

}
