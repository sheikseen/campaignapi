package com.shiel.campaignapi.service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.colors.Color;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.canvas.draw.SolidLine;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.AreaBreak;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.LineSeparator;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.AreaBreakType;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.shiel.campaignapi.config.CurrentUser;
import com.shiel.campaignapi.config.IndiaTime;
import com.shiel.campaignapi.dto.AttendanceDto;
import com.shiel.campaignapi.dto.BookingDto;
import com.shiel.campaignapi.dto.BookingRequest;
import com.shiel.campaignapi.dto.CheckInRequest;
import com.shiel.campaignapi.dto.DependentDto;
import com.shiel.campaignapi.dto.MemberDetailsRequest;
import com.shiel.campaignapi.dto.EventDto;
import com.shiel.campaignapi.dto.SignupUserDto;
import com.shiel.campaignapi.entity.Attendee;
import com.shiel.campaignapi.entity.Booking;
import com.shiel.campaignapi.entity.Dependent;
import com.shiel.campaignapi.entity.Dependent.Relation;
import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.exception.UserIllegalArgumentException;
import com.shiel.campaignapi.repository.BookingRepository;
import com.shiel.campaignapi.repository.DependentRepository;
import com.shiel.campaignapi.repository.EventRepository;
import com.shiel.campaignapi.repository.UserRepository;

import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

@Service
public class BookingService {
	private static final int RESTORE_DAYS = 7;
	/** The camps are in India; the server clock runs on UTC. */

	private final BookingRepository bookingRepository;
	@Autowired
	EventRepository eventRepository;

	@Autowired
	UserRepository userRepository;

	@Autowired
	DependentRepository dependentRepository;

	/** Seat updates go straight to the database, so the loaded event has to be read again. */
	@Autowired
	EntityManager entityManager;

	@Autowired
	private static final Logger logger = LoggerFactory.getLogger(BookingService.class);

	@Autowired
	FirstCamps firstCamps;

	public BookingService(BookingRepository bookingRepository) {
		this.bookingRepository = bookingRepository;

	}

