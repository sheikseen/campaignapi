package com.shiel.campaignapi.controller;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.config.CurrentUser;
import com.shiel.campaignapi.dto.AnswerRequest;
import com.shiel.campaignapi.dto.MyQuestion;
import com.shiel.campaignapi.dto.PageResponse;
import com.shiel.campaignapi.dto.QuestionCard;
import com.shiel.campaignapi.dto.QuestionDto;
import com.shiel.campaignapi.dto.QuestionForm;
import com.shiel.campaignapi.dto.WaitingCounts;
import com.shiel.campaignapi.entity.ActivityLog.Action;
import com.shiel.campaignapi.entity.Question.Status;
import com.shiel.campaignapi.service.ActivityLogService;
import com.shiel.campaignapi.service.PrayerRequestService;
import com.shiel.campaignapi.service.QuestionService;

/** Everybody can read GET /questions. The rest of that path is for members, /admin for admins. */
@RestController
public class QuestionController {
	private final QuestionService questions;
	private final PrayerRequestService prayers;
	private final ActivityLogService activityLog;

	public QuestionController(QuestionService questions, PrayerRequestService prayers,
			ActivityLogService activityLog) {
		this.questions = questions;
		this.prayers = prayers;
		this.activityLog = activityLog;
	}

	@GetMapping("/questions")
	public PageResponse<QuestionCard> getPublic(@RequestParam(required = false) String q, Pageable pageable) {
		return questions.findPublic(q, CurrentUser.id(), pageable);
	}

	@GetMapping("/questions/mine")
	public List<MyQuestion> getMine() {
		return questions.findMine(CurrentUser.id());
	}

	@PostMapping("/questions")
	public MyQuestion add(@RequestBody QuestionForm form) {
		return questions.add(CurrentUser.id(), form);
	}

	@DeleteMapping("/questions/{questionId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteOwn(@PathVariable Long questionId) {
		questions.deleteOwn(CurrentUser.id(), questionId);
	}

	@PostMapping("/questions/{questionId}/helpful")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void setHelpful(@PathVariable Long questionId, @RequestParam boolean helpful) {
		questions.setHelpful(CurrentUser.id(), questionId, helpful);
	}

	@GetMapping("/admin/questions")
	public PageResponse<QuestionDto> find(@RequestParam(required = false) String q,
			@RequestParam(required = false) Status status, Pageable pageable) {
		return questions.find(q, status, pageable);
	}

	@PostMapping("/admin/questions/{questionId}/answer")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void answer(@PathVariable Long questionId, @RequestBody AnswerRequest request) {
		questions.answer(questionId, request);
		log(Action.QUESTION_ANSWERED, questionId);
	}

	@DeleteMapping("/admin/questions/{questionId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable Long questionId) {
		questions.deleteAsAdmin(questionId);
		log(Action.QUESTION_DELETED, questionId);
	}

	/** For the numbers in the menu of the dashboard. */
	@GetMapping("/admin/waiting")
	public WaitingCounts getWaiting() {
		return new WaitingCounts(prayers.countToCheck(), questions.countWaiting());
	}

	/** Without the text, which can be personal. */
	private void log(Action action, Long questionId) {
		activityLog.record(action, questionId, "Question " + questionId);
	}
}
