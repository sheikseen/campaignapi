package com.shiel.campaignapi.controller;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.dto.ArticleCheck;
import com.shiel.campaignapi.dto.ArticleDetail;
import com.shiel.campaignapi.dto.ArticleSummary;
import com.shiel.campaignapi.dto.ArticleUpdateRequest;
import com.shiel.campaignapi.dto.PageResponse;
import com.shiel.campaignapi.entity.ActivityLog.Action;
import com.shiel.campaignapi.entity.Article;
import com.shiel.campaignapi.service.ActivityLogService;
import com.shiel.campaignapi.service.ArticleService;

/** /articles is public, for the mobile app. An empty list is answered with [] and not with 404. */
@RestController
public class ArticleController {
	private final ArticleService articleService;
	private final ActivityLogService activityLog;

	public ArticleController(ArticleService articleService, ActivityLogService activityLog) {
		this.articleService = articleService;
		this.activityLog = activityLog;
	}

	/** Every article without its text, by title. q also searches the texts. */
	@GetMapping("/articles")
	public List<ArticleSummary> getVisibleArticles(@RequestParam(required = false) String q) {
		return articleService.findVisible(q);
	}

	@GetMapping("/articles/highlights")
	public List<ArticleSummary> getHighlights() {
		return articleService.findHighlights();
	}

	@GetMapping("/articles/{articleId}")
	public ArticleDetail getArticle(@PathVariable Long articleId) {
		return articleService.findVisibleArticle(articleId);
	}

	@GetMapping("/admin/articles")
	public PageResponse<Article> getArticles(@RequestParam(required = false) String q,
			@RequestParam(required = false) Boolean visible, @RequestParam(required = false) Boolean featured,
			@PageableDefault(size = 20, sort = "publishedAt", direction = Sort.Direction.DESC) Pageable pageable) {
		return articleService.find(q, visible, featured, pageable);
	}

	@PostMapping("/admin/articles/{articleId}")
	public Article updateArticle(@PathVariable Long articleId, @RequestBody ArticleUpdateRequest request) {
		Article article = articleService.updateArticle(articleId, request);
		activityLog.record(Action.ARTICLE_UPDATED, article.getArticleId(), article.getTitle());
		return article;
	}

	/** Does now what the server does every 3 hours. */
	@PostMapping("/admin/articles/check")
	public ArticleCheck checkWebsite() {
		return articleService.checkWebsite();
	}

	/** null when there was no check since the server started. */
	@GetMapping("/admin/articles/last-check")
	public Optional<ArticleCheck> getLastCheck() {
		return Optional.ofNullable(articleService.getLastCheck());
	}
}