	/** For people who do not book in the app themselves. */
	@Transactional
	public BookingDto addBookingFor(BookingRequest request) {
		if (request.userId() == null || request.eventId() == null) {
			throw new IllegalArgumentException("Choose a member and an event");
		}
		List<DependentDto> family = request.dependents() == null ? List.of() : request.dependents();
		if (!request.self() && family.isEmpty()) {
			throw new IllegalArgumentException("Nobody is chosen for this booking");
		}
		family.forEach(DependentsService::requireAge);
		User booker = userRepository.findById(request.userId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This member was not found."));
		if (booker.getStatus() == User.UserStatus.DEACTIVATED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This member is deactivated.");
		}
		Event event = eventRepository.findById(request.eventId().toString())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This event was not found."));
		if (event.getStatus() == Event.EventStatus.CANCELLED || event.getStatus() == Event.EventStatus.COMPLETED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This event is over or cancelled.");
		}
		bookingRepository.findByUserIdAndEventId(booker, event)
				.filter(existing -> existing.getBookingStatus() != Booking.BookingStatus.CANCELLED).ifPresent(existing -> {
					throw new ResponseStatusException(HttpStatus.CONFLICT, booker.getFullName()
							+ " already has a booking for this event: " + existing.getBookingNo() + ".");
				});

		BookingDto bookingDto = new BookingDto();
		bookingDto.setEventId(request.eventId());
		bookingDto.setBookingForSelf(request.self());
		bookingDto.setDependents(family);
		bookingDto.setAmountPaid(BigDecimal.ZERO);
		bookingDto.setNeedsRoom(request.needsRoom());
		Booking booking = saveBooking(bookingDto, booker);
		if (booking.getDependents() == null) {
			booking.setDependents(new ArrayList<>());
		}
		return mapToBookingDto(booking);
	}

	@Transactional
	public Booking saveBooking(BookingDto bookingDto) {
		String email = SecurityContextHolder.getContext().getAuthentication().getName();
		return saveBooking(bookingDto, userRepository.findByEmail(email)
				.orElseThrow(() -> new RuntimeException("Current user not found with email: " + email)));
	}

	private Booking saveBooking(BookingDto bookingDto, User currentUser) {
		if (bookingDto.getEventId() == null) {
			throw new IllegalArgumentException("Event ID is required");
		}
		if (bookingDto.getDependents() != null
				&& bookingDto.getDependents().stream().anyMatch(dependent -> dependent.getAge() == null)) {
			throw new IllegalArgumentException("Every participant needs an age");
		}
		try {
			

			logger.info("Starting booking process for event ID: {}", bookingDto.getEventId());

			Event event = eventRepository.findById(bookingDto.getEventId().toString())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
							"Event not found with ID: " + bookingDto.getEventId()));

			logger.debug("Event found: {}", event.getTitle());

			int newDependentsCount = (bookingDto.getDependents() != null) ? bookingDto.getDependents().size() : 0;

			logger.debug("New dependents count: {}", newDependentsCount);
			
			int lastBookingNo = bookingRepository
			        .findTopByEventIdOrderByBookingNoDesc(event)
			        .map(b -> {
			            try {
			                // Example: "CAMP 007" -> extract "007"
			                String numPart = b.getBookingNo().replace("CAMP", "").trim();
			                return Integer.parseInt(numPart);
			            } catch (NumberFormatException e) {
			                return 0; // if format is wrong or no booking exists yet
			            }
			        })
			        .orElse(0);
			int nextBookingNo = lastBookingNo + 1;
			String formattedBookingNo = String.format("CAMP %03d", nextBookingNo);
			
			Booking booking = bookingRepository.findByUserIdAndEventId(currentUser, event).orElse(null);
			boolean isNewBooking = (booking == null);
			boolean isUserBookingForSelf = bookingDto.isBookingForSelf();
			// False when the user already has a seat and is only adding family.
			boolean bookerNeedsSeat = isUserBookingForSelf && (isNewBooking || !booking.isBookerAttending());

			int seatsNeeded = newDependentsCount + (bookerNeedsSeat ? 1 : 0);
			if (eventRepository.takeSeats(event.getEventId(), seatsNeeded) == 0) {
				logger.error("Booking is full for this event. No more seats available.");
				throw new UserIllegalArgumentException("Booking is full", "No more seats available", 400);
			}
			entityManager.refresh(event);

			logger.debug("Is this a new booking: {}", isNewBooking);

			BigDecimal totalAmount = BigDecimal.ZERO;
			if (isNewBooking) {
				// totalAmount = totalAmount.add(event.getAdultAmount());
				booking = new Booking();
				booking.setPaymentVia(bookingDto.getPaymentVia());
				booking.setAmountPaid(bookingDto.getAmountPaid());
				booking.setBookingStatus(Booking.BookingStatus.CONFIRMED);
				booking.setIsPaid(bookingDto.getIsPaid());
				booking.setBookingDate(IndiaTime.now());
				booking.setUserId(currentUser);
				booking.setEventId(event);
				booking.setBookingNo(formattedBookingNo);
				booking.setSelfAttending(isUserBookingForSelf);

				logger.info("Created new booking for user: {}", currentUser.getEmail());
			}
			if (isUserBookingForSelf) {

				if (bookerNeedsSeat) {
					totalAmount = totalAmount.add(event.getAdultAmount());
					booking.setSelfAttending(true);
					booking.setCancelledAt(null);
				}
				booking.setBookingStatus(Booking.BookingStatus.CONFIRMED);

			} else {
				if (isNewBooking || Booking.BookingStatus.CANCELLED.equals(booking.getBookingStatus())) {
					booking.setBookingStatus(Booking.BookingStatus.DEPENDENT);
				}
			}

			if (bookingDto.getNeedsRoom() != null) {
				booking.setNeedsRoom(bookingDto.getNeedsRoom());
			}

			List<Dependent> newDependents = new ArrayList<>();
			if (bookingDto.getDependents() != null && !bookingDto.getDependents().isEmpty()) {
				for (DependentDto dependentDto : bookingDto.getDependents()) {
					totalAmount = totalAmount.add(event.feeForAge(dependentDto.getAge()));
				}
				
				List<Dependent> existingDependents = booking.getDependents() != null ? booking.getDependents()
						: new ArrayList<>();

				boolean hasHusband = existingDependents.stream().anyMatch(d -> d.getRelation() == Relation.HUSBAND);
				boolean hasWife = existingDependents.stream().anyMatch(d -> d.getRelation() == Relation.WIFE);

				for (DependentDto dependentDto : bookingDto.getDependents()) {

					String gender = dependentDto.getGender();
					Relation relation = dependentDto.getRelation();

					if ("Male".equalsIgnoreCase(gender)) {
						if (!Set.of(Relation.SON, Relation.HUSBAND, Relation.BROTHER, Relation.FATHER, Relation.OTHER)
								.contains(relation)) {
							throw new UserIllegalArgumentException(" Allowed values are: Son, Husband, Brother, Father, Other",
									"Invalid relation for male gender", 400);
						}
						if (relation == Relation.HUSBAND && hasHusband) {
							throw new UserIllegalArgumentException("Only one husband can be added", "Duplicate Husband",
									400);
						}
						if (relation == Relation.HUSBAND && dependentDto.getAge() < 21) {
							throw new UserIllegalArgumentException("Husband age must be atleast 21",
									"Verify Husband's Age", 400);
						}
						if (relation == Relation.FATHER && dependentDto.getAge() <= currentUser.getAge()) {

							throw new UserIllegalArgumentException("Father's age must be greater than the user's age",
									"Verify Father's Age", 400);

						}

					} else if ("Female".equalsIgnoreCase(gender)) {

						if (!Set.of(Relation.WIFE, Relation.MOTHER, Relation.DAUGHTER, Relation.SISTER, Relation.OTHER)
								.contains(relation)) {
							throw new UserIllegalArgumentException(" Allowed values are: Wife, Mother, Daughter, Sister, Other",
									"Invalid relation for female gender", 400);
						}
						if (relation == Relation.WIFE && dependentDto.getAge() < 18) {
							throw new UserIllegalArgumentException("Wife age must be at least 18", " Verify Wife's Age",
									400);
						}
						if (relation == Relation.MOTHER && dependentDto.getAge() <= currentUser.getAge()) {
							throw new UserIllegalArgumentException("Mother's age must be greater than the user's age",
									" Verify Mother's Age", 400);
						}
						if (relation == Relation.WIFE && hasWife) {
							throw new UserIllegalArgumentException("Only one wife can be added", "Duplicate Wife", 400);
						}
					}

					Dependent dependent = new Dependent();
					dependent.setName(dependentDto.getName());
					dependent.setPhone(dependentDto.getPhone());
					dependent.setPlace(dependentDto.getPlace());
					dependent.setGender(dependentDto.getGender());
					dependent.setAge(dependentDto.getAge());
					dependent.setRelation(dependentDto.getRelation());
					dependent.setUserId(currentUser);
					dependent.setBookingId(booking);
					newDependents.add(dependent);

					if (relation == Relation.HUSBAND) {
						hasHusband = true;
					}
					if (relation == Relation.WIFE) {
						hasWife = true;
					}
				}
				dependentRepository.saveAll(newDependents);

				if (booking.getDependents() != null) {
					booking.getDependents().addAll(newDependents);
				} else {
					booking.setDependents(newDependents);
				}
				booking.setDependentCount(booking.getDependents().size());

				logger.debug("Added {} dependents to booking.", newDependents.size());
			}

			BigDecimal currentTotal = booking.getTotalAmount();
			if (currentTotal == null) {
				currentTotal = BigDecimal.ZERO;
			}
			BigDecimal newTotal = currentTotal.add(totalAmount);
			booking.setTotalAmount(newTotal);

			logger.debug("Updated total amount: {}", newTotal);

			Booking savedBooking = bookingRepository.save(booking);

			logger.info("Booking saved with ID: {}", savedBooking.getBookingId());

			return savedBooking;

		} catch (UserIllegalArgumentException e) {
			logger.error("User input error: {}", e.getMessage(), e);
			throw e; // Let it propagate to the GlobalExceptionHandler
		} catch (Exception e) {
			logger.error("Unexpected error: {}", e.getMessage(), e);
			throw new RuntimeException("Error saving booking", e);
		}

	}

	public List<BookingDto> findAllBookings() {
		logger.info("Fetching all bookings...");
		List<Booking> bookings = bookingRepository.findAll();
		List<BookingDto> bookingDtos = new ArrayList<>();

		for (Booking booking : bookings) {
			BookingDto bookingDto = new BookingDto();
			bookingDto.setBookingId(booking.getBookingId());
			bookingDto.setBookingNo(booking.getBookingNo());			
			bookingDto.setPaymentVia(booking.getPaymentVia());
			bookingDto.setTotalAmount(booking.getTotalAmount());
			bookingDto.setAmountPaid(booking.getAmountPaid());
			bookingDto.setBookingStatus(booking.getBookingStatus());
			bookingDto.setIsPaid(booking.getIsPaid());
			bookingDto.setBookingDate(booking.getBookingDate());
			bookingDto.setDependentCount(booking.getDependentCount());
			copyAttendance(booking, bookingDto);

			User user = booking.getUserId();
			if (user != null) {
				SignupUserDto userDto = new SignupUserDto();
				userDto.setUserId(user.getUserId());
				userDto.setFullName(user.getFullName());
				userDto.setEmail(user.getEmail());
				userDto.setAge(user.getAge());
				userDto.setPlace(user.getPlace());
				userDto.setPhone(user.getPhone());
				userDto.setGender(user.getGender());
				bookingDto.setUser(userDto);
			}
			Event event = booking.getEventId();
			if (event != null) {
				EventDto eventDto = new EventDto();
				eventDto.setEventId(event.getEventId());
				eventDto.setTitle(event.getTitle());
				eventDto.setDescription(event.getDescription());
				eventDto.setPlace(event.getPlace());
				eventDto.setAdultAmount(event.getAdultAmount());
				eventDto.setChildAmount(event.getChildAmount());
				eventDto.setStartDate(event.getStartDate());
				eventDto.setEndDate(event.getEndDate());
				eventDto.setSeats(event.getSeats());
				eventDto.setSeatsBooked(event.getSeatsBooked());
				eventDto.setStatus(event.getStatus());
				eventDto.setRoomsAvailable(event.isRoomsAvailable());
				bookingDto.setEvent(eventDto);
			}

			bookingDtos.add(bookingDto);
		}
		logger.info("Found {} bookings.", bookings.size());
		return bookingDtos;
	}

	public Booking updateBooking(BookingDto bookingDto) {
		try {
			logger.info("Updating booking with ID: {}", bookingDto.getBookingId());
			Optional<Booking> optionalBooking = bookingRepository.findById(bookingDto.getBookingId());

			if (optionalBooking.isPresent()) {
				Booking booking = optionalBooking.get();
				Booking.BookingStatus next = bookingDto.getBookingStatus();
				if (next != booking.getBookingStatus()
						&& (next == Booking.BookingStatus.CANCELLED || next == Booking.BookingStatus.REJECTED)) {
					booking.getEventId().requireNotOver();
				}
				booking.setPaymentVia(bookingDto.getPaymentVia());
				// The mobile app crashes on a booking without a total.
				if (bookingDto.getTotalAmount() != null) {
					booking.setTotalAmount(bookingDto.getTotalAmount());
				}
				booking.setAmountPaid(bookingDto.getAmountPaid());
				if (bookingDto.getBookingStatus() != null) {
					booking.setBookingStatus(bookingDto.getBookingStatus());
				}
				booking.setIsPaid(bookingDto.getIsPaid());
				booking.setBookingDate(bookingDto.getBookingDate());
				booking.setDependentCount(bookingDto.getDependentCount());

				User user = userRepository.findById(bookingDto.getUserId())
						.orElseThrow(() -> new IllegalArgumentException("User not found with ID: " + bookingDto.getUserId()));
				booking.setUserId(user);

				Event event = eventRepository.findById(bookingDto.getEventId().toString())
						.orElseThrow(() -> new IllegalArgumentException("Event not found with ID: " + bookingDto.getEventId()));
				booking.setEventId(event);

				return bookingRepository.save(booking);

			} else {
				logger.warn("Booking not found for ID: {}", bookingDto.getBookingId());
				throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found");
			}
		} catch (Exception e) {
			logger.error("Error updating booking for ID: {}", bookingDto.getBookingId(), e);
			throw new RuntimeException("Error updating booking", e);
		}
	}

	public BookingDto getBookingWithDependents(Long bookingId) {
		try {
			logger.info("Fetching booking with dependents for booking ID: {}", bookingId);
			Booking booking = bookingRepository.findById(bookingId)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found with ID: " + bookingId));
			CurrentUser.requireSelfOrManager(booking.getUserId().getUserId());
			logger.debug("Booking found: {}", booking.getBookingId());

			BookingDto bookingDto = new BookingDto();
			bookingDto.setBookingId(booking.getBookingId());
			bookingDto.setBookingNo(booking.getBookingNo());			
			bookingDto.setPaymentVia(booking.getPaymentVia());
			bookingDto.setTotalAmount(booking.getTotalAmount());
			bookingDto.setAmountPaid(booking.getAmountPaid());
			bookingDto.setBookingStatus(booking.getBookingStatus());
			bookingDto.setIsPaid(booking.getIsPaid());
			bookingDto.setBookingDate(booking.getBookingDate());
			bookingDto.setDependentCount(booking.getDependentCount());
			bookingDto.setUserId(booking.getUserId().getUserId());
			bookingDto.setEventId(booking.getEventId().getEventId());
			copyAttendance(booking, bookingDto);

			List<DependentDto> dependentDtos = booking.getDependents().stream().map(dependent -> {
				DependentDto dependentDto = new DependentDto();

				dependentDto.setDependentId(dependent.getDependentId());
				dependentDto.setPhone(dependent.getPhone());
				dependentDto.setName(dependent.getName());
				dependentDto.setPlace(dependent.getPlace());
				dependentDto.setAge(dependent.getAge());
				dependentDto.setGender(dependent.getGender());
				dependentDto.setRelation(dependent.getRelation());
				dependentDto.setUserId(dependent.ownerId());
				dependentDto.setBookingId(dependent.getBookingId().getBookingId());
				dependentDto.setCheckedInAt(dependent.getCheckedInAt());
				return dependentDto;
			}).collect(Collectors.toList());

			Event event = booking.getEventId();
			if (event != null) {
				EventDto eventDto = new EventDto();
				eventDto.setEventId(event.getEventId());
				eventDto.setTitle(event.getTitle());
				eventDto.setDescription(event.getDescription());
				eventDto.setPlace(event.getPlace());
				eventDto.setAdultAmount(event.getAdultAmount());
				eventDto.setChildAmount(event.getChildAmount());
				eventDto.setStartDate(event.getStartDate());
				eventDto.setEndDate(event.getEndDate());
				eventDto.setSeats(event.getSeats());
				eventDto.setSeatsBooked(event.getSeatsBooked());
				eventDto.setStatus(event.getStatus());
				eventDto.setRoomsAvailable(event.isRoomsAvailable());
				bookingDto.setEvent(eventDto);
			}

			bookingDto.setDependents(dependentDtos);
			logger.info("Booking with dependents fetched successfully for ID: {}", bookingId);
			return bookingDto;

		} catch (Exception e) {
			logger.error("Error fetching booking with dependents for ID: {}", bookingId, e);
			throw new RuntimeException("Error fetching booking", e);
		}
	}

	public List<BookingDto> findBookingsByEventId(Event eventId) {
		try {
			logger.info("Fetching bookings for event ID: {}", eventId.getEventId());
			List<Booking> bookings = bookingRepository.findByEventId(eventId);
			logger.debug("Found {} bookings for event ID: {}", bookings.size(), eventId.getEventId());

			List<BookingDto> bookingDtos = mapWithFirstCamps(bookings);
			logger.info("Mapped {} bookings to BookingDtos.", bookingDtos.size());

			return bookingDtos;
		} catch (Exception e) {
			logger.error("Error fetching bookings for event ID: {}", eventId.getEventId(), e);
			throw new RuntimeException("Error fetching bookings", e);
		}
	}

	public List<BookingDto> findBookingsByUserId(User userId) {
		try {
			logger.info("Fetching bookings for user ID: {}", userId.getUserId());
			List<Booking> bookings = bookingRepository.findByUserId(userId);
			logger.debug("Found {} bookings for user ID: {}", bookings.size(), userId.getUserId());

			List<BookingDto> bookingDtos = mapWithFirstCamps(bookings);
			logger.info("Mapped {} bookings to BookingDtos.", bookingDtos.size());

			return bookingDtos;
		} catch (Exception e) {
			logger.error("Error fetching bookings for user ID: {}", userId.getUserId(), e);
			throw new RuntimeException("Error fetching bookings", e);
		}
	}

	@Transactional
	public Booking cancelBooking(Long bookingId) {
		try {
			logger.info("Cancelling booking for booking ID: {}", bookingId);
			Booking booking = bookingRepository.findById(bookingId)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found with ID: " + bookingId));
			CurrentUser.requireSelfOrManager(booking.getUserId().getUserId());
			booking.getEventId().requireNotOver();
			if (!booking.isBookerAttending()) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking is already cancelled.");
			}

			boolean hasDependents = dependentRepository.existsByBookingId_BookingId(bookingId);

			if (hasDependents) {
				booking.setBookingStatus(Booking.BookingStatus.DEPENDENT);
				logger.info("Booking status set to DEPENDENT as dependents exist for booking ID: {}", bookingId);
			} else {
				booking.setBookingStatus(Booking.BookingStatus.CANCELLED);
				logger.info("Booking cancelled successfully for booking ID: {}", bookingId);
			}

			BigDecimal amountToSubtract = booking.getEventId().getAdultAmount();
			booking.setTotalAmount(booking.getTotalAmount().subtract(amountToSubtract));
			booking.setSelfAttending(false);
			clearCheckIn(booking);
			booking.setCancelledAt(IndiaTime.now());

			eventRepository.releaseSeat(booking.getEventId().getEventId());
			entityManager.refresh(booking.getEventId());

			return bookingRepository.save(booking);
		} catch (Exception e) {
			logger.error("Error cancelling booking for ID: {}", bookingId, e);
			throw new RuntimeException("Error cancelling booking", e);
		}
	}

	/** Gives the booker their seat back. Dependents keep their seats on a cancel, so they need no restoring. */
	@Transactional
	public BookingDto restoreBooking(Long bookingId) {
		Booking booking = findBooking(bookingId);
		if (booking.isBookerAttending() || booking.getCancelledAt() == null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking has no cancellation to restore.");
		}
		if (booking.getCancelledAt().isBefore(IndiaTime.now().minusDays(RESTORE_DAYS))) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Only bookings cancelled in the last " + RESTORE_DAYS + " days can be restored.");
		}
		Event event = booking.getEventId();
		if (event.getStatus() == Event.EventStatus.CANCELLED || event.getStatus() == Event.EventStatus.COMPLETED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This event is over or cancelled.");
		}
		if (eventRepository.takeSeats(event.getEventId(), 1) == 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The event is full, so the seat cannot be given back.");
		}
		entityManager.refresh(event);

		booking.setBookingStatus(Booking.BookingStatus.CONFIRMED);
		booking.setSelfAttending(true);
		booking.setCancelledAt(null);
		booking.setTotalAmount(booking.getTotalAmount().add(event.getAdultAmount()));
		return mapToBookingDto(bookingRepository.save(booking));
	}

	/** Sets or clears the check-in time and the payment. Without a selection it applies to everyone on the booking. */
	@Transactional
	public BookingDto setCheckedIn(Long bookingId, CheckInRequest request, boolean checkedIn) {
		Booking booking = findForCheckIn(bookingId);
		List<Attendee> people = choosePeople(booking, request);
		if (checkedIn) {
			// Checking in twice keeps the first time and the first manager.
			List<Attendee> waiting = people.stream().filter(person -> person.getCheckedInAt() == null).toList();
			if (request != null && request.received() != null) {
				if (waiting.size() != people.size()) {
					throw new ResponseStatusException(HttpStatus.CONFLICT,
							"Someone here is already checked in, so the payment was not saved. Check the list and try again.");
				}
				recordPayment(people, request);
			}
			for (Attendee person : waiting) {
				person.setCheckedInAt(IndiaTime.now());
				person.setCheckedInBy(CurrentUser.id());
			}
		} else {
			requireOwnCheckIns(people);
			people.forEach(BookingService::clearCheckIn);
		}
		return mapToBookingDto(bookingRepository.save(booking));
	}

	@Transactional
	public BookingDto changePayment(Long bookingId, CheckInRequest request) {
		Booking booking = findForCheckIn(bookingId);
		List<Attendee> people = choosePeople(booking, request);
		if (people.stream().anyMatch(person -> person.getCheckedInAt() == null)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This person is not checked in any more.");
		}
		requireOwnCheckIns(people);
		recordPayment(people, request);
		return mapToBookingDto(bookingRepository.save(booking));
	}

	private Booking findForCheckIn(Long bookingId) {
		Booking booking = bookingRepository.findForUpdate(bookingId).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found with ID: " + bookingId));
		if (booking.getBookingStatus() == Booking.BookingStatus.CANCELLED
				|| booking.getBookingStatus() == Booking.BookingStatus.REJECTED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking is cancelled or rejected.");
		}
		return booking;
	}

	private static List<Attendee> choosePeople(Booking booking, CheckInRequest request) {
		List<Long> chosen = request == null || request.dependentIds() == null ? List.of() : request.dependentIds();
		boolean chosenSelf = request != null && request.self();
		boolean everyone = !chosenSelf && chosen.isEmpty();

		if (chosenSelf && !booking.isBookerAttending()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The person who booked is not attending.");
		}
		List<Dependent> dependents = booking.getDependents().stream()
				.filter(dependent -> everyone || chosen.contains(dependent.getDependentId())).toList();
		if (!everyone && dependents.size() != Set.copyOf(chosen).size()) {
			throw new IllegalArgumentException("A participant does not belong to this booking");
		}
		List<Attendee> people = new ArrayList<>(dependents);
		if (chosenSelf || (everyone && booking.isBookerAttending())) {
			people.add(0, booking);
		}
		return people;
	}

	/** Fills up each person's fee in turn, so the parts always add up to the amount received. */
	private static void recordPayment(List<Attendee> people, CheckInRequest request) {
		BigDecimal left = request.received();
		BigDecimal fees = people.stream().map(Attendee::fee).reduce(BigDecimal.ZERO, BigDecimal::add);
		if (left == null || left.signum() < 0 || left.compareTo(fees) > 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"The amount received must be between 0 and " + fees.toPlainString() + ".");
		}
		if (left.signum() > 0 && request.receivedVia() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose cash or UPI.");
		}
		for (Attendee person : people) {
			BigDecimal part = left.min(person.fee());
			person.setReceivedAmount(part);
			person.setReceivedVia(part.signum() == 0 ? null : request.receivedVia());
			left = left.subtract(part);
		}
	}

	private static void clearCheckIn(Attendee person) {
		person.setCheckedInAt(null);
		person.setCheckedInBy(null);
		person.setReceivedAmount(null);
		person.setReceivedVia(null);
	}

	/** These changes move money in a manager's report, so another manager may not make them. */
	private static void requireOwnCheckIns(List<Attendee> people) {
		if (!CurrentUser.isAdmin() && people.stream().anyMatch(person -> person.getCheckedInAt() != null
				&& (person.getCheckedInBy() == null || !person.getCheckedInBy().equals(CurrentUser.id())))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the person who checked them in, or an admin, can change this.");
		}
	}

	/** Everyone sees who has arrived. Only admins see which manager checked in someone else's people. */
	public AttendanceDto getAttendance(Long eventId) {
		Event event = eventRepository.findById(eventId.toString()).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found with ID: " + eventId));

		List<Booking> bookings = bookingRepository.findByEventId(event).stream()
				.filter(booking -> booking.getBookingStatus() != Booking.BookingStatus.CANCELLED
						&& booking.getBookingStatus() != Booking.BookingStatus.REJECTED)
				.toList();
		List<Integer> staffIds = bookings.stream()
				.flatMap(booking -> Stream.concat(Stream.of(booking).map(Booking::getCheckedInBy),
						booking.getDependents().stream().map(Dependent::getCheckedInBy)))
				.filter(Objects::nonNull).distinct()
				.filter(id -> CurrentUser.isAdmin() || id.equals(CurrentUser.id())).toList();
		Map<Integer, User> staff = userRepository.findAllById(staffIds).stream()
				.collect(Collectors.toMap(User::getUserId, user -> user));

		Set<Long> first = firstCamps.among(bookings);
		List<AttendanceDto.Participant> participants = new ArrayList<>();
		for (Booking booking : bookings) {
			if (booking.isBookerAttending()) {
				User user = booking.getUserId();
				participants.add(new AttendanceDto.Participant(booking.getBookingId(), booking.getBookingNo(), null,
						user.getFullName(), user.getPhone(), user.getPlace(), user.getAge(), user.getGender(), "SELF",
						booking.getBookingStatus(), booking.getCheckedInAt(), booking.fee(),
						idOf(staff.get(booking.getCheckedInBy())), nameOf(staff.get(booking.getCheckedInBy())),
						maySeePayment(booking) ? booking.getReceivedAmount() : null,
						maySeePayment(booking) ? booking.getReceivedVia() : null,
						first.contains(booking.getBookingId()), booking.isNeedsRoom()));
			}
			for (Dependent dependent : booking.getDependents()) {
				participants.add(new AttendanceDto.Participant(booking.getBookingId(), booking.getBookingNo(),
						dependent.getDependentId(), dependent.getName(), dependent.getPhone(), dependent.getPlace(),
						dependent.getAge(), dependent.getGender(), dependent.getRelation().name(),
						booking.getBookingStatus(), dependent.getCheckedInAt(), dependent.fee(),
						idOf(staff.get(dependent.getCheckedInBy())), nameOf(staff.get(dependent.getCheckedInBy())),
						maySeePayment(dependent) ? dependent.getReceivedAmount() : null,
						maySeePayment(dependent) ? dependent.getReceivedVia() : null, false,
						booking.isNeedsRoom()));
			}
		}
		participants.sort(Comparator.comparing(AttendanceDto.Participant::name, String.CASE_INSENSITIVE_ORDER));

		int checkedIn = (int) participants.stream().filter(participant -> participant.checkedInAt() != null).count();
		return new AttendanceDto(event.getEventId(), event.getTitle(), event.getPlace(), event.getStartDate(),
				event.getEndDate(), participants.size(), checkedIn, participants.size() - checkedIn, participants);
	}

	private static boolean maySeePayment(Attendee person) {
		return CurrentUser.isAdmin()
				|| (person.getCheckedInBy() != null && person.getCheckedInBy().equals(CurrentUser.id()));
	}

	private static Integer idOf(User user) {
		return user == null ? null : user.getUserId();
	}

	private static String nameOf(User user) {
		return user == null ? null : user.getFullName();
	}

	private Booking findBooking(Long bookingId) {
		return bookingRepository.findById(bookingId).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found with ID: " + bookingId));
	}

	private void copyAttendance(Booking booking, BookingDto bookingDto) {
		bookingDto.setCheckedInAt(booking.getCheckedInAt());
		bookingDto.setCancelledAt(booking.getCancelledAt());
		bookingDto.setSelfAttending(booking.isBookerAttending());
		bookingDto.setNeedsRoom(booking.isNeedsRoom());
		bookingDto.setCameBefore(booking.getUserId() != null && booking.getUserId().isCameBefore());
	}

	/** For lists: works out in one query which bookings are a first camp. */
	public List<BookingDto> mapWithFirstCamps(List<Booking> bookings) {
		Set<Long> first = firstCamps.among(bookings);
		return bookings.stream().map(booking -> {
			BookingDto bookingDto = mapToBookingDto(booking);
			bookingDto.setFirstCamp(first.contains(booking.getBookingId()));
			return bookingDto;
		}).collect(Collectors.toList());
	}

	/**
	 * Corrects the details of the person who booked. Managers use it at the camp, so it reaches only accounts of
	 * ordinary members, and nothing that gives access to an account.
	 */
	@Transactional
	public User updateMember(Long bookingId, MemberDetailsRequest details) {
		User member = bookingRepository.findById(bookingId).map(Booking::getUserId).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found with ID: " + bookingId));
		boolean isStaffAccount = member.getRoles() != null
				&& member.getRoles().stream().anyMatch(role -> !"ROLE_USER".equals(role.getRoleName()));
		if (isStaffAccount && !CurrentUser.isAdmin() && !member.getUserId().equals(CurrentUser.id())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only an admin can change the details of another manager or admin.");
		}
		if (Stream.of(details.fullName(), details.phone(), details.gender(), details.place())
				.anyMatch(text -> text == null || text.isBlank() || text.length() > 255)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fill in the name, phone, gender and place.");
		}
		if (details.age() == null || details.age() < 15 || details.age() > 100) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Age must be between 15 and 100.");
		}
		String phone = details.phone().trim();
		// A number that is not changed may be from before this rule.
		if (!phone.equals(member.getPhone())) {
			if (!phone.matches("^\\+?[1-9]\\d{8,11}$")) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a phone number of 9 to 12 digits.");
			}
			if (userRepository.existsByPhone(phone)) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "Another member already has this phone number.");
			}
			// Otherwise the person who really has the old number could not be added.
			if (member.getPhone() != null
					&& AuthenticationService.placeholderEmail(member.getPhone()).equals(member.getEmail())) {
				member.setEmail(AuthenticationService.placeholderEmail(phone));
			}
		}
		member.setFullName(details.fullName().trim()).setPhone(phone).setAge(details.age())
				.setGender(details.gender().trim()).setPlace(details.place().trim());
		return userRepository.save(member);
	}

	@Transactional
	public BookingDto setNeedsRoom(Long bookingId, boolean needsRoom) {
		Booking booking = findForCheckIn(bookingId);
		if (!booking.getEventId().isRoomsAvailable()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This event has no rooms.");
		}
		booking.setNeedsRoom(needsRoom);
		return mapToBookingDto(bookingRepository.save(booking));
	}

	/** For someone who came to camps before the app was used, so they are not shown as new. */
	@Transactional
	public User setCameBefore(Integer userId, boolean cameBefore) {
		User member = userRepository.findById(userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This member was not found."));
		member.setCameBefore(cameBefore);
		return userRepository.save(member);
	}

	public BookingDto mapToBookingDto(Booking booking) {

		try {
			logger.debug("Mapping booking ID: {}", booking.getBookingId());

			BookingDto bookingDto = new BookingDto();
			bookingDto.setBookingId(booking.getBookingId());
			bookingDto.setBookingNo(booking.getBookingNo());			
			bookingDto.setPaymentVia(booking.getPaymentVia());
			bookingDto.setTotalAmount(booking.getTotalAmount());
			bookingDto.setAmountPaid(booking.getAmountPaid());
			bookingDto.setBookingStatus(booking.getBookingStatus());
			bookingDto.setIsPaid(booking.getIsPaid());
			bookingDto.setBookingDate(booking.getBookingDate());
			bookingDto.setDependentCount(booking.getDependentCount());
			copyAttendance(booking, bookingDto);

			User user = booking.getUserId();
			if (user != null) {
				SignupUserDto userDto = new SignupUserDto();
				userDto.setUserId(user.getUserId());
				userDto.setFullName(user.getFullName());
				userDto.setEmail(user.getEmail());
				userDto.setAge(user.getAge());
				userDto.setPlace(user.getPlace());
				userDto.setPhone(user.getPhone());
				userDto.setGender(user.getGender());
				bookingDto.setUser(userDto);
			}

			Event event = booking.getEventId();
			if (event != null) {
				EventDto eventDto = new EventDto();
				eventDto.setEventId(event.getEventId());
				eventDto.setTitle(event.getTitle());
				eventDto.setDescription(event.getDescription());
				eventDto.setPlace(event.getPlace());
				eventDto.setAdultAmount(event.getAdultAmount());
				eventDto.setChildAmount(event.getChildAmount());
				eventDto.setStartDate(event.getStartDate());
				eventDto.setEndDate(event.getEndDate());
				eventDto.setSeats(event.getSeats());
				eventDto.setSeatsBooked(event.getSeatsBooked());
				eventDto.setStatus(event.getStatus());
				eventDto.setRoomsAvailable(event.isRoomsAvailable());
				eventDto.setMap(event.getMap());
				eventDto.setImage(event.getImage());
				eventDto.setReminder(event.isReminder());
				bookingDto.setEvent(eventDto);
			}

			List<DependentDto> dependentDtos = booking.getDependents().stream().map(dependent -> {
				DependentDto dependentDto = new DependentDto();
				dependentDto.setDependentId(dependent.getDependentId());
				dependentDto.setName(dependent.getName());
				dependentDto.setPhone(dependent.getPhone());
				dependentDto.setPlace(dependent.getPlace());
				dependentDto.setAge(dependent.getAge());
				dependentDto.setGender(dependent.getGender());
				dependentDto.setRelation(dependent.getRelation());
				dependentDto.setUserId(dependent.ownerId());
				dependentDto.setBookingId(dependent.getBookingId().getBookingId());
				dependentDto.setCheckedInAt(dependent.getCheckedInAt());
				return dependentDto;
			}).collect(Collectors.toList());
			bookingDto.setDependents(dependentDtos);

			logger.debug("Mapped booking ID: {}", booking.getBookingId());
			return bookingDto;
		} catch (Exception e) {
			logger.error("Error mapping booking ID: {}", booking.getBookingId(), e);
			throw new RuntimeException("Error mapping booking", e);
		}
	}

	public boolean isUserBookedForEvent(User userId, Event eventId) {
		try {
			return bookingRepository.existsByUserIdAndEventId(userId, eventId);
		} catch (Exception e) {
			throw new RuntimeException("Error checking booking status: " + e.getMessage(), e);
		}
	}

	public byte[] generateBookingsPdf(Long eventId) {
	    try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

	        PdfWriter writer = new PdfWriter(outputStream);
	        PdfDocument pdfDocument = new PdfDocument(writer);
	        Document document = new Document(pdfDocument);

	        document.setMargins(20, 20, 20, 20);
	        document.setFontSize(11);
	        document.setFont(PdfFontFactory.createFont(StandardFonts.HELVETICA));

	        Event event = eventRepository.findById(eventId.toString())
	                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));

	        List<Booking> bookings = bookingRepository.findByEventId(event);

	        int totalParticipants = 0;
	        int totalGents = 0;
	        int totalLadies = 0;
	        int totalKids = 0;

	        BigDecimal totalAmount = BigDecimal.ZERO;

	        // Title and heading
	        document.add(new Paragraph("SHIEL BIBLE HOME")
	                .setFontSize(20)
	                .setBold()
	                .setTextAlignment(TextAlignment.CENTER));

	        document.add(new Paragraph("Booking Report for: " + event.getTitle())
	                .setFontSize(14)
	                .setTextAlignment(TextAlignment.CENTER));

	        document.add(new LineSeparator(new SolidLine()));
	        document.add(new Paragraph(" "));

	        // ✅ Collect all participants into one flat list
	        List<Object> allParticipants = new ArrayList<>();

	        for (Booking booking : bookings) {
	            if (booking.getBookingStatus() == Booking.BookingStatus.CANCELLED) {
	                continue;
	            }

	            User user = booking.getUserId();

	            // ✅ Add USER only if needed
	            // (Condition: user has NO dependents OR you explicitly want to include them)
	            if (booking.getDependents() == null || booking.getDependents().isEmpty()) {

	                allParticipants.add(user);
	                totalParticipants++;

	                int age = user.getAge();

	                if ("Male".equalsIgnoreCase(user.getGender())) totalGents++;
	                else if ("Female".equalsIgnoreCase(user.getGender())) totalLadies++;
	                if (age < 12) totalKids++;

	                totalAmount = totalAmount.add(event.feeForAge(age));
	            }

	            // ✅ ALWAYS add dependents
	            if (booking.getDependents() != null) {
	                for (Dependent d : booking.getDependents()) {

	                    allParticipants.add(d);
	                    totalParticipants++;

	                    int depAge = d.getAge() != null ? d.getAge() : 0;

	                    if ("Male".equalsIgnoreCase(d.getGender())) totalGents++;
	                    else if ("Female".equalsIgnoreCase(d.getGender())) totalLadies++;
	                    if (depAge < 12) totalKids++;

	                    totalAmount = totalAmount.add(event.feeForAge(depAge));
	                }
	            }
	        }

	        // ✅ Single alphabetical sort
	        allParticipants.sort(Comparator.comparing(p -> {
	            if (p instanceof User) {
	                return Optional.ofNullable(((User) p).getFullName()).orElse("").toLowerCase();
	            } else if (p instanceof Dependent) {
	                return Optional.ofNullable(((Dependent) p).getName()).orElse("").toLowerCase();
	            }
	            return "";
	        }));

	        document.add(new Paragraph(" "));
	        document.add(new Paragraph("Registration Details").setBold().setFontSize(14));
	        document.add(new Paragraph(" "));

	        // Booking Table Header
	        Table table = new Table(UnitValue.createPercentArray(new float[]{1, 3, 3, 2, 3, 2, 3, 3}))
	                .useAllAvailableWidth()
	                .setMarginBottom(10);

	        String[] headers = {"S.No", "Name", "Phone", "Age", "Place", "Gender", "Amount", "Status"};

	        for (String header : headers) {
	            table.addHeaderCell(new Cell()
	                    .add(new Paragraph(header))
	                    .setBackgroundColor(ColorConstants.LIGHT_GRAY)
	                    .setTextAlignment(TextAlignment.CENTER)
	                    .setBold());
	        }

	        // ✅ Iterate over sorted participants instead of bookings
	        int serialNo = 1;
	        Color bgColor = new DeviceRgb(240, 240, 255);

	        for (Object participant : allParticipants) {
	            if (participant instanceof User) {
	                User user = (User) participant;
	                BigDecimal userAmount = event.feeForAge(user.getAge());

	                table.addCell(new Cell().add(new Paragraph(String.valueOf(serialNo++))).setBackgroundColor(bgColor));
	                table.addCell(new Cell().add(new Paragraph(user.getFullName() != null ? user.getFullName() : "")).setBackgroundColor(bgColor));
	                table.addCell(new Cell().add(new Paragraph(user.getPhone() != null ? user.getPhone() : "")).setBackgroundColor(bgColor));
	                table.addCell(new Cell().add(new Paragraph(String.valueOf(user.getAge()))).setBackgroundColor(bgColor));
	                table.addCell(new Cell().add(new Paragraph(user.getPlace() != null ? user.getPlace() : "")).setBackgroundColor(bgColor));
	                table.addCell(new Cell().add(new Paragraph(user.getGender() != null ? user.getGender() : "")).setBackgroundColor(bgColor));
	                table.addCell(new Cell().add(new Paragraph("₹ " + userAmount)).setBackgroundColor(bgColor));
	                table.addCell(new Cell().add(new Paragraph("CONFIRMED")).setBackgroundColor(bgColor));

	            } else if (participant instanceof Dependent) {
	                Dependent dep = (Dependent) participant;
	                int depAge = dep.getAge() != null ? dep.getAge() : 0;
	                BigDecimal depAmount = event.feeForAge(depAge);

	                table.addCell(new Cell().add(new Paragraph(String.valueOf(serialNo++))).setBackgroundColor(ColorConstants.WHITE));
	                table.addCell(new Cell().add(new Paragraph(dep.getName() != null ? dep.getName() : "")).setBackgroundColor(ColorConstants.WHITE));
	                table.addCell(new Cell().add(new Paragraph(dep.getPhone() != null ? dep.getPhone() : "")).setBackgroundColor(ColorConstants.WHITE));
	                table.addCell(new Cell().add(new Paragraph(String.valueOf(depAge))).setBackgroundColor(ColorConstants.WHITE));
	                table.addCell(new Cell().add(new Paragraph(dep.getPlace() != null ? dep.getPlace() : "")).setBackgroundColor(ColorConstants.WHITE));
	                table.addCell(new Cell().add(new Paragraph(dep.getGender() != null ? dep.getGender() : "")).setBackgroundColor(ColorConstants.WHITE));
	                table.addCell(new Cell().add(new Paragraph("₹ " + depAmount)).setBackgroundColor(ColorConstants.WHITE));
	                table.addCell(new Cell().add(new Paragraph("Family")).setBackgroundColor(ColorConstants.WHITE));
	            }
	        }

	        // ✅ Add table to document
	        document.add(table);

	        document.close();
	        return outputStream.toByteArray();
	    } catch (Exception e) {
	        throw new RuntimeException("Error generating PDF", e);
	    }
	}


	
	
}
