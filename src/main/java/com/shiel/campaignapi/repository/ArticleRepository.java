package com.shiel.campaignapi.repository;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import com.shiel.campaignapi.dto.ArticleRef;
import com.shiel.campaignapi.dto.ArticleSummary;
import com.shiel.campaignapi.entity.Article;

public interface ArticleRepository extends JpaRepository<Article, Long>, JpaSpecificationExecutor<Article> {
	String SUMMARY = "select new com.shiel.campaignapi.dto.ArticleSummary(a.articleId, a.title, a.excerpt, a.thumbnail, "
			+ "a.publishedAt, a.featured) from Article a where a.visible = true and a.removed = false ";

	interface SiteState {
		Long getSiteId();

		Date getModifiedAt();
	}

	@Query(SUMMARY + "order by a.title, a.articleId")
	List<ArticleSummary> findVisible();

	/** Articles with the words in the title come first. pattern is in lower case and has ! as its escape character. */
	@Query(SUMMARY + "and (lower(a.title) like :pattern escape '!' or lower(a.content) like :pattern escape '!') "
			+ "order by case when lower(a.title) like :pattern escape '!' then 0 else 1 end, a.title, a.articleId")
	List<ArticleSummary> searchVisible(String pattern);

	@Query(SUMMARY + "order by a.featured desc, a.publishedAt desc, a.articleId desc")
	List<ArticleSummary> findHighlights(Pageable pageable);

	Optional<Article> findByArticleIdAndVisibleTrueAndRemovedFalse(Long articleId);

	@Query("select new com.shiel.campaignapi.dto.ArticleRef(a.articleId, a.title) from Article a "
			+ "where a.articleId in :articleIds and a.visible = true and a.removed = false")
	List<ArticleRef> findRefs(Collection<Long> articleIds);

	Optional<Article> findByArticleIdAndRemovedFalse(Long articleId);

	/** Also of articles that are removed. */
	@Query("select a.siteId as siteId, a.modifiedAt as modifiedAt from Article a")
	List<SiteState> findSiteStates();

	/** Leaves out what the admin decides, so that a check cannot undo a change made at the same moment. */
	@Transactional
	@Modifying
	@Query("update Article a set a.title = :#{#n.title}, a.link = :#{#n.link}, a.image = :#{#n.image}, "
			+ "a.thumbnail = :#{#n.thumbnail}, a.excerpt = :#{#n.excerpt}, a.content = :#{#n.content}, "
			+ "a.publishedAt = :#{#n.publishedAt}, a.modifiedAt = :#{#n.modifiedAt} where a.siteId = :#{#n.siteId}")
	void refresh(Article n);

	/** Removes the articles that are not in the list, and brings back those that are. */
	@Transactional
	@Modifying
	@Query("update Article a set a.removed = case when a.siteId in :siteIds then false else true end")
	void keepOnly(Collection<Long> siteIds);
}
