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
import jakarta.persistence.UniqueConstraint;

/** One tap of one member on a prayer request or question. The unique key counts everybody once. */
@Entity
@Table(name = "member_mark", uniqueConstraints = @UniqueConstraint(name = "uk_member_mark", columnNames = { "kind",
		"recordid", "userid" }))
public class MemberMark {

	/** The first two belong to a prayer request, HELPFUL to a question. */
	public enum Kind {
		PRAYING, PRAYER_REPORT, HELPFUL
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "markid", nullable = false)
	private Long markId;

	@Enumerated(EnumType.STRING)
	@Column(name = "kind", nullable = false, columnDefinition = "varchar(20)")
	private Kind kind;

	@Column(name = "recordid", nullable = false)
	private Long recordId;

	@Column(name = "userid", nullable = false)
	private Integer userId;

	@Column(name = "createdat", nullable = false)
	private Date createdAt;

	protected MemberMark() {
	}
}
