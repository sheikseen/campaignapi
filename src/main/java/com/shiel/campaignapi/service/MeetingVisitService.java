package com.shiel.campaignapi.service;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.config.IndiaTime;
import com.shiel.campaignapi.dto.MeetingChildrenRequest;
import com.shiel.campaignapi.dto.MeetingPersonDto;
import com.shiel.campaignapi.dto.MeetingVisitRequest;
import com.shiel.campaignapi.dto.MeetingVisitorRequest;
import com.shiel.campaignapi.dto.MemberDto;
import com.shiel.campaignapi.entity.MeetingAttendance;
import com.shiel.campaignapi.entity.MeetingVisit;
import com.shiel.campaignapi.entity.MeetingVisitor;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.repository.MeetingAttendanceRepository;
import com.shiel.campaignapi.repository.MeetingRepository;
import com.shiel.campaignapi.repository.MeetingVisitRepository;
import com.shiel.campaignapi.repository.MeetingVisitorRepository;
import com.shiel.campaignapi.repository.UserRepository;

/**
 * Who came to the regular meetings, by name. The totals in MeetingAttendance are worked out again after every change.
 * Counts from before names were kept have totals only, and are never changed here.
 */
@Service
public class MeetingVisitService {
	private static final int MOST_CHILDREN = 100_000;
	private static final int PHONE_DIGITS = 10;

	private final MeetingRepository meetingRepository;
	private final MeetingAttendanceRepository attendanceRepository;
	private final MeetingVisitRepository visitRepository;
	private final MeetingVisitorRepository visitorRepository;
	private final UserRepository userRepository;
	private final AdminService adminService;

	public MeetingVisitService(MeetingRepository meetingRepository, MeetingAttendanceRepository attendanceRepository,
			MeetingVisitRepository visitRepository, MeetingVisitorRepository visitorRepository,
			UserRepository userRepository, AdminService adminService) {
		this.meetingRepository = meetingRepository;
		this.attendanceRepository = attendanceRepository;
		this.visitRepository = visitRepository;
		this.visitorRepository = visitorRepository;
		this.userRepository = userRepository;
		this.adminService = adminService;
	}

	public List<MeetingAttendance> findAttendance() {
		return attendanceRepository.findAllByOrderByDate();
	}

	/** Everyone who ever came to this meeting. */
	@Transactional(readOnly = true)
	public List<MeetingPersonDto> findPeople(Long meetingId) {
		List<MeetingVisit> visits = visitRepository.findByMeetingIdOrderByDate(meetingId);
		Map<Integer, List<LocalDate>> members = datesBy(visits, MeetingVisit::getUserId);
		Map<Long, List<LocalDate>> visitors = datesBy(visits, MeetingVisit::getVisitorId);

		List<MeetingVisitor> found = visitorRepository.findAllById(visitors.keySet());
		Set<String> phones = found.stream().filter(v -> !v.isKeptApart()).map(v -> phoneEnd(v.getPhone()))
				.collect(Collectors.toSet());
		Map<String, User> accounts = phones.isEmpty() ? Map.of()
				: userRepository.findOpenByPhoneEnds(phones).stream()
						.collect(Collectors.toMap(u -> phoneEnd(u.getPhone()), Function.identity(), (a, b) -> a));
		return Stream.concat(
				userRepository.findAllById(members.keySet()).stream()
						.map(user -> MeetingPersonDto.of(user, members.get(user.getUserId()))),
				found.stream().map(visitor -> {
					User account = visitor.isKeptApart() ? null : accounts.get(phoneEnd(visitor.getPhone()));
					return MeetingPersonDto.of(visitor, visitor.isNewAt(meetingId), visitors.get(visitor.getVisitorId()),
							account == null ? null : MemberDto.of(account));
				})).toList();
	}

	/** Members and visitors of every meeting. Short searches find nothing, as in the search for a booking. */
	public List<MeetingPersonDto> search(String q) {
		if (q == null || q.trim().length() < 3) {
			return List.of();
		}
		Specification<MeetingVisitor> filter = (root, query, cb) -> AdminService.contains(cb, q, root.get("fullName"),
				root.get("phone"));
		return Stream.concat(
				adminService.findMembers(q).stream().map(m -> new MeetingPersonDto(m.userId(), null, m.fullName(),
						m.phone(), m.place(), null, null, null, false, List.of(), null)),
				visitorRepository.findAll(filter, PageRequest.of(0, 10, Sort.by("fullName"))).stream()
						.map(visitor -> MeetingPersonDto.of(visitor, null, List.of(), null)))
				.toList();
	}

