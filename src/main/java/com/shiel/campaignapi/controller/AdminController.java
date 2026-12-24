package com.shiel.campaignapi.controller;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.multipart.MultipartFile;
import com.shiel.campaignapi.entity.ActivityLog;
import com.shiel.campaignapi.entity.ActivityLog.Action;
import com.shiel.campaignapi.entity.ZoomMeetings;
import com.shiel.campaignapi.dto.BookingRequest;
import com.shiel.campaignapi.dto.MemberDetailsRequest;
import com.shiel.campaignapi.dto.MemberDto;
import com.shiel.campaignapi.dto.NewMemberRequest;
import com.shiel.campaignapi.service.ActivityLogService;
import com.shiel.campaignapi.service.AuthenticationService;
import com.shiel.campaignapi.service.EventReminderService;
import com.shiel.campaignapi.dto.FollowUpDto;
import com.shiel.campaignapi.dto.FollowUpRequest;
import com.shiel.campaignapi.dto.MeetingAttendanceRequest;
import com.shiel.campaignapi.dto.MeetingDto;
import com.shiel.campaignapi.entity.FollowUp;
import com.shiel.campaignapi.entity.MeetingAttendance;
import com.shiel.campaignapi.service.FollowUpService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.shiel.campaignapi.service.ImageService;
import com.shiel.campaignapi.service.ZoomMeetingService;
import java.time.LocalDate;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.dto.AttendanceDto;
import com.shiel.campaignapi.dto.BookingDto;
import com.shiel.campaignapi.dto.EventDto;
import com.shiel.campaignapi.dto.PageResponse;
import com.shiel.campaignapi.dto.RevenueReportDto;
import com.shiel.campaignapi.dto.SignupUserDto;
import com.shiel.campaignapi.entity.Booking;
import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.Meeting;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.service.AdminService;
import com.shiel.campaignapi.service.BookingService;
import com.shiel.campaignapi.service.MeetingService;

/** For the dashboard only. SecurityConfiguration opens events, bookings and images to managers; the rest is for admins. */
@RestController
@RequestMapping("/admin")
public class AdminController {
	private final AdminService adminService;
	private final BookingService bookingService;
	private final ZoomMeetingService zoomMeetingService;
	private final MeetingService meetingService;
	private final ImageService imageService;
	private final ActivityLogService activityLog;
	private final AuthenticationService authenticationService;
	private final EventReminderService eventReminderService;
	private final FollowUpService followUpService;

	public AdminController(AdminService adminService, BookingService bookingService,
			ZoomMeetingService zoomMeetingService, MeetingService meetingService, ImageService imageService,
			ActivityLogService activityLog, AuthenticationService authenticationService,
			EventReminderService eventReminderService, FollowUpService followUpService) {
		this.followUpService = followUpService;
		this.eventReminderService = eventReminderService;
		this.authenticationService = authenticationService;
		this.adminService = adminService;
		this.bookingService = bookingService;
		this.zoomMeetingService = zoomMeetingService;
		this.meetingService = meetingService;
		this.imageService = imageService;
		this.activityLog = activityLog;
	}

	@GetMapping("/users")
	public PageResponse<SignupUserDto> getUsers(@RequestParam(required = false) String q,
			@RequestParam(required = false) String role, @RequestParam(required = false) User.UserStatus status,
			@PageableDefault(size = 20, sort = "userId", direction = Sort.Direction.DESC) Pageable pageable) {
		return adminService.findUsers(q, role, status, pageable);
	}

	@GetMapping("/events")
	public PageResponse<EventDto> getEvents(@RequestParam(required = false) String q,
			@RequestParam(required = false) Event.EventStatus status,
			@PageableDefault(size = 20, sort = "eventId", direction = Sort.Direction.DESC) Pageable pageable) {
		return adminService.findEvents(q, status, pageable);
	}

	@GetMapping("/bookings")
	public PageResponse<BookingDto> getBookings(@RequestParam(required = false) String q,
			@RequestParam(required = false) Long eventId, @RequestParam(required = false) Booking.BookingStatus status,
			@RequestParam(defaultValue = "false") boolean firstCamp,
			@RequestParam(defaultValue = "false") boolean needsRoom,
			@PageableDefault(size = 20, sort = "bookingId", direction = Sort.Direction.DESC) Pageable pageable) {
		return adminService.findBookings(q, eventId, status, firstCamp, needsRoom, pageable);
	}

