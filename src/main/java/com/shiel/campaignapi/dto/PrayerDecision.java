package com.shiel.campaignapi.dto;

/** version is the one the admin read. The other fields belong to one action each. */
public record PrayerDecision(Integer version, String text, String thanks, String reason) {
}
