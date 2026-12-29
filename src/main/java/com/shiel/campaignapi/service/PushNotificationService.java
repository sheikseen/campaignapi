package com.shiel.campaignapi.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.Timeout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiel.campaignapi.entity.ExpoPushToken;
import com.shiel.campaignapi.repository.ExpoPushTokenRepository;

import jakarta.annotation.PreDestroy;

@Service
public class PushNotificationService {
	private static final Logger logger = LoggerFactory.getLogger(PushNotificationService.class);
	/** The most messages Expo takes in one request. */
	private static final int BATCH_SIZE = 100;
	/** Expo allows 600 messages a second. Five groups of 100, each taking at least a second, stay below that. */
	private static final int SENDERS = 5;
	private static final int MAX_ATTEMPTS = 4;
	private static final String CHANNEL = "default";

	private final ExpoPushTokenRepository tokenRepository;
	private final String expoUrl;
	private final String accessToken;
	private final boolean autoPush;
	private final ObjectMapper mapper = new ObjectMapper();
	private final ExecutorService senders = Executors.newFixedThreadPool(SENDERS);
	private final CloseableHttpClient client = HttpClients.custom().setDefaultRequestConfig(RequestConfig.custom()
			.setConnectTimeout(Timeout.ofSeconds(10)).setResponseTimeout(Timeout.ofSeconds(30)).build()).build();
	private volatile Progress progress = new Progress(0);
	/** The least time one group takes, and the first wait before a retry. Tests make it shorter. */
	long pauseMillis = 1000;

	public PushNotificationService(ExpoPushTokenRepository tokenRepository,
			@Value("${EXPO_PUSH_URL:https://exp.host/--/api/v2/push/send}") String expoUrl,
			@Value("${EXPO_ACCESS_TOKEN:}") String accessToken,
			@Value("${AUTO_PUSH_ENABLED:#{environment.matchesProfiles('prod')}}") boolean autoPush) {
		this.tokenRepository = tokenRepository;
		this.expoUrl = expoUrl;
		this.accessToken = accessToken;
		this.autoPush = autoPush;
	}

	/** How many phones Expo accepted the message for, and how many it did not. */
	public record SendResult(int sent, int failed) {
	}

	/**
	 * For messages that no person sends: new events and reminders. Only the live server sends them, so that testing
	 * does not reach real phones. Runs in the background, because a caller should not wait for Expo.
	 */
	@Async
	public void announce(String title, String message) {
		announceContent(title, message, content(title, message));
	}

	/**
	 * The same, for a message that opens a link when it is tapped. A phone that is off for longer than these minutes
	 * does not get it any more. Older versions of the app only open themselves.
	 */
	@Async
	public void announce(String title, String message, String link, int minutes) {
		Map<String, Object> content = content(title, message);
		content.put("ttl", minutes * 60);
		if (link != null) {
			content.put("data", Map.of("link", link));
		}
		announceContent(title, message, content);
	}

	private void announceContent(String title, String message, Map<String, Object> content) {
		if (autoPush) {
			send(tokenRepository.findAll(), content).join();
		} else {
			logger.info("Not sent, automatic messages are off: {}: {}", title, message);
		}
	}

	/** The same, but only to the phones of these members. */
	@Async
	public void announceTo(Collection<String> userIds, String title, String message) {
		if (autoPush) {
			send(tokenRepository.findByUserIdIn(userIds), content(title, message)).join();
		} else {
			logger.info("Not sent to {} members, automatic messages are off: {}: {}", userIds.size(), title, message);
		}
	}

	/**
	 * Tells one member about something of their own, on every server. Runs in the background, because a caller should
	 * not wait for Expo.
	 */
	@Async
	public void notifyMember(Integer userId, String title, String message) {
		sendNotificationToUser(String.valueOf(userId), title, message);
	}

	/** The same for several members, such as the managers. */
	@Async
	public void notifyMembers(Collection<Integer> userIds, String title, String message) {
		if (!userIds.isEmpty()) {
			send(tokenRepository.findByUserIdIn(userIds.stream().map(String::valueOf).toList()), content(title, message))
					.join();
		}
	}

	/** Waits until every phone is done. */
	public SendResult sendNotification(String title, String message) {
		return send(tokenRepository.findAll(), content(title, message)).join().result();
	}

	/** Waits until every phone is done. */
	public SendResult sendNotificationToUser(String userId, String title, String message) {
		return send(tokenRepository.findByUserId(userId), content(title, message)).join().result();
	}

	/**
	 * Starts sending to every phone and returns how many there are. With many phones this takes longer than a browser
	 * waits, so the result is read from {@link #getProgress()}.
	 */
	public synchronized int broadcast(String title, String message) {
		if (progress.isRunning()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Another message is still being sent. Wait until it is finished.");
		}
		List<ExpoPushToken> saved = tokenRepository.findAll();
		send(saved, content(title, message), progress = new Progress(expoTokens(saved).size()));
		return progress.total;
	}

	/** Of the last message to everyone since the backend started. The total is 0 when there was none. */
	public PushProgress getProgress() {
		Progress last = progress;
		return new PushProgress(last.total, last.sent.get(), last.failed.get());
	}

	public record PushProgress(int total, int sent, int failed) {
	}

	private static final class Progress {
		private final int total;
		private final AtomicInteger sent = new AtomicInteger();
		private final AtomicInteger failed = new AtomicInteger();

		private Progress(int total) {
			this.total = total;
		}

