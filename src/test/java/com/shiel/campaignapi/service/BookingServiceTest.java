package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.dto.AttendanceDto;
import com.shiel.campaignapi.dto.BookingDto;
import com.shiel.campaignapi.dto.CheckInRequest;
import com.shiel.campaignapi.dto.DependentDto;
import com.shiel.campaignapi.entity.Booking;
import com.shiel.campaignapi.entity.Booking.BookingStatus;
import com.shiel.campaignapi.entity.Dependent;
import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.exception.UserIllegalArgumentException;
import com.shiel.campaignapi.repository.BookingRepository;
import com.shiel.campaignapi.repository.DependentRepository;
import com.shiel.campaignapi.repository.EventRepository;
import com.shiel.campaignapi.repository.UserRepository;

import jakarta.persistence.EntityManager;

class BookingServiceTest {
	private final BookingRepository bookings = mock(BookingRepository.class);
	private final BookingService service = new BookingService(bookings);
	private final Event event = new Event();
	private final User booker = new User();
	private final Booking booking = new Booking();

	@BeforeEach
	void setUp() {
		service.eventRepository = mock(EventRepository.class);
		service.userRepository = mock(UserRepository.class);
		service.dependentRepository = mock(DependentRepository.class);
		service.entityManager = mock(EntityManager.class);

		event.setEventId(1L);
		event.setSeats(10);
		event.setStatus(Event.EventStatus.STARTED);
		event.setAdultAmount(new BigDecimal("600"));
		event.setChildAmount(new BigDecimal("400"));
		booker.setUserId(7);
		booker.setFullName("Booker").setEmail("booker@example.com").setAge(40);

		booking.setBookingId(5L);
		booking.setUserId(booker);
		booking.setEventId(event);
		booking.setBookingStatus(BookingStatus.CONFIRMED);
		booking.setTotalAmount(new BigDecimal("600"));
		booking.setDependents(new ArrayList<>());

		when(bookings.findById(5L)).thenReturn(Optional.of(booking));
		when(bookings.save(any())).thenAnswer(call -> call.getArgument(0));
		when(service.eventRepository.findById("1")).thenReturn(Optional.of(event));
		when(service.eventRepository.takeSeats(anyLong(), anyInt())).thenReturn(1);
		when(service.userRepository.findByEmail("booker@example.com")).thenReturn(Optional.of(booker));
		signIn(booker, "ROLE_USER");
	}

	@AfterEach
	void signOut() {
		SecurityContextHolder.clearContext();
	}

	private void signIn(User user, String role) {
		SecurityContextHolder.getContext().setAuthentication(
				new UsernamePasswordAuthenticationToken(user, null, List.of(new SimpleGrantedAuthority(role))));
	}

	private Dependent addDependent(long id, int age) {
		Dependent dependent = new Dependent(id, "Child " + id, null, "Kochi", age, "Male", Dependent.Relation.SON,
				booker, booking);
		booking.getDependents().add(dependent);
		return dependent;
	}

	private void assertStatus(HttpStatus expected, Runnable action) {
		RuntimeException thrown = assertThrows(RuntimeException.class, action::run);
		Throwable cause = thrown instanceof ResponseStatusException ? thrown : thrown.getCause();
		assertEquals(expected, ((ResponseStatusException) cause).getStatusCode());
	}

	@Test
	void cancellingTwiceTakesTheFeeAndSeatOffOnce() {
		service.cancelBooking(5L);
		assertStatus(HttpStatus.CONFLICT, () -> service.cancelBooking(5L));

		assertEquals(0, booking.getTotalAmount().signum());
		assertNotNull(booking.getCancelledAt());
		verify(service.eventRepository, times(1)).releaseSeat(1L);
	}

	@Test
	void anotherUserCannotCancelButAnAdminCan() {
		User other = new User();
		other.setUserId(8);
		signIn(other, "ROLE_USER");
		assertStatus(HttpStatus.FORBIDDEN, () -> service.cancelBooking(5L));

		signIn(other, "ROLE_ADMIN");
		assertEquals(BookingStatus.CANCELLED, service.cancelBooking(5L).getBookingStatus());
	}

	@Test
	void restoreUndoesACancel() {
		service.cancelBooking(5L);
		service.restoreBooking(5L);

		assertEquals(BookingStatus.CONFIRMED, booking.getBookingStatus());
		assertEquals(new BigDecimal("600"), booking.getTotalAmount());
		assertNull(booking.getCancelledAt());
		verify(service.eventRepository).takeSeats(1L, 1);
	}

