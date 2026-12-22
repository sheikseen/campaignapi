package com.shiel.campaignapi.controller;

import com.shiel.campaignapi.entity.ActivityLog.Action;
import com.shiel.campaignapi.service.ActivityLogService;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.config.CurrentUser;
import com.shiel.campaignapi.dto.AttendanceDto;
import com.shiel.campaignapi.dto.BookingDto;
import com.shiel.campaignapi.dto.CheckInRequest;
import com.shiel.campaignapi.entity.Booking;
import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.service.BookingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/booking")
public class BookingController {

	@Autowired
	BookingService bookingService;
	

	@Autowired
	ActivityLogService activityLog;

	@PostMapping("/add")
	public ResponseEntity<?> addBooking(@RequestBody BookingDto bookingDto) {
		
		Booking booking = bookingService.saveBooking(bookingDto);
		return ResponseEntity.ok(booking);
	}

	@GetMapping("/all")
	public ResponseEntity<?> getAllBooking() {
		List<BookingDto> bookings = bookingService.findAllBookings();
		if (bookings.isEmpty()) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No bookings found");
		}
		return ResponseEntity.ok(bookings);
	}

	@GetMapping("/{bookingId}")
	public ResponseEntity<BookingDto> getBookingWithDependents(@PathVariable Long bookingId) {
		BookingDto bookingDto = bookingService.getBookingWithDependents(bookingId);
		return ResponseEntity.ok(bookingDto);
	}

	@PostMapping("/update/{id}")
	public ResponseEntity<Booking> updateBooking(@PathVariable("id") Long bookingId,
			@Valid @RequestBody BookingDto bookingDto) {
		if (!bookingId.equals(bookingDto.getBookingId())) {
			return ResponseEntity.badRequest().body(null);
		}

		Booking updatedBooking = bookingService.updateBooking(bookingDto);
		activityLog.record(Action.BOOKING_STATUS_CHANGED, bookingId,
				describe(updatedBooking) + ", now " + updatedBooking.getBookingStatus().name().toLowerCase());
		return ResponseEntity.ok(updatedBooking);
	}

	@PostMapping("/restore/{bookingId}")
	public ResponseEntity<BookingDto> restoreBooking(@PathVariable Long bookingId) {
		BookingDto booking = bookingService.restoreBooking(bookingId);
		activityLog.record(Action.BOOKING_RESTORED, bookingId, describe(booking));
		return ResponseEntity.ok(booking);
	}

	@PostMapping("/{bookingId}/check-in")
	public ResponseEntity<BookingDto> checkIn(@PathVariable Long bookingId,
			@RequestBody(required = false) CheckInRequest request) {
		BookingDto booking = bookingService.setCheckedIn(bookingId, request, true);
		activityLog.record(Action.BOOKING_CHECKED_IN, bookingId, describe(booking) + ", " + people(request) + payment(request));
		return ResponseEntity.ok(booking);
	}

	/** Corrects what was received from people who are already checked in. */
	@PostMapping("/{bookingId}/payment")
	public ResponseEntity<BookingDto> changePayment(@PathVariable Long bookingId, @RequestBody CheckInRequest request) {
		BookingDto booking = bookingService.changePayment(bookingId, request);
		activityLog.record(Action.BOOKING_PAYMENT_CHANGED, bookingId,
				describe(booking) + ", " + people(request) + payment(request));
		return ResponseEntity.ok(booking);
	}

	@PostMapping("/{bookingId}/undo-check-in")
	public ResponseEntity<BookingDto> undoCheckIn(@PathVariable Long bookingId,
			@RequestBody(required = false) CheckInRequest request) {
		BookingDto booking = bookingService.setCheckedIn(bookingId, request, false);
		activityLog.record(Action.BOOKING_CHECK_IN_UNDONE, bookingId, describe(booking) + ", " + people(request));
		return ResponseEntity.ok(booking);
	}

	@GetMapping("/event/{eventId}/attendance")
	public ResponseEntity<AttendanceDto> getAttendance(@PathVariable Long eventId) {
		return ResponseEntity.ok(bookingService.getAttendance(eventId));
	}

	@GetMapping("/event/{eventId}")
	public ResponseEntity<?> getBookingsByEventId(@PathVariable Event eventId) {
		List<BookingDto> bookings = bookingService.findBookingsByEventId(eventId);
		if (bookings.isEmpty()) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No bookings found for the specified event");
		} else {
			return ResponseEntity.ok(bookings);
		}
	}

	@GetMapping("/user/{userId}")
	public ResponseEntity<?> getBookingsByUserId(@PathVariable User userId) {
		CurrentUser.requireSelfOrAdmin(userId.getUserId());
		List<BookingDto> bookings = bookingService.findBookingsByUserId(userId);
		if (bookings.isEmpty()) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No bookings found for the specified User");
		} else {
			return ResponseEntity.ok(bookings);
		}
	}

	@DeleteMapping("/delete/{bookingId}")
	public ResponseEntity<Booking> cancelBooking(@PathVariable Long bookingId) {
		Booking updatedBooking = bookingService.cancelBooking(bookingId);
		activityLog.record(Action.BOOKING_CANCELLED, bookingId, describe(updatedBooking));
		return ResponseEntity.ok(updatedBooking);
	}

	@GetMapping("/isUserBooked")
	public ResponseEntity<Boolean> isUserBookedForEvent(@RequestParam User userId, @RequestParam Event eventId) {
		CurrentUser.requireSelfOrAdmin(userId.getUserId());
		boolean isBooked = bookingService.isUserBookedForEvent(userId, eventId);
		return ResponseEntity.ok(isBooked);
	}

	@GetMapping("/download/{eventId}")
	public ResponseEntity<byte[]> downloadAllBookings(@PathVariable Long eventId) {
		byte[] pdfBytes = bookingService.generateBookingsPdf(eventId);
	    return ResponseEntity.ok()
	        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=booking_report.pdf")
	        .contentType(MediaType.APPLICATION_PDF)
	        .body(pdfBytes);
	}
	
	@GetMapping("/download-pdf")
	public ResponseEntity<byte[]> downloadPdf(@RequestParam Long eventId) {
	    byte[] pdfBytes = bookingService.generateBookingsPdf(eventId);
	    return ResponseEntity.ok()
	        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=booking_report.pdf")
	        .contentType(MediaType.APPLICATION_PDF)
	        .body(pdfBytes);
	}

	private static String describe(Booking booking) {
		return describe(booking.getBookingNo(), booking.getUserId().getFullName(), booking.getEventId().getTitle());
	}

	private static String describe(BookingDto booking) {
		return describe(booking.getBookingNo(), booking.getUser().getFullName(), booking.getEvent().getTitle());
	}

	private static String describe(String bookingNo, String person, String event) {
		return person + ", " + event + ", " + bookingNo;
	}

	private static String payment(CheckInRequest request) {
		if (request == null || request.received() == null) {
			return "";
		}
		return request.received().signum() == 0 ? ", nothing received"
				: ", received " + request.received().toPlainString() + " " + request.receivedVia();
	}

	private static String people(CheckInRequest request) {
		int count = request == null ? 0
				: (request.self() ? 1 : 0) + (request.dependentIds() == null ? 0 : request.dependentIds().size());
		return count == 0 ? "everyone" : count == 1 ? "1 person" : count + " people";
	}
}
