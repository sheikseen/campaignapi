package com.shiel.campaignapi.service;

import com.shiel.campaignapi.entity.ActivityLog;
import com.shiel.campaignapi.repository.ActivityLogRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import com.shiel.campaignapi.config.CurrentUser;
import com.shiel.campaignapi.dto.AttendanceDto;
import com.shiel.campaignapi.dto.BookingDto;
import com.shiel.campaignapi.dto.EventDto;
import com.shiel.campaignapi.dto.MemberDto;
import com.shiel.campaignapi.dto.PageResponse;
import com.shiel.campaignapi.dto.RevenueReportDto;
import com.shiel.campaignapi.dto.SignupUserDto;
import com.shiel.campaignapi.entity.Booking;
import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.repository.BookingRepository;
import com.shiel.campaignapi.repository.EventRepository;
import com.shiel.campaignapi.repository.UserRepository;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

@Service
public class AdminService {
	private final UserRepository userRepository;
	private final EventRepository eventRepository;
	private final BookingRepository bookingRepository;
	private final ActivityLogRepository activityLogRepository;
	private final UserService userService;
	private final EventService eventService;
	private final BookingService bookingService;

	public AdminService(UserRepository userRepository, EventRepository eventRepository,
			BookingRepository bookingRepository, ActivityLogRepository activityLogRepository, UserService userService, EventService eventService,
			BookingService bookingService) {
		this.userRepository = userRepository;
		this.eventRepository = eventRepository;
		this.bookingRepository = bookingRepository;
		this.activityLogRepository = activityLogRepository;
		this.userService = userService;
		this.eventService = eventService;
		this.bookingService = bookingService;
	}

	public PageResponse<SignupUserDto> findUsers(String q, String role, User.UserStatus status, Pageable pageable) {
		Specification<User> filter = (root, query, cb) -> {
			List<Predicate> all = new ArrayList<>();
			if (hasText(q)) {
				all.add(contains(cb, q, root.get("fullName"), root.get("email"), root.get("phone"), root.get("place")));
			}
			if (hasText(role)) {
				all.add(cb.equal(root.join("roles").get("roleName"), role));
			}
			if (status != null) {
				all.add(cb.equal(root.get("status"), status));
			}
			return cb.and(all.toArray(Predicate[]::new));
		};
		return PageResponse.of(userRepository.findAll(filter, pageable).map(userService::mapUserToDto));
	}

	/** For adding a booking. Short searches find nothing, so the list of members cannot be read page by page. */
	public List<MemberDto> findMembers(String q) {
		if (q == null || q.trim().length() < 3) {
			return List.of();
		}
		Specification<User> filter = (root, query, cb) -> cb.and(
				contains(cb, q, root.get("fullName"), root.get("phone")),
				cb.or(cb.isNull(root.get("status")), cb.notEqual(root.get("status"), User.UserStatus.DEACTIVATED)));
		return userRepository.findAll(filter, PageRequest.of(0, 10, Sort.by("fullName"))).map(MemberDto::of).getContent();
	}

	public PageResponse<EventDto> findEvents(String q, Event.EventStatus status, Pageable pageable) {
		Specification<Event> filter = (root, query, cb) -> {
			List<Predicate> all = new ArrayList<>();
			if (hasText(q)) {
				all.add(contains(cb, q, root.get("title"), root.get("place")));
			}
			if (status != null) {
				all.add(cb.equal(root.get("status"), status));
			}
			return cb.and(all.toArray(Predicate[]::new));
		};
		return PageResponse.of(eventRepository.findAll(filter, pageable).map(eventService::mapToEventDto));
	}

	public PageResponse<BookingDto> findBookings(String q, Long eventId, Booking.BookingStatus status,
			boolean firstCamp, boolean needsRoom, Pageable pageable) {
		Specification<Booking> filter = (root, query, cb) -> {
			List<Predicate> all = new ArrayList<>();
			if (hasText(q)) {
				var user = root.join("userId", JoinType.LEFT);
				var event = root.join("eventId", JoinType.LEFT);
				all.add(contains(cb, q, root.get("bookingNo"), user.get("fullName"), user.get("phone"),
						user.get("email"), event.get("title")));
			}
			if (eventId != null) {
				all.add(cb.equal(root.get("eventId").get("eventId"), eventId));
			}
			if (status != null) {
				all.add(cb.equal(root.get("bookingStatus"), status));
			}
			if (firstCamp) {
				all.add(FirstCamps.isFirst(root, query, cb));
			}
			if (needsRoom) {
				all.add(cb.isTrue(root.get("needsRoom")));
				all.add(cb.isTrue(root.get("eventId").get("roomsAvailable")));
				all.add(cb.not(root.get("bookingStatus").in(Booking.BookingStatus.CANCELLED,
						Booking.BookingStatus.REJECTED)));
			}
			return cb.and(all.toArray(Predicate[]::new));
		};
		Page<Booking> page = bookingRepository.findAll(filter, pageable);
		return PageResponse.of(new PageImpl<>(bookingService.mapWithFirstCamps(page.getContent()), pageable,
				page.getTotalElements()));
	}

