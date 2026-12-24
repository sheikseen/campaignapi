package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.dto.AnswerRequest;
import com.shiel.campaignapi.dto.QuestionForm;
import com.shiel.campaignapi.entity.Question;
import com.shiel.campaignapi.entity.Question.Status;
import com.shiel.campaignapi.repository.ArticleRepository;
import com.shiel.campaignapi.repository.MemberMarkRepository;
import com.shiel.campaignapi.repository.QuestionRepository;
import com.shiel.campaignapi.repository.UserRepository;

class QuestionServiceTest {
	private final QuestionRepository questions = mock(QuestionRepository.class);
	private final MemberMarkRepository marks = mock(MemberMarkRepository.class);
	private final PushNotificationService push = mock(PushNotificationService.class);
	private final QuestionService service = new QuestionService(questions, marks, mock(UserRepository.class),
			mock(ArticleRepository.class), push);

	private Question saved(boolean privateOnly) {
		Question question = new Question(1, "Why?", privateOnly);
		when(questions.findById(5L)).thenReturn(Optional.of(question));
		when(questions.save(any())).thenAnswer(call -> call.getArgument(0));
		return question;
	}

	private static AnswerRequest answer(boolean publish) {
		return new AnswerRequest("Why?", "Because", null, publish);
	}

	@Test
	void aPrivateQuestionNeverBecomesPublic() {
		Question question = saved(true);
		assertThrows(IllegalArgumentException.class, () -> service.answer(5L, answer(true)));
		assertEquals(Status.WAITING, question.getStatus());
		service.answer(5L, answer(false));
		assertThrows(IllegalArgumentException.class, () -> service.answer(5L, answer(true)));
		assertEquals(Status.PRIVATE, question.getStatus());
	}

	@Test
	void theMemberIsToldAboutTheFirstAnswerOnly() {
		saved(false);
		service.answer(5L, answer(true));
		service.answer(5L, answer(false));
		verify(push, times(1)).notifyMember(eq(1), anyString(), anyString());
	}

	@Test
	void onlyPublicAnswersCanBeMarked() {
		saved(false);
		assertThrows(ResponseStatusException.class, () -> service.setHelpful(2, 5L, true));
		service.answer(5L, answer(true));
		service.setHelpful(2, 5L, true);
		assertThrows(IllegalArgumentException.class, () -> service.setHelpful(1, 5L, true));
		verify(marks, times(1)).add(anyString(), anyLong(), any());
	}

	@Test
	void aQuestionWithoutAnArticleCanBeListed() {
		when(questions.findByUserIdOrderByCreatedAtDesc(1)).thenReturn(List.of(new Question(1, "Why?", false)));
		assertNull(service.findMine(1).get(0).article());
	}

	@Test
	void limitsAndOwners() {
		saved(false);
		assertThrows(ResponseStatusException.class, () -> service.deleteOwn(2, 5L));
		when(questions.countByUserIdAndStatus(1, Status.WAITING)).thenReturn(3L);
		assertThrows(ResponseStatusException.class, () -> service.add(1, new QuestionForm("x", false)));
	}
}
