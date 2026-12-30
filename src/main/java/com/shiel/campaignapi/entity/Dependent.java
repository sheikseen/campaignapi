package com.shiel.campaignapi.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Table(name = "dependent")
@Entity
public class Dependent implements Serializable, Attendee {
	private static final long serialVersionUID = 1L;
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "dependentid", nullable = false)
	private Long dependentId;

	@Column(name = "name", nullable = false)
	private String name;

	@Column(name = "phone",nullable = true)
	private String phone;

	@Column(name = "place", nullable = false)
	private String place;

	@Column(name = "age", nullable = false)
	private Integer age;

	@Column(name = "gender", nullable = false)
	private String gender;

	@Column(name = "relation", nullable = false, columnDefinition = "varchar(20)")
	@Enumerated(EnumType.STRING)
	private Relation relation;

	@Column(name = "checkedinat")
	private LocalDateTime checkedInAt;

	/** User ID of the manager or admin. Null on check-ins made before this column existed. */
	@Column(name = "checkedinby")
	private Integer checkedInBy;

	/** Taken at the entrance. */
	@JsonIgnore
	@Column(name = "receivedamount")
	private BigDecimal receivedAmount;

	// Text, because a database enum column would refuse payment types added later.
	@JsonIgnore
	@Enumerated(EnumType.STRING)
	@Column(name = "receivedvia", columnDefinition = "varchar(20)")
	private ReceivedVia receivedVia;

	@ManyToOne
	@JoinColumn(name = "userid", referencedColumnName = "userid", nullable = true)
	private User userId;

	@ManyToOne
	@JsonIgnore
	@JoinColumn(name = "bookingid", referencedColumnName = "bookingid", nullable = true)
	private Booking bookingId;

	public Long getDependentId() {
		return dependentId;
	}

	public void setDependentId(Long dependentId) {
		this.dependentId = dependentId;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getPlace() {
		return place;
	}

	public void setPlace(String place) {
		this.place = place;
	}

	public Integer getAge() {
		return age;
	}

	public void setAge(Integer age) {
		this.age = age;
	}

	public String getGender() {
		return gender;
	}

	public void setGender(String gender) {
		this.gender = gender;
	}

	public Relation getRelation() {
		return relation;
	}

	public void setRelation(Relation relation) {
		this.relation = relation;
	}

	public User getUserId() {
		return userId;
	}

	public void setUserId(User userId) {
		this.userId = userId;
	}

	/** Old rows have no user of their own, so they belong to whoever made the booking. */
	public Integer ownerId() {
		User owner = userId != null || bookingId == null ? userId : bookingId.getUserId();
		return owner == null ? null : owner.getUserId();
	}

	public Booking getBookingId() {
		return bookingId;
	}

	public void setBookingId(Booking bookingId) {
		this.bookingId = bookingId;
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

	@Override
	public BigDecimal fee() {
		return bookingId.getEventId().feeForAge(age);
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}



	public Dependent(Long dependentId, String name, String phone, String place, Integer age, String gender,
			Relation relation, User userId, Booking bookingId) {
		super();
		this.dependentId = dependentId;
		this.name = name;
		this.phone = phone;
		this.place = place;
		this.age = age;
		this.gender = gender;
		this.relation = relation;
		this.userId = userId;
		this.bookingId = bookingId;
	}



	public enum Relation {
		FATHER, MOTHER, WIFE, HUSBAND, DAUGHTER, SON, SISTER, BROTHER,
		/** Someone who is not a relative. Fits both genders and every age. */
		OTHER
	}

	public Dependent() {

	}
}
