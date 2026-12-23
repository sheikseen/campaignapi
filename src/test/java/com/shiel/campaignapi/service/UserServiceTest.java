package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.shiel.campaignapi.entity.PasswordResetToken;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.exception.UserBadCredential;
import com.shiel.campaignapi.repository.PasswordResetTokenRepository;
import com.shiel.campaignapi.repository.UserRepository;

class UserServiceTest {
	private final UserRepository users = mock(UserRepository.class);
	private final PasswordResetTokenRepository codes = mock(PasswordResetTokenRepository.class);
	private final UserService service = new UserService(users, null, codes, null);

	@Test
	void aNewCodeReplacesTheOldOnes() {
		User user = new User();
		when(users.findByEmail("a@example.com")).thenReturn(Optional.of(user));
		assertTrue(service.createPasswordResetToken("a@example.com").getToken().matches("\\d{6}"));
		var order = inOrder(codes);
		order.verify(codes).deleteOld(eq(user), any());
		order.verify(codes).save(any());
	}

	@Test
	void tooManyWrongCodesCancelEveryOpenCode() {
		when(codes.findByToken(any())).thenReturn(Optional.empty());
		for (int i = 1; i < 20; i++) {
			assertThrows(UserBadCredential.class, () -> service.validatePasswordResetToken("1"));
		}
		verify(codes, never()).deleteAllInBatch();
		assertThrows(UserBadCredential.class, () -> service.validatePasswordResetToken("1"));
		verify(codes).deleteAllInBatch();
	}

	@Test
	void anOldCodeIsRefused() {
		when(codes.findByToken("123456")).thenReturn(
				Optional.of(new PasswordResetToken("123456", new User(), LocalDateTime.now().minusSeconds(1))));
		assertThrows(UserBadCredential.class, () -> service.validatePasswordResetToken("123456"));
	}
}
