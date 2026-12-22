package com.shiel.campaignapi.service;

import java.util.ArrayList;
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
        if (!tokenRepository.existsByPushToken(pushToken)) {
            ExpoPushToken expoToken = new ExpoPushToken();
            expoToken.setUserId(userId);
            expoToken.setPushToken(pushToken);
            tokenRepository.save(expoToken);
        }
    }

	
	//Get all push tokens for a specific user
	public List<ExpoPushToken> getUserTokens(String userId) {
		return tokenRepository.findByUserId(userId);
	}
	
	public List<String> findAllTokens() {
	    List<String> tokens = new ArrayList<>();
	    tokenRepository.findAll().forEach(token -> tokens.add(token.getPushToken()));
	    return tokens;
	}



}