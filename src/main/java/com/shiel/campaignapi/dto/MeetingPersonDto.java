package com.shiel.campaignapi.dto;

import java.time.LocalDate;
import java.util.List;

import com.shiel.campaignapi.entity.MeetingVisitor;
import com.shiel.campaignapi.entity.User;

/**
 * Someone who can be marked at a meeting: a member (userId) or a visitor (visitorId). Managers see it, so a member has
 * no age or gender here.
 *
 * @param newHere what staff said about the first visit to this meeting; null when it follows from the visits
 * @param closed the account was closed, so the person is only shown in the past
 * @param dates  when they came to this meeting, oldest first
 * @param member the account with the same phone, when staff still has to say whether it is the same person
 */
public record MeetingPersonDto(Integer userId, Long visitorId, String fullName, String phone, String place,
		String gender, Integer age, Boolean newHere, boolean closed, List<LocalDate> dates, MemberDto member) {

	public static MeetingPersonDto of(User user, List<LocalDate> dates) {
		return new MeetingPersonDto(user.getUserId(), null, user.getFullName(), user.getPhone(), user.getPlace(), null,
				null, null, user.getStatus() == User.UserStatus.DEACTIVATED, dates, null);
	}

	public static MeetingPersonDto of(MeetingVisitor visitor, Boolean newHere, List<LocalDate> dates,
			MemberDto member) {
		return new MeetingPersonDto(null, visitor.getVisitorId(), visitor.getFullName(), visitor.getPhone(),
				visitor.getPlace(), visitor.getGender(), visitor.getAge(), newHere, false, dates, member);
	}
}
