package com.shiel.campaignapi.dto;

import java.util.Date;

/** A public question. It never says who asked. */
public record QuestionCard(Long questionId, String text, String answer, ArticleRef article, Date answeredAt,
		boolean mine, boolean helpful) {
}
