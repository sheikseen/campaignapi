package com.shiel.campaignapi.service;

import static com.shiel.campaignapi.service.PrayerRequestService.required;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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

import com.shiel.campaignapi.dto.AnswerRequest;
import com.shiel.campaignapi.dto.ArticleRef;
import com.shiel.campaignapi.dto.MyQuestion;
import com.shiel.campaignapi.dto.PageResponse;
import com.shiel.campaignapi.dto.QuestionCard;
import com.shiel.campaignapi.dto.QuestionDto;
import com.shiel.campaignapi.dto.QuestionForm;
import com.shiel.campaignapi.entity.MemberMark.Kind;
import com.shiel.campaignapi.entity.Question;
import com.shiel.campaignapi.entity.Question.Status;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.repository.ArticleRepository;
import com.shiel.campaignapi.repository.MemberMarkRepository;
import com.shiel.campaignapi.repository.QuestionRepository;
import com.shiel.campaignapi.repository.UserRepository;

import jakarta.persistence.criteria.Predicate;

/** Questions of members. An admin answers them, for everybody or only for the member. */
@Service
public class QuestionService {
	static final int MAX_WAITING = 3;
	private static final int MAX_TEXT = 500;
	private static final int MAX_ANSWER = 5000;

	private final QuestionRepository questions;
	private final MemberMarkRepository marks;
	private final UserRepository users;
	private final ArticleRepository articles;
	private final PushNotificationService push;

	public QuestionService(QuestionRepository questions, MemberMarkRepository marks, UserRepository users,
			ArticleRepository articles, PushNotificationService push) {
		this.questions = questions;
		this.marks = marks;
		this.users = users;
		this.articles = articles;
		this.push = push;
	}

	// The mobile app

