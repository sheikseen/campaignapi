package com.shiel.campaignapi.dto;

/** How many prayer requests and questions an admin still has to look at. */
public record WaitingCounts(long prayerRequests, long questions) {
}
