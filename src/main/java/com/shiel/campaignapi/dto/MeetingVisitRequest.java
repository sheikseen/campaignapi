package com.shiel.campaignapi.dto;

import java.time.LocalDate;

/** Exactly one of userId and visitorId is set. */
public record MeetingVisitRequest(LocalDate date, Integer userId, Long visitorId, boolean came) {
}
