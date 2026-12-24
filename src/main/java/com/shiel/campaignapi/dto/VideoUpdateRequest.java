package com.shiel.campaignapi.dto;

/** Null keeps the saved value. playlistId 0 takes the video out of its playlist. */
public record VideoUpdateRequest(Boolean visible, Boolean featured, Long playlistId) {
}
