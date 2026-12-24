package com.shiel.campaignapi.entity;

import java.util.Date;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.shiel.campaignapi.dto.SocialLinkRequest;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A page of the ministry on another site, such as its YouTube channel. */
@Entity
@Table(name = "social_link")
public class SocialLink {

	public enum Platform {
		YOUTUBE, INSTAGRAM, FACEBOOK, WHATSAPP, TELEGRAM, WEBSITE, OTHER
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "linkid", nullable = false)
	private Long linkId;

	// Text, because a database enum column would refuse platforms added later.
	@Enumerated(EnumType.STRING)
	@Column(name = "platform", nullable = false, columnDefinition = "varchar(20)")
	private Platform platform;

	@Column(name = "title", nullable = false)
	private String title;

	@Column(name = "description")
	private String description;

	@Column(name = "url", nullable = false)
	private String url;

	@Column(name = "image")
	private String image;

	/** Lowest first. */
	@Column(name = "sortorder", nullable = false)
	private int sortOrder;

	/** The mobile app does not show a link that is switched off. */
	@Column(name = "active", nullable = false)
	private boolean active;

	@CreationTimestamp
	@Column(updatable = false, name = "createdat")
	private Date createdAt;

	@UpdateTimestamp
	@Column(name = "updatedat")
	private Date updatedAt;

	public void set(SocialLinkRequest request) {
		this.platform = request.platform();
		this.title = request.title();
		this.description = request.description();
		this.url = request.url();
		this.image = request.image();
		this.sortOrder = request.sortOrder();
		this.active = request.active();
	}

	public Long getLinkId() {
		return linkId;
	}

	public Platform getPlatform() {
		return platform;
	}

	public String getTitle() {
		return title;
	}

	public String getDescription() {
		return description;
	}

	public String getUrl() {
		return url;
	}

	public String getImage() {
		return image;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	public boolean isActive() {
		return active;
	}

	public Date getCreatedAt() {
		return createdAt;
	}

	public Date getUpdatedAt() {
		return updatedAt;
	}
}
