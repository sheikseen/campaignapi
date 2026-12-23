package com.shiel.campaignapi.controller;

import java.util.List;
import java.util.Map;

import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.service.ExpoPushTokenService;
import com.shiel.campaignapi.service.PushNotificationService;
import com.shiel.campaignapi.service.PushNotificationService.PushProgress;
import com.shiel.campaignapi.service.PushNotificationService.SendResult;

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

	        expoPushTokenService.saveToken(userId, token, request.get("projectId"), request.get("oldPushToken"));
	        return ResponseEntity.ok("Expo Push Token saved successfully!");
	    }
	    
	    @PostMapping("/send-token")
	    public ResponseEntity<String> sendPushNotification(@RequestBody Map<String, String> request) {
	        String title = request.get("title");
	        String message = request.get("message");

	        if (title == null || message == null || title.isEmpty() || message.isEmpty()) {
	            return ResponseEntity.badRequest().body("Title and Message are required");
	        }

	        int phones = pushNotificationService.broadcast(title, message);
	        return phones == 0 ? describe(new SendResult(0, 0)) : ResponseEntity.ok("Sending to " + phones + " phones.");
	    }

	    /** How far the last message to everyone is. */
	    @GetMapping("/progress")
	    public PushProgress getProgress() {
	        return pushNotificationService.getProgress();
	    }
	    
	    @PostMapping("/send-to-user")
	    public ResponseEntity<String> sendPushNotificationToUser(@RequestBody Map<String, String> request) {
	        String userId = request.get("userId");
	        String title = request.get("title");
	        String message = request.get("message");

	        if (userId == null || title == null || message == null || userId.isEmpty() || title.isEmpty() || message.isEmpty()) {
	            return ResponseEntity.badRequest().body("User ID, Title, and Message are required");
	        }

	        return describe(pushNotificationService.sendNotificationToUser(userId, title, message));
	    }
	    
	    /**
	     * Always empty: a token is enough to message that phone, and this address is public.
	     * Installed apps call it at start, and save their token when it is not in the list.
	     */
	    @GetMapping("/get-all-tokens")
	    public ResponseEntity<List<String>> getAllExpoPushTokens() {
	        return ResponseEntity.ok(List.of());
	    }

	    private static ResponseEntity<String> describe(SendResult result) {
	        if (result.sent() == 0) {
	            return result.failed() == 0
	                    ? ResponseEntity.status(HttpStatus.NOT_FOUND).body("No phones are registered for push messages.")
	                    : ResponseEntity.status(HttpStatus.BAD_GATEWAY)
	                            .body("The message could not be sent to any of the " + result.failed() + " phones.");
	        }
	        String failed = result.failed() == 0 ? "" : ", failed for " + result.failed();
	        return ResponseEntity.ok("Sent to " + result.sent() + " phones" + failed + ".");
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
