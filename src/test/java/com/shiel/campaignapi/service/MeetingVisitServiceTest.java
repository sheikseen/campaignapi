package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.dto.MeetingChildrenRequest;
import com.shiel.campaignapi.dto.MeetingVisitRequest;
import com.shiel.campaignapi.dto.MeetingVisitorRequest;
import com.shiel.campaignapi.entity.Meeting;
import com.shiel.campaignapi.entity.MeetingAttendance;
import com.shiel.campaignapi.entity.MeetingVisit;
import com.shiel.campaignapi.entity.MeetingVisitor;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.repository.MeetingAttendanceRepository;
import com.shiel.campaignapi.repository.MeetingRepository;
import com.shiel.campaignapi.repository.MeetingVisitRepository;
import com.shiel.campaignapi.repository.MeetingVisitorRepository;
import com.shiel.campaignapi.repository.UserRepository;

class MeetingVisitServiceTest {
	private static final LocalDate NOV = LocalDate.of(2026, 11, 7);
	private static final LocalDate DEC = LocalDate.of(2026, 12, 5);

	private final MeetingRepository meetings = mock(MeetingRepository.class);
	private final MeetingAttendanceRepository attendance = mock(MeetingAttendanceRepository.class);
	private final MeetingVisitRepository visits = mock(MeetingVisitRepository.class);
	private final MeetingVisitorRepository visitors = mock(MeetingVisitorRepository.class);
	private final UserRepository users = mock(UserRepository.class);
	private final MeetingVisitService service = new MeetingVisitService(meetings, attendance, visits, visitors, users,
			mock(AdminService.class));

	private final List<MeetingVisit> savedVisits = new ArrayList<>();
	private final Map<LocalDate, MeetingAttendance> rows = new HashMap<>();
	private final Map<Long, MeetingVisitor> savedVisitors = new HashMap<>();
	private final Map<Integer, User> savedUsers = new HashMap<>();

	@BeforeEach
	void keepWhatIsSaved() {
		when(meetings.findLocked(1L)).thenReturn(Optional.of(new Meeting()));
		when(visits.findByMeetingIdOrderByDate(1L)).thenAnswer(call -> List.copyOf(savedVisits));
		when(visits.findByVisitorId(any())).thenAnswer(
				call -> savedVisits.stream().filter(v -> call.getArgument(0).equals(v.getVisitorId())).toList());
		when(visits.findByUserId(any())).thenAnswer(
				call -> savedVisits.stream().filter(v -> call.getArgument(0).equals(v.getUserId())).toList());
		when(visits.save(any())).thenAnswer(call -> {
			if (!savedVisits.contains(call.<MeetingVisit>getArgument(0))) {
				savedVisits.add(call.getArgument(0));
			}
			return call.getArgument(0);
		});
		doAnswer(call -> savedVisits.remove(call.<MeetingVisit>getArgument(0))).when(visits).delete(any());
		when(attendance.findByMeetingIdAndDate(any(), any()))
				.thenAnswer(call -> Optional.ofNullable(rows.get(call.<LocalDate>getArgument(1))));
		when(attendance.findByMeetingId(1L)).thenAnswer(call -> List.copyOf(rows.values()));
		when(attendance.save(any())).thenAnswer(call -> {
			MeetingAttendance row = call.getArgument(0);
			rows.put(row.getDate(), row);
			return row;
		});
		doAnswer(call -> rows.remove(call.<MeetingAttendance>getArgument(0).getDate())).when(attendance).delete(any());
		when(visitors.save(any())).thenAnswer(call -> {
			MeetingVisitor visitor = call.getArgument(0);
			if (visitor.getVisitorId() == null) {
				ReflectionTestUtils.setField(visitor, "visitorId", savedVisitors.size() + 1L);
			}
			savedVisitors.put(visitor.getVisitorId(), visitor);
			return visitor;
		});
		when(visitors.findById(any())).thenAnswer(call -> Optional.ofNullable(savedVisitors.get(call.getArgument(0))));
		when(visitors.findAllById(any())).thenAnswer(call -> call.<Collection<Long>>getArgument(0).stream()
				.map(savedVisitors::get).toList());
		when(users.findById(any())).thenAnswer(call -> Optional.ofNullable(savedUsers.get(call.getArgument(0))));
		when(users.findAllById(any())).thenAnswer(
				call -> call.<Collection<Integer>>getArgument(0).stream().map(savedUsers::get).toList());
		user(1, "Male", "9000555010");
		user(2, "Female", "+919000555011");
	}

	@Test
	void markingTwiceCountsOnceAndUndoingTheLastRemovesTheDate() {
		assertTrue(mark(DEC, 1, true));
		assertFalse(mark(DEC, 1, true));
		assertEquals(1, savedVisits.size());
		assertCounts(DEC, 1, 0, 0, 0);

		mark(DEC, 1, false);
		assertTrue(rows.isEmpty());
	}

	@Test
	void countsNewPeopleFromTheSecondDateAndAgainWhenAnEarlierDateIsAdded() {
		mark(DEC, 1, true);
		mark(DEC, 2, true);
		assertCounts(DEC, 1, 1, 0, 0);

		mark(NOV, 1, true);
		assertCounts(NOV, 1, 0, 0, 0);
		assertCounts(DEC, 1, 1, 0, 1);
	}

