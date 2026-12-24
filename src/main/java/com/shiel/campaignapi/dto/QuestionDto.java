package com.shiel.campaignapi.dto;

import java.util.Date;

import com.shiel.campaignapi.entity.Question.Status;

/** A question for the dashboard. */
public record QuestionDto(Long questionId, Integer userId, String fullName, String phone, String text,
		boolean privateOnly, Status status, String answer, Long articleId, Date createdAt, Date answeredAt,
		long helpfulCount) {
}
