package com.shiel.campaignapi.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Someone who comes to meetings without an account. The phone is not unique, because couples share one. */
@Entity
@Table(name = "meeting_visitor")
public class MeetingVisitor {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "visitorid", nullable = false)
	private Long visitorId;

	@Column(name = "fullname", nullable = false)
	private String fullName;

	@Column(name = "phone", nullable = false)
	private String phone;

	@Column(name = "gender", nullable = false)
	private String gender;

	@Column(name = "age", nullable = false)
	private int age;

	@Column(name = "place", nullable = false)
	private String place;

	/** Staff said that the member with the same phone is someone else. */
	@Column(name = "keptapart", nullable = false)
	private boolean keptApart;

	public void setDetails(String fullName, String phone, String gender, int age, String place) {
		this.fullName = fullName;
		this.phone = phone;
		this.gender = gender;
		this.age = age;
		this.place = place;
	}

	public void setKeptApart(boolean keptApart) {
		this.keptApart = keptApart;
	}

	public Long getVisitorId() {
		return visitorId;
	}

	public String getFullName() {
		return fullName;
	}

	public String getPhone() {
		return phone;
	}

	public String getGender() {
		return gender;
	}

	public int getAge() {
		return age;
	}

	public String getPlace() {
		return place;
	}

	public boolean isKeptApart() {
		return keptApart;
	}
}
