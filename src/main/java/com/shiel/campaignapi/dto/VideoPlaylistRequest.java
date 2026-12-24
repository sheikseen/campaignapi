package com.shiel.campaignapi.dto;

/** Every field is saved, so an update must send all of them. */
public record VideoPlaylistRequest(String title, int sortOrder, boolean active) {
}
