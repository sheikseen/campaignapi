package com.shiel.campaignapi.dto;

import java.time.LocalDate;

/** newPeople are part of the men, women and children, not extra. */
public record MeetingAttendanceRequest(LocalDate date, int men, int women, int children, int newPeople) {
}
