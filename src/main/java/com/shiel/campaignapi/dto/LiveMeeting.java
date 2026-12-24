package com.shiel.campaignapi.dto;

import java.time.Instant;

/**
 * A Zoom meeting that is on or comes next. The seconds count from the moment of the answer, so that a phone with a
 * wrong clock shows it at the right time too. startsInSeconds is negative while the meeting is on.
 */
public record LiveMeeting(Integer meetingId, String place, String zoomLink, Instant startsAt, long startsInSeconds,
		long endsInSeconds) {
}
