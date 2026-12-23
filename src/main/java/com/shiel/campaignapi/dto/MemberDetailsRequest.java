package com.shiel.campaignapi.dto;

/** What staff may correct on a member's account. Email, password and role are not part of it. */
public record MemberDetailsRequest(String fullName, String phone, Integer age, String gender, String place) {
}
