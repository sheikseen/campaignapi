package com.shiel.campaignapi.dto;

import com.shiel.campaignapi.entity.User;

/** The little that managers may see of a member when they add a booking. */
public record MemberDto(Integer userId, String fullName, String phone, String place) {

	public static MemberDto of(User user) {
		return new MemberDto(user.getUserId(), user.getFullName(), user.getPhone(), user.getPlace());
	}
}
