package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.service.YoutubeClient.VideoInfo;
import com.sun.net.httpserver.HttpServer;

class YoutubeClientTest {
	private HttpServer server;
	private YoutubeClient client;
	private volatile int status = 200;
	private volatile String body;
	private volatile String sentKey;
	private volatile String query;

	@BeforeEach
	void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", exchange -> {
			sentKey = exchange.getRequestHeaders().getFirst("X-goog-api-key");
			query = exchange.getRequestURI().getQuery();
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(status, bytes.length);
			exchange.getResponseBody().write(bytes);
			exchange.close();
		});
		server.start();
		client = new YoutubeClient(" secret ", "http://localhost:" + server.getAddress().getPort());
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	@Test
	void readsVideos() {
		body = """
				{"items": [
				 {"id": "a", "snippet": {"publishedAt": "2026-12-22T11:00:00Z", "title": "\u0d05\u0d2e\u0d4d\u0d2e", "channelId": "UC1",
				  "channelTitle": "C", "liveBroadcastContent": "none", "thumbnails": {"medium": {"url": "http://x/a.jpg"}}},
				  "status": {"embeddable": true, "privacyStatus": "public"}},
				 {"id": "b", "snippet": {"publishedAt": "2026-12-01T11:00:00Z", "title": "Live", "liveBroadcastContent": "live"},
				  "status": {"embeddable": true, "privacyStatus": "unlisted"},
				  "liveStreamingDetails": {"actualStartTime": "2026-12-23T04:30:00Z"}},
				 {"id": "c", "snippet": {"publishedAt": "2026-12-01T11:00:00Z", "title": "Soon", "liveBroadcastContent": "upcoming"},
				  "status": {"embeddable": false, "privacyStatus": "public"}, "liveStreamingDetails": {}}]}""";

		List<VideoInfo> videos = client.findVideos(List.of("a", "b", "c"));

		assertEquals(new VideoInfo("a", "\u0d05\u0d2e\u0d4d\u0d2e", "http://x/a.jpg", "UC1", "C", at("2026-12-22T11:00:00Z"), true, false),
				videos.get(0));
		assertEquals(at("2026-12-23T04:30:00Z"), videos.get(1).publishedAt());
		assertFalse(videos.get(1).playable());
		assertTrue(videos.get(2).upcoming());
		assertFalse(videos.get(2).playable());
		assertEquals("secret", sentKey);
		assertFalse(query.contains("secret"));
	}

	@Test
	void saysWhyYoutubeRefused() {
		status = 403;
		body = "{\"error\": {\"message\": \"Too much\", \"errors\": [{\"reason\": \"quotaExceeded\"}]}}";
		assertTrue(reasonOf(client).contains("daily limit"));
		body = "{\"error\": {\"message\": \"API key not valid\", \"errors\": [{\"reason\": \"badRequest\"}]}}";
		assertTrue(reasonOf(client).contains("API key not valid"));
		body = "<html>";
		assertTrue(reasonOf(client).contains("could not be reached"));
		assertTrue(reasonOf(new YoutubeClient("", "http://localhost:1")).contains("key is missing"));
	}

	private static String reasonOf(YoutubeClient client) {
		return assertThrows(ResponseStatusException.class, () -> client.findNewestVideoIds("UU1")).getReason();
	}

	private static Date at(String time) {
		return Date.from(Instant.parse(time));
	}
}
