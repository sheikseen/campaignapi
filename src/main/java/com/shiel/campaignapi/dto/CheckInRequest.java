package com.shiel.campaignapi.dto;

import java.math.BigDecimal;
import java.util.List;

import com.shiel.campaignapi.entity.Attendee.ReceivedVia;

/**
 * Who to check in. Nobody chosen, or no body, means everyone on the booking. received is the total for the people
 * chosen: null when not recorded, 0 when not paid.
 */
public record CheckInRequest(boolean self, List<Long> dependentIds, BigDecimal received, ReceivedVia receivedVia) {
}
