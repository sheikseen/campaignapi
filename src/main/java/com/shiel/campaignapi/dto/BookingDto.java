package com.shiel.campaignapi.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.shiel.campaignapi.entity.Booking;

public class BookingDto {
	public Long bookingId;
	public String bookingNo;
	public int dependentCount;
	public Booking.PaymentMethod paymentVia;
	public BigDecimal totalAmount;
	public BigDecimal amountPaid;
	public boolean isPaid;
	public Booking.BookingStatus bookingStatus;
	public LocalDateTime bookingDate;
	public Integer userId;
	public Long eventId;
	private Integer loggedInUserId;
	private SignupUserDto user;
	private EventDto event;
	public List<DependentDto> dependents;
	private boolean isBooked; 
	private LocalDateTime checkedInAt;
	private LocalDateTime cancelledAt;
	private Boolean selfAttending;
	
	/** Null in a request means the app did not ask. */
	private Boolean needsRoom;
	/** Whether this is the first camp of the person who booked. Null where it is not worked out. */
	private Boolean firstCamp;
	/** Staff know that this member came to camps before the app was used. */
	private boolean cameBefore;

	public Boolean getNeedsRoom() {
		return needsRoom;
	}

	public void setNeedsRoom(Boolean needsRoom) {
		this.needsRoom = needsRoom;
	}

	public Boolean getFirstCamp() {
		return firstCamp;
	}

	public void setFirstCamp(Boolean firstCamp) {
		this.firstCamp = firstCamp;
	}

	public boolean isCameBefore() {
		return cameBefore;
	}

	public void setCameBefore(boolean cameBefore) {
		this.cameBefore = cameBefore;
	}

	@JsonProperty("isBookingForSelf")
	private boolean isBookingForSelf;

	public boolean isBookingForSelf() {
		return isBookingForSelf;
	}

	public boolean isBooked() {
		return isBooked;
	}

	public void setBooked(boolean isBooked) {
		this.isBooked = isBooked;
	}

	public void setBookingForSelf(boolean bookingForSelf) {
		this.isBookingForSelf = bookingForSelf;
	}

	public LocalDateTime getCheckedInAt() {
		return checkedInAt;
	}

	public void setCheckedInAt(LocalDateTime checkedInAt) {
		this.checkedInAt = checkedInAt;
	}

	public LocalDateTime getCancelledAt() {
		return cancelledAt;
	}

	public void setCancelledAt(LocalDateTime cancelledAt) {
		this.cancelledAt = cancelledAt;
	}

	public Boolean getSelfAttending() {
		return selfAttending;
	}

	public void setSelfAttending(Boolean selfAttending) {
		this.selfAttending = selfAttending;
	}

	public Long getBookingId() {
		return bookingId;
	}

	public void setBookingId(Long bookingId) {
		this.bookingId = bookingId;
	}

	public int getDependentCount() {
		return dependentCount;
	}

	public void setDependentCount(int dependentCount) {
		this.dependentCount = dependentCount;
	}

	public Booking.PaymentMethod getPaymentVia() {
		return paymentVia;
	}

	public void setPaymentVia(Booking.PaymentMethod paymentVia) {
		this.paymentVia = paymentVia;
	}

	public Booking.BookingStatus getBookingStatus() {
		return bookingStatus;
	}

	public void setBookingStatus(Booking.BookingStatus bookingStatus) {
		this.bookingStatus = bookingStatus;
	}

	public BigDecimal getTotalAmount() {
		return totalAmount;
	}

	public void setTotalAmount(BigDecimal totalAmount) {
		this.totalAmount = totalAmount;
	}

	public BigDecimal getAmountPaid() {
		return amountPaid;
	}

	public void setAmountPaid(BigDecimal amountPaid) {
		this.amountPaid = amountPaid;
	}

	public boolean getIsPaid() {
		return isPaid;
	}

	public void setIsPaid(boolean isPaid) {
		this.isPaid = isPaid;
	}

	public LocalDateTime getBookingDate() {
		return bookingDate;
	}

	public void setBookingDate(LocalDateTime localDateTime) {
		this.bookingDate = localDateTime;
	}

	public Integer getUserId() {
		return userId;
	}

	public void setUserId(Integer userId) {
		this.userId = userId;
	}

	public Long getEventId() {
		return eventId;
	}

	public void setEventId(Long eventId) {
		this.eventId = eventId;
	}

	public Integer getLoggedInUserId() {
		return loggedInUserId;
	}

	public void setLoggedInUserId(Integer loggedInUserId) {
		this.loggedInUserId = loggedInUserId;
	}

	public List<DependentDto> getDependents() {
		return dependents;
	}

	public void setDependents(List<DependentDto> dependents) {
		this.dependents = dependents;

	}

	public SignupUserDto getUser() {
		return user;
	}

	public void setUser(SignupUserDto user) {
		this.user = user;
	}

	public EventDto getEvent() {
		return event;
	}

	public void setEvent(EventDto event) {
		this.event = event;
	}

	public String getBookingNo() {
		return bookingNo;
	}

	public void setBookingNo(String bookingNo) {
		this.bookingNo = bookingNo;
	}

	public void setPaid(boolean isPaid) {
		this.isPaid = isPaid;
	}

	

	
}
