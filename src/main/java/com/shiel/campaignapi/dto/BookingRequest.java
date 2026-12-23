package com.shiel.campaignapi.dto;

import java.util.List;

/** A booking that staff add for a member. self is false when only the family comes. */
public record BookingRequest(Integer userId, Long eventId, boolean self, List<DependentDto> dependents,
		boolean needsRoom) {
}
