package com.shiel.campaignapi.entity;

import java.util.Date;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A copy of an article on the ministry's website. It is written there; the admin only decides what the app shows. */
@Entity
@Table(name = "article")
public class Article {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "articleid", nullable = false)
	private Long articleId;

	/** The website's own ID of the page. */
	@Column(name = "siteid", nullable = false, unique = true)
	private Long siteId;

	// The character set is named, because Greek and Hebrew words must not depend on the default of the database.
	@Column(name = "title", nullable = false, columnDefinition = "varchar(255) character set utf8mb4")
	private String title;

	@Column(name = "link", nullable = false, length = 500)
	private String link;

	/** About 700 pixels wide, or null. */
	@Column(name = "image", length = 500)
	private String image;

	/** About 300 pixels on its longest side, or null. */
	@Column(name = "thumbnail", length = 500)
	private String thumbnail;

	@Column(name = "excerpt", columnDefinition = "varchar(255) character set utf8mb4")
	private String excerpt;

	/** One part of the text per line, see ArticleText. */
	@JsonIgnore
	@Column(name = "content", nullable = false, columnDefinition = "mediumtext character set utf8mb4")
	private String content;

	@Column(name = "publishedat", nullable = false)
	private Date publishedAt;

	/** When the article was last changed on the website. */
	@Column(name = "modifiedat", nullable = false)
	private Date modifiedAt;

	@Column(name = "visible", nullable = false)
	private boolean visible;

	@Column(name = "featured", nullable = false)
	private boolean featured;

	/** Not on the website any more. The row stays, so that the admin's choices are kept if it comes back. */
	@JsonIgnore
	@Column(name = "removed", nullable = false)
	private boolean removed;

	protected Article() {
	}

	/** An article without any text starts hidden. */
	public Article(Long siteId, String title, String link, String image, String thumbnail, String excerpt,
			String content, Date publishedAt, Date modifiedAt) {
		this.siteId = siteId;
		this.title = title;
		this.link = link;
		this.image = image;
		this.thumbnail = thumbnail;
		this.excerpt = excerpt;
		this.content = content;
		this.publishedAt = publishedAt;
		this.modifiedAt = modifiedAt;
		this.visible = !content.isEmpty();
	}

	public void setVisible(boolean visible) {
		this.visible = visible;
	}

	public void setFeatured(boolean featured) {
		this.featured = featured;
	}

	public Long getArticleId() {
		return articleId;
	}

	public Long getSiteId() {
		return siteId;
	}

	public String getTitle() {
		return title;
	}

	public String getLink() {
		return link;
	}

	public String getImage() {
		return image;
	}

	public String getThumbnail() {
		return thumbnail;
	}

	public String getExcerpt() {
		return excerpt;
	}

	public String getContent() {
		return content;
	}

	public Date getPublishedAt() {
		return publishedAt;
	}

	public Date getModifiedAt() {
		return modifiedAt;
	}

	public boolean isVisible() {
		return visible;
	}

	public boolean isFeatured() {
		return featured;
	}

	public boolean isRemoved() {
		return removed;
	}
}
