package com.shiel.campaignapi.controller;

import java.util.List;
import java.util.Map;

import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.service.ExpoPushTokenService;
import com.shiel.campaignapi.service.PushNotificationService;

@RestController
@RequestMapping("/push")
public class PushNotificationController {
	 @Autowired
	    private ExpoPushTokenService expoPushTokenService;

	    @Autowired
	    private PushNotificationService pushNotificationService;
	    @Autowired
	    private Scheduler scheduler;

	    @PostMapping("/save-token")
	    public ResponseEntity<String> saveExpoPushToken(@RequestBody Map<String, String> request) {
	        String userId = request.get("userId");
	        String token = request.get("pushToken");

	        if (userId == null || token == null || userId.isEmpty() || token.isEmpty()) {
	            return ResponseEntity.badRequest().body("User ID and Expo Push Token are required");
	        }

	        expoPushTokenService.saveToken(userId, token);
	        return ResponseEntity.ok("Expo Push Token saved successfully!");
	    }
	    
	    @PostMapping("/send-token")
	    public ResponseEntity<String> sendPushNotification(@RequestBody Map<String, String> request) {
	        String title = request.get("title");
	        String message = request.get("message");

	        if (title == null || message == null || title.isEmpty() || message.isEmpty()) {
	            return ResponseEntity.badRequest().body("Title and Message are required");
	        }

	        pushNotificationService.sendNotification(title, message);
	        return ResponseEntity.ok("Push notification sent successfully!");
	    }
	    
	    @PostMapping("/send-to-user")
	    public ResponseEntity<String> sendPushNotificationToUser(@RequestBody Map<String, String> request) {
	        String userId = request.get("userId");
	        String title = request.get("title");
	        String message = request.get("message");

	        if (userId == null || title == null || message == null || userId.isEmpty() || title.isEmpty() || message.isEmpty()) {
	            return ResponseEntity.badRequest().body("User ID, Title, and Message are required");
	        }

	        pushNotificationService.sendNotificationToUser(userId, title, message);
	        return ResponseEntity.ok("Push notification sent to user successfully!");
	    }
	    
	    @GetMapping("/get-all-tokens")
	    public ResponseEntity<List<String>> getAllExpoPushTokens() {
	        List<String> tokens = expoPushTokenService.findAllTokens();

	        if (tokens.isEmpty()) {
	            return ResponseEntity.noContent().build(); // 204 No Content
	        }

	        return ResponseEntity.ok(tokens); // 200 OK with list of tokens
	    }


	    
	    
	    @PostMapping("/manual-trigger")
	    public ResponseEntity<String> manualTrigger(@RequestBody Map<String, String> request) throws SchedulerException {
	        String jobName = request.get("jobName");
	        String groupName = request.get("groupName");

	        System.out.println("🔹 Manually triggering job: " + jobName);

	        JobKey jobKey = new JobKey(jobName, groupName);
	        if (scheduler.checkExists(jobKey)) {
	            scheduler.triggerJob(jobKey);
	            return ResponseEntity.ok("✅ Job triggered successfully: " + jobName);
	        } else {
	            return ResponseEntity.badRequest().body("❌ Job not found: " + jobName);
	        }
	    }
}
