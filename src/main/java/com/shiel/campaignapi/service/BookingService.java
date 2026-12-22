package com.shiel.campaignapi.service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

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
import com.shiel.campaignapi.dto.BookingDto;
import com.shiel.campaignapi.dto.DependentDto;
import com.shiel.campaignapi.dto.EventDto;
import com.shiel.campaignapi.dto.SignupUserDto;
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

import jakarta.transaction.Transactional;

@Service
public class BookingService {

	private final BookingRepository bookingRepository;
	@Autowired
	EventRepository eventRepository;

	@Autowired
	UserRepository userRepository;

	@Autowired
	DependentRepository dependentRepository;

	@Autowired
	private static final Logger logger = LoggerFactory.getLogger(BookingService.class);

	public BookingService(BookingRepository bookingRepository) {
		this.bookingRepository = bookingRepository;

	}

	@Transactional
	public Booking saveBooking(BookingDto bookingDto) {
		try {
			

			logger.info("Starting booking process for event ID: {}", bookingDto.getEventId());

			Event event = eventRepository.findById(bookingDto.getEventId().toString())
					.orElseThrow(() -> new RuntimeException("Event not found with ID: " + bookingDto.getEventId()));

			logger.debug("Event found: {}", event.getTitle());

			String currentUserEmail = SecurityContextHolder.getContext().getAuthentication().getName();
			User currentUser = userRepository.findByEmail(currentUserEmail)
					.orElseThrow(() -> new RuntimeException("Current user not found with email: " + currentUserEmail));

			logger.debug("Current user found: {}", currentUser.getEmail());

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
			
			int availableSeats = event.getSeats() - event.getSeatsBooked();
		
			if (availableSeats <= 0 || newDependentsCount > availableSeats) {

				logger.error("Booking is full for this event. No more seats available.");

				throw new UserIllegalArgumentException("Booking is full", "No more seats available", 400);
			}

			Booking booking = bookingRepository.findByUserIdAndEventId(currentUser, event).orElse(null);
			boolean isNewBooking = (booking == null);
			boolean isUserBookingForSelf = bookingDto.isBookingForSelf();

			logger.debug("Is this a new booking: {}", isNewBooking);

			BigDecimal totalAmount = BigDecimal.ZERO;
			if (isNewBooking) {
				// totalAmount = totalAmount.add(event.getAdultAmount());
				booking = new Booking();
				booking.setPaymentVia(bookingDto.getPaymentVia());
				booking.setAmountPaid(bookingDto.getAmountPaid());
				booking.setBookingStatus(Booking.BookingStatus.CONFIRMED);
				booking.setIsPaid(bookingDto.getIsPaid());
				booking.setBookingDate(LocalDateTime.now());
				booking.setUserId(currentUser);
				booking.setEventId(event);
				booking.setBookingNo(formattedBookingNo);

				logger.info("Created new booking for user: {}", currentUser.getEmail());
			}
			if (isUserBookingForSelf) {

				if (isNewBooking || !Booking.BookingStatus.CONFIRMED.equals(booking.getBookingStatus())) {
					totalAmount = totalAmount.add(event.getAdultAmount());
					booking.setBookingStatus(Booking.BookingStatus.CONFIRMED);
				}

			} else {
				if (isNewBooking || Booking.BookingStatus.CANCELLED.equals(booking.getBookingStatus())) {
					booking.setBookingStatus(Booking.BookingStatus.DEPENDENT);
				}
			}

			List<Dependent> newDependents = new ArrayList<>();
			if (bookingDto.getDependents() != null && !bookingDto.getDependents().isEmpty()) {
				for (DependentDto dependentDto : bookingDto.getDependents()) {
					BigDecimal amount = BigDecimal.ZERO;

					if (dependentDto.getAge() < 6) {
					    amount = BigDecimal.ZERO; 
					} else if (dependentDto.getAge() >= 6 && dependentDto.getAge() <= 12) {
					    amount = event.getChildAmount(); 
					} else if (dependentDto.getAge() > 12) {
					    amount = event.getAdultAmount(); 
					}

					totalAmount = totalAmount.add(amount);

				}
				
				List<Dependent> existingDependents = booking.getDependents() != null ? booking.getDependents()
						: new ArrayList<>();

				boolean hasHusband = existingDependents.stream().anyMatch(d -> d.getRelation() == Relation.HUSBAND);
				boolean hasWife = existingDependents.stream().anyMatch(d -> d.getRelation() == Relation.WIFE);

				for (DependentDto dependentDto : bookingDto.getDependents()) {

					String gender = dependentDto.getGender();
					Relation relation = dependentDto.getRelation();

					if ("Male".equalsIgnoreCase(gender)) {
						if (!Set.of(Relation.SON, Relation.HUSBAND, Relation.BROTHER, Relation.FATHER)
								.contains(relation)) {
							throw new UserIllegalArgumentException(" Allowed values are: Son, Husband, Brother, Father",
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

						if (!Set.of(Relation.WIFE, Relation.MOTHER, Relation.DAUGHTER, Relation.SISTER)
								.contains(relation)) {
							throw new UserIllegalArgumentException(" Allowed values are: Wife, Mother, Daughter",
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

			int seatsToAdd = isNewBooking ? (isUserBookingForSelf ? newDependentsCount + 1 : newDependentsCount)
					: newDependentsCount;

			event.setSeatsBooked(event.getSeatsBooked() + seatsToAdd);
			eventRepository.save(event);

			logger.debug("Updated event seats booked: {}", event.getSeatsBooked());

			return savedBooking;

		} catch (UserIllegalArgumentException e) {
			logger.error("User input error: {}", e.getMessage(), e);
			throw e; // Let it propagate to the GlobalExceptionHandler
		} catch (Exception e) {
			logger.error("Unexpected error: {}", e.getMessage(), e);
			throw new RuntimeException("Error saving booking: " + e.getMessage());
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
				booking.setPaymentVia(bookingDto.getPaymentVia());
				booking.setTotalAmount(bookingDto.getTotalAmount());
				booking.setAmountPaid(bookingDto.getAmountPaid());
				booking.setBookingStatus(bookingDto.getBookingStatus());
				booking.setIsPaid(bookingDto.getIsPaid());
				booking.setBookingDate(bookingDto.getBookingDate());
				booking.setDependentCount(bookingDto.getDependentCount());

				User user = userRepository.findById(bookingDto.getUserId())
						.orElseThrow(() -> new RuntimeException("User not found with ID: " + bookingDto.getUserId()));
				logger.info("User not found with ID: {}", bookingDto.getUserId());
				booking.setUserId(user);

				Event event = eventRepository.findById(bookingDto.getEventId().toString())
						.orElseThrow(() -> new RuntimeException("Event not found with ID: " + bookingDto.getEventId()));
				logger.info("Event not found with ID: {}", bookingDto.getEventId());
				booking.setEventId(event);

				return bookingRepository.save(booking);

			} else {
				logger.warn("Booking not found for ID: {}", bookingDto.getBookingId());
				throw new RuntimeException("Booking Not Found");
			}
		} catch (Exception e) {
			logger.error("Error updating booking for ID: {}", bookingDto.getBookingId(), e);
			throw new RuntimeException("Error updating booking: " + e.getMessage());
		}
	}

	public BookingDto getBookingWithDependents(Long bookingId) {
		try {
			logger.info("Fetching booking with dependents for booking ID: {}", bookingId);
			Booking booking = bookingRepository.findById(bookingId)
					.orElseThrow(() -> new RuntimeException("Booking not found with ID: " + bookingId));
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

			List<DependentDto> dependentDtos = booking.getDependents().stream().map(dependent -> {
				DependentDto dependentDto = new DependentDto();

				dependentDto.setDependentId(dependent.getDependentId());
				dependentDto.setPhone(dependent.getPhone());
				dependentDto.setName(dependent.getName());
				dependentDto.setPlace(dependent.getPlace());
				dependentDto.setAge(dependent.getAge());
				dependentDto.setGender(dependent.getGender());
				dependentDto.setRelation(dependent.getRelation());
				dependentDto.setUserId(dependent.getUserId().getUserId());
				dependentDto.setBookingId(dependent.getBookingId().getBookingId());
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
				bookingDto.setEvent(eventDto);
			}

			bookingDto.setDependents(dependentDtos);
			logger.info("Booking with dependents fetched successfully for ID: {}", bookingId);
			return bookingDto;

		} catch (Exception e) {
			logger.error("Error fetching booking with dependents for ID: {}", bookingId, e);
			throw new RuntimeException("Error fetching booking: " + e.getMessage());
		}
	}

	public List<BookingDto> findBookingsByEventId(Event eventId) {
		try {
			logger.info("Fetching bookings for event ID: {}", eventId.getEventId());
			List<Booking> bookings = bookingRepository.findByEventId(eventId);
			logger.debug("Found {} bookings for event ID: {}", bookings.size(), eventId.getEventId());

			List<BookingDto> bookingDtos = bookings.stream().map(this::mapToBookingDto).collect(Collectors.toList());
			logger.info("Mapped {} bookings to BookingDtos.", bookingDtos.size());

			return bookingDtos;
		} catch (Exception e) {
			logger.error("Error fetching bookings for event ID: {}", eventId.getEventId(), e);
			throw new RuntimeException("Error fetching bookings: " + e.getMessage());
		}
	}

	public List<BookingDto> findBookingsByUserId(User userId) {
		try {
			logger.info("Fetching bookings for user ID: {}", userId.getUserId());
			List<Booking> bookings = bookingRepository.findByUserId(userId);
			logger.debug("Found {} bookings for user ID: {}", bookings.size(), userId.getUserId());

			List<BookingDto> bookingDtos = bookings.stream().map(this::mapToBookingDto).collect(Collectors.toList());
			logger.info("Mapped {} bookings to BookingDtos.", bookingDtos.size());

			return bookingDtos;
		} catch (Exception e) {
			logger.error("Error fetching bookings for user ID: {}", userId.getUserId(), e);
			throw new RuntimeException("Error fetching bookings: " + e.getMessage());
		}
	}

	public Booking cancelBooking(Long bookingId) {
		try {
			logger.info("Cancelling booking for booking ID: {}", bookingId);
			Booking booking = bookingRepository.findById(bookingId)
					.orElseThrow(() -> new RuntimeException("Booking not found with ID: " + bookingId));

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

			Event event = booking.getEventId();
			int updatedSeats = Math.max(0, event.getSeatsBooked() - 1);
			event.setSeatsBooked(updatedSeats);
			eventRepository.save(event);

			return bookingRepository.save(booking);
		} catch (Exception e) {
			logger.error("Error cancelling booking for ID: {}", bookingId, e);
			throw new RuntimeException("Error cancelling booking: " + e.getMessage());
		}
	}

	private BookingDto mapToBookingDto(Booking booking) {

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
				eventDto.setMap(event.getMap());
				eventDto.setImage(event.getImage());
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
				dependentDto.setUserId(dependent.getUserId().getUserId());
				dependentDto.setBookingId(dependent.getBookingId().getBookingId());
				return dependentDto;
			}).collect(Collectors.toList());
			bookingDto.setDependents(dependentDtos);

			logger.debug("Mapped booking ID: {}", booking.getBookingId());
			return bookingDto;
		} catch (Exception e) {
			logger.error("Error mapping booking ID: {}", booking.getBookingId(), e);
			throw new RuntimeException("Error mapping booking: " + e.getMessage());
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
	                .orElseThrow(() -> new RuntimeException("Event not found"));

	        List<Booking> bookings = bookingRepository.findByEventId(event);

	        int totalParticipants = 0;
	        int totalGents = 0;
	        int totalLadies = 0;
	        int totalKids = 0;

	        BigDecimal totalAmount = BigDecimal.ZERO;
	        BigDecimal adultAmt = event.getAdultAmount() != null ? event.getAdultAmount() : BigDecimal.ZERO;
	        BigDecimal childAmt = event.getChildAmount() != null ? event.getChildAmount() : BigDecimal.ZERO;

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

	                if (age < 6) {
	                    // free
	                } else if (age <= 12) {
	                    totalAmount = totalAmount.add(childAmt);
	                } else {
	                    totalAmount = totalAmount.add(adultAmt);
	                }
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

	                    if (depAge < 6) {
	                        // free
	                    } else if (depAge <= 12) {
	                        totalAmount = totalAmount.add(childAmt);
	                    } else {
	                        totalAmount = totalAmount.add(adultAmt);
	                    }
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
	                BigDecimal userAmount = BigDecimal.ZERO;
	                int userAge = user.getAge();

	                if (userAge < 6) {
	                    userAmount = BigDecimal.ZERO;
	                } else if (userAge >= 6 && userAge <= 12) {
	                    userAmount = childAmt;
	                } else if (userAge > 12) {
	                    userAmount = adultAmt;
	                }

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
	                BigDecimal depAmount = BigDecimal.ZERO;

	                if (depAge > 12) depAmount = adultAmt;
	                else if (depAge >= 8) depAmount = childAmt;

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
