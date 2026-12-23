package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiel.campaignapi.entity.ExpoPushToken;
import com.shiel.campaignapi.repository.ExpoPushTokenRepository;
import com.shiel.campaignapi.service.PushNotificationService.SendResult;
import com.sun.net.httpserver.HttpServer;

/** Runs against a fake Expo server on this computer. Nothing reaches a phone. */
class PushNotificationServiceTest {
	private final ExpoPushTokenRepository tokens = mock(ExpoPushTokenRepository.class);
	private final List<Integer> batches = new ArrayList<>();
	private final List<String> authorization = new ArrayList<>();
	private int failingBatch = -1;
	private HttpServer expo;
	private PushNotificationService service;

	@BeforeEach
	void startExpo() throws Exception {
		expo = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		expo.createContext("/", exchange -> {
			JsonNode messages = new ObjectMapper().readTree(exchange.getRequestBody());
			batches.add(messages.size());
			authorization.add(exchange.getRequestHeaders().getFirst("Authorization"));
			List<String> tickets = new ArrayList<>();
			for (JsonNode message : messages) {
				tickets.add(message.path("to").asText().contains("gone")
						? "{\"status\":\"error\",\"message\":\"x\",\"details\":{\"error\":\"DeviceNotRegistered\"}}"
						: "{\"status\":\"ok\",\"id\":\"1\"}");
			}
			byte[] body = ("{\"data\":[" + String.join(",", tickets) + "]}").getBytes();
			exchange.sendResponseHeaders(batches.size() - 1 == failingBatch ? 500 : 200, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		expo.start();
		service = new PushNotificationService(tokens,
				"http://" + expo.getAddress().getHostString() + ":" + expo.getAddress().getPort() + "/", "secret");
	}

	@AfterEach
	void stopExpo() {
		expo.stop(0);
	}

	@Test
	void sendsToEveryExpoTokenInGroups() {
		List<ExpoPushToken> saved = phones(250);
		saved.add(token("firebase:token", "1"));
		when(tokens.findAll()).thenReturn(saved);

		assertEquals(new SendResult(250, 0), service.sendNotification("Title", "Message"));
		assertEquals(List.of(100, 100, 50), batches);
		assertEquals("Bearer secret", authorization.get(0));
	}

	@Test
	void aFailedGroupDoesNotStopTheRest() {
		failingBatch = 0;
		when(tokens.findAll()).thenReturn(phones(250));

		assertEquals(new SendResult(150, 100), service.sendNotification("Title", "Message"));
	}

	@Test
	void removesPhonesThatUninstalledTheApp() {
		ExpoPushToken gone = token("ExponentPushToken[gone]", "1");
		when(tokens.findAll()).thenReturn(List.of(token("ExponentPushToken[a]", "1"), gone));

		assertEquals(new SendResult(1, 1), service.sendNotification("Title", "Message"));
		verify(tokens).deleteAll(List.of(gone));
	}

	@Test
	void signingInLinksAGuestPhoneAndSigningOutKeepsIt() throws Exception {
		ExpoPushToken phone = token("ExponentPushToken[a]", "guest");
		phone.setId(1L);
		when(tokens.findByPushToken(any())).thenReturn(Optional.of(phone));
		ExpoPushTokenService tokenService = new ExpoPushTokenService();
		var field = ExpoPushTokenService.class.getDeclaredField("tokenRepository");
		field.setAccessible(true);
		field.set(tokenService, tokens);

		tokenService.saveToken("7", phone.getPushToken());
		assertEquals("7", phone.getUserId());
		tokenService.saveToken("guest", phone.getPushToken());
		assertEquals("7", phone.getUserId());
		verify(tokens, times(1)).save(phone);
	}

	private static List<ExpoPushToken> phones(int count) {
		return new ArrayList<>(IntStream.range(0, count).mapToObj(i -> token("ExponentPushToken[" + i + "]", "1")).toList());
	}

	private static ExpoPushToken token(String value, String userId) {
		ExpoPushToken token = new ExpoPushToken();
		token.setPushToken(value);
		token.setUserId(userId);
		return token;
	}
}
