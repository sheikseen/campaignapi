package com.shiel.campaignapi.service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.dto.MyPrayer;
import com.shiel.campaignapi.dto.PageResponse;
import com.shiel.campaignapi.dto.PrayerCard;
import com.shiel.campaignapi.dto.PrayerDecision;
import com.shiel.campaignapi.dto.PrayerForm;
import com.shiel.campaignapi.dto.PrayerRequestDto;
import com.shiel.campaignapi.entity.MemberMark;
import com.shiel.campaignapi.entity.MemberMark.Kind;
import com.shiel.campaignapi.entity.PrayerRequest;
import com.shiel.campaignapi.entity.PrayerRequest.Status;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.repository.MemberMarkRepository;
import com.shiel.campaignapi.repository.PrayerRequestRepository;
import com.shiel.campaignapi.repository.UserRepository;

import jakarta.persistence.criteria.Predicate;

/** Prayer requests of members. An admin reads every text before others can. */
@Service
public class PrayerRequestService {
	static final int MAX_OPEN = 3;
	private static final int MAX_TEXT = 500;
	private static final int MAX_THANKS = 300;
	private static final int MAX_REASON = 255;
	private static final Duration SHOWN_FOR = Duration.ofDays(30);
	private static final Duration NOTICE_PAUSE = Duration.ofDays(1);

	/** The lists of the dashboard. TO_CHECK also holds reported requests and new thank-yous. */
	public enum View {
		TO_CHECK, SHOWN, ANSWERED, TEAM, REJECTED, EXPIRED
	}

	private final PrayerRequestRepository prayers;
	private final MemberMarkRepository marks;
	private final UserRepository users;
	private final PushNotificationService push;
	/** When a member was last told that people are praying. Lost at a restart, which costs one extra message. */
	private final Map<Integer, Date> lastNotice = new ConcurrentHashMap<>();

	public PrayerRequestService(PrayerRequestRepository prayers, MemberMarkRepository marks, UserRepository users,
			PushNotificationService push) {
		this.prayers = prayers;
		this.marks = marks;
		this.users = users;
		this.push = push;
	}

	// The mobile app

	/** viewer is null for people who are not signed in: they never get a name. */
	public PageResponse<PrayerCard> findShown(Integer viewer, Pageable pageable) {
		// The order is fixed.
		Page<PrayerRequest> page = prayers.findShown(new Date(),
				PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
		List<Long> ids = page.map(PrayerRequest::getPrayerId).getContent();
		Map<Integer, User> names = viewer == null ? Map.of() : usersOf(page.getContent());
		Set<Long> praying = viewer == null ? Set.of() : marks.findMarked(Kind.PRAYING, viewer, ids);
		Map<Long, Long> totals = viewer == null ? Map.of() : marks.totals(Kind.PRAYING, ids);
		return PageResponse.of(page.map(p -> {
			boolean mine = p.getUserId().equals(viewer);
			User user = p.isHideName() ? null : names.get(p.getUserId());
			return new PrayerCard(p.getPrayerId(), p.getText(), user == null ? null : user.getFullName(), p.getStatus(),
					p.isEmergency(),
					p.isThanksApproved() ? p.getThanks() : null, p.getCreatedAt(), mine,
					praying.contains(p.getPrayerId()), mine ? totals.getOrDefault(p.getPrayerId(), 0L) : null);
		}));
	}

	public List<MyPrayer> findMine(Integer userId) {
		List<PrayerRequest> mine = prayers.findByUserIdOrderByCreatedAtDesc(userId);
		Map<Long, Long> totals = marks.totals(Kind.PRAYING, mine.stream().map(PrayerRequest::getPrayerId).toList());
		return mine.stream().map(p -> toMine(p, totals.getOrDefault(p.getPrayerId(), 0L))).toList();
	}

	public MyPrayer add(Integer userId, PrayerForm form) {
		requireRoom(userId);
		return write(new PrayerRequest(userId), form);
	}

	/** An admin has to approve it again. */
	public MyPrayer update(Integer userId, Long prayerId, PrayerForm form) {
		PrayerRequest prayer = own(userId, prayerId);
		if (prayer.getStatus() == Status.ANSWERED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "An answered prayer cannot be changed.");
		}
		if (!isOpen(prayer)) {
			requireRoom(userId);
			prayer.setEmergency(false);
		}
		return write(prayer, form);
	}

