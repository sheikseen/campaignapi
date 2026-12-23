package com.shiel.campaignapi.dto;

import com.shiel.campaignapi.entity.FollowUp;

public record FollowUpRequest(FollowUp.Status status, String note) {
}
