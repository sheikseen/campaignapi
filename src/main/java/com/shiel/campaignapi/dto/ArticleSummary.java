package com.shiel.campaignapi.dto;

import java.util.Date;

/** An article in a list of the mobile app, without its text. */
public record ArticleSummary(Long articleId, String title, String excerpt, String thumbnail, Date publishedAt,
		boolean featured) {
}