	private MyPrayer write(PrayerRequest prayer, PrayerForm form) {
		boolean waitedAlready = prayer.getPrayerId() != null && prayer.getStatus() == Status.WAITING;
		prayer.setText(required(form.text(), MAX_TEXT, "Write your prayer request"));
		prayer.setHideName(form.hideName());
		prayer.setTeamOnly(form.teamOnly());
		prayer.setStatus(Status.WAITING);
		prayer.setReason(null);
		prayer.setExpiresAt(null);
		MyPrayer saved = toMine(prayers.save(prayer));
		if (!waitedAlready) {
			push.notifyMembers(users.findManagerIds(), "A prayer request is waiting", "Open the Admin page to read it.");
		}
		return saved;
	}

	public MyPrayer markAnswered(Integer userId, Long prayerId, String thanks) {
		PrayerRequest prayer = own(userId, prayerId);
		if (prayer.getStatus() != Status.APPROVED || prayer.isTeamOnly()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a request that is shown can be marked as answered.");
		}
		prayer.setThanks(optional(thanks, MAX_THANKS));
		prayer.setThanksApproved(false);
		prayer.setStatus(Status.ANSWERED);
		prayer.setEmergency(false);
		prayer.setExpiresAt(inThirtyDays());
		return toMine(prayers.save(prayer));
	}

	/** Shows an approved request for another 30 days. The text is the same, so nobody has to read it again. */
	public MyPrayer renew(Integer userId, Long prayerId) {
		PrayerRequest prayer = own(userId, prayerId);
		if (prayer.getStatus() != Status.APPROVED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Only an approved request can be renewed.");
		}
		if (!isOpen(prayer)) {
			requireRoom(userId);
			prayer.setEmergency(false);
		}
		prayer.setExpiresAt(inThirtyDays());
		return toMine(prayers.save(prayer));
	}

	public void deleteOwn(Integer userId, Long prayerId) {
		delete(own(userId, prayerId));
	}

	public void setPraying(Integer userId, Long prayerId, boolean praying) {
		if (!praying) {
			marks.remove(Kind.PRAYING, prayerId, userId);
			return;
		}
		PrayerRequest prayer = shownToOthers(userId, prayerId);
		if (prayer.getStatus() != Status.APPROVED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This prayer is answered already.");
		}
		if (marks.add(Kind.PRAYING.name(), prayerId, userId) == 1 && isNoticeDue(prayer.getUserId())) {
			long count = marks.countByKindAndRecordId(Kind.PRAYING, prayerId);
			push.notifyMember(prayer.getUserId(), "People are praying for you",
					count == 1 ? "1 person is praying for your request." : count + " people are praying for your request.");
		}
	}

	/** At most one message a day, however many people pray. */
	private boolean isNoticeDue(Integer userId) {
		Date now = new Date();
		Date before = new Date(now.getTime() - NOTICE_PAUSE.toMillis());
		return lastNotice.merge(userId, now, (last, next) -> last.before(before) ? next : last) == now;
	}

	public void report(Integer userId, Long prayerId) {
		shownToOthers(userId, prayerId);
		marks.add(Kind.PRAYER_REPORT.name(), prayerId, userId);
	}

	// The dashboard