	@Test
	void restoreIsRefusedAfterSevenDaysOrWhenFullOrNotCancelled() {
		assertStatus(HttpStatus.CONFLICT, () -> service.restoreBooking(5L));

		service.cancelBooking(5L);
		when(service.eventRepository.takeSeats(1L, 1)).thenReturn(0);
		assertStatus(HttpStatus.CONFLICT, () -> service.restoreBooking(5L));

		when(service.eventRepository.takeSeats(1L, 1)).thenReturn(1);
		booking.setCancelledAt(LocalDateTime.now().minusDays(7).minusMinutes(1));
		assertStatus(HttpStatus.CONFLICT, () -> service.restoreBooking(5L));
		assertEquals(BookingStatus.CANCELLED, booking.getBookingStatus());
	}

	@Test
	void rebookingAfterACancelTakesTheSeatAgain() {
		service.cancelBooking(5L);
		when(bookings.findByUserIdAndEventId(booker, event)).thenReturn(Optional.of(booking));

		BookingDto request = new BookingDto();
		request.setEventId(1L);
		request.setBookingForSelf(true);
		service.saveBooking(request);

		verify(service.eventRepository).takeSeats(1L, 1);
		assertEquals(new BigDecimal("600"), booking.getTotalAmount());
		assertNull(booking.getCancelledAt());
	}

	@Test
	void theBookerCountsTowardsTheSeatLimit() {
		when(service.eventRepository.takeSeats(1L, 2)).thenReturn(0);
		BookingDto request = new BookingDto();
		request.setEventId(1L);
		request.setBookingForSelf(true);
		DependentDto child = new DependentDto();
		child.setAge(5);
		request.setDependents(List.of(child));

		assertThrows(UserIllegalArgumentException.class, () -> service.saveBooking(request));
		verify(bookings, never()).save(any());
	}

	@Test
	void checkInCoversTheFamilyOrOnlyThoseChosen() {
		Dependent first = addDependent(1, 10);
		Dependent second = addDependent(2, 12);

		service.setCheckedIn(5L, new CheckInRequest(false, List.of(1L)), true);
		assertNotNull(first.getCheckedInAt());
		assertNull(second.getCheckedInAt());
		assertNull(booking.getCheckedInAt());

		LocalDateTime firstTime = first.getCheckedInAt();
		service.setCheckedIn(5L, null, true);
		assertEquals(firstTime, first.getCheckedInAt());
		assertNotNull(second.getCheckedInAt());
		assertNotNull(booking.getCheckedInAt());

		service.setCheckedIn(5L, null, false);
		assertNull(first.getCheckedInAt());
		assertNull(booking.getCheckedInAt());

		assertThrows(IllegalArgumentException.class,
				() -> service.setCheckedIn(5L, new CheckInRequest(false, List.of(99L)), true));
	}

	@Test
	void attendanceCountsPeopleAndLeavesOutABookerWhoIsNotComing() {
		addDependent(1, 10).setCheckedInAt(LocalDateTime.now());
		booking.setSelfAttending(false);
		booking.setBookingStatus(BookingStatus.COMPLETED);
		Booking cancelled = new Booking();
		cancelled.setBookingStatus(BookingStatus.CANCELLED);
		when(bookings.findByEventId(event)).thenReturn(List.of(booking, cancelled));

		AttendanceDto attendance = service.getAttendance(1L);

		assertEquals(1, attendance.booked());
		assertEquals(1, attendance.checkedIn());
		assertEquals(0, attendance.notCheckedIn());
		assertEquals("SON", attendance.participants().get(0).relation());
	}

	@Test
	void oldRowsWithMissingValuesStillLoad() {
		Dependent child = addDependent(1, 10);
		child.setUserId(null);
		booking.setBookingStatus(null);

		BookingDto listed = service.mapToBookingDto(booking);
		assertEquals(7, listed.getDependents().get(0).getUserId());
		assertTrue(listed.getSelfAttending());
		assertEquals(7, service.getBookingWithDependents(5L).getDependents().get(0).getUserId());

		booking.setUserId(null);
		assertNull(service.mapToBookingDto(booking).getDependents().get(0).getUserId());
	}

	@Test
	void feesFollowTheAgeBands() {
		assertEquals(0, event.feeForAge(5).signum());
		assertEquals(new BigDecimal("400"), event.feeForAge(6));
		assertEquals(new BigDecimal("400"), event.feeForAge(12));
		assertEquals(new BigDecimal("600"), event.feeForAge(13));
	}
}
