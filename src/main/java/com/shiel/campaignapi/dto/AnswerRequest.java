package com.shiel.campaignapi.dto;

/** text is the question, which an admin can correct before others read it. */
public record AnswerRequest(String text, String answer, Long articleId, boolean publish) {
}
