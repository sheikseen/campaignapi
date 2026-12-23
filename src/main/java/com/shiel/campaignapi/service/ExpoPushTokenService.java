package com.shiel.campaignapi.service;

import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.shiel.campaignapi.repository.ExpoPushTokenRepository;
import com.shiel.campaignapi.entity.ExpoPushToken;

@Service
public class ExpoPushTokenService {

	@Autowired
	private ExpoPushTokenRepository tokenRepository;

    /**
     * @param projectId    the Expo project of the app, or null from older apps
     * @param oldPushToken the token the same phone had in the previous Expo project, or null. It is removed, so that
     *                     the phone does not get every message twice.
     */
    public void saveToken(String userId, String pushToken, String projectId, String oldPushToken) {
        ExpoPushToken old = oldPushToken == null || oldPushToken.equals(pushToken) ? null
                : tokenRepository.findByPushToken(oldPushToken).orElse(null);
        ExpoPushToken expoToken = tokenRepository.findByPushToken(pushToken).orElseGet(ExpoPushToken::new);
        // The app sends "guest" until someone signs in. That must not replace a known member.
        String member = !"guest".equals(userId) ? userId
                : expoToken.getUserId() != null ? expoToken.getUserId()
                : old != null ? old.getUserId() : userId;
        String project = projectId == null || projectId.isBlank() ? expoToken.getProjectId() : projectId;
        if (expoToken.getId() == null || !member.equals(expoToken.getUserId())
                || !Objects.equals(project, expoToken.getProjectId())) {
            expoToken.setUserId(member);
            expoToken.setPushToken(pushToken);
            expoToken.setProjectId(project);
            tokenRepository.save(expoToken);
        }
        if (old != null) {
            tokenRepository.delete(old);
        }
    }

	
	//Get all push tokens for a specific user
	public List<ExpoPushToken> getUserTokens(String userId) {
		return tokenRepository.findByUserId(userId);
	}
	



}