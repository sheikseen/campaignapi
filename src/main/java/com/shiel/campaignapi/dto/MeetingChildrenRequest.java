package com.shiel.campaignapi.dto;

import java.time.LocalDate;

public record MeetingChildrenRequest(LocalDate date, int children) {
}
