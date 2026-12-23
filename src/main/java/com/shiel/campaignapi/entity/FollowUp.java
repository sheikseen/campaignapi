package com.shiel.campaignapi.entity;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The last contact with a member who has not come to a camp for a long time. One per member. */
@Entity
@Table(name = "follow_up")
public class FollowUp {

	public enum Status {
		TO_CALL, CALLED, NOT_REACHED
	}

	@Id
	@Column(name = "userid", nullable = false)
	private Integer userId;

	// Text, because a database enum column would refuse values added later.
	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, columnDefinition = "varchar(20)")
	private Status status;

	@Column(name = "note")
	private String note;

	@Column(name = "updatedby", nullable = false)
	private String updatedBy;

	/** A Date, so it can be compared with the end of an event. */
	@Column(name = "updatedat", nullable = false)
	private Date updatedAt;

	protected FollowUp() {
	}

	public FollowUp(Integer userId, Status status, String note, String updatedBy, Date updatedAt) {
		this.userId = userId;
		this.status = status;
		this.note = note;
		this.updatedBy = updatedBy;
		this.updatedAt = updatedAt;
	}

	public Integer getUserId() {
		return userId;
	}

	public Status getStatus() {
		return status;
	}

	public String getNote() {
		return note;
	}

	public String getUpdatedBy() {
		return updatedBy;
	}

	public Date getUpdatedAt() {
		return updatedAt;
	}
}
