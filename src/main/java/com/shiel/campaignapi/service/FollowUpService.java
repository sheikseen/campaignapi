package com.shiel.campaignapi.service;

import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.config.IndiaTime;
import com.shiel.campaignapi.dto.FollowUpDto;
import com.shiel.campaignapi.dto.FollowUpRequest;
import com.shiel.campaignapi.dto.PageResponse;
import com.shiel.campaignapi.entity.Booking;
import com.shiel.campaignapi.entity.Booking.BookingStatus;
import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.Event.EventStatus;
import com.shiel.campaignapi.entity.FollowUp;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.repository.BookingRepository;
import com.shiel.campaignapi.repository.FollowUpRepository;
import com.shiel.campaignapi.repository.UserRepository;

/** Members who used to come and have not booked for a long time, so that someone can call them. */
@Service
public class FollowUpService {
	private static final int MAX_NOTE = 255;

	private final FollowUpRepository followUpRepository;
	private final BookingRepository bookingRepository;
	private final UserRepository userRepository;

	public FollowUpService(FollowUpRepository followUpRepository, BookingRepository bookingRepository,
			UserRepository userRepository) {
		this.followUpRepository = followUpRepository;
		this.bookingRepository = bookingRepository;
		this.userRepository = userRepository;
	}

	public PageResponse<FollowUpDto> findMissing(int months, String q, FollowUp.Status status, Pageable pageable) {
		if (months < 1 || months > 120) {
			throw new IllegalArgumentException("months must be from 1 to 120");
		}
		String search = "%" + (q == null ? "" : q.trim().toLowerCase(Locale.ROOT).replaceAll("([!%_])", "!$1")) + "%";
		Page<User> members = followUpRepository.findMissing(
				Date.from(ZonedDateTime.now(IndiaTime.INDIA).minusMonths(months).toInstant()), search,
				status == null ? List.of(FollowUp.Status.values()) : List.of(status),
				status == null || status == FollowUp.Status.TO_CALL,
				// The order is fixed, and sorting by a column of the table is not supported.
				PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));

		List<User> users = members.getContent();
		Map<Integer, List<Booking>> bookings = bookingRepository.findByUserIdIn(users).stream()
				.filter(FollowUpService::counts).collect(Collectors.groupingBy(b -> b.getUserId().getUserId()));
		Map<Integer, FollowUp> contacts = followUpRepository.findAllById(users.stream().map(User::getUserId).toList())
				.stream().collect(Collectors.toMap(FollowUp::getUserId, Function.identity()));
		return PageResponse.of(members.map(user -> describe(user, bookings.getOrDefault(user.getUserId(), List.of()),
				contacts.get(user.getUserId()))));
	}

	public User save(Integer userId, FollowUpRequest request, String staff) {
		if (request.status() == null) {
			throw new IllegalArgumentException("Choose what happened");
		}
		String note = request.note() == null || request.note().isBlank() ? null : request.note().trim();
		if (note != null && note.length() > MAX_NOTE) {
			throw new IllegalArgumentException("The note can have " + MAX_NOTE + " characters at most");
		}
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This member was not found."));
		followUpRepository.save(new FollowUp(userId, request.status(), note, staff, new Date()));
		return user;
	}

	/** The same rules as in FollowUpRepository.LAST_EVENT. */
	private static boolean counts(Booking booking) {
		Event event = booking.getEventId();
		return booking.getBookingStatus() != null && booking.getBookingStatus() != BookingStatus.CANCELLED
				&& booking.getBookingStatus() != BookingStatus.REJECTED && event != null && event.getEndDate() != null
				&& event.getStatus() != EventStatus.CANCELLED;
	}

	private static FollowUpDto describe(User user, List<Booking> bookings, FollowUp contact) {
		Event last = bookings.stream().map(Booking::getEventId).max(Comparator.comparing(Event::getEndDate)).orElse(null);
		boolean current = contact != null && (last == null || contact.getUpdatedAt().after(last.getEndDate()));
		return new FollowUpDto(user.getUserId(), user.getFullName(), user.getPhone(), user.getPlace(),
				last == null ? null : last.getTitle(), last == null ? null : last.getEndDate(), bookings.size(),
				current ? contact.getStatus() : FollowUp.Status.TO_CALL, contact == null ? null : contact.getNote(),
				contact == null ? null : contact.getUpdatedBy(), contact == null ? null : contact.getUpdatedAt());
	}
}
