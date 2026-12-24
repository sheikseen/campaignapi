package com.shiel.campaignapi.entity;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A YouTube channel whose new videos are added by VideoService. */
@Entity
@Table(name = "youtube_channel")
public class YoutubeChannel {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "channelid", nullable = false)
	private Long channelId;

	/** YouTube's own ID, which starts with UC. */
	@Column(name = "youtubeid", nullable = false, unique = true, length = 50)
	private String youtubeId;

	// The character set is named, because titles in Malayalam must not depend on the default of the database.
	@Column(name = "title", nullable = false, columnDefinition = "varchar(255) character set utf8mb4")
	private String title;

	@Column(name = "image", length = 500)
	private String image;

	/** The YouTube playlist with everything the channel uploads. */
	@Column(name = "uploadsid", nullable = false, length = 50)
	private String uploadsId;

	/** Off: the channel is not checked. */
	@Column(name = "active", nullable = false)
	private boolean active = true;

	/** Only videos published after this are added. */
	@Column(name = "addedat", nullable = false)
	private Date addedAt;

	@Column(name = "lastcheckedat")
	private Date lastCheckedAt;

	/** Why the last check failed, or null when it did not. */
	@Column(name = "lasterror", columnDefinition = "varchar(255) character set utf8mb4")
	private String lastError;

	protected YoutubeChannel() {
	}

	public YoutubeChannel(String youtubeId, String title, String image, String uploadsId, Date addedAt) {
		this.youtubeId = youtubeId;
		this.title = title;
		this.image = image;
		this.uploadsId = uploadsId;
		this.addedAt = addedAt;
	}

	public void setActive(boolean active) {
		this.active = active;
	}

	public Long getChannelId() {
		return channelId;
	}

	public String getYoutubeId() {
		return youtubeId;
	}

	public String getTitle() {
		return title;
	}

	public String getImage() {
		return image;
	}

	public String getUploadsId() {
		return uploadsId;
	}

	public boolean isActive() {
		return active;
	}

	public Date getAddedAt() {
		return addedAt;
	}

	public Date getLastCheckedAt() {
		return lastCheckedAt;
	}

	public String getLastError() {
		return lastError;
	}
}
