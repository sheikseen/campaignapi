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

import com.shiel.campaignapi.config.IndiaTime;
import com.shiel.campaignapi.dto.AttendanceDto;
import com.shiel.campaignapi.dto.BookingDto;
import com.shiel.campaignapi.dto.BookingRequest;
import com.shiel.campaignapi.dto.CheckInRequest;
import com.shiel.campaignapi.dto.DependentDto;
import com.shiel.campaignapi.dto.MemberDetailsRequest;
import com.shiel.campaignapi.entity.Attendee.ReceivedVia;
import com.shiel.campaignapi.entity.Booking;
import com.shiel.campaignapi.entity.Booking.BookingStatus;
import com.shiel.campaignapi.entity.Dependent;
import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.Role;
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
		service.firstCamps = mock(FirstCamps.class);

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
		when(bookings.findForUpdate(5L)).thenReturn(Optional.of(booking));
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

	private static DependentDto child(int age) {
		DependentDto child = new DependentDto();
		child.setDependentId(9L);
		child.setName("Anu");
		child.setPlace("Kochi");
		child.setGender("Male");
		child.setAge(age);
		child.setRelation(Dependent.Relation.SON);
		return child;
	}

	@Test
	void staffBookForAMemberAndNotForThemselves() {
		User member = new User();
		member.setUserId(20);
		member.setFullName("Member").setEmail("member@example.com").setAge(35);
		when(service.userRepository.findById(20)).thenReturn(Optional.of(member));
		signIn(booker, "ROLE_MANAGER");

		BookingDto saved = service.addBookingFor(new BookingRequest(20, 1L, true, List.of(child(8), child(3)), false));

		assertEquals(20, saved.getUser().getUserId());
		assertEquals(0, new BigDecimal("1000").compareTo(saved.getTotalAmount()));
		assertFalse(saved.getIsPaid());
		verify(service.eventRepository).takeSeats(1L, 3);
	}

	@Test
	void otherFitsBothGendersButASonIsNotFemale() {
		User member = new User();
		member.setUserId(20);
		member.setFullName("Member").setEmail("member@example.com").setAge(35);
		when(service.userRepository.findById(20)).thenReturn(Optional.of(member));
		signIn(booker, "ROLE_MANAGER");
		DependentDto friend = child(30);
		friend.setRelation(Dependent.Relation.OTHER);
		for (String gender : List.of("Male", "Female")) {
			friend.setGender(gender);
			assertNotNull(service.addBookingFor(new BookingRequest(20, 1L, true, List.of(friend), false)));
		}
		friend.setRelation(Dependent.Relation.SON);
		assertThrows(UserIllegalArgumentException.class,
				() -> service.addBookingFor(new BookingRequest(20, 1L, true, List.of(friend), false)));
	}

	@Test
	void staffCannotBookTwiceOrForAnEventThatIsOver() {
		when(service.userRepository.findById(7)).thenReturn(Optional.of(booker));
		when(bookings.findByUserIdAndEventId(booker, event)).thenReturn(Optional.of(booking));
		assertStatus(HttpStatus.CONFLICT, () -> service.addBookingFor(new BookingRequest(7, 1L, true, null, false)));

		booking.setBookingStatus(BookingStatus.CANCELLED);
		event.setStatus(Event.EventStatus.COMPLETED);
		assertStatus(HttpStatus.CONFLICT, () -> service.addBookingFor(new BookingRequest(7, 1L, true, null, false)));
		assertThrows(IllegalArgumentException.class, () -> service.addBookingFor(new BookingRequest(7, 1L, false, null, false)));
		verify(service.eventRepository, never()).takeSeats(anyLong(), anyInt());
	}

	@Test
	void aNewAgeChangesTheTotalAndOnlyStaffOrTheOwnerCanEdit() {
		Dependent dependent = addDependent(9, 8);
		booking.setTotalAmount(new BigDecimal("1000"));
		when(bookings.findForUpdateByDependent(9L)).thenReturn(Optional.of(booking));
		when(service.dependentRepository.findById(9L)).thenReturn(Optional.of(dependent));
		when(service.dependentRepository.save(any())).thenAnswer(call -> call.getArgument(0));
		DependentsService family = new DependentsService(service.dependentRepository, bookings);
		User other = new User();
		other.setUserId(99);

		signIn(other, "ROLE_USER");
		assertStatus(HttpStatus.FORBIDDEN, () -> family.updateDependent(child(3)));
		assertEquals(new BigDecimal("1000"), booking.getTotalAmount());

		signIn(other, "ROLE_STAFF");
		family.updateDependent(child(13));
		signIn(other, "ROLE_MANAGER");
		assertEquals(new BigDecimal("1200"), booking.getTotalAmount());
		family.updateDependent(child(5));
		assertEquals(new BigDecimal("600"), booking.getTotalAmount());
		assertEquals("Anu", dependent.getName());
		assertThrows(IllegalArgumentException.class, () -> family.updateDependent(child(-1)));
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
	void nobodyIsRemovedFromACampThatIsOver() {
		User admin = new User();
		admin.setUserId(8);
		signIn(admin, "ROLE_ADMIN");
		Dependent dependent = addDependent(9, 8);
		when(service.dependentRepository.findById(9L)).thenReturn(Optional.of(dependent));
		DependentsService family = new DependentsService(service.dependentRepository, bookings);
		family.eventRepository = service.eventRepository;
		BookingDto cancelled = new BookingDto();
		cancelled.setBookingId(5L);
		cancelled.setBookingStatus(BookingStatus.CANCELLED);

		// The hourly job has not run yet.
		event.setEndDate(new java.util.Date(System.currentTimeMillis() - 1000));
		assertStatus(HttpStatus.CONFLICT, () -> service.cancelBooking(5L));

		event.setEndDate(null);
		event.setStatus(Event.EventStatus.COMPLETED);
		booking.setBookingStatus(BookingStatus.COMPLETED);
		assertStatus(HttpStatus.CONFLICT, () -> service.cancelBooking(5L));
		assertStatus(HttpStatus.CONFLICT, () -> family.deleteDependentById(9L));
		assertStatus(HttpStatus.CONFLICT, () -> service.updateBooking(cancelled));

		assertEquals(BookingStatus.COMPLETED, booking.getBookingStatus());
		assertEquals(1, booking.getDependents().size());
		verify(service.eventRepository, never()).releaseSeat(any());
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
		booking.setCancelledAt(IndiaTime.now().minusDays(7).minusMinutes(1));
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

		service.setCheckedIn(5L, new CheckInRequest(false, List.of(1L), null, null), true);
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
				() -> service.setCheckedIn(5L, new CheckInRequest(false, List.of(99L), null, null), true));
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
	void managersSeeTheirOwnCheckInsAndAdminsSeeEveryones() {
		User asha = staff(20, "Asha");
		User biju = staff(21, "Biju");
		addDependent(1, 5);
		addDependent(2, 12);
		when(bookings.findByEventId(event)).thenReturn(List.of(booking));
		when(service.userRepository.findAllById(any())).thenAnswer(call -> {
			List<User> found = new ArrayList<>();
			Iterable<Integer> ids = call.getArgument(0);
			ids.forEach(id -> found.add(id == 20 ? asha : biju));
			return found;
		});

		signIn(asha, "ROLE_MANAGER");
		service.setCheckedIn(5L, new CheckInRequest(true, List.of(1L), null, null), true);
		assertTrue(java.time.Duration.between(booking.getCheckedInAt(), IndiaTime.now()).abs().toMinutes() < 1);

		// Checking in everyone later must not take over Asha's people.
		signIn(biju, "ROLE_MANAGER");
		service.setCheckedIn(5L, null, true);
		assertEquals("[Booker null 600, Child 1 null 0, Child 2 Biju 400]", seen());

		signIn(asha, "ROLE_MANAGER");
		assertEquals("[Booker Asha 600, Child 1 Asha 0, Child 2 null 400]", seen());

		// A family with someone else's check-in is refused as a whole, so nobody is half undone.
		for (CheckInRequest request : new CheckInRequest[] { null, new CheckInRequest(false, List.of(2L), null, null) }) {
			ResponseStatusException refused = assertThrows(ResponseStatusException.class,
					() -> service.setCheckedIn(5L, request, false));
			assertEquals(403, refused.getStatusCode().value());
		}
		assertEquals("[Booker Asha 600, Child 1 Asha 0, Child 2 null 400]", seen());
		service.setCheckedIn(5L, new CheckInRequest(false, List.of(1L), null, null), false);
		service.setCheckedIn(5L, new CheckInRequest(false, List.of(1L), null, null), true);

		// Check-ins from before managers were recorded belong to nobody.
		booking.setCheckedInBy(null);
		assertThrows(ResponseStatusException.class,
				() -> service.setCheckedIn(5L, new CheckInRequest(true, null, null, null), false));
		booking.setCheckedInBy(20);

		signIn(staff(22, "Admin"), "ROLE_ADMIN");
		assertEquals("[Booker Asha 600, Child 1 Asha 0, Child 2 Biju 400]", seen());

		service.setCheckedIn(5L, null, false);
		assertNull(booking.getCheckedInBy());
		assertEquals("[Booker null 600, Child 1 null 0, Child 2 null 400]", seen());
	}

	@Test
	void paymentIsSharedOutAndOnlyItsManagerCanChangeIt() {
		Dependent small = addDependent(1, 5);
		Dependent child = addDependent(2, 12);
		when(bookings.findByEventId(event)).thenReturn(List.of(booking));
		User asha = staff(20, "Asha");
		signIn(asha, "ROLE_MANAGER");

		// The family owes 600 + 0 + 400.
		assertEquals(400, refusedStatus(() -> service.setCheckedIn(5L, paid("1000.01", ReceivedVia.CASH), true)));
		assertEquals(400, refusedStatus(() -> service.setCheckedIn(5L, paid("-1", ReceivedVia.CASH), true)));
		assertEquals(400, refusedStatus(() -> service.setCheckedIn(5L, paid("100", null), true)));
		assertEquals(409, refusedStatus(() -> service.changePayment(5L, paid("100", ReceivedVia.CASH))));
		assertNull(booking.getCheckedInAt());

		service.setCheckedIn(5L, paid("700", ReceivedVia.UPI), true);
		assertEquals("600 UPI, 0 null, 100 UPI", payments(small, child));
		// A second payment for the same people must not replace the first one.
		assertEquals(409, refusedStatus(() -> service.setCheckedIn(5L, paid("1000", ReceivedVia.CASH), true)));

		CheckInRequest rest = new CheckInRequest(false, List.of(2L), new BigDecimal("400"), ReceivedVia.CASH);
		signIn(staff(21, "Biju"), "ROLE_MANAGER");
		assertEquals(403, refusedStatus(() -> service.changePayment(5L, rest)));
		assertTrue(service.getAttendance(1L).participants().stream().allMatch(p -> p.received() == null));

		signIn(asha, "ROLE_MANAGER");
		service.changePayment(5L, rest);
		assertEquals("600 UPI, 0 null, 400 CASH", payments(small, child));

		service.setCheckedIn(5L, null, false);
		assertEquals("null null, null null, null null", payments(small, child));
	}

	private static CheckInRequest paid(String amount, ReceivedVia via) {
		return new CheckInRequest(false, null, new BigDecimal(amount), via);
	}

	private static int refusedStatus(org.junit.jupiter.api.function.Executable call) {
		return assertThrows(ResponseStatusException.class, call).getStatusCode().value();
	}

	private String payments(Dependent small, Dependent child) {
		return java.util.stream.Stream.of(booking, small, child)
				.map(p -> p.getReceivedAmount() + " " + p.getReceivedVia())
				.collect(java.util.stream.Collectors.joining(", "));
	}

	private String seen() {
		return service.getAttendance(1L).participants().stream()
				.map(p -> p.name() + " " + p.checkedInByName() + " " + p.amount()).toList().toString();
	}

	private User staff(int id, String name) {
		User user = new User();
		user.setUserId(id);
		user.setFullName(name);
		return user;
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

	@Test
	void aRoomIsOnlyForEventsWithRooms() {
		assertStatus(HttpStatus.CONFLICT, () -> service.setNeedsRoom(5L, true));
		event.setRoomsAvailable(true);
		assertTrue(service.setNeedsRoom(5L, true).getNeedsRoom());
		event.setRoomsAvailable(false);
		assertFalse(booking.isNeedsRoom());
		booking.setBookingStatus(BookingStatus.CANCELLED);
		assertStatus(HttpStatus.CONFLICT, () -> service.setNeedsRoom(5L, false));
	}

	@Test
	void anAppThatDoesNotAskKeepsTheRoom() {
		event.setRoomsAvailable(true);
		booking.setNeedsRoom(true);
		when(bookings.findByUserIdAndEventId(booker, event)).thenReturn(Optional.of(booking));
		BookingDto more = new BookingDto();
		more.setEventId(1L);
		more.setDependents(List.of(child(8)));
		assertTrue(service.saveBooking(more).isNeedsRoom());
	}

	private static MemberDetailsRequest details(String phone, Integer age) {
		return new MemberDetailsRequest(" New Name ", phone, age, "Female", "Kochi");
	}

	@Test
	void managersCorrectAMemberButNothingThatGivesAccess() {
		booker.setPhone("9000000001").setPassword("secret");
		booker.setRoles(List.of(new Role(1L, "ROLE_USER", null, null, null)));
		User manager = new User();
		manager.setUserId(30);
		signIn(manager, "ROLE_MANAGER");
		when(service.userRepository.save(any())).thenAnswer(call -> call.getArgument(0));

		User saved = service.updateMember(5L, details("9000000002", 41));
		assertEquals("New Name", saved.getFullName());
		assertEquals("9000000002", saved.getPhone());
		assertEquals(41, saved.getAge());
		assertEquals("booker@example.com", saved.getEmail());
		assertEquals("secret", saved.getPassword());

		// Someone without an email has one made from the phone number.
		booker.setEmail("9000000002@no-email.local");
		assertEquals("9000000003@no-email.local", service.updateMember(5L, details("9000000003", 41)).getEmail());

		when(service.userRepository.existsByPhone("9000000009")).thenReturn(true);
		assertStatus(HttpStatus.CONFLICT, () -> service.updateMember(5L, details("9000000009", 41)));
		assertStatus(HttpStatus.BAD_REQUEST, () -> service.updateMember(5L, details("0123", 41)));
		assertStatus(HttpStatus.BAD_REQUEST, () -> service.updateMember(5L, details("9000000003", 14)));
		assertStatus(HttpStatus.BAD_REQUEST, () -> service.updateMember(5L, details(" ", 41)));
		assertStatus(HttpStatus.NOT_FOUND, () -> service.updateMember(6L, details("9000000003", 41)));
	}

	@Test
	void managersCannotChangeStaffAccounts() {
		booker.setPhone("9000000001");
		booker.setRoles(List.of(new Role(2L, "ROLE_ADMIN", null, null, null)));
		User manager = new User();
		manager.setUserId(30);
		when(service.userRepository.save(any())).thenAnswer(call -> call.getArgument(0));

		signIn(manager, "ROLE_MANAGER");
		assertStatus(HttpStatus.FORBIDDEN, () -> service.updateMember(5L, details("9000000001", 41)));
		signIn(manager, "ROLE_ADMIN");
		assertEquals("New Name", service.updateMember(5L, details("9000000001", 41)).getFullName());
	}
}