	/** Returns true when this starts the attendance of a date. */
	@Transactional
	public boolean mark(Long meetingId, MeetingVisitRequest request) {
		if ((request.userId() == null) == (request.visitorId() == null)) {
			throw new IllegalArgumentException("Choose one person");
		}
		boolean started = open(meetingId, request.date());
		MeetingVisit saved = visitRepository.findByMeetingIdOrderByDate(meetingId).stream()
				.filter(v -> v.getDate().equals(request.date()) && v.isOf(request.userId(), request.visitorId()))
				.findFirst().orElse(null);
		if (request.came() && saved == null) {
			if (request.userId() != null) {
				findMember(request.userId());
			} else {
				findVisitor(request.visitorId());
			}
			visitRepository.save(new MeetingVisit(meetingId, request.date(), request.userId(), request.visitorId()));
		} else if (!request.came() && saved != null) {
			visitRepository.delete(saved);
		}
		countAgain(meetingId);
		return started && request.came();
	}

	@Transactional
	public boolean setChildren(Long meetingId, MeetingChildrenRequest request) {
		if (request.children() < 0 || request.children() > MOST_CHILDREN) {
			throw new IllegalArgumentException("The number of children must be from 0 to " + MOST_CHILDREN);
		}
		boolean started = open(meetingId, request.date());
		MeetingAttendance attendance = attendanceRepository.findByMeetingIdAndDate(meetingId, request.date())
				.orElseGet(() -> MeetingAttendance.byName(meetingId, request.date()));
		attendance.setCounts(attendance.getMen(), attendance.getWomen(), request.children(), attendance.getNewPeople());
		attendanceRepository.save(attendance);
		countAgain(meetingId);
		return started && request.children() > 0;
	}

	/** Adds someone without an account, and marks them. */
	@Transactional
	public MeetingVisitor addVisitor(Long meetingId, MeetingVisitorRequest request) {
		open(meetingId, request.date());
		MeetingVisitor visitor = new MeetingVisitor();
		setDetails(visitor, request);
		visitor.setKeptApart(request.sharesPhone());
		visitor.setAddedAt(meetingId);
		visitor.setNewHere(request.newHere());
		visitor = visitorRepository.save(visitor);
		visitRepository.save(new MeetingVisit(meetingId, request.date(), null, visitor.getVisitorId()));
		countAgain(meetingId);
		return visitor;
	}

