package com.shiel.campaignapi.dto;

import java.util.Date;

import com.shiel.campaignapi.entity.PrayerRequest.Status;

/** A prayer request for the dashboard. */
public record PrayerRequestDto(Long prayerId, int version, Integer userId, String fullName, String phone, String text,
		boolean hideName, boolean teamOnly, boolean emergency, Status status, String reason, String thanks, boolean thanksApproved,
		Date createdAt, Date expiresAt, boolean current, long prayingCount, long reports) {
}
