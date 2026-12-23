package com.shiel.campaignapi.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.shiel.campaignapi.entity.ExpoPushToken;

@Repository
public interface ExpoPushTokenRepository extends JpaRepository<ExpoPushToken, Long> {
    Optional<ExpoPushToken> findByPushToken(String pushToken);
    List<ExpoPushToken> findByUserId(String userId);
    List<ExpoPushToken> findByUserIdIn(Collection<String> userIds);

}
