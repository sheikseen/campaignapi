package com.shiel.campaignapi.repository;

import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import com.shiel.campaignapi.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import com.shiel.campaignapi.entity.PasswordResetToken;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Integer> {
    Optional<PasswordResetToken> findByToken(String token);

    @Transactional
    @Modifying
    @Query("delete from PasswordResetToken t where t.userId = :user or t.expiryDate < :now")
    void deleteOld(@Param("user") User user, @Param("now") LocalDateTime now);
}