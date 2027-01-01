package com.shiel.campaignapi.entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** How many people came to a regular meeting on one date. */
@Entity
@Table(name = "meeting_attendance", uniqueConstraints = @UniqueConstraint(columnNames = { "meetingid", "meetingdate" }))
public class MeetingAttendance {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "attendanceid", nullable = false)
	private Long attendanceId;

	@Column(name = "meetingid", nullable = false)
	private Long meetingId;

	@Column(name = "meetingdate", nullable = false)
	private LocalDate date;

	@Column(name = "men", nullable = false)
	private int men;

	@Column(name = "women", nullable = false)
	private int women;

	@Column(name = "children", nullable = false)
	private int children;

	/** Already counted in the other three. */
	@Column(name = "newpeople", nullable = false)
	private int newPeople;

	/** The totals come from names. Null on counts from before names were kept. */
	@Column(name = "named")
	private Boolean named;

	protected MeetingAttendance() {
	}

	public static MeetingAttendance byName(Long meetingId, LocalDate date) {
		MeetingAttendance attendance = new MeetingAttendance(meetingId, date);
		attendance.named = true;
		return attendance;
	}

	public boolean isNamed() {
		return Boolean.TRUE.equals(named);
	}

	public MeetingAttendance(Long meetingId, LocalDate date) {
		this.meetingId = meetingId;
		this.date = date;
	}

	public void setCounts(int men, int women, int children, int newPeople) {
		this.men = men;
		this.women = women;
		this.children = children;
		this.newPeople = newPeople;
	}

	public Long getAttendanceId() {
		return attendanceId;
	}

	public Long getMeetingId() {
		return meetingId;
	}

	public LocalDate getDate() {
		return date;
	}

	public int getMen() {
		return men;
	}

	public int getWomen() {
		return women;
	}

	public int getChildren() {
		return children;
	}

	public int getNewPeople() {
		return newPeople;
	}
}
