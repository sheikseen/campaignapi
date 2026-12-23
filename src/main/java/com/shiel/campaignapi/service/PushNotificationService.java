package com.shiel.campaignapi.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiel.campaignapi.entity.ExpoPushToken;
import com.shiel.campaignapi.repository.ExpoPushTokenRepository;

@Service
public class PushNotificationService {
	private static final Logger logger = LoggerFactory.getLogger(PushNotificationService.class);
	/** The most messages Expo takes in one request. */
	private static final int BATCH_SIZE = 100;

	private final ExpoPushTokenRepository tokenRepository;
	private final String expoUrl;
	private final String accessToken;
	private final ObjectMapper mapper = new ObjectMapper();

	public PushNotificationService(ExpoPushTokenRepository tokenRepository,
			@Value("${EXPO_PUSH_URL:https://exp.host/--/api/v2/push/send}") String expoUrl,
			@Value("${EXPO_ACCESS_TOKEN:}") String accessToken) {
		this.tokenRepository = tokenRepository;
		this.expoUrl = expoUrl;
		this.accessToken = accessToken;
	}

	/** How many phones Expo accepted the message for, and how many it did not. */
	public record SendResult(int sent, int failed) {
	}

	public SendResult sendNotification(String title, String message) {
		return send(tokenRepository.findAll(), title, message);
	}

	public SendResult sendNotificationToUser(String userId, String title, String message) {
		return send(tokenRepository.findByUserId(userId), title, message);
	}

	private SendResult send(List<ExpoPushToken> saved, String title, String message) {
		// Older apps also saved Firebase tokens, which Expo refuses.
		List<ExpoPushToken> tokens = saved.stream().filter(token -> isExpoToken(token.getPushToken())).toList();
		int sent = 0;
		RequestConfig timeouts = RequestConfig.custom().setConnectTimeout(Timeout.ofSeconds(10))
				.setResponseTimeout(Timeout.ofSeconds(30)).build();
		try (CloseableHttpClient client = HttpClients.custom().setDefaultRequestConfig(timeouts).build()) {
			for (int i = 0; i < tokens.size(); i += BATCH_SIZE) {
				List<ExpoPushToken> batch = tokens.subList(i, Math.min(i + BATCH_SIZE, tokens.size()));
				try {
					sent += sendBatch(client, batch, title, message);
				} catch (IOException | RuntimeException e) {
					logger.error("A group of {} push messages could not be sent", batch.size(), e);
				}
			}
		} catch (IOException e) {
			logger.warn("The connection to Expo did not close cleanly", e);
		}
		logger.info("Push message accepted for {} of {} phones", sent, tokens.size());
		return new SendResult(sent, tokens.size() - sent);
	}

	private int sendBatch(CloseableHttpClient client, List<ExpoPushToken> batch, String title, String message)
			throws IOException {
		// Android delays messages to a sleeping phone unless the priority is high.
		List<Map<String, String>> messages = batch.stream().map(
				token -> Map.of("to", token.getPushToken(), "title", title, "body", message, "priority", "high")).toList();
		HttpPost request = new HttpPost(expoUrl);
		request.setHeader("Accept", "application/json");
		if (!accessToken.isBlank()) {
			request.setHeader("Authorization", "Bearer " + accessToken);
		}
		request.setEntity(new StringEntity(mapper.writeValueAsString(messages), ContentType.APPLICATION_JSON));

		String body = client.execute(request, response -> {
			String text = EntityUtils.toString(response.getEntity());
			if (response.getCode() != 200) {
				throw new IOException("Expo answered " + response.getCode() + ": " + text);
			}
			return text;
		});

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

	private static boolean isExpoToken(String token) {
		return token != null && (token.startsWith("ExponentPushToken[") || token.startsWith("ExpoPushToken["));
	}
}
