package com.shiel.campaignapi.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.shiel.campaignapi.config.IndiaTime;
import com.shiel.campaignapi.entity.Booking.BookingStatus;
import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.Event.EventStatus;
import com.shiel.campaignapi.repository.BookingRepository;
import com.shiel.campaignapi.repository.EventRepository;

/** Reminds the people who booked, the evening before their event starts. */
@Service
public class EventReminderService {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
			.withZone(IndiaTime.INDIA);

	private final EventRepository eventRepository;
	private final BookingRepository bookingRepository;
	private final PushNotificationService pushNotificationService;

	public EventReminderService(EventRepository eventRepository, BookingRepository bookingRepository,
			PushNotificationService pushNotificationService) {
		this.eventRepository = eventRepository;
		this.bookingRepository = bookingRepository;
		this.pushNotificationService = pushNotificationService;
	}

	@Scheduled(cron = "0 0 18 * * *", zone = "Asia/Kolkata")
	public void remindOfTomorrow() {
		remindOf(LocalDate.now(IndiaTime.INDIA).plusDays(1));
	}

	void remindOf(LocalDate date) {
		for (Event event : eventRepository.findByStartDateGreaterThanEqualAndStartDateLessThan(startOf(date),
				startOf(date.plusDays(1)))) {
			if (event.getStatus() == EventStatus.CANCELLED || event.getStatus() == EventStatus.COMPLETED) {
				continue;
			}
			// DEPENDENT: only the family is coming, and their phone is the one of the person who booked.
			Set<String> userIds = bookingRepository
					.findByEventIdAndBookingStatusIn(event, List.of(BookingStatus.CONFIRMED, BookingStatus.DEPENDENT))
					.stream().map(booking -> booking.getUserId().getUserId().toString()).collect(Collectors.toSet());
			if (!userIds.isEmpty()) {
				pushNotificationService.announceTo(userIds, event.getTitle().trim() + " starts tomorrow",
						TIME.format(event.getStartDate().toInstant()) + ", " + event.getPlace().trim());
			}
		}
	}

	private static Date startOf(LocalDate date) {
		return Date.from(date.atStartOfDay(IndiaTime.INDIA).toInstant());
	}
}
