package com.shiel.campaignapi.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Table(name = "booking")
@Entity
public class Booking implements Serializable, Attendee {
	private static final long serialVersionUID = 1L;
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "bookingid")
	private Long bookingId;

	@Column(name = "bookingno")
	private String bookingNo;

	@Column(name = "dependentcount", nullable = true)
	private int dependentCount;

	@Column(name = "paymentvia")
	private PaymentMethod paymentVia;

	@Column(name = "totalamount")
	private BigDecimal totalAmount;

	@Column(name = "amountpaid")
	private BigDecimal amountPaid;

	@Column(name = "ispaid")
	private boolean isPaid;

	@Column(name = "bookingstatus")
	private BookingStatus bookingStatus;

	@Column(name = "bookingdate")
	private LocalDateTime bookingDate;

	@Column(name = "paymentlink")
	private String paymentLink;

	@Column(name = "checkedinat")
	private LocalDateTime checkedInAt;

	/** User ID of the manager or admin. Null on check-ins made before this column existed. */
	@Column(name = "checkedinby")
	private Integer checkedInBy;

	/** Taken at the entrance. paymentVia and amountPaid are filled in by the mobile app, so they prove nothing. */
	@JsonIgnore
	@Column(name = "receivedamount")
	private BigDecimal receivedAmount;

	// Text, because a database enum column would refuse payment types added later.
	@JsonIgnore
	@Enumerated(EnumType.STRING)
	@Column(name = "receivedvia", columnDefinition = "varchar(20)")
	private ReceivedVia receivedVia;

	@Column(name = "cancelledat")
	private LocalDateTime cancelledAt;

	/** Null on bookings made before this column existed. Use isBookerAttending() to read it. */
	@Column(name = "selfattending")
	private Boolean selfAttending;

	/** One answer for the whole booking. Null on bookings made before this column existed. */
	@Column(name = "needsroom")
	private Boolean needsRoom;

	@ManyToOne
	@JoinColumn(name = "userid", referencedColumnName = "userid")
	private User userId;

	@ManyToOne
	@JoinColumn(name = "eventid", referencedColumnName = "eventid", nullable = true)
	private Event eventId;

	@OneToMany(mappedBy = "bookingId", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
	private List<Dependent> dependents;

	@CreationTimestamp
	@Column(updatable = false, name = "createdat")
	private Date createdAt;

	@UpdateTimestamp
	@Column(name = "updatedat")
	private Date updatedAt;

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

	public PaymentMethod getPaymentVia() {
		return paymentVia;
	}

	public void setPaymentVia(PaymentMethod paymentVia) {
		this.paymentVia = paymentVia;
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

	public BookingStatus getBookingStatus() {
		return bookingStatus;
	}

	public void setBookingStatus(BookingStatus bookingStatus) {
		this.bookingStatus = bookingStatus;
	}

	public LocalDateTime getBookingDate() {
		return bookingDate;
	}

	public void setBookingDate(LocalDateTime localDateTime) {
		this.bookingDate = localDateTime;
	}

	public User getUserId() {
		return userId;
	}

	public void setUserId(User userId) {
		this.userId = userId;
	}

	public Event getEventId() {
		return eventId;
	}

	public String getBookingNo() {
		return bookingNo;
	}

	public void setBookingNo(String bookingNo) {
		this.bookingNo = bookingNo;
	}

	public void setEventId(Event eventId) {
		this.eventId = eventId;
	}

	public enum PaymentMethod {
		CASH, GOOGLE_PAY, CARD
	}

	public enum BookingStatus {
		PENDING, CONFIRMED, CANCELLED, COMPLETED, REJECTED, DEPENDENT
	}

	public enum PaymentStatus {
		PENDING, PAID, REFUNDED, CANCELLED,
	}

	public Date getCreatedAt() {
		return createdAt;
	}

	public Booking setCreatedAt(Date createdAt) {
		this.createdAt = createdAt;
		return this;
	}

	public Date getUpdatedAt() {
		return updatedAt;
	}

	public Booking setUpdatedAt(Date updatedAt) {
		this.updatedAt = updatedAt;
		return this;
	}

	public String getPaymentLink() {
		return paymentLink;
	}

	public void setPaymentLink(String paymentLink) {
		this.paymentLink = paymentLink;
	}

	public void setPaid(boolean isPaid) {
		this.isPaid = isPaid;
	}

	public List<Dependent> getDependents() {
		return dependents;
	}

	public void setDependents(List<Dependent> dependents) {
		this.dependents = dependents;
	}

	public LocalDateTime getCheckedInAt() {
		return checkedInAt;
	}

	public void setCheckedInAt(LocalDateTime checkedInAt) {
		this.checkedInAt = checkedInAt;
	}

	public Integer getCheckedInBy() {
		return checkedInBy;
	}

	public void setCheckedInBy(Integer checkedInBy) {
		this.checkedInBy = checkedInBy;
	}

	@Override
	public BigDecimal getReceivedAmount() {
		return receivedAmount;
	}

	@Override
	public void setReceivedAmount(BigDecimal receivedAmount) {
		this.receivedAmount = receivedAmount;
	}

	@Override
	public ReceivedVia getReceivedVia() {
		return receivedVia;
	}

	@Override
	public void setReceivedVia(ReceivedVia receivedVia) {
		this.receivedVia = receivedVia;
	}

	/** A booking always charges the booker the adult fee. */
	@Override
	public BigDecimal fee() {
		return eventId.getAdultAmount() == null ? BigDecimal.ZERO : eventId.getAdultAmount();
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

	/** Always false while the event has no rooms, or when nobody on this booking comes. */
	public boolean isNeedsRoom() {
		return Boolean.TRUE.equals(needsRoom) && eventId != null && eventId.isRoomsAvailable()
				&& bookingStatus != BookingStatus.CANCELLED && bookingStatus != BookingStatus.REJECTED;
	}

	public void setNeedsRoom(boolean needsRoom) {
		this.needsRoom = needsRoom;
	}

	/** Whether the person who booked has a seat, and not only their family. */
	@JsonIgnore
	public boolean isBookerAttending() {
		if (bookingStatus == null) {
			return !Boolean.FALSE.equals(selfAttending);
		}
		return switch (bookingStatus) {
		case CANCELLED, REJECTED, DEPENDENT -> false;
		case PENDING, CONFIRMED, COMPLETED -> !Boolean.FALSE.equals(selfAttending);
		};
	}

	public Booking() {
	}

	@Override
	public String toString() {
		return "Booking [bookingId=" + bookingId + ", dependentCount=" + dependentCount
				+ ", paymentVia=" + paymentVia + ", totalAmount=" + totalAmount + ", amountPaid=" + amountPaid
				+ ", isPaid=" + isPaid + ", bookingStatus=" + bookingStatus + ", bookingDate=" + bookingDate
				+ ", paymentLink=" + paymentLink + ", userId=" + userId + ", eventId=" + eventId + ", dependents="
				+ dependents + ", createdAt=" + createdAt + ", updatedAt=" + updatedAt + "]";
	}

}
