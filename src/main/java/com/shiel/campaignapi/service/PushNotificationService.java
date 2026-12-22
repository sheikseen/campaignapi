package com.shiel.campaignapi.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiel.campaignapi.entity.ExpoPushToken;
import com.shiel.campaignapi.repository.ExpoPushTokenRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class PushNotificationService {
	private static final String EXPO_API_URL = "https://exp.host/--/api/v2/push/send";

	@Autowired
	private ExpoPushTokenRepository tokenRepository;
	private static final int BATCH_SIZE = 100;

	// Send push notification to all registered users

    public void sendNotification(String title, String message) {
        List<String> tokens = tokenRepository.findAll()
                .stream()
                .map(ExpoPushToken::getPushToken)
                .filter(token -> token != null && token.startsWith("ExpoPushToken["))
                .toList();

        sendExpoNotifications(tokens, title, message);
    }

	/**
	 * 🔹 Send push notification to a specific user by userId
	 */
    public void sendNotificationToUser(String userId, String title, String message) {
        List<String> tokens = tokenRepository.findByUserId(userId)
                .stream()
                .map(ExpoPushToken::getPushToken)
                .filter(token -> token != null && token.startsWith("ExpoPushToken["))
                .toList();

        sendExpoNotifications(tokens, title, message);
    }

	 @Async
	private void sendExpoNotifications(List<String> tokens, String title, String message) {
		if (tokens.isEmpty()) {
			System.out.println("No Expo Push Tokens found. Skipping notification.");
			return;
		}

		List<List<String>> batches = createBatches(tokens, BATCH_SIZE);
		
		 try (CloseableHttpClient client = HttpClients.createDefault()) {
	            ObjectMapper mapper = new ObjectMapper();

	            for (List<String> batch : batches) {
	                List<Map<String, Object>> messages = new ArrayList<>();
	                for (String token : batch) {
	                    Map<String, Object> notification = new HashMap<>();
	                    notification.put("to", token);
	                    notification.put("title", title);
	                    notification.put("body", message);
	                    messages.add(notification);
	                }

	                String jsonBody = mapper.writeValueAsString(messages);

				HttpPost request = new HttpPost(EXPO_API_URL);
				request.setHeader("Accept", "application/json");
				request.setHeader("Content-Type", "application/json");
				
				 request.setEntity(new StringEntity(jsonBody, ContentType.APPLICATION_JSON));

				String response = client.execute(request,
                        httpResponse -> EntityUtils.toString(httpResponse.getEntity()));


				System.out.println("Expo Response: " + response);
				

                // Optional: parse response to check status
				List<Map<String, Object>> responseList = mapper.readValue(response, List.class);
                for (Map<String, Object> res : responseList) {
                    System.out.println("Status: " + res.get("status") +
                            ", Message: " + res.get("message"));
                }
			}
		} catch (Exception e) {
			System.err.println("Error sending push notification:");
			e.printStackTrace();
		}
	}
	 
	 private List<List<String>> createBatches(List<String> tokens, int batchSize) {
	        List<List<String>> batches = new ArrayList<>();
	        for (int i = 0; i < tokens.size(); i += batchSize) {
	            int end = Math.min(i + batchSize, tokens.size());
	            batches.add(tokens.subList(i, end));
	        }
	        return batches;
	    }

}
