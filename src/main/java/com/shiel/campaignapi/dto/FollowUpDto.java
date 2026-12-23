package com.shiel.campaignapi.dto;

import java.util.Date;

import com.shiel.campaignapi.entity.FollowUp;

/** A member who has not come for a long time. note, updatedBy and updatedAt are null when nobody wrote anything yet. */
public record FollowUpDto(Integer userId, String fullName, String phone, String place, String lastEvent,
		Date lastEventDate, int bookings, FollowUp.Status status, String note, String updatedBy, Date updatedAt) {
}
