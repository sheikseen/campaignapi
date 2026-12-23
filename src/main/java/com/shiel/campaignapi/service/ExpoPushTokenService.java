package com.shiel.campaignapi.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.shiel.campaignapi.repository.ExpoPushTokenRepository;
import com.shiel.campaignapi.entity.ExpoPushToken;

@Service
public class ExpoPushTokenService {

	@Autowired
	private ExpoPushTokenRepository tokenRepository;

    public void saveToken(String userId, String pushToken) {
        ExpoPushToken expoToken = tokenRepository.findByPushToken(pushToken).orElseGet(ExpoPushToken::new);
        // The app sends "guest" until someone signs in. That must not replace a known member.
        if (expoToken.getId() != null && ("guest".equals(userId) || userId.equals(expoToken.getUserId()))) {
            return;
        }
        expoToken.setUserId(userId);
        expoToken.setPushToken(pushToken);
        tokenRepository.save(expoToken);
    }

	
	//Get all push tokens for a specific user
	public List<ExpoPushToken> getUserTokens(String userId) {
		return tokenRepository.findByUserId(userId);
	}
	



}