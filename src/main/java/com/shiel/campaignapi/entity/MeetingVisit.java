package com.shiel.campaignapi.entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** One person at a regular meeting on one date: either a member or a visitor, never both. */
@Entity
@Table(name = "meeting_visit", uniqueConstraints = {
		@UniqueConstraint(name = "uk_visit_member", columnNames = { "meetingid", "meetingdate", "userid" }),
		@UniqueConstraint(name = "uk_visit_visitor", columnNames = { "meetingid", "meetingdate", "visitorid" }) })
public class MeetingVisit {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "visitid", nullable = false)
	private Long visitId;

	@Column(name = "meetingid", nullable = false)
	private Long meetingId;

	@Column(name = "meetingdate", nullable = false)
	private LocalDate date;

	@Column(name = "userid")
	private Integer userId;

	@Column(name = "visitorid")
	private Long visitorId;

	/** What staff said about a visitor, kept when the visit moves to an account. Null otherwise. */
	@Column(name = "newhere")
	private Boolean newHere;

	protected MeetingVisit() {
	}

	public MeetingVisit(Long meetingId, LocalDate date, Integer userId, Long visitorId) {
		this.meetingId = meetingId;
		this.date = date;
		this.userId = userId;
		this.visitorId = visitorId;
	}

	public void moveTo(Integer memberId, Boolean newHere) {
		this.newHere = newHere;
		this.userId = memberId;
		this.visitorId = null;
	}

	public boolean isOf(Integer otherUserId, Long otherVisitorId) {
		return userId != null ? userId.equals(otherUserId) : visitorId.equals(otherVisitorId);
	}

	public Boolean getNewHere() {
		return newHere;
	}

	public Long getMeetingId() {
		return meetingId;
	}

	public LocalDate getDate() {
		return date;
	}

	public Integer getUserId() {
		return userId;
	}

	public Long getVisitorId() {
		return visitorId;
	}
}
