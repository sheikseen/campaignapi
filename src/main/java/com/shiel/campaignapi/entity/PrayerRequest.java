package com.shiel.campaignapi.entity;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** A prayer request of a member. Others read it only after an admin approved it. */
@Entity
@Table(name = "prayer_request")
public class PrayerRequest {

	public enum Status {
		WAITING, APPROVED, REJECTED, ANSWERED
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "prayerid", nullable = false)
	private Long prayerId;

	/** Changes with every edit, so that an admin cannot approve a text that was changed after reading it. */
	@Version
	@Column(name = "version", nullable = false)
	private int version;

	@Column(name = "userid", nullable = false)
	private Integer userId;

	// The character set is named, because Malayalam and emoji must not depend on the default of the database.
	@Column(name = "text", nullable = false, columnDefinition = "varchar(500) character set utf8mb4")
	private String text;

	@Column(name = "hidename", nullable = false)
	private boolean hideName;

	/** Only admins read it. */
	@Column(name = "teamonly", nullable = false)
	private boolean teamOnly;

	/** Set by an admin or manager. The app shows it first. The default is for the rows that exist already. */
	@Column(name = "emergency", columnDefinition = "boolean not null default false")
	private boolean emergency;

	// Text, because a database enum column would refuse values added later.
	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, columnDefinition = "varchar(20)")
	private Status status = Status.WAITING;

	/** Why it was not approved, for the member. */
	@Column(name = "reason", columnDefinition = "varchar(255) character set utf8mb4")
	private String reason;

	/** What the member wrote when the prayer was answered. */
	@Column(name = "thanks", columnDefinition = "varchar(300) character set utf8mb4")
	private String thanks;

	@Column(name = "thanksapproved", nullable = false)
	private boolean thanksApproved;

	@Column(name = "createdat", nullable = false)
	private Date createdAt = new Date();

	/** The app stops showing it then. Null until it is approved. */
	@Column(name = "expiresat")
	private Date expiresAt;

	protected PrayerRequest() {
	}

	public PrayerRequest(Integer userId) {
		this.userId = userId;
	}

	/** Approved and not too old. It says nothing about teamOnly. */
	public boolean isCurrent(Date now) {
		return (status == Status.APPROVED || status == Status.ANSWERED) && expiresAt != null && expiresAt.after(now);
	}

	public Long getPrayerId() {
		return prayerId;
	}

	public int getVersion() {
		return version;
	}

	public Integer getUserId() {
		return userId;
	}

	public String getText() {
		return text;
	}

	public void setText(String text) {
		this.text = text;
	}

	public boolean isHideName() {
		return hideName;
	}

	public void setHideName(boolean hideName) {
		this.hideName = hideName;
	}

	public boolean isTeamOnly() {
		return teamOnly;
	}

	public void setTeamOnly(boolean teamOnly) {
		this.teamOnly = teamOnly;
	}

	public boolean isEmergency() {
		return emergency;
	}

	public void setEmergency(boolean emergency) {
		this.emergency = emergency;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
	}

	public String getThanks() {
		return thanks;
	}

	public void setThanks(String thanks) {
		this.thanks = thanks;
	}

	public boolean isThanksApproved() {
		return thanksApproved;
	}

	public void setThanksApproved(boolean thanksApproved) {
		this.thanksApproved = thanksApproved;
	}

	public Date getCreatedAt() {
		return createdAt;
	}

	public Date getExpiresAt() {
		return expiresAt;
	}

	public void setExpiresAt(Date expiresAt) {
		this.expiresAt = expiresAt;
	}
}
