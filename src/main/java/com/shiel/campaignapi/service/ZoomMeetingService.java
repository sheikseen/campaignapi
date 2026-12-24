package com.shiel.campaignapi.service;

import org.quartz.SchedulerException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.shiel.campaignapi.dto.LiveMeeting;
import com.shiel.campaignapi.dto.ZoomMeetingDto;
import com.shiel.campaignapi.entity.ZoomMeetings;
import com.shiel.campaignapi.repository.ZoomMeetingRepository;

import jakarta.validation.Valid;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ZoomMeetingService {

	@Autowired
	private final ZoomMeetingRepository zoomMeetingRepository;
	private static final Logger logger = LoggerFactory.getLogger(ZoomMeetingService.class);
	private final MeetingSchedulerService meetingSchedulerService;
	private static final int MIN_LENGTH = 5;
	private static final int MAX_LENGTH = 720;
	private static final Duration LIVE_AHEAD = Duration.ofDays(1);

	public ZoomMeetingService(ZoomMeetingRepository zoomMeetingRepository,
			MeetingSchedulerService meetingSchedulerService) {
		this.zoomMeetingRepository = zoomMeetingRepository;
		this.meetingSchedulerService = meetingSchedulerService;
	}

	public boolean existsByPlace(String place) {
		return zoomMeetingRepository.existsByPlace(place);
	}

	public ZoomMeetings saveMeeting(ZoomMeetingDto zoomDto) {
		checkLength(zoomDto);
		logger.info("Saving Zoom Meetings");
		try {
			String timeZone = zoomDto.getTimeZone();
			ZoneId zoneId;

			try {
				zoneId = ZoneId.of(timeZone);
			} catch (DateTimeException e) {
				logger.error("Invalid time zone: {}", timeZone, e);
				throw new IllegalArgumentException("Invalid time zone: " + timeZone, e);
			}

			// ZonedDateTime now = ZonedDateTime.now(zoneId);
			// Parse the meeting time from the DTO

			LocalTime meetingTime = zoomDto.getTime();
			if (meetingTime == null) {
				logger.error("Meeting time is required");
				throw new IllegalArgumentException("Meeting time cannot be null");
			}

			// Delegate to MeetingSchedulerService to calculate next meeting time
			ZonedDateTime nextMeeting = meetingSchedulerService.getNextMeetingTime(zoomDto.getDay(), meetingTime,
					timeZone);

			if (nextMeeting == null) {
				logger.error("Failed to determine the next meeting time");
				throw new RuntimeException("Could not schedule the next meeting");
			}

			logger.info("Next meeting scheduled for: {}", nextMeeting);

			// Create and save ZoomMeeting entity without storing next meeting time
			ZoomMeetings zoomMeeting = new ZoomMeetings();
			zoomMeeting.setPlace(zoomDto.getPlace());
			zoomMeeting.setDescription(zoomDto.getDescription());
			zoomMeeting.setDay(zoomDto.getDay());
			zoomMeeting.setZoomId(zoomDto.getZoomId());
			zoomMeeting.setZoomLink(zoomDto.getZoomLink());
			zoomMeeting.setTime(meetingTime);
			zoomMeeting.setTimeZone(timeZone);
			zoomMeeting.setDistrict(zoomDto.getDistrict());
			if (zoomDto.getLengthMinutes() != null) {
				zoomMeeting.setLengthMinutes(zoomDto.getLengthMinutes());
			}
			
			  ZoomMeetings savedMeeting = zoomMeetingRepository.save(zoomMeeting);
			
			  meetingSchedulerService.refreshReminder(savedMeeting);

	            return savedMeeting;

		} catch (IllegalArgumentException e) {
			logger.error("Validation error while saving Zoom meeting", e);
			throw e;
		} catch (Exception e) {
			logger.error("Error occurred while saving Zoom meeting", e);
			throw new RuntimeException("Failed to save Zoom meeting", e);
		}
	}

	/** What the mobile app lists. */
	public List<ZoomMeetings> findActiveMeetings() {
		return findAllMeetings().stream().filter(ZoomMeetings::isActive).toList();
	}

	/** Also stops or restarts the reminder, so nobody is called to a meeting that is switched off. */
	public ZoomMeetings setActive(Integer meetingId, boolean active) {
		ZoomMeetings meeting = getMeeting(meetingId);
		meeting.setActive(active);
		return saveAndRefresh(meeting);
	}

	public ZoomMeetings setReminder(Integer meetingId, boolean reminder) {
		ZoomMeetings meeting = getMeeting(meetingId);
		meeting.setReminder(reminder);
		return saveAndRefresh(meeting);
	}

	public ZoomMeetings setShowLive(Integer meetingId, boolean showLive) {
		ZoomMeetings meeting = getMeeting(meetingId);
		meeting.setShowLive(showLive);
		return zoomMeetingRepository.save(meeting);
	}

	/** The meetings to show as live that are on now or start within a day, the earliest first. */
	public List<LiveMeeting> findLiveMeetings(Instant now) {
		return zoomMeetingRepository.findAll().stream()
				.filter(meeting -> meeting.isActive() && meeting.isShowLive())
				.flatMap(meeting -> toLive(meeting, now).stream())
				.filter(meeting -> meeting.startsInSeconds() <= LIVE_AHEAD.toSeconds())
				.sorted(Comparator.comparingLong(LiveMeeting::startsInSeconds)).toList();
	}

	private static Optional<LiveMeeting> toLive(ZoomMeetings meeting, Instant now) {
		try {
			ZonedDateTime here = now.atZone(ZoneId.of(meeting.getTimeZone()));
			DayOfWeek day = DayOfWeek.valueOf(meeting.getDay().trim().toUpperCase(Locale.ROOT));
			ZonedDateTime start = here.with(TemporalAdjusters.previousOrSame(day)).with(meeting.getTime());
			if (start.isAfter(here)) {
				start = start.minusWeeks(1);
			}
			// The last one may still be on, also after midnight.
			if (!start.plusMinutes(meeting.getLengthMinutes()).isAfter(here)) {
				start = start.plusWeeks(1);
			}
			long startsIn = Duration.between(now, start).toSeconds();
			return Optional.of(new LiveMeeting(meeting.getMeetingId(), meeting.getPlace(), meeting.getZoomLink(),
					start.toInstant(), startsIn, startsIn + meeting.getLengthMinutes() * 60L));
		} catch (DateTimeException | IllegalArgumentException e) {
			// Old meetings can have a day or time zone that is not valid.
			logger.warn("Zoom meeting {} cannot be shown as live: {}", meeting.getMeetingId(), e.getMessage());
			return Optional.empty();
		}
	}

	private static void checkLength(ZoomMeetingDto meeting) {
		Integer minutes = meeting.getLengthMinutes();
		if (minutes != null && (minutes < MIN_LENGTH || minutes > MAX_LENGTH)) {
			throw new IllegalArgumentException("The length must be from " + MIN_LENGTH + " to " + MAX_LENGTH + " minutes");
		}
	}

	private ZoomMeetings getMeeting(Integer meetingId) {
		return zoomMeetingRepository.findById(meetingId.toString()).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Zoom meeting not found with ID: " + meetingId));
	}

	private ZoomMeetings saveAndRefresh(ZoomMeetings meeting) {
		ZoomMeetings saved = zoomMeetingRepository.save(meeting);
		meetingSchedulerService.refreshReminder(saved);
		return saved;
	}

	public List<ZoomMeetings> findAllMeetings() {
		return zoomMeetingRepository.findAll();
	}

	public ZoomMeetings updateMeeting(ZoomMeetingDto zoomMeetingDto) {
		checkLength(zoomMeetingDto);
		logger.info("update Zoom Meetings");
		try {
			Optional<ZoomMeetings> existingMeeting = zoomMeetingRepository
					.findById(zoomMeetingDto.getMeetingId().toString());
			if (existingMeeting.isPresent()) {
				ZoomMeetings zoomMeeting = existingMeeting.get();
				zoomMeeting.setPlace(zoomMeetingDto.getPlace());
				zoomMeeting.setDescription(zoomMeetingDto.getDescription());
				zoomMeeting.setDay(zoomMeetingDto.getDay());
				zoomMeeting.setZoomId(zoomMeetingDto.getZoomId());
				zoomMeeting.setZoomLink(zoomMeetingDto.getZoomLink());
				zoomMeeting.setTime(zoomMeetingDto.getTime());
				zoomMeeting.setTimeZone(zoomMeetingDto.getTimeZone());
				zoomMeeting.setDistrict(zoomMeetingDto.getDistrict());
				if (zoomMeetingDto.getLengthMinutes() != null) {
					zoomMeeting.setLengthMinutes(zoomMeetingDto.getLengthMinutes());
				}
				return saveAndRefresh(zoomMeeting);
			} else {
				return null;
			}

		} catch (Exception e) {
			logger.error("Error occurred while update zoom meeting", e);
			throw new RuntimeException("Failed to update zoom meeting", e);
		}
	}

	public ZoomMeetingDto findZoomMeetingById(@Valid Integer meetingId) {
		return zoomMeetingRepository.findById(meetingId.toString()).map(this::mapToZoomMeetingtDto).orElse(null);

	}

	public ZoomMeetingDto deleteMeetingById(@Valid Integer meetingId) {
		Optional<ZoomMeetings> optionalMeeting = zoomMeetingRepository.findById(meetingId.toString());
		if (optionalMeeting.isPresent()) {
			ZoomMeetings zoomMeeting = optionalMeeting.get();
			zoomMeetingRepository.delete(zoomMeeting);
			try {
				meetingSchedulerService.cancelReminder(meetingId);
			} catch (SchedulerException e) {
				logger.error("The reminder for Zoom meeting {} could not be removed", meetingId, e);
			}

			return mapToZoomMeetingtDto(zoomMeeting);
		} else {
			return null;
		}
	}

	public List<ZoomMeetingDto> findMeetingsByPlace(String place) {
		List<ZoomMeetings> zoomMeetings = zoomMeetingRepository.findByPlace(place);
		return zoomMeetings.stream().map(this::mapToZoomMeetingtDto).collect(Collectors.toList());
	}

	private ZoomMeetingDto mapToZoomMeetingtDto(ZoomMeetings zoomMeeting) {
		ZoomMeetingDto zoomMeetingDto = new ZoomMeetingDto();
		zoomMeetingDto.setPlace(zoomMeeting.getPlace());
		zoomMeetingDto.setDescription(zoomMeeting.getDescription());
		zoomMeetingDto.setDay(zoomMeeting.getDay());
		zoomMeetingDto.setZoomId(zoomMeeting.getZoomId());
		zoomMeetingDto.setZoomLink(zoomMeeting.getZoomLink());
		zoomMeetingDto.setTime(zoomMeeting.getTime());
		zoomMeetingDto.setTimeZone(zoomMeeting.getTimeZone());
		zoomMeetingDto.setDistrict(zoomMeeting.getDistrict());
		zoomMeetingDto.setLengthMinutes(zoomMeeting.getLengthMinutes());
		return zoomMeetingDto;

	}

	public String getLocalMeetingTime(String utcDateTime, String userTimeZone) {
		ZonedDateTime zonedUtc = ZonedDateTime.parse(utcDateTime, DateTimeFormatter.ISO_ZONED_DATE_TIME);
		ZonedDateTime localDateTime = zonedUtc.withZoneSameInstant(ZoneId.of(userTimeZone));
		return localDateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z"));
	}

}
