package com.shiel.campaignapi.entity;

import java.util.Date;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A YouTube video in the mobile app. The video itself stays on YouTube. */
@Entity
@Table(name = "video")
public class Video {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "videoid", nullable = false)
	private Long videoId;

	@Column(name = "youtubeid", nullable = false, unique = true, length = 20)
	private String youtubeId;

	// The character set is named, because titles in Malayalam must not depend on the default of the database.
	@Column(name = "title", nullable = false, columnDefinition = "varchar(255) character set utf8mb4")
	private String title;

	@Column(name = "thumbnail", length = 500)
	private String thumbnail;

	/** YouTube's ID, also for channels that are not in youtube_channel. */
	@Column(name = "channelyoutubeid", length = 50)
	private String channelYoutubeId;

	@Column(name = "channeltitle", columnDefinition = "varchar(255) character set utf8mb4")
	private String channelTitle;

	/** For a live stream, the time it started. */
	@Column(name = "publishedat", nullable = false)
	private Date publishedAt;

	/** Null when the video is in no playlist. */
	@Column(name = "playlistid")
	private Long playlistId;

	@Column(name = "visible", nullable = false)
	private boolean visible = true;

	/** Featured videos come first. */
	@Column(name = "featured", nullable = false)
	private boolean featured;

	/** The row stays, because the next check would add the video again otherwise. */
	@JsonIgnore
	@Column(name = "deleted", nullable = false)
	private boolean deleted;

	protected Video() {
	}

	public Video(String youtubeId, String title, String thumbnail, String channelYoutubeId, String channelTitle,
			Date publishedAt) {
		this.youtubeId = youtubeId;
		this.title = title;
		this.thumbnail = thumbnail;
		this.channelYoutubeId = channelYoutubeId;
		this.channelTitle = channelTitle;
		this.publishedAt = publishedAt;
	}

	public void setPlaylistId(Long playlistId) {
		this.playlistId = playlistId;
	}

	public void setVisible(boolean visible) {
		this.visible = visible;
	}

	public void setFeatured(boolean featured) {
		this.featured = featured;
	}

	public void delete() {
		deleted = true;
	}

	/** Like a new video: shown, not featured and in no playlist. */
	public void restore() {
		deleted = false;
		visible = true;
		featured = false;
		playlistId = null;
	}

	public Long getVideoId() {
		return videoId;
	}

	public String getYoutubeId() {
		return youtubeId;
	}

	public String getTitle() {
		return title;
	}

	public String getThumbnail() {
		return thumbnail;
	}

	public String getChannelYoutubeId() {
		return channelYoutubeId;
	}

	public String getChannelTitle() {
		return channelTitle;
	}

	public Date getPublishedAt() {
		return publishedAt;
	}

	public Long getPlaylistId() {
		return playlistId;
	}

	public boolean isVisible() {
		return visible;
	}

	public boolean isFeatured() {
		return featured;
	}

	public boolean isDeleted() {
		return deleted;
	}
}