		private boolean isRunning() {
			return sent.get() + failed.get() < total;
		}

		private SendResult result() {
			return new SendResult(sent.get(), failed.get());
		}
	}

	// Older apps also saved Firebase tokens, which Expo refuses.
	private static List<ExpoPushToken> expoTokens(List<ExpoPushToken> saved) {
		return saved.stream().filter(token -> isExpoToken(token.getPushToken())).toList();
	}

	/** What Expo gets for every phone, without the phone itself. */
	private static Map<String, Object> content(String title, String message) {
		// Android delays messages to a sleeping phone unless the priority is high, and only shows them on top of other
		// apps in a channel of high importance. Every version of the app makes "default" with the highest one before it
		// saves its token. Without a channel, Android uses its own, which stays silent in the list.
		return new HashMap<>(Map.of("title", title, "body", message, "priority", "high", "channelId", CHANNEL));
	}

	private CompletableFuture<Progress> send(List<ExpoPushToken> saved, Map<String, Object> content) {
		return send(saved, content, new Progress(expoTokens(saved).size()));
	}

	private CompletableFuture<Progress> send(List<ExpoPushToken> saved, Map<String, Object> content, Progress counter) {
		List<ExpoPushToken> tokens = expoTokens(saved);
		List<CompletableFuture<Void>> groups = new ArrayList<>();
		// Expo refuses a whole request when it holds tokens of more than one project.
		for (List<ExpoPushToken> project : tokens.stream()
				.collect(Collectors.groupingBy(token -> Objects.requireNonNullElse(token.getProjectId(), ""))).values()) {
			for (int i = 0; i < project.size(); i += BATCH_SIZE) {
				List<ExpoPushToken> batch = project.subList(i, Math.min(i + BATCH_SIZE, project.size()));
				groups.add(CompletableFuture.runAsync(() -> sendGroup(batch, content, counter), senders));
			}
		}
		return CompletableFuture.allOf(groups.toArray(CompletableFuture[]::new)).thenApply(done -> {
			logger.info("Push message accepted for {} of {} phones", counter.sent, counter.total);
			return counter;
		});
	}

	private void sendGroup(List<ExpoPushToken> batch, Map<String, Object> content, Progress counter) {
		long start = System.nanoTime();
		int sent = 0;
		try {
			sent = sendBatch(batch, content);
		} catch (IOException | RuntimeException e) {
			logger.error("A group of {} push messages could not be sent", batch.size(), e);
		}
		counter.sent.addAndGet(sent);
		counter.failed.addAndGet(batch.size() - sent);
		pause(pauseMillis - (System.nanoTime() - start) / 1_000_000);
	}

	private static void pause(long millis) {
		try {
			Thread.sleep(Math.max(0, millis));
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	@PreDestroy
	void stop() throws IOException {
		senders.shutdownNow();
		client.close();
	}

	private int sendBatch(List<ExpoPushToken> batch, Map<String, Object> content) throws IOException {
		List<Map<String, Object>> messages = batch.stream().map(token -> {
			Map<String, Object> message = new HashMap<>(content);
			message.put("to", token.getPushToken());
			return message;
		}).toList();
		HttpPost request = new HttpPost(expoUrl);
		request.setHeader("Accept", "application/json");
		if (!accessToken.isBlank()) {
			request.setHeader("Authorization", "Bearer " + accessToken);
		}
		request.setEntity(new StringEntity(mapper.writeValueAsString(messages), ContentType.APPLICATION_JSON));

		String body = null;
		for (int attempt = 1; body == null; attempt++) {
			body = post(request, attempt == MAX_ATTEMPTS);
			if (body == null) {
				pause(pauseMillis << attempt);
			}
		}

		// One ticket per message, in the same order.
		JsonNode tickets = mapper.readTree(body).path("data");
		if (tickets.size() != batch.size()) {
			throw new IOException("Unexpected answer from Expo: " + body);
		}
		int sent = 0;
		List<ExpoPushToken> uninstalled = new ArrayList<>();
		for (int i = 0; i < batch.size(); i++) {
			JsonNode ticket = tickets.get(i);
			if ("ok".equals(ticket.path("status").asText())) {
				sent++;
			} else if ("DeviceNotRegistered".equals(ticket.path("details").path("error").asText())) {
				uninstalled.add(batch.get(i));
			} else {
				logger.warn("Expo refused a push message: {}", ticket.path("message").asText());
			}
		}
		if (!uninstalled.isEmpty()) {
			try {
				tokenRepository.deleteAll(uninstalled);
			} catch (RuntimeException e) {
				// The messages are already out, so this must not count them as failed.
				logger.error("{} old push tokens could not be removed", uninstalled.size(), e);
			}
		}
		return sent;
	}

	/** Returns null when Expo is too busy and the caller should try again. */
	private String post(HttpPost request, boolean lastAttempt) throws IOException {
		return client.execute(request, response -> {
			String text = EntityUtils.toString(response.getEntity());
			if (response.getCode() == 200) {
				return text;
			}
			if (!lastAttempt && (response.getCode() == 429 || response.getCode() >= 500)) {
				logger.warn("Expo answered {}, trying again", response.getCode());
				return null;
			}
			throw new IOException("Expo answered " + response.getCode() + ": " + text);
		});
	}

	private static boolean isExpoToken(String token) {
		return token != null && (token.startsWith("ExponentPushToken[") || token.startsWith("ExpoPushToken["));
	}
}
