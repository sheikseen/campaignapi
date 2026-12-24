package com.shiel.campaignapi.service;

import java.net.URI;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.dto.ArticleCheck;
import com.shiel.campaignapi.dto.ArticleDetail;
import com.shiel.campaignapi.dto.ArticleSummary;
import com.shiel.campaignapi.dto.ArticleUpdateRequest;
import com.shiel.campaignapi.dto.PageResponse;
import com.shiel.campaignapi.entity.Article;
import com.shiel.campaignapi.repository.ArticleRepository;
import com.shiel.campaignapi.repository.ArticleRepository.SiteState;
import com.shiel.campaignapi.service.WebsiteClient.PageContent;
import com.shiel.campaignapi.service.WebsiteClient.PageInfo;

import jakarta.persistence.criteria.Predicate;

/** Copies of the articles on the website, for the mobile app. */
@Service
public class ArticleService {
	private static final Logger logger = LoggerFactory.getLogger(ArticleService.class);
	private static final int MAX_TITLE = 255;
	private static final int BATCH = 20;
	private static final int HIGHLIGHTS = 6;
	/** Pages of the website that are not articles. "/" is its home page. */
	private static final Set<String> NOT_ARTICLES = Set.of("/", "/topics/", "/contact-us/", "/privacy-policy/");

	private final ArticleRepository articles;
	private final WebsiteClient website;
	/** Null until the first check after a restart. */
	private volatile ArticleCheck lastCheck;

	public ArticleService(ArticleRepository articles, WebsiteClient website) {
		this.articles = articles;
		this.website = website;
	}

	// The mobile app

	/** All of them, by title. With a search, those with the words in the title come first. */
	public List<ArticleSummary> findVisible(String q) {
		if (q == null || q.isBlank()) {
			return articles.findVisible();
		}
		String escaped = q.trim().toLowerCase().replace("!", "!!").replace("%", "!%").replace("_", "!_");
		return articles.searchVisible("%" + escaped + "%");
	}

	/** For the home page: featured articles first, then the newest. */
	public List<ArticleSummary> findHighlights() {
		return articles.findHighlights(PageRequest.of(0, HIGHLIGHTS));
	}

	public ArticleDetail findVisibleArticle(Long articleId) {
		Article article = articles.findByArticleIdAndVisibleTrueAndRemovedFalse(articleId)
				.orElseThrow(ArticleService::gone);
		return new ArticleDetail(article.getArticleId(), article.getTitle(), article.getLink(), article.getImage(),
				article.getPublishedAt(), ArticleText.blocks(article.getContent()));
	}

	// The dashboard

	public PageResponse<Article> find(String q, Boolean visible, Boolean featured, Pageable pageable) {
		Specification<Article> filter = (root, query, cb) -> {
			List<Predicate> all = new ArrayList<>();
			all.add(cb.isFalse(root.get("removed")));
			if (q != null && !q.isBlank()) {
				all.add(AdminService.contains(cb, q, root.get("title")));
			}
			if (visible != null) {
				all.add(cb.equal(root.get("visible"), visible));
			}
			if (featured != null) {
				all.add(cb.equal(root.get("featured"), featured));
			}
			return cb.and(all.toArray(Predicate[]::new));
		};
		return PageResponse.of(articles.findAll(filter, pageable));
	}

	public Article updateArticle(Long articleId, ArticleUpdateRequest request) {
		Article article = articles.findByArticleIdAndRemovedFalse(articleId).orElseThrow(ArticleService::gone);
		if (request.visible() != null) {
			article.setVisible(request.visible());
		}
		if (request.featured() != null) {
			article.setFeatured(request.featured());
		}
		return articles.save(article);
	}

	public ArticleCheck getLastCheck() {
		return lastCheck;
	}

	// The check

	/** Not on the hour, when the reminders go out on the same thread. */
	@Scheduled(cron = "0 20 0/3 * * *")
	public void checkOnSchedule() {
		checkWebsite();
	}

	/** Copies new and changed articles, and hides those that were taken off the website. */
	public synchronized ArticleCheck checkWebsite() {
		int added = 0;
		int updated = 0;
		int failed = 0;
		String error = null;
		try {
			List<PageInfo> pages = website.findPages().stream().filter(page -> isArticle(page.link())).toList();
			if (pages.isEmpty()) {
				// Rather a mistake on the website than a reason to empty the app.
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The website has no articles.");
			}
			Map<Long, Date> known = articles.findSiteStates().stream()
					.collect(Collectors.toMap(SiteState::getSiteId, SiteState::getModifiedAt));
			// Compared in seconds, because a database may drop the rest.
			List<Long> changed = pages.stream().filter(page -> !known.containsKey(page.siteId())
					|| known.get(page.siteId()).getTime() / 1000 != page.modifiedAt().getTime() / 1000)
					.map(PageInfo::siteId).toList();
			for (int from = 0; from < changed.size(); from += BATCH) {
				for (PageContent page : website.findContents(
						changed.subList(from, Math.min(from + BATCH, changed.size())))) {
					try {
						Article article = toArticle(page);
						if (known.containsKey(page.siteId())) {
							articles.refresh(article);
							updated++;
						} else {
							articles.save(article);
							added++;
						}
					} catch (RuntimeException e) {
						logger.error("Article {} could not be saved", page.link(), e);
						failed++;
					}
				}
			}
			articles.keepOnly(pages.stream().map(PageInfo::siteId).toList());
			if (failed > 0) {
				error = failed + (failed == 1 ? " article" : " articles") + " could not be saved.";
			}
		} catch (ResponseStatusException e) {
			error = e.getReason();
		} catch (RuntimeException e) {
			logger.error("The articles could not be checked", e);
			error = "The articles could not be saved.";
		}
		lastCheck = new ArticleCheck(new Date(), added, updated, error);
		return lastCheck;
	}

	private static boolean isArticle(String link) {
		return !NOT_ARTICLES.contains(URI.create(link).getPath());
	}

	private static Article toArticle(PageContent page) {
		String title = ArticleText.title(page.title());
		String content = ArticleText.clean(page.html(), title);
		return new Article(page.siteId(), title.length() > MAX_TITLE ? title.substring(0, MAX_TITLE) : title,
				page.link(), page.image(), page.thumbnail(), ArticleText.excerpt(content), content,
				page.publishedAt(), page.modifiedAt());
	}

	private static ResponseStatusException gone() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "This article is not available any more.");
	}
}
