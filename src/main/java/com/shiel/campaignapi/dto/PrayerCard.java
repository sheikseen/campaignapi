package com.shiel.campaignapi.dto;

import java.util.Date;

import com.shiel.campaignapi.entity.PrayerRequest.Status;

/**
 * A prayer request as everybody sees it. name is null for people who are not signed in and when the member hid it.
 * Only the member who wrote it gets the number of people praying.
 */
public record PrayerCard(Long prayerId, String text, String name, Status status, boolean emergency, String thanks, Date createdAt,
		boolean mine, boolean praying, Long prayingCount) {
}
