package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.dto.ArticleCheck;
import com.shiel.campaignapi.entity.Article;
import com.shiel.campaignapi.repository.ArticleRepository;
import com.shiel.campaignapi.repository.ArticleRepository.SiteState;
import com.shiel.campaignapi.service.WebsiteClient.PageContent;
import com.shiel.campaignapi.service.WebsiteClient.PageInfo;

class ArticleServiceTest {
	private static final Date OLD = new Date(1_000_000);
	private static final Date NEW = new Date(2_000_000);

	private final ArticleRepository articles = mock(ArticleRepository.class);
	private final WebsiteClient website = mock(WebsiteClient.class);
	private final ArticleService service = new ArticleService(articles, website);

	private static PageInfo page(long id, String path, Date modified) {
		return new PageInfo(id, "https://example.com" + path, modified);
	}

	private static PageContent content(long id, String html) {
		return new PageContent(id, "https://example.com/a/", "Title " + id, html, null, null, OLD, NEW);
	}

	private void saved(long id, Date modified) {
		SiteState state = mock(SiteState.class);
		when(state.getSiteId()).thenReturn(id);
		when(state.getModifiedAt()).thenReturn(modified);
		when(articles.findSiteStates()).thenReturn(List.of(state));
	}

	@Test
	void copiesOnlyNewAndChangedArticles() {
		saved(1, OLD);
		when(website.findPages()).thenReturn(List.of(page(1, "/one/", NEW), page(2, "/two/", NEW),
				page(3, "/contact-us/", NEW), page(4, "/", NEW)));
		when(website.findContents(List.of(1L, 2L))).thenReturn(List.of(content(1, "<p>a</p>"), content(2, "")));

		ArticleCheck check = service.checkWebsite();

		assertEquals("1 1 null", check.added() + " " + check.updated() + " " + check.error());
		verify(articles).refresh(argThat(article -> article.getSiteId() == 1));
		// Without any text there is nothing to show.
		verify(articles).save(argThat((Article article) -> article.getSiteId() == 2 && !article.isVisible()));
		verify(articles).keepOnly(List.of(1L, 2L));
	}

	@Test
	void anUnchangedArticleIsNotRead() {
		saved(1, NEW);
		when(website.findPages()).thenReturn(List.of(page(1, "/one/", NEW)));
		assertNull(service.checkWebsite().error());
		verify(website, never()).findContents(any());
	}

	@Test
	void aWebsiteThatFailsOrIsEmptyRemovesNothing() {
		when(website.findPages()).thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "blocked"))
				.thenReturn(List.of());
		assertEquals("blocked", service.checkWebsite().error());
		assertNotNull(service.checkWebsite().error());
		verify(articles, never()).keepOnly(any());
	}

	@Test
	void oneBadArticleDoesNotStopTheOthers() {
		when(website.findPages()).thenReturn(List.of(page(1, "/one/", NEW), page(2, "/two/", NEW)));
		when(website.findContents(any())).thenReturn(List.of(content(1, "<p>a</p>"), content(2, "<p>b</p>")));
		when(articles.save(argThat(article -> article != null && article.getSiteId() == 1)))
				.thenThrow(new IllegalStateException());
		ArticleCheck check = service.checkWebsite();
		assertEquals(1, check.added());
		assertEquals("1 article could not be saved.", check.error());
	}
}
