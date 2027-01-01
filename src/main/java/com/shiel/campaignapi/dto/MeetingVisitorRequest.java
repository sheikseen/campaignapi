package com.shiel.campaignapi.dto;

import java.time.LocalDate;

/**
 * @param date        the meeting they came to; not used when details are corrected
 * @param newHere     staff said whether they come to this meeting for the first time; null keeps what was saved
 * @param sharesPhone staff saw that someone else has this phone, and it is not the same person
 */
public record MeetingVisitorRequest(LocalDate date, String fullName, String phone, String gender, Integer age,
		String place, Boolean newHere, boolean sharesPhone) {
}
