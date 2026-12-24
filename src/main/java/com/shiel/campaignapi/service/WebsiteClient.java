package com.shiel.campaignapi.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Reads the public pages of the ministry's WordPress website. Its articles are pages and not blog posts. */
@Component
public class WebsiteClient {
	private static final Logger logger = LoggerFactory.getLogger(WebsiteClient.class);
	/** The most entries WordPress gives in one request. */
	private static final int PAGE = 100;

	private final String url;
	private final ObjectMapper mapper = new ObjectMapper();
	private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
			.followRedirects(HttpClient.Redirect.NORMAL).build();

	public WebsiteClient(@Value("${WEBSITE_URL:https://shielbiblehome.com}") String url) {
		this.url = url;
	}

	public record PageInfo(Long siteId, String link, Date modifiedAt) {
	}

	/** title and html are as the website sends them. */
	public record PageContent(Long siteId, String link, String title, String html, String image, String thumbnail,
			Date publishedAt, Date modifiedAt) {
	}

	/** Every page of the website, or an exception. Never a part of them. */
	public List<PageInfo> findPages() {
		List<PageInfo> pages = new ArrayList<>();
		int last = 1;
		for (int page = 1; page <= last; page++) {
			HttpResponse<String> response = get("per_page=" + PAGE + "&page=" + page
					+ "&orderby=id&order=asc&_fields=id,link,modified_gmt");
			last = response.headers().firstValue("X-WP-TotalPages").map(Integer::parseInt).orElse(1);
			for (JsonNode item : read(response)) {
				pages.add(new PageInfo(item.path("id").asLong(), item.path("link").asText(),
						date(item.path("modified_gmt"))));
			}
		}
		return pages;
	}

	/** At most 100 at once. */
	public List<PageContent> findContents(Collection<Long> siteIds) {
		List<PageContent> contents = new ArrayList<>();
		for (JsonNode item : read(get("per_page=" + PAGE + "&include="
				+ siteIds.stream().map(String::valueOf).collect(Collectors.joining(","))
				+ "&_embed=wp:featuredmedia&_fields=id,link,title,content,date_gmt,modified_gmt,_links,_embedded"))) {
			JsonNode media = item.path("_embedded").path("wp:featuredmedia").path(0);
			String original = media.path("source_url").asText(null);
			JsonNode sizes = media.path("media_details").path("sizes");
			contents.add(new PageContent(item.path("id").asLong(), item.path("link").asText(),
					item.path("title").path("rendered").asText(), item.path("content").path("rendered").asText(),
					sizes.path("medium_large").path("source_url").asText(original),
					sizes.path("medium").path("source_url").asText(original), date(item.path("date_gmt")),
					date(item.path("modified_gmt"))));
		}
		return contents;
	}

	private static Date date(JsonNode gmt) {
		return Date.from(Instant.parse(gmt.asText() + "Z"));
	}

	private JsonNode read(HttpResponse<String> response) {
		try {
			JsonNode body = mapper.readTree(response.body());
			if (response.statusCode() == 200 && body.isArray()) {
				return body;
			}
		} catch (JsonProcessingException e) {
			// The web host shows a page of its own when it takes the server for a robot.
		}
		logger.warn("The website answered {} without articles", response.statusCode());
		throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The website did not give its articles (answer "
				+ response.statusCode() + "). If this stays, its web host may be blocking this server.");
	}

	private HttpResponse<String> get(String query) {
		HttpRequest request = HttpRequest.newBuilder(URI.create(url + "/wp-json/wp/v2/pages?" + query))
				.timeout(Duration.ofSeconds(60)).build();
		try {
			return client.send(request, HttpResponse.BodyHandlers.ofString());
		} catch (IOException e) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
					"The website could not be reached. Try again later.", e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The request to the website was stopped.", e);
		}
	}
}