	public PageResponse<PrayerRequestDto> find(String q, View view, Pageable pageable) {
		// Emergencies come first, then what waits longest.
		Sort order = Sort.by(Sort.Direction.DESC, "emergency").and(Sort.by(view == View.TO_CHECK ? Sort.Direction.ASC : Sort.Direction.DESC, "createdAt", "prayerId"));
		Page<PrayerRequest> page = prayers.findAll(filter(q, view),
				PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), order));
		List<Long> ids = page.map(PrayerRequest::getPrayerId).getContent();
		Map<Integer, User> members = usersOf(page.getContent());
		Map<Long, Long> praying = marks.totals(Kind.PRAYING, ids);
		Map<Long, Long> reports = marks.totals(Kind.PRAYER_REPORT, ids);
		Date now = new Date();
		return PageResponse.of(page.map(p -> {
			User user = members.get(p.getUserId());
			return new PrayerRequestDto(p.getPrayerId(), p.getVersion(), p.getUserId(),
					user == null ? null : user.getFullName(), user == null ? null : user.getPhone(), p.getText(),
					p.isHideName(), p.isTeamOnly(), p.isEmergency(), p.getStatus(), p.getReason(), p.getThanks(), p.isThanksApproved(),
					p.getCreatedAt(), p.getExpiresAt(), p.isCurrent(now), praying.getOrDefault(p.getPrayerId(), 0L),
					reports.getOrDefault(p.getPrayerId(), 0L));
		}));
	}

	public long countToCheck() {
		return prayers.count(filter(null, View.TO_CHECK));
	}

	private static Specification<PrayerRequest> filter(String q, View view) {
		Date now = new Date();
		return (root, query, cb) -> {
			List<Predicate> all = new ArrayList<>();
			if (q != null && !q.isBlank()) {
				var user = query.subquery(Integer.class);
				var u = user.from(User.class);
				user.select(u.get("userId")).where(cb.equal(u.get("userId"), root.get("userId")),
						AdminService.contains(cb, q, u.get("fullName"), u.get("phone")));
				all.add(cb.or(AdminService.contains(cb, q, root.get("text")), cb.exists(user)));
			}
			Predicate approved = cb.equal(root.get("status"), Status.APPROVED);
			if (view == View.TO_CHECK) {
				var report = query.subquery(Long.class);
				var mark = report.from(MemberMark.class);
				report.select(mark.get("recordId")).where(cb.equal(mark.get("kind"), Kind.PRAYER_REPORT),
						cb.equal(mark.get("recordId"), root.get("prayerId")));
				all.add(cb.or(cb.equal(root.get("status"), Status.WAITING),
						cb.and(cb.equal(root.get("status"), Status.ANSWERED), cb.isNotNull(root.get("thanks")),
								cb.isFalse(root.get("thanksApproved"))),
						cb.exists(report)));
			} else if (view == View.SHOWN) {
				all.add(cb.and(approved, cb.isFalse(root.get("teamOnly")), cb.greaterThan(root.get("expiresAt"), now)));
			} else if (view == View.EXPIRED) {
				all.add(cb.and(approved, cb.isFalse(root.get("teamOnly")),
						cb.lessThanOrEqualTo(root.get("expiresAt"), now)));
			} else if (view == View.TEAM) {
				all.add(cb.and(approved, cb.isTrue(root.get("teamOnly"))));
			} else if (view != null) {
				all.add(cb.equal(root.get("status"), view == View.ANSWERED ? Status.ANSWERED : Status.REJECTED));
			}
			return cb.and(all.toArray(Predicate[]::new));
		};
	}

	public PrayerRequest approve(Long prayerId, PrayerDecision decision) {
		PrayerRequest prayer = asRead(prayerId, decision);
		if (prayer.getStatus() == Status.APPROVED || prayer.getStatus() == Status.ANSWERED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This request is approved already.");
		}
		prayer.setStatus(Status.APPROVED);
		prayer.setReason(null);
		prayer.setExpiresAt(inThirtyDays());
		PrayerRequest saved = prayers.save(prayer);
		if (saved.isTeamOnly()) {
			push.notifyMember(saved.getUserId(), "The prayer team has your request", "They are praying for you.");
		} else {
			push.notifyMember(saved.getUserId(), "Your prayer request is approved", "Others can now pray with you.");
		}
		return saved;
	}

	/** Also takes an approved request off the app. */
	public PrayerRequest reject(Long prayerId, PrayerDecision decision) {
		PrayerRequest prayer = asRead(prayerId, decision);
		prayer.setReason(optional(decision.reason(), MAX_REASON));
		prayer.setStatus(Status.REJECTED);
		prayer.setEmergency(false);
		prayer.setThanks(null);
		prayer.setThanksApproved(false);
		prayer.setExpiresAt(null);
		PrayerRequest saved = prayers.save(prayer);
		marks.removeAll(List.of(Kind.PRAYER_REPORT), prayerId);
		// The reason is not in the message, because anybody can read a locked phone.
		push.notifyMember(saved.getUserId(), "Your prayer request is not shown", "Open the app to read more.");
		return saved;
	}

	/** Corrects the words. An empty thank-you removes it. */
	public PrayerRequest edit(Long prayerId, PrayerDecision decision) {
		PrayerRequest prayer = asRead(prayerId, decision);
		prayer.setText(required(decision.text(), MAX_TEXT, "Write the prayer request"));
		if (prayer.getStatus() == Status.ANSWERED) {
			prayer.setThanks(optional(decision.thanks(), MAX_THANKS));
		}
		return prayers.save(prayer);
	}

	public PrayerRequest approveThanks(Long prayerId, PrayerDecision decision) {
		PrayerRequest prayer = asRead(prayerId, decision);
		if (prayer.getStatus() != Status.ANSWERED || prayer.getThanks() == null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This request has no thank-you.");
		}
		prayer.setThanksApproved(true);
		return prayers.save(prayer);
	}

	public PrayerRequest setEmergency(Long prayerId, boolean emergency) {
		PrayerRequest prayer = get(prayerId);
		if (emergency && (prayer.getStatus() == Status.ANSWERED || !isOpen(prayer))) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Only a request that waits or is shown can be an emergency.");
		}
		prayer.setEmergency(emergency);
		return prayers.save(prayer);
	}

	/** An admin looked at a reported request and keeps it. */
	public PrayerRequest clearReports(Long prayerId) {
		PrayerRequest prayer = get(prayerId);
		marks.removeAll(List.of(Kind.PRAYER_REPORT), prayerId);
		return prayer;
	}

	public PrayerRequest deleteAsAdmin(Long prayerId) {
		PrayerRequest prayer = get(prayerId);
		delete(prayer);
		return prayer;
	}

	private void delete(PrayerRequest prayer) {
		prayers.deleteById(prayer.getPrayerId());
		marks.removeAll(List.of(Kind.PRAYING, Kind.PRAYER_REPORT), prayer.getPrayerId());
	}

	private PrayerRequest get(Long prayerId) {
		return prayers.findById(prayerId).orElseThrow(PrayerRequestService::gone);
	}

	/** Others must not learn that a request exists. */
	private PrayerRequest own(Integer userId, Long prayerId) {
		return prayers.findById(prayerId).filter(p -> p.getUserId().equals(userId))
				.orElseThrow(PrayerRequestService::gone);
	}

	private PrayerRequest shownToOthers(Integer userId, Long prayerId) {
		PrayerRequest prayer = prayers.findById(prayerId).filter(p -> !p.isTeamOnly() && p.isCurrent(new Date()))
				.orElseThrow(PrayerRequestService::gone);
		if (prayer.getUserId().equals(userId)) {
			throw new IllegalArgumentException("This is your own request.");
		}
		return prayer;
	}

	private PrayerRequest asRead(Long prayerId, PrayerDecision decision) {
		PrayerRequest prayer = get(prayerId);
		if (decision.version() == null || decision.version() != prayer.getVersion()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"This request was changed in the meantime. Load the page again and read it once more.");
		}
		return prayer;
	}

	private static boolean isOpen(PrayerRequest prayer) {
		return prayer.getStatus() == Status.WAITING || prayer.isCurrent(new Date());
	}

	private void requireRoom(Integer userId) {
		if (prayers.countOpen(userId, new Date()) >= MAX_OPEN) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have " + MAX_OPEN
					+ " open requests. Mark one as answered or delete one first.");
		}
	}

	private Map<Integer, User> usersOf(List<PrayerRequest> list) {
		return users.findAllById(list.stream().map(PrayerRequest::getUserId).distinct().toList()).stream()
				.collect(Collectors.toMap(User::getUserId, Function.identity()));
	}

	private MyPrayer toMine(PrayerRequest prayer) {
		return toMine(prayer, marks.countByKindAndRecordId(Kind.PRAYING, prayer.getPrayerId()));
	}

	private static MyPrayer toMine(PrayerRequest p, long praying) {
		return new MyPrayer(p.getPrayerId(), p.getText(), p.isHideName(), p.isTeamOnly(), p.getStatus(), p.getReason(),
				p.getThanks(), p.isThanksApproved(), p.getCreatedAt(), p.getExpiresAt(),
				!p.isTeamOnly() && p.isCurrent(new Date()), praying);
	}

	private static Date inThirtyDays() {
		return new Date(System.currentTimeMillis() + SHOWN_FOR.toMillis());
	}

	static String required(String value, int max, String message) {
		String text = optional(value, max);
		if (text == null) {
			throw new IllegalArgumentException(message);
		}
		return text;
	}

	static String optional(String value, int max) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String text = value.strip();
		if (text.length() > max) {
			throw new IllegalArgumentException("Use " + max + " characters at most");
		}
		return text;
	}

	private static ResponseStatusException gone() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "This prayer request is not available any more.");
	}
}
