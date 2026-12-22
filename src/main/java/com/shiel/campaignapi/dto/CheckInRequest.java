package com.shiel.campaignapi.dto;

import java.util.List;

/** Who to check in. An empty or missing body means everyone on the booking. */
public record CheckInRequest(boolean self, List<Long> dependentIds) {
}
