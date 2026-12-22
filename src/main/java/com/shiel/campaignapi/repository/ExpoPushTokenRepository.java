package com.shiel.campaignapi.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.shiel.campaignapi.entity.ExpoPushToken;

@Repository
public interface ExpoPushTokenRepository extends JpaRepository<ExpoPushToken, Long> {
    boolean existsByPushToken(String pushToken);
    List<ExpoPushToken> findByUserId(String userId);

}
