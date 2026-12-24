package com.shiel.campaignapi.dto;

import com.shiel.campaignapi.entity.SocialLink;

/** Every field is saved, so an update must send all of them. */
public record SocialLinkRequest(SocialLink.Platform platform, String title, String description, String url,
		String image, int sortOrder, boolean active) {
}
