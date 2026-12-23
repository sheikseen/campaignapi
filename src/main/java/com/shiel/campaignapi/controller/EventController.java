package com.shiel.campaignapi.controller;

import com.shiel.campaignapi.entity.ActivityLog.Action;
import com.shiel.campaignapi.service.ActivityLogService;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.config.IndiaTime;
import com.shiel.campaignapi.dto.EventDto;
import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.Event.EventStatus;
import com.shiel.campaignapi.service.EventService;
import com.shiel.campaignapi.service.PushNotificationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/events")
public class EventController {

	@Autowired
	EventService eventService;

	@Autowired
	ActivityLogService activityLog;

	@Autowired
	PushNotificationService pushNotificationService;

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
			.withZone(IndiaTime.INDIA);

	@PostMapping("/add")
	public ResponseEntity<?> addEvent(@RequestBody EventDto eventDto) {
		if (eventService.existsByTitle(eventDto.getTitle())) {
			return ResponseEntity.badRequest().body("Event title is already taken!");
		}
		if (!eventService.isValidDate(eventDto.getStartDate(), eventDto.getEndDate())) {
			return ResponseEntity.badRequest()
					.body("Start date must be before end date and both dates must be in the future");
		}
		if (eventDto.getChildAmount() == null || eventDto.getAdultAmount() == null) {
			return ResponseEntity.badRequest().body("Adult amount and child amount are required.");
		}
		if (eventDto.getChildAmount().compareTo(eventDto.getAdultAmount()) > 0) {
			return ResponseEntity.badRequest()
					.body("Child amount cannot be more than adult amount.");
		}
		String eventid = eventService.saveEvent(eventDto);
		activityLog.record(Action.EVENT_ADDED, Long.valueOf(eventid), eventDto.getTitle());
		String from = DAY.format(eventDto.getStartDate().toInstant());
		String to = DAY.format(eventDto.getEndDate().toInstant());
		pushNotificationService.announce("New event: " + eventDto.getTitle(),
				eventDto.getPlace() + ", " + (from.equals(to) ? from : from + " to " + to));
		String message = String.format("Event %s registered successfully!", eventid);
		return ResponseEntity.ok(message);
	}

	@GetMapping("/all")
	public ResponseEntity<?> getAllEvent() {
		List<EventDto> events = eventService.findAllEvents();
		if (events.isEmpty()) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No Events found");
		} else {
			return ResponseEntity.ok().body(events);
		}

	}

	@GetMapping("{eventId}")
	public ResponseEntity<?> getEventById(@PathVariable("eventId") @Valid String eventId) {
		if (eventId.isBlank()) {
			return ResponseEntity.badRequest().body("Event Id cannot be null");
		}
		EventDto eventDto = eventService.findEventById(eventId);
		if (eventDto == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No Events found");
		} else {
			return ResponseEntity.ok().body(eventDto);
		}
	}

	@PostMapping("/update/{eventId}")
	public ResponseEntity<?> updateEvent(@PathVariable("eventId") @Valid Long eventId,
			@Valid @RequestBody EventDto eventDto) {

		if (eventDto == null || eventId == null) {
			return ResponseEntity.badRequest().body("Request cannot be empty ");
		}

		if (!eventId.equals(eventDto.getEventId())) {
			return ResponseEntity.badRequest().body("Invalid Event ID in the request");

		}

		if (!eventService.isValidDate(eventDto.getStartDate(), eventDto.getEndDate())) {
			return ResponseEntity.badRequest()
					.body("start date must be before end date and both dates must be in the future");
		}

		Event event = eventService.updateEvent(eventDto);
		if (event == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No Event found");
		} else {
			activityLog.record(Action.EVENT_UPDATED, eventId, event.getTitle());
			return ResponseEntity.ok().body(event);
		}

	}

	@DeleteMapping("/delete/{eventId}")
	public ResponseEntity<?> deleteEventById(@PathVariable("eventId") @Valid Long eventId) {
		if (eventId == null) {
			return ResponseEntity.badRequest().body("Event ID cannot be empty");
		}
		EventDto event = eventService.deleteEventById(eventId);
		if (event == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Event not found with ID: " + eventId);

		}
		activityLog.record(Action.EVENT_DELETED, eventId, event.getTitle());
		return ResponseEntity.ok().body("Event deleted successfully");
	}
	 @GetMapping("/status")
	    public ResponseEntity<List<String>> getAllBookTypes() {
	        List<String> types = Arrays.stream(EventStatus.values())
	                                   .map(Enum::name)
	                                   .collect(Collectors.toList());
	        return ResponseEntity.ok(types);
	    }

}
