package com.shiel.campaignapi.dto;

import java.util.Date;
import java.util.List;

import com.shiel.campaignapi.service.ArticleText.Block;

/** An article as the mobile app shows it. */
public record ArticleDetail(Long articleId, String title, String link, String image, Date publishedAt,
		List<Block> blocks) {
}