	@Test
	void childrenStayWhenPeopleAreMarked() {
		service.setChildren(1L, new MeetingChildrenRequest(DEC, 4));
		mark(DEC, 2, true);
		assertCounts(DEC, 0, 1, 4, 0);
		mark(DEC, 2, false);
		assertCounts(DEC, 0, 0, 4, 0);
	}

	@Test
	void neverChangesACountWithoutNames() {
		MeetingAttendance old = new MeetingAttendance(1L, NOV);
		old.setCounts(30, 40, 5, 2);
		rows.put(NOV, old);

		assertThrows(ResponseStatusException.class, () -> mark(NOV, 1, true));
		assertThrows(ResponseStatusException.class,
				() -> service.setChildren(1L, new MeetingChildrenRequest(NOV, 1)));
		mark(DEC, 1, true);
		assertCounts(NOV, 30, 40, 5, 2);
	}

	@Test
	void refusesWhatCannotBeRight() {
		assertThrows(IllegalArgumentException.class, () -> mark(LocalDate.now().plusDays(2), 1, true));
		assertThrows(IllegalArgumentException.class, () -> mark(null, 1, true));
		assertThrows(IllegalArgumentException.class,
				() -> service.mark(1L, new MeetingVisitRequest(DEC, 1, 1L, true)));
		assertThrows(ResponseStatusException.class, () -> mark(DEC, 99, true));
		assertThrows(ResponseStatusException.class,
				() -> service.mark(2L, new MeetingVisitRequest(DEC, 1, null, true)));
		assertThrows(IllegalArgumentException.class, () -> service.addVisitor(1L, visitor(DEC, "9000555012", 12)));
		assertThrows(IllegalArgumentException.class, () -> service.addVisitor(1L, visitor(DEC, "123", 30)));
		assertTrue(savedVisits.isEmpty());

		savedUsers.get(1).setStatus(User.UserStatus.DEACTIVATED);
		assertThrows(ResponseStatusException.class, () -> mark(DEC, 1, true));
	}

	@Test
	void joiningMovesTheVisitsAndKeepsOneForADateInCommon() {
		// The account was saved with +91 and the visitor without.
		Long id = service.addVisitor(1L, visitor(NOV, "9000555011", 30)).getVisitorId();
		service.mark(1L, new MeetingVisitRequest(DEC, null, id, true));
		mark(DEC, 2, true);
		assertCounts(DEC, 0, 2, 0, 1);
		assertThrows(IllegalArgumentException.class, () -> service.join(id, 1));

		service.join(id, 2);

		assertEquals(2, savedVisits.size());
		assertTrue(savedVisits.stream().allMatch(v -> v.getUserId() == 2 && v.getVisitorId() == null));
		assertCounts(NOV, 0, 1, 0, 0);
		assertCounts(DEC, 0, 1, 0, 0);
		verify(visitors).delete(savedVisitors.get(id));
	}

	@Test
	void correctingTheGenderChangesTheTotals() {
		Long id = service.addVisitor(1L, visitor(DEC, "9000555012", 30)).getVisitorId();
		service.updateVisitor(id, new MeetingVisitorRequest(null, "Celin", "9000555012", "Male", 31, "Kalady", null, false));
		assertCounts(DEC, 1, 0, 0, 0);
	}

	@Test
	void staffSayWhoIsNewAlsoOnTheFirstDate() {
		Long id = service.addVisitor(1L, said(DEC, "9000555011", true)).getVisitorId();
		service.addVisitor(1L, said(DEC, "9000555013", false));
		assertCounts(DEC, 0, 2, 0, 1);

		// An undo by accident does not lose it.
		service.mark(1L, new MeetingVisitRequest(DEC, null, id, false));
		assertCounts(DEC, 0, 1, 0, 0);
		service.mark(1L, new MeetingVisitRequest(DEC, null, id, true));
		assertCounts(DEC, 0, 2, 0, 1);

		service.updateVisitor(id, said(null, "9000555011", false));
		assertCounts(DEC, 0, 2, 0, 0);
		service.updateVisitor(id, said(null, "9000555011", true));
		service.join(id, 2);
		assertCounts(DEC, 0, 2, 0, 1);

		// Someone who came earlier after all is not new twice.
		mark(NOV, 2, true);
		assertCounts(DEC, 0, 2, 0, 0);
	}

	private static MeetingVisitorRequest said(LocalDate date, String phone, boolean newHere) {
		return new MeetingVisitorRequest(date, "Susy", phone, "Female", 40, "Kalady", newHere, false);
	}

	private boolean mark(LocalDate date, int userId, boolean came) {
		return service.mark(1L, new MeetingVisitRequest(date, userId, null, came));
	}

	private static MeetingVisitorRequest visitor(LocalDate date, String phone, int age) {
		return new MeetingVisitorRequest(date, "Celine", phone, "Female", age, "Kalady", null, false);
	}

	private void user(int id, String gender, String phone) {
		User user = new User().setGender(gender).setPhone(phone).setStatus(User.UserStatus.ACTIVE);
		user.setUserId(id);
		savedUsers.put(id, user);
	}

	private void assertCounts(LocalDate date, int men, int women, int children, int newPeople) {
		MeetingAttendance row = rows.get(date);
		assertEquals(List.of(men, women, children, newPeople),
				List.of(row.getMen(), row.getWomen(), row.getChildren(), row.getNewPeople()));
	}
}