	/** Adds a booking for a member who does not use the app. */
	@PostMapping("/bookings")
	public BookingDto addBooking(@RequestBody BookingRequest request) {
		BookingDto booking = bookingService.addBookingFor(request);
		activityLog.record(Action.BOOKING_ADDED, booking.getBookingId(), booking.getUser().getFullName() + ", "
				+ booking.getEvent().getTitle() + ", " + booking.getBookingNo());
		return booking;
	}

	@PostMapping("/bookings/{bookingId}/room")
	public BookingDto setNeedsRoom(@PathVariable Long bookingId, @RequestParam boolean needed) {
		BookingDto booking = bookingService.setNeedsRoom(bookingId, needed);
		activityLog.record(Action.BOOKING_ROOM_CHANGED, bookingId, booking.getUser().getFullName() + ", "
				+ booking.getEvent().getTitle() + ", " + (needed ? "needs a room" : "needs no room"));
		return booking;
	}

	/** true: the member is not shown as new any more. */
	@PostMapping("/bookings/members/{userId}/came-before")
	public Map<String, Boolean> setCameBefore(@PathVariable Integer userId, @RequestParam boolean cameBefore) {
		User member = bookingService.setCameBefore(userId, cameBefore);
		activityLog.record(Action.USER_UPDATED, userId,
				member.getFullName() + (cameBefore ? ", came to camps before" : ", new member"));
		return Map.of("cameBefore", cameBefore);
	}

	@GetMapping("/bookings/members")
	public List<MemberDto> findMembers(@RequestParam String q) {
		return adminService.findMembers(q);
	}

	@PostMapping("/bookings/members")
	public MemberDto addMember(@RequestBody NewMemberRequest request) {
		User member = authenticationService.addMember(request);
		activityLog.record(Action.USER_ADDED, member.getUserId(), member.getFullName());
		return MemberDto.of(member);
	}

	/** Corrects the details of the person who booked. */
	@PostMapping("/bookings/{bookingId}/member")
	public MemberDto updateMember(@PathVariable Long bookingId, @RequestBody MemberDetailsRequest request) {
		User member = bookingService.updateMember(bookingId, request);
		activityLog.record(Action.USER_UPDATED, member.getUserId(), member.getFullName());
		return MemberDto.of(member);
	}

	/** On: every phone is reminded the evening before. Off: only the people who booked. */
	@PostMapping("/events/{eventId}/reminder")
	public Event setEventReminder(@PathVariable Long eventId, @RequestParam boolean reminder) {
		Event event = eventReminderService.setReminder(eventId, reminder);
		activityLog.record(Action.EVENT_UPDATED, eventId, event.getTitle());
		return event;
	}

	@GetMapping("/events/{eventId}/attendance-report")
	public AttendanceDto getAttendanceReport(@PathVariable Long eventId) {
		return bookingService.getAttendance(eventId);
	}

