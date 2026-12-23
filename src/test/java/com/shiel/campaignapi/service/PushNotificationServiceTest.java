package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiel.campaignapi.entity.ExpoPushToken;
import com.shiel.campaignapi.repository.ExpoPushTokenRepository;
import com.shiel.campaignapi.service.PushNotificationService.PushProgress;
import com.shiel.campaignapi.service.PushNotificationService.SendResult;
import com.sun.net.httpserver.HttpServer;

/** Runs against a fake Expo server on this computer. Nothing reaches a phone. */
class PushNotificationServiceTest {
	private final ExpoPushTokenRepository tokens = mock(ExpoPushTokenRepository.class);
	private final List<Integer> batches = Collections.synchronizedList(new ArrayList<>());
	private final List<String> authorization = Collections.synchronizedList(new ArrayList<>());
	private final AtomicInteger atOnce = new AtomicInteger();
	private final AtomicInteger mostAtOnce = new AtomicInteger();
	private int failures;
	private long answerMillis;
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
			mostAtOnce.accumulateAndGet(atOnce.incrementAndGet(), Math::max);
			sleep(answerMillis);
			atOnce.decrementAndGet();
			// The group with the first phone fails as often as asked.
			boolean fail = messages.get(0).path("to").asText().equals("ExponentPushToken[0]") && failures-- > 0;
			exchange.sendResponseHeaders(fail ? 429 : 200, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		expo.setExecutor(Executors.newCachedThreadPool());
		expo.start();
		service = new PushNotificationService(tokens,
				"http://" + expo.getAddress().getHostString() + ":" + expo.getAddress().getPort() + "/", "secret", true);
		service.pauseMillis = 1;
	}

	@AfterEach
	void stopExpo() throws Exception {
		service.stop();
		expo.stop(0);
	}

	@Test
	void sendsToEveryExpoTokenInGroups() {
		List<ExpoPushToken> saved = phones(250);
		saved.add(token("firebase:token", "1"));
		when(tokens.findAll()).thenReturn(saved);

		assertEquals(new SendResult(250, 0), service.sendNotification("Title", "Message"));
		assertEquals(List.of(50, 100, 100), batches.stream().sorted().toList());
		assertEquals("Bearer secret", authorization.get(0));
	}

	@Test
	void automaticMessagesAreSentOnlyByTheLiveServer() {
		new PushNotificationService(tokens, "http://127.0.0.1:1/", "", false).announce("Title", "Message");
		verifyNoInteractions(tokens);

		assertEquals(true, autoPushWith("prod"));
		assertEquals(false, autoPushWith("dev"));
	}

	private Object autoPushWith(String profile) {
		try (var context = new AnnotationConfigApplicationContext()) {
			context.getEnvironment().setActiveProfiles(profile);
			context.registerBean(ExpoPushTokenRepository.class, () -> tokens);
			context.register(PropertyPlaceholderAutoConfiguration.class, PushNotificationService.class);
			context.refresh();
			return ReflectionTestUtils.getField(context.getBean(PushNotificationService.class), "autoPush");
		}
	}

	@Test
	void aFailedGroupDoesNotStopTheRest() {
		failures = 99;
		when(tokens.findAll()).thenReturn(phones(250));

		assertEquals(new SendResult(150, 100), service.sendNotification("Title", "Message"));
	}

	@Test
	void triesAgainWhenExpoIsBusy() {
		failures = 2;
		when(tokens.findAll()).thenReturn(phones(250));

		assertEquals(new SendResult(250, 0), service.sendNotification("Title", "Message"));
	}

	@Test
	void sendsInTheBackgroundAndOnlyOneAtATime() throws Exception {
		answerMillis = 300;
		when(tokens.findAll()).thenReturn(phones(1000));

		assertEquals(1000, service.broadcast("Title", "Message"));
		assertTrue(service.getProgress().sent() < 1000);
		assertThrows(ResponseStatusException.class, () -> service.broadcast("Title", "Message"));

		for (int i = 0; i < 100 && service.getProgress().sent() < 1000; i++) {
			Thread.sleep(50);
		}
		assertEquals(new PushProgress(1000, 1000, 0), service.getProgress());
		assertEquals(10, batches.size());
		assertEquals(5, mostAtOnce.get());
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
		ReflectionTestUtils.setField(tokenService, "tokenRepository", tokens);

		tokenService.saveToken("7", phone.getPushToken());
		assertEquals("7", phone.getUserId());
		tokenService.saveToken("guest", phone.getPushToken());
		assertEquals("7", phone.getUserId());
		verify(tokens, times(1)).save(phone);
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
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