	/** viewer is null for people who are not signed in. */
	public PageResponse<QuestionCard> findPublic(String q, Integer viewer, Pageable pageable) {
		String pattern = "%" + (q == null ? "" : q.trim().toLowerCase(Locale.ROOT).replaceAll("([!%_])", "!$1")) + "%";
		// The order is fixed.
		Page<Question> page = questions.findPublic(pattern,
				PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
		Map<Long, ArticleRef> links = articlesOf(page.getContent());
		Set<Long> helpful = viewer == null ? Set.of()
				: marks.findMarked(Kind.HELPFUL, viewer, page.map(Question::getQuestionId).getContent());
		return PageResponse.of(page.map(x -> new QuestionCard(x.getQuestionId(), x.getText(), x.getAnswer(),
				linkOf(x, links), x.getAnsweredAt(), x.getUserId().equals(viewer),
				helpful.contains(x.getQuestionId()))));
	}

	public List<MyQuestion> findMine(Integer userId) {
		List<Question> mine = questions.findByUserIdOrderByCreatedAtDesc(userId);
		Map<Long, ArticleRef> links = articlesOf(mine);
		return mine.stream().map(x -> toMine(x, linkOf(x, links))).toList();
	}

	public MyQuestion add(Integer userId, QuestionForm form) {
		String text = required(form.text(), MAX_TEXT, "Write your question");
		if (questions.countByUserIdAndStatus(userId, Status.WAITING) >= MAX_WAITING) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"You already have " + MAX_WAITING + " questions waiting for a reply.");
		}
		MyQuestion saved = toMine(questions.save(new Question(userId, text, form.privateOnly())), null);
		push.notifyMembers(users.findManagerIds(), "A question is waiting", "Open the Admin page to answer it.");
		return saved;
	}

	public void deleteOwn(Integer userId, Long questionId) {
		// Others must not learn that a question exists.
		delete(questions.findById(questionId).filter(x -> x.getUserId().equals(userId))
				.orElseThrow(QuestionService::gone));
	}

	public void setHelpful(Integer userId, Long questionId, boolean helpful) {
		if (!helpful) {
			marks.remove(Kind.HELPFUL, questionId, userId);
			return;
		}
		Question question = questions.findById(questionId).filter(x -> x.getStatus() == Status.PUBLIC)
				.orElseThrow(QuestionService::gone);
		if (question.getUserId().equals(userId)) {
			throw new IllegalArgumentException("This is your own question.");
		}
		marks.add(Kind.HELPFUL.name(), questionId, userId);
	}

	// The dashboard

	public PageResponse<QuestionDto> find(String q, Status status, Pageable pageable) {
		Specification<Question> filter = (root, query, cb) -> {
			List<Predicate> all = new ArrayList<>();
			if (q != null && !q.isBlank()) {
				var user = query.subquery(Integer.class);
				var u = user.from(User.class);
				user.select(u.get("userId")).where(cb.equal(u.get("userId"), root.get("userId")),
						AdminService.contains(cb, q, u.get("fullName"), u.get("phone")));
				all.add(cb.or(AdminService.contains(cb, q, root.get("text"), root.get("answer")), cb.exists(user)));
			}
			if (status != null) {
				all.add(cb.equal(root.get("status"), status));
			}
			return cb.and(all.toArray(Predicate[]::new));
		};
		// What waits longest comes first.
		Sort order = Sort.by(status == Status.WAITING ? Sort.Direction.ASC : Sort.Direction.DESC, "createdAt",
				"questionId");
		Page<Question> page = questions.findAll(filter,
				PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), order));
		Map<Integer, User> members = users.findAllById(page.map(Question::getUserId).toSet()).stream()
				.collect(Collectors.toMap(User::getUserId, Function.identity()));
		Map<Long, Long> helpful = marks.totals(Kind.HELPFUL, page.map(Question::getQuestionId).getContent());
		return PageResponse.of(page.map(x -> {
			User user = members.get(x.getUserId());
			return new QuestionDto(x.getQuestionId(), x.getUserId(), user == null ? null : user.getFullName(),
					user == null ? null : user.getPhone(), x.getText(), x.isPrivateOnly(), x.getStatus(), x.getAnswer(),
					x.getArticleId(), x.getCreatedAt(), x.getAnsweredAt(),
					helpful.getOrDefault(x.getQuestionId(), 0L));
		}));
	}

	public long countWaiting() {
		return questions.countByStatus(Status.WAITING);
	}

	/** Answers a question, or changes an earlier answer. */
	public Question answer(Long questionId, AnswerRequest request) {
		Question question = questions.findById(questionId).orElseThrow(QuestionService::gone);
		if (request.publish() && question.isPrivateOnly()) {
			throw new IllegalArgumentException("This member asked for a private answer.");
		}
		boolean first = question.getStatus() == Status.WAITING;
		question.answer(required(request.text(), MAX_TEXT, "Write the question"),
				required(request.answer(), MAX_ANSWER, "Write the answer"), request.articleId(),
				request.publish() ? Status.PUBLIC : Status.PRIVATE);
		Question saved = questions.save(question);
		if (first) {
			// Without the question, because anybody can read a locked phone.
			push.notifyMember(saved.getUserId(), "Your question has an answer", "Open the app to read it.");
		}
		return saved;
	}

	public Question deleteAsAdmin(Long questionId) {
		Question question = questions.findById(questionId).orElseThrow(QuestionService::gone);
		delete(question);
		return question;
	}

	private void delete(Question question) {
		questions.deleteById(question.getQuestionId());
		marks.removeAll(List.of(Kind.HELPFUL), question.getQuestionId());
	}

	/** Without articles that are hidden now. */
	private Map<Long, ArticleRef> articlesOf(List<Question> list) {
		List<Long> ids = list.stream().map(Question::getArticleId).filter(Objects::nonNull).distinct().toList();
		return ids.isEmpty() ? Map.of()
				: articles.findRefs(ids).stream().collect(Collectors.toMap(ArticleRef::articleId, Function.identity()));
	}

	private static ArticleRef linkOf(Question question, Map<Long, ArticleRef> links) {
		return question.getArticleId() == null ? null : links.get(question.getArticleId());
	}

	private static MyQuestion toMine(Question x, ArticleRef article) {
		return new MyQuestion(x.getQuestionId(), x.getText(), x.isPrivateOnly(), x.getStatus(), x.getAnswer(), article,
				x.getCreatedAt(), x.getAnsweredAt());
	}

	private static ResponseStatusException gone() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "This question is not available any more.");
	}
}
