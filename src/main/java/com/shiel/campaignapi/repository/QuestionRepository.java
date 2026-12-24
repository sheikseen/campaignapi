package com.shiel.campaignapi.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import com.shiel.campaignapi.entity.Question;
import com.shiel.campaignapi.entity.Question.Status;

public interface QuestionRepository extends JpaRepository<Question, Long>, JpaSpecificationExecutor<Question> {

	/** pattern is in lower case and has ! as its escape character. */
	@Query("""
			select q from Question q where q.status = com.shiel.campaignapi.entity.Question$Status.PUBLIC
			and (lower(q.text) like :pattern escape '!' or lower(q.answer) like :pattern escape '!')
			order by q.answeredAt desc, q.questionId desc""")
	Page<Question> findPublic(String pattern, Pageable pageable);

	List<Question> findByUserIdOrderByCreatedAtDesc(Integer userId);

	long countByUserIdAndStatus(Integer userId, Status status);

	long countByStatus(Status status);
}
