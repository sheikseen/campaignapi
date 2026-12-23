package com.shiel.campaignapi.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.config.IndiaTime;
import com.shiel.campaignapi.dto.MeetingAttendanceRequest;
import com.shiel.campaignapi.dto.MeetingDto;
import com.shiel.campaignapi.entity.Meeting;
import com.shiel.campaignapi.entity.MeetingAttendance;
import com.shiel.campaignapi.repository.MeetingAttendanceRepository;
import com.shiel.campaignapi.repository.MeetingRepository;

import jakarta.validation.Valid;

@Service
public class MeetingService {

	private final MeetingRepository meetingRepository;
	private static final Logger logger = LoggerFactory.getLogger(MeetingService.class);

	private static final Pattern WEEK_OF_MONTH = Pattern.compile("\\b([1-5])\\s*(?:st|nd|rd|th)\\b");
	private static final Pattern EVERY_DAY = Pattern.compile("\\b(daily|every\\s*day)\\b");
	private final PushNotificationService pushNotificationService;
	private final MeetingAttendanceRepository attendanceRepository;
	private static final int MOST_PEOPLE = 100_000;

	public MeetingService(MeetingRepository meetingRepository, PushNotificationService pushNotificationService,
			MeetingAttendanceRepository attendanceRepository) {
		this.attendanceRepository = attendanceRepository;
		this.meetingRepository = meetingRepository;
		this.pushNotificationService = pushNotificationService;
	}

	/** These meetings have no time of their own, and people have to travel, so the reminder comes the evening before. */
	@Scheduled(cron = "0 0 18 * * *", zone = "Asia/Kolkata")
	public void remindOfTomorrow() {
		remindOf(LocalDate.now(IndiaTime.INDIA).plusDays(1));
	}

	void remindOf(LocalDate date) {
		for (Meeting meeting : meetingRepository.findAll()) {
			if (meeting.isReminder() && meetsOn(meeting.getDay(), date)) {
				pushNotificationService.announce(meeting.getTitle().trim() + " meeting tomorrow",
						meeting.getPlace().trim() + "\n" + meeting.getDescription());
			}
		}
	}