	/** Reads what others saved while it waited for the lock, which comes late here. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MeetingVisitor updateVisitor(Long visitorId, MeetingVisitorRequest request) {
		MeetingVisitor visitor = findVisitor(visitorId);
		if (request.phone() != null && !request.phone().trim().equals(visitor.getPhone())) {
			// Another phone can belong to another account.
			visitor.setKeptApart(false);
		}
		if (request.newHere() != null) {
			visitor.setNewHere(request.newHere());
		}
		setDetails(visitor, request);
		visitorRepository.save(visitor);
		// The gender and the New mark decide which totals they are in.
		countAgain(visitRepository.findByVisitorId(visitorId));
		return visitor;
	}

	@Transactional
	public void keepApart(Long visitorId) {
		MeetingVisitor visitor = findVisitor(visitorId);
		visitor.setKeptApart(true);
		visitorRepository.save(visitor);
	}

	/** Moves every visit to the account that the visitor opened later. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public User join(Long visitorId, Integer userId) {
		MeetingVisitor visitor = findVisitor(visitorId);
		User member = findMember(userId);
		if (!phoneEnd(visitor.getPhone()).equals(phoneEnd(member.getPhone()))) {
			throw new IllegalArgumentException("The phone numbers are not the same");
		}
		Set<List<Object>> own = visitRepository.findByUserId(userId).stream()
				.map(v -> List.<Object>of(v.getMeetingId(), v.getDate())).collect(Collectors.toCollection(HashSet::new));
		List<MeetingVisit> visits = visitRepository.findByVisitorId(visitorId);
		for (MeetingVisit visit : visits) {
			if (own.contains(List.<Object>of(visit.getMeetingId(), visit.getDate()))) {
				visitRepository.delete(visit);
			} else {
				visit.moveTo(userId, visitor.isNewAt(visit.getMeetingId()));
				visitRepository.save(visit);
			}
		}
		visitorRepository.delete(visitor);
		countAgain(visits);
		return member;
	}

	/** Removes a date with its names, or an old count. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MeetingAttendance deleteDate(Long attendanceId) {
		MeetingAttendance attendance = attendanceRepository.findById(attendanceId).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This attendance is already deleted."));
		lock(attendance.getMeetingId());
		visitRepository.deleteByMeetingIdAndDate(attendance.getMeetingId(), attendance.getDate());
		attendanceRepository.delete(attendance);
		countAgain(attendance.getMeetingId());
		return attendance;
	}

	/** Checks the meeting and the date, and returns true when nothing is saved for this date yet. */
	private boolean open(Long meetingId, LocalDate date) {
		lock(meetingId);
		if (date == null || date.isAfter(LocalDate.now(IndiaTime.INDIA))) {
			throw new IllegalArgumentException("Choose a date that is not in the future");
		}
		MeetingAttendance saved = attendanceRepository.findByMeetingIdAndDate(meetingId, date).orElse(null);
		if (saved != null && !saved.isNamed()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"This date has a count without names. An admin must delete that count first.");
		}
		return saved == null;
	}

	private void lock(Long meetingId) {
		meetingRepository.findLocked(meetingId).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This meeting was not found."));
	}

	private void countAgain(List<MeetingVisit> visits) {
		// Always in the same order, so two changes cannot wait for each other.
		for (Long meetingId : new TreeSet<>(visits.stream().map(MeetingVisit::getMeetingId).toList())) {
			lock(meetingId);
			countAgain(meetingId);
		}
	}

	/** All dates, because a visit that is added later for an early date changes who was new afterwards. */
	private void countAgain(Long meetingId) {
		List<MeetingVisit> visits = visitRepository.findByMeetingIdOrderByDate(meetingId);
		Map<Integer, String> members = userRepository
				.findAllById(datesBy(visits, MeetingVisit::getUserId).keySet()).stream()
				.collect(Collectors.toMap(User::getUserId, User::getGender));
		Map<Long, MeetingVisitor> visitors = visitorRepository
				.findAllById(datesBy(visits, MeetingVisit::getVisitorId).keySet()).stream()
				.collect(Collectors.toMap(MeetingVisitor::getVisitorId, Function.identity()));
		Map<LocalDate, List<MeetingVisit>> byDate = visits.stream().collect(Collectors.groupingBy(MeetingVisit::getDate));
		Map<LocalDate, MeetingAttendance> rows = attendanceRepository.findByMeetingId(meetingId).stream()
				.collect(Collectors.toMap(MeetingAttendance::getDate, Function.identity()));

		Set<LocalDate> dates = new TreeSet<>(byDate.keySet());
		rows.values().stream().filter(MeetingAttendance::isNamed).forEach(row -> dates.add(row.getDate()));
		Set<Object> seen = new HashSet<>();
		for (LocalDate date : dates) {
			List<MeetingVisit> people = byDate.getOrDefault(date, List.of());
			int men = (int) people.stream().filter(v -> "male".equalsIgnoreCase(
					v.getUserId() != null ? members.get(v.getUserId()) : visitors.get(v.getVisitorId()).getGender())).count();
			boolean firstDate = seen.isEmpty();
			int newPeople = (int) people.stream()
					.filter(v -> seen.add(v.getUserId() != null ? (Object) v.getUserId() : v.getVisitorId()))
					.filter(v -> {
						Boolean said = v.getUserId() != null ? v.getNewHere()
								: visitors.get(v.getVisitorId()).isNewAt(meetingId);
						// On the first date with names, who came before is only known when staff said it.
						return said != null ? said : !firstDate;
					}).count();

			MeetingAttendance row = rows.getOrDefault(date, MeetingAttendance.byName(meetingId, date));
			if (people.isEmpty() && row.getChildren() == 0) {
				attendanceRepository.delete(row);
			} else {
				row.setCounts(men, people.size() - men, row.getChildren(), newPeople);
				attendanceRepository.save(row);
			}
		}
	}

	private static <K> Map<K, List<LocalDate>> datesBy(List<MeetingVisit> visits, Function<MeetingVisit, K> person) {
		return visits.stream().filter(v -> person.apply(v) != null).collect(
				Collectors.groupingBy(person, Collectors.mapping(MeetingVisit::getDate, Collectors.toList())));
	}

	private MeetingVisitor findVisitor(Long visitorId) {
		return visitorRepository.findById(visitorId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
				"This person is no longer on the list. Load it again."));
	}

	private User findMember(Integer userId) {
		return userRepository.findById(userId).filter(user -> user.getStatus() != User.UserStatus.DEACTIVATED)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This member was not found."));
	}

	/** The same rules as for a member, without an email. */
	private static void setDetails(MeetingVisitor visitor, MeetingVisitorRequest request) {
		if (Stream.of(request.fullName(), request.phone(), request.place()).anyMatch(v -> v == null || v.isBlank())) {
			throw new IllegalArgumentException("Enter the name, phone and place");
		}
		if (!request.phone().trim().matches("^\\+?[1-9]\\d{8,11}$")) {
			throw new IllegalArgumentException("Enter a valid phone number");
		}
		if (request.age() == null || request.age() < 15 || request.age() > 100) {
			throw new IllegalArgumentException("Age must be from 15 to 100. Count younger people as children");
		}
		if (!"Male".equals(request.gender()) && !"Female".equals(request.gender())) {
			throw new IllegalArgumentException("Choose male or female");
		}
		visitor.setDetails(request.fullName().trim(), request.phone().trim(), request.gender(), request.age(),
				request.place().trim());
	}

	/** Members type the same number with and without +91. */
	static String phoneEnd(String phone) {
		String digits = phone.replaceAll("\\D", "");
		return digits.substring(Math.max(0, digits.length() - PHONE_DIGITS));
	}
}