	@GetMapping("/events/{eventId}/attendance-report.csv")
	public ResponseEntity<String> downloadAttendanceCsv(@PathVariable Long eventId) {
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=attendance-event-" + eventId + ".csv")
				.header(HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8")
				.body(adminService.getAttendanceCsv(eventId));
	}

	/** Includes the meetings that are switched off, which /zoom-meetings/all leaves out. */
	@GetMapping("/zoom-meetings")
	public List<ZoomMeetings> getZoomMeetings() {
		return zoomMeetingService.findAllMeetings();
	}

	@PostMapping("/zoom-meetings/{meetingId}/active")
	public ZoomMeetings setZoomMeetingActive(@PathVariable Integer meetingId, @RequestParam boolean active) {
		ZoomMeetings meeting = zoomMeetingService.setActive(meetingId, active);
		activityLog.record(active ? Action.ZOOM_SWITCHED_ON : Action.ZOOM_SWITCHED_OFF, meetingId, meeting.getPlace());
		return meeting;
	}

	@PostMapping("/zoom-meetings/{meetingId}/reminder")
	public ZoomMeetings setZoomMeetingReminder(@PathVariable Integer meetingId, @RequestParam boolean reminder) {
		ZoomMeetings meeting = zoomMeetingService.setReminder(meetingId, reminder);
		activityLog.record(Action.ZOOM_UPDATED, meetingId, meeting.getPlace());
		return meeting;
	}

	/** Whether the mobile app shows the meeting as live while it is on. */
	@PostMapping("/zoom-meetings/{meetingId}/live")
	public ZoomMeetings setZoomMeetingShowLive(@PathVariable Integer meetingId, @RequestParam boolean showLive) {
		ZoomMeetings meeting = zoomMeetingService.setShowLive(meetingId, showLive);
		activityLog.record(Action.ZOOM_UPDATED, meetingId, meeting.getPlace());
		return meeting;
	}

	@PostMapping("/meetings/{meetingId}/reminder")
	public Meeting setMeetingReminder(@PathVariable Long meetingId, @RequestParam boolean reminder) {
		Meeting meeting = meetingService.setReminder(meetingId, reminder);
		activityLog.record(Action.MEETING_UPDATED, meetingId, meeting.getTitle());
		return meeting;
	}

	/** Of all meetings, oldest first. */
	@GetMapping("/meetings/attendance")
	public List<MeetingAttendance> getMeetingAttendance() {
		return meetingService.findAttendance();
	}

	@PostMapping("/meetings/{meetingId}/attendance")
	public MeetingAttendance saveMeetingAttendance(@PathVariable Long meetingId,
			@RequestBody MeetingAttendanceRequest request) {
		MeetingAttendance attendance = meetingService.saveAttendance(meetingId, request);
		activityLog.record(Action.MEETING_ATTENDANCE_SAVED, meetingId, describe(attendance));
		return attendance;
	}

	@DeleteMapping("/meetings/attendance/{attendanceId}")
	public MeetingAttendance deleteMeetingAttendance(@PathVariable Long attendanceId) {
		MeetingAttendance attendance = meetingService.deleteAttendance(attendanceId);
		activityLog.record(Action.MEETING_ATTENDANCE_DELETED, attendance.getMeetingId(), describe(attendance));
		return attendance;
	}

	private String describe(MeetingAttendance attendance) {
		MeetingDto meeting = meetingService.findMeetingById(attendance.getMeetingId().toString());
		return (meeting == null ? "" : meeting.getTitle().trim() + ", ") + attendance.getDate() + ", "
				+ (attendance.getMen() + attendance.getWomen() + attendance.getChildren()) + " people";
	}

	/** Members who have not booked for some months. */
	@GetMapping("/follow-ups")
	public PageResponse<FollowUpDto> getFollowUps(@RequestParam(defaultValue = "6") int months,
			@RequestParam(required = false) String q, @RequestParam(required = false) FollowUp.Status status,
			@PageableDefault(size = 20) Pageable pageable) {
		return followUpService.findMissing(months, q, status, pageable);
	}

	/** The note is left out of the log, because it can be personal. */
	@PostMapping("/follow-ups/{userId}")
	public Map<String, String> saveFollowUp(@PathVariable Integer userId, @RequestBody FollowUpRequest request,
			@AuthenticationPrincipal User staff) {
		User member = followUpService.save(userId, request, staff.getFullName());
		activityLog.record(Action.USER_FOLLOWED_UP, userId, member.getFullName());
		return Map.of("status", request.status().name());
	}

	@PostMapping("/images")
	public Map<String, String> uploadImage(@RequestParam MultipartFile file) throws IOException {
		return Map.of("url", imageService.save(file));
	}

	/** type is the start of an action: EVENT, BOOKING, USER, BOOK, MEETING, ZOOM, SOCIAL, VIDEO or ARTICLE. */
	@GetMapping("/activity")
	public PageResponse<ActivityLog> getActivity(@RequestParam(required = false) String q,
			@RequestParam(required = false) String type,
			@PageableDefault(size = 20, sort = "activityId", direction = Sort.Direction.DESC) Pageable pageable) {
		return adminService.findActivity(q, type, pageable);
	}

	@GetMapping("/reports/revenue")
	public RevenueReportDto getRevenue(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(defaultValue = "day") String groupBy) {
		return adminService.getRevenue(from, to, groupBy);
	}
}
