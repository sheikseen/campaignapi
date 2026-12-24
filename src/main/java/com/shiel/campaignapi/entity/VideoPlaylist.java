package com.shiel.campaignapi.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A group of videos in the mobile app. Not a YouTube playlist. */
@Entity
@Table(name = "video_playlist")
public class VideoPlaylist {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "playlistid", nullable = false)
	private Long playlistId;

	@Column(name = "title", nullable = false, columnDefinition = "varchar(255) character set utf8mb4")
	private String title;

	/** Lowest first. */
	@Column(name = "sortorder", nullable = false)
	private int sortOrder;

	/** The mobile app does not show a playlist that is switched off. Its videos stay in the full list. */
	@Column(name = "active", nullable = false)
	private boolean active;

	public void set(String title, int sortOrder, boolean active) {
		this.title = title;
		this.sortOrder = sortOrder;
		this.active = active;
	}

	public Long getPlaylistId() {
		return playlistId;
	}

	public String getTitle() {
		return title;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	public boolean isActive() {
		return active;
	}
}