	public PageResponse<ActivityLog> findActivity(String q, String type, Pageable pageable) {
		Specification<ActivityLog> filter = (root, query, cb) -> {
			List<Predicate> all = new ArrayList<>();
			if (hasText(q)) {
				all.add(contains(cb, q, root.get("userName"), root.get("details")));
			}
			if (hasText(type)) {
				// The underscore is escaped, so BOOK does not find BOOKING actions.
				all.add(cb.like(root.get("action"), type.replaceAll("[^A-Z]", "") + "!_%", '!'));
			}
			return cb.and(all.toArray(Predicate[]::new));
		};
		return PageResponse.of(activityLogRepository.findAll(filter, pageable));
	}

	public RevenueReportDto getRevenue(LocalDate from, LocalDate to, String groupBy) {
		if (from.isAfter(to)) {
			throw new IllegalArgumentException("from must not be after to");
		}
		if (!groupBy.equals("day") && !groupBy.equals("month")) {
			throw new IllegalArgumentException("groupBy must be day or month");
		}

		Map<String, RevenueReportDto.Point> points = new LinkedHashMap<>();
		BigDecimal total = BigDecimal.ZERO;
		long bookings = 0;
		for (Object[] row : bookingRepository.sumByDay(from.atStartOfDay(), to.plusDays(1).atStartOfDay(),
				List.of(Booking.BookingStatus.CANCELLED, Booking.BookingStatus.REJECTED))) {
			String day = row[0].toString();
			BigDecimal amount = row[1] == null ? BigDecimal.ZERO : (BigDecimal) row[1];
			long count = (Long) row[2];
			String period = groupBy.equals("day") ? day : day.substring(0, 7);
			points.merge(period, new RevenueReportDto.Point(period, amount, count),
					(a, b) -> new RevenueReportDto.Point(period, a.totalAmount().add(b.totalAmount()),
							a.bookings() + b.bookings()));
			total = total.add(amount);
			bookings += count;
		}
		return new RevenueReportDto(from, to, groupBy, total, bookings, List.copyOf(points.values()));
	}

	/** Admins get everyone. Managers get the people they checked in themselves. */
	public String getAttendanceCsv(Long eventId) {
		// The byte order mark makes Excel read Malayalam names correctly.
		StringBuilder csv = new StringBuilder("\uFEFF")
				.append("Booking no.,Name,Relation,Phone,Age,Gender,Place,Checked in,Checked in at,Fee,Received,Paid by,Balance due,Checked in by");
		for (AttendanceDto.Participant p : bookingService.getAttendance(eventId).participants()) {
			if (!CurrentUser.isAdmin() && p.checkedInBy() == null) {
				continue;
			}
			// Empty when the payment was not recorded, which is not the same as nothing due.
			BigDecimal due = p.received() == null ? null : p.amount().subtract(p.received()).max(BigDecimal.ZERO);
			csv.append("\r\n").append(String.join(",",
					Stream.of(p.bookingNo(), p.name(), p.relation(), p.phone(), p.age(), p.gender(), p.place(),
							p.checkedInAt() == null ? "No" : "Yes", p.checkedInAt(), p.amount(), p.received(),
							p.receivedVia(), due, p.checkedInByName())
							.map(AdminService::csvCell).toList()));
		}
		return csv.toString();
	}

	/** Same rules as the dashboard's toCsv. */
	static String csvCell(Object value) {
		String text = value == null ? "" : value.toString();
		// Names are typed in by the public: a leading = + - @ would run as a spreadsheet formula.
		if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
			text = "'" + text;
		}
		return text.matches("(?s).*[\",\r\n].*") ? '"' + text.replace("\"", "\"\"") + '"' : text;
	}

	private static boolean hasText(String value) {
		return value != null && !value.isBlank();
	}

	@SafeVarargs
	private static Predicate contains(CriteriaBuilder cb, String q, Expression<String>... fields) {
		String escaped = q.trim().toLowerCase().replace("!", "!!").replace("%", "!%").replace("_", "!_");
		return cb.or(Stream.of(fields).map(field -> cb.like(cb.lower(field), "%" + escaped + "%", '!'))
				.toArray(Predicate[]::new));
	}
}
