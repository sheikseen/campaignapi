package com.shiel.campaignapi.service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Reads public data from the YouTube Data API. Every request costs 1 of the 10,000 units a key has per day. */
@Component
public class YoutubeClient {
	private static final Logger logger = LoggerFactory.getLogger(YoutubeClient.class);
	/** The most results YouTube gives in one request. */
	private static final int PAGE = 50;

	private final String key;
	private final String url;
	private final ObjectMapper mapper = new ObjectMapper();
	private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

	public YoutubeClient(@Value("${YOUTUBE_API_KEY:}") String key,
			@Value("${YOUTUBE_API_URL:https://www.googleapis.com/youtube/v3}") String url) {
		this.key = key.trim();
		this.url = url;
	}

	public record ChannelInfo(String youtubeId, String title, String image, String uploadsId) {
	}

	/** playable: public, and allowed outside YouTube. upcoming: a stream or premiere that has not started. */
	public record VideoInfo(String youtubeId, String title, String thumbnail, String channelYoutubeId,
			String channelTitle, Date publishedAt, boolean playable, boolean upcoming) {
	}

	public boolean hasKey() {
		return !key.isEmpty();
	}

	public Optional<ChannelInfo> findChannelById(String youtubeId) {
		return findChannel("id", youtubeId);
	}

	/** With or without the @. */
	public Optional<ChannelInfo> findChannelByHandle(String handle) {
		return findChannel("forHandle", handle);
	}

	private Optional<ChannelInfo> findChannel(String filter, String value) {
		for (JsonNode item : get("channels?part=snippet,contentDetails&" + filter + "=" + encode(value))) {
			return Optional.of(new ChannelInfo(item.path("id").asText(), item.path("snippet").path("title").asText(),
					thumbnail(item), item.path("contentDetails").path("relatedPlaylists").path("uploads").asText()));
		}
		return Optional.empty();
	}

	/** shortcut: the newest 50, read more pages when a channel uploads more than that between two checks. */
	public List<String> findNewestVideoIds(String uploadsId) {
		List<String> ids = new ArrayList<>();
		for (JsonNode item : get(
				"playlistItems?part=contentDetails&maxResults=" + PAGE + "&playlistId=" + encode(uploadsId))) {
			ids.add(item.path("contentDetails").path("videoId").asText());
		}
		return ids;
	}

	/** At most 50 at once. Leaves out videos that are private or do not exist. */
	public List<VideoInfo> findVideos(Collection<String> youtubeIds) {
		List<VideoInfo> videos = new ArrayList<>();
		if (youtubeIds.isEmpty()) {
			return videos;
		}
		for (JsonNode item : get(
				"videos?part=snippet,status,liveStreamingDetails&id=" + encode(String.join(",", youtubeIds)))) {
			JsonNode snippet = item.path("snippet");
			JsonNode status = item.path("status");
			// A planned stream counts as published on the day it was planned.
			String published = item.path("liveStreamingDetails").path("actualStartTime")
					.asText(snippet.path("publishedAt").asText());
			videos.add(new VideoInfo(item.path("id").asText(), snippet.path("title").asText(), thumbnail(item),
					snippet.path("channelId").asText(), snippet.path("channelTitle").asText(),
					Date.from(Instant.parse(published)),
					status.path("embeddable").asBoolean() && status.path("privacyStatus").asText().equals("public"),
					snippet.path("liveBroadcastContent").asText().equals("upcoming")));
		}
		return videos;
	}

	private static String thumbnail(JsonNode item) {
		return item.path("snippet").path("thumbnails").path("medium").path("url").asText(null);
	}

	private static String encode(String value) {
		return URLEncoder.encode(value, StandardCharsets.UTF_8);
	}

	/** The key goes in a header, so that it is not part of any address in a log. */
	private JsonNode get(String path) {
		if (!hasKey()) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
					"The YouTube key is missing. Set YOUTUBE_API_KEY on the server.");
		}
		HttpRequest request = HttpRequest.newBuilder(URI.create(url + "/" + path)).header("X-goog-api-key", key)
				.timeout(Duration.ofSeconds(15)).build();
		try {
			HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
			JsonNode body = mapper.readTree(response.body());
			if (response.statusCode() == 200) {
				return body.path("items");
			}
			JsonNode error = body.path("error");
			logger.warn("YouTube answered {}: {}", response.statusCode(), error.path("message").asText());
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
					error.path("errors").path(0).path("reason").asText().equals("quotaExceeded")
							? "The daily limit of the YouTube key is used up. It starts again at midnight Pacific Time."
							: "YouTube refused the request: " + error.path("message").asText("no reason given"));
		} catch (IOException e) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "YouTube could not be reached. Try again later.", e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The request to YouTube was stopped.", e);
		}
	}
}
