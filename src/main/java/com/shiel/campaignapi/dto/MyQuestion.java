package com.shiel.campaignapi.dto;

import java.util.Date;

import com.shiel.campaignapi.entity.Question.Status;

/** A question for the member who asked it. */
public record MyQuestion(Long questionId, String text, boolean privateOnly, Status status, String answer,
		ArticleRef article, Date createdAt, Date answeredAt) {
}