	public Meeting setReminder(Long meetingId, boolean reminder) {
		Meeting meeting = meetingRepository.findById(meetingId.toString()).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meeting not found with ID: " + meetingId));
		LocalDate today = LocalDate.now(IndiaTime.INDIA);
		// Two months are not enough to find a 5th Saturday.
		if (reminder && today.datesUntil(today.plusYears(1)).noneMatch(date -> meetsOn(meeting.getDay(), date))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No date can be read from \"" + meeting.getDay()
					+ "\". Edit the day first, for example \"Every 1st Saturday\".");
		}
		meeting.setReminder(reminder);
		return meetingRepository.save(meeting);
	}

	public List<MeetingAttendance> findAttendance() {
		return attendanceRepository.findAllByOrderByDate();
	}

	/** A second count for the same date replaces the first. */
	public MeetingAttendance saveAttendance(Long meetingId, MeetingAttendanceRequest request) {
		if (!meetingRepository.existsById(meetingId.toString())) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Meeting not found with ID: " + meetingId);
		}
		if (request.date() == null || request.date().isAfter(LocalDate.now(IndiaTime.INDIA))) {
			throw new IllegalArgumentException("Choose a date that is not in the future");
		}
		if (IntStream.of(request.men(), request.women(), request.children(), request.newPeople())
				.anyMatch(count -> count < 0 || count > MOST_PEOPLE)) {
			throw new IllegalArgumentException("Every count must be from 0 to " + MOST_PEOPLE);
		}
		int total = request.men() + request.women() + request.children();
		if (total == 0 || request.newPeople() > total) {
			throw new IllegalArgumentException(
					total == 0 ? "Enter how many people came" : "There cannot be more new people than people in total");
		}
		MeetingAttendance attendance = attendanceRepository.findByMeetingIdAndDate(meetingId, request.date())
				.orElseGet(() -> new MeetingAttendance(meetingId, request.date()));
		attendance.setCounts(request.men(), request.women(), request.children(), request.newPeople());
		return attendanceRepository.save(attendance);
	}

	public MeetingAttendance deleteAttendance(Long attendanceId) {
		MeetingAttendance attendance = attendanceRepository.findById(attendanceId).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This attendance is already deleted."));
		attendanceRepository.delete(attendance);
		return attendance;
	}

	/** Reads free text such as "Every 1st Saturday". The dashboard has the same rules in schedule.ts. */
	static boolean meetsOn(String day, LocalDate date) {
		String text = day.toLowerCase(Locale.ROOT);
		if (EVERY_DAY.matcher(text).find()) {
			return true;
		}
		if (!text.contains(date.getDayOfWeek().name().toLowerCase(Locale.ROOT))) {
			return false;
		}
		if (text.matches("(?s).*\\blast\\b.*")) {
			return date.getDayOfMonth() + 7 > date.lengthOfMonth();
		}
		List<Integer> weeks = WEEK_OF_MONTH.matcher(text).results().map(match -> Integer.valueOf(match.group(1))).toList();
		return weeks.isEmpty() || weeks.contains((date.getDayOfMonth() + 6) / 7);
	}

	public Meeting saveMeeting(MeetingDto meetingDto) {
		logger.info("Save meeting: {}", meetingDto);
		try {
			Meeting meeting = new Meeting();
			meeting.setTitle(meetingDto.getTitle());
			meeting.setPlace(meetingDto.getPlace());
			meeting.setDescription(meetingDto.getDescription());
			meeting.setDay(meetingDto.getDay());
			meeting.setMap(meetingDto.getMap());
			meeting.setImage(meetingDto.getImage());
			meeting.setCategory(meetingDto.getCategory());
			return meetingRepository.save(meeting);
		} catch (Exception e) {
			logger.error("Error saving meeting: {}", meetingDto, e);
			throw new RuntimeException("Error saving meeting", e);
		}
	}

	public boolean existsByTitle(String title) {
		return meetingRepository.existsByTitle(title);
	}

	public List<Meeting> findAllMeetings() {
		List<Meeting> meetings = new ArrayList<>();
		meetingRepository.findAll().forEach(meetings::add);
		return meetings;
	}

	public Meeting updateMeeting(MeetingDto meetingDto) {
		logger.info("Updating meeting: {}", meetingDto);
		try {
			Optional<Meeting> optionalMeeting = meetingRepository.findById(meetingDto.getMeetingId().toString());
			if (optionalMeeting.isPresent()) {
				Meeting meeting = optionalMeeting.get();

				meeting.setTitle(meetingDto.getTitle());
				meeting.setPlace(meetingDto.getPlace());
				meeting.setDescription(meetingDto.getDescription());
				meeting.setDay(meetingDto.getDay());
				meeting.setMap(meetingDto.getMap());
				meeting.setImage(meetingDto.getImage());
				meeting.setCategory(meetingDto.getCategory());
				return meetingRepository.save(meeting);
			} else {
				logger.warn("Meeting not found with ID: {}", meetingDto.getMeetingId());
				return null;
			}

		} catch (Exception e) {
			logger.error("Error updating meeting: {}", meetingDto, e);
			throw new RuntimeException("Error updating meeting", e);
		}

	}

	public MeetingDto findMeetingById(@Valid String meetingId) {
		return meetingRepository.findById(meetingId).map(this::mapToMeetingtDto).orElse(null);

	}

	/** The attendance of the meeting goes too, because nothing could show it any more. */
	@Transactional
	public MeetingDto deleteMeetingById(@Valid Long meetingId) {
		logger.info("Deleting meeting by ID: {}", meetingId);
		try {
			Optional<Meeting> optionalMeeting = meetingRepository.findById(meetingId.toString());
			if (optionalMeeting.isPresent()) {
				Meeting meeting = optionalMeeting.get();
				attendanceRepository.deleteByMeetingId(meetingId);
				meetingRepository.delete(meeting);

				return mapToMeetingtDto(meeting);
			} else {

				return null;
			}
		} catch (Exception e) {
			logger.error("Error deleting meeting by ID: {}", meetingId, e);
			throw new RuntimeException("Error deleting meeting", e);
		}
	}

	private MeetingDto mapToMeetingtDto(Meeting meeting) {
		MeetingDto meetingDto = new MeetingDto();
		meetingDto.setTitle(meeting.getTitle());
		meetingDto.setDescription(meeting.getDescription());
		meetingDto.setPlace(meeting.getPlace());
		meetingDto.setDay(meeting.getDay());
		meetingDto.setMap(meeting.getMap());
		meetingDto.setImage(meeting.getImage());
		meetingDto.setCategory(meeting.getCategory());
		return meetingDto;

	}

}
