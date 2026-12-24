package com.shiel.campaignapi.entity;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A question of a member. Others read it only with a public answer, and never with the member's name. */
@Entity
@Table(name = "question")
public class Question {

	public enum Status {
		WAITING, PUBLIC, PRIVATE
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "questionid", nullable = false)
	private Long questionId;

	@Column(name = "userid", nullable = false)
	private Integer userId;

	// The character set is named, because Malayalam and emoji must not depend on the default of the database.
	@Column(name = "text", nullable = false, columnDefinition = "varchar(500) character set utf8mb4")
	private String text;

	/** The member asked for a private answer, so it can never become public. */
	@Column(name = "privateonly", nullable = false)
	private boolean privateOnly;

	// Text, because a database enum column would refuse values added later.
	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, columnDefinition = "varchar(20)")
	private Status status = Status.WAITING;

	@Column(name = "answer", columnDefinition = "text character set utf8mb4")
	private String answer;

	/** An article to read more, or null. */
	@Column(name = "articleid")
	private Long articleId;

	@Column(name = "createdat", nullable = false)
	private Date createdAt = new Date();

	/** Of the first answer. */
	@Column(name = "answeredat")
	private Date answeredAt;

	protected Question() {
	}

	public Question(Integer userId, String text, boolean privateOnly) {
		this.userId = userId;
		this.text = text;
		this.privateOnly = privateOnly;
	}

	public void answer(String text, String answer, Long articleId, Status status) {
		this.text = text;
		this.answer = answer;
		this.articleId = articleId;
		this.status = status;
		if (answeredAt == null) {
			answeredAt = new Date();
		}
	}

	public Long getQuestionId() {
		return questionId;
	}

	public Integer getUserId() {
		return userId;
	}

	public String getText() {
		return text;
	}

	public boolean isPrivateOnly() {
		return privateOnly;
	}

	public Status getStatus() {
		return status;
	}

	public String getAnswer() {
		return answer;
	}

	public Long getArticleId() {
		return articleId;
	}

	public Date getCreatedAt() {
		return createdAt;
	}

	public Date getAnsweredAt() {
		return answeredAt;
	}
}
