package com.shiel.campaignapi.dto;

import java.util.Date;

import com.shiel.campaignapi.entity.PrayerRequest.Status;

/** A prayer request for the member who wrote it. shown is false when it is not in the app, or not any more. */
public record MyPrayer(Long prayerId, String text, boolean hideName, boolean teamOnly, Status status, String reason,
		String thanks, boolean thanksApproved, Date createdAt, Date expiresAt, boolean shown, long prayingCount) {
}
