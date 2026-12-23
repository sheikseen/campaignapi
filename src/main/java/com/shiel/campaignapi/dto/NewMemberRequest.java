package com.shiel.campaignapi.dto;

/** Someone who books without the app. The email may be left out. */
public record NewMemberRequest(String fullName, String phone, Integer age, String gender, String place, String email) {
}
