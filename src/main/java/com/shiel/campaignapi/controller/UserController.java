package com.shiel.campaignapi.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import java.util.stream.Collectors;
import com.shiel.campaignapi.entity.ActivityLog.Action;
import com.shiel.campaignapi.service.ActivityLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.config.CurrentUser;
import com.shiel.campaignapi.dto.ChangePasswordDto;
import com.shiel.campaignapi.dto.ForgotPasswordDto;
import com.shiel.campaignapi.dto.ResetPasswordDto;
import com.shiel.campaignapi.dto.SignupUserDto;
import com.shiel.campaignapi.entity.PasswordResetToken;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.exception.UserBadRequest;
import com.shiel.campaignapi.exception.UserNotFoundException;
import com.shiel.campaignapi.repository.UserRepository;
import com.shiel.campaignapi.service.UserService;

import jakarta.validation.Valid;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@RequestMapping("/users")
@RestController
public class UserController {
	private static final Logger logger = LoggerFactory.getLogger(UserController.class);
	private final UserService userService;
	@Autowired
	UserRepository userRepository;
	@Autowired
	private PasswordEncoder passwordEncoder;
	@Autowired
	private JavaMailSender mailSender;

	@Autowired
	private ActivityLogService activityLog;

	public UserController(UserService userService) {
		this.userService = userService;

	}

	@GetMapping("/all")
	public ResponseEntity<?> allUsers() {
		List<SignupUserDto> users = userService.allUsers();

		return ResponseEntity.ok(users);
	}

	@PostMapping("/update/{userId}")
	public ResponseEntity<?> updateUser(@PathVariable("userId") Integer userId,
			@Valid @RequestBody SignupUserDto userDto) {

		if (userDto == null || userId == null) {
			return ResponseEntity.badRequest().body("Request cannot be empty");
		}

		CurrentUser.requireSelfOrAdmin(userId);
		if (userDto.getAge() == null) {
			throw new UserBadRequest("Age is required", "Missing details", 400);
		}
		int age = userDto.getAge();
		if (age < 15 || age > 100) {
			throw new UserBadRequest("Invalid Age", "Age must be above 15 ", 400);
		}

		if (!userId.equals(userDto.getUserId())) {
			return ResponseEntity.badRequest().body("Invalid User ID in the request");
		}

		String loggedInUsername = SecurityContextHolder.getContext().getAuthentication().getName();
		User loggedInUser = userRepository.findByEmail(loggedInUsername)
				.orElseThrow(() -> new RuntimeException("Current user not found with email: " + loggedInUsername));

		if (loggedInUser == null) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Unauthorized");
		}

		String oldRoles = userRepository.findById(userId).map(UserController::roleNames).orElse("");
		 User updatedUser = userService.updateUser(userDto);
		String newRoles = roleNames(updatedUser);
		if (userDto.getPassword() != null && !userId.equals(loggedInUser.getUserId())) {
			activityLog.record(Action.USER_PASSWORD_RESET, userId, updatedUser.getFullName());
		}
		if (oldRoles.equals(newRoles)) {
			activityLog.record(Action.USER_UPDATED, userId, updatedUser.getFullName());
		} else {
			activityLog.record(Action.USER_ROLE_CHANGED, userId,
					updatedUser.getFullName() + ", from " + oldRoles + " to " + newRoles);
		}
	        return ResponseEntity.ok(updatedUser);
	}

	@GetMapping("{userId}")
	public ResponseEntity<?> getUserById(@PathVariable("userId") Integer userId) {
		CurrentUser.requireSelfOrAdmin(userId);
		try {
			SignupUserDto userDto = userService.findUserById(userId);
			return ResponseEntity.ok(userDto);
		} catch (UserNotFoundException ex) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage()); // Correct
		}
	}

	@DeleteMapping("delete/{userId}")
	public ResponseEntity<Void> softDeleteEntity(@PathVariable Integer userId) {
		CurrentUser.requireSelfOrAdmin(userId);
		Optional<User> user = userRepository.findById(userId);

		if (user.isPresent()) {
			User users = user.get();
			users.setDeletedAt(LocalDateTime.now());
			users.setStatus(User.UserStatus.DEACTIVATED);
			userRepository.save(users);
			activityLog.record(Action.USER_DEACTIVATED, userId, users.getFullName());
			return ResponseEntity.noContent().build();
		} else {
			return ResponseEntity.notFound().build();
		}
	}

	@PostMapping("/change-password")
	public ResponseEntity<?> changePassword(@Valid @RequestBody ChangePasswordDto changePasswordDto) {
		String loggedInUsername = SecurityContextHolder.getContext().getAuthentication().getName();
		User loggedInUser = userRepository.findByEmail(loggedInUsername)
				.orElseThrow(() -> new RuntimeException("Current user not found with email: " + loggedInUsername));

		if (!passwordEncoder.matches(changePasswordDto.getCurrentPassword(), loggedInUser.getPassword())) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Current password is incorrect");
		}

		loggedInUser.setPassword(passwordEncoder.encode(changePasswordDto.getNewPassword()));
		userRepository.save(loggedInUser);
		return ResponseEntity.ok("Password updated successfully");
	}

	@PostMapping("/forgot-password")
	public ResponseEntity<?> forgotPassword(@Valid @RequestBody ForgotPasswordDto forgotPasswordDto) {

		PasswordResetToken resetToken = userService.createPasswordResetToken(forgotPasswordDto.getEmail());

		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(resetToken.getUser().getEmail());
		message.setSubject("Password Reset Request");
		message.setText("Use this OTP to reset your password:\n\n" + resetToken.getToken());

		mailSender.send(message);

		return ResponseEntity.ok("Password reset email sent");
	}

	@PostMapping("/reset-password")
	public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordDto resetPasswordDto) {
		PasswordResetToken token = userService.validatePasswordResetToken(resetPasswordDto.getToken());

		User user = token.getUser();
		user.setPassword(passwordEncoder.encode(resetPasswordDto.getNewPassword()));
		userRepository.save(user);

		userService.invalidatePasswordResetToken(token);
		try {
			userService.sendUpdateEmail(user.getEmail(), user.getFullName(), "Password Reset");
		} catch (MailException e) {
			// The password is changed already, so this must not look like a failure.
			logger.warn("The password reset notice could not be sent", e);
		}

		return ResponseEntity.ok("Password reset successfully");
	}

	/** "ROLE_MANAGER" becomes "manager". */
	private static String roleNames(User user) {
		return user.getRoles().stream().map(role -> role.getRoleName().replace("ROLE_", "").toLowerCase()).sorted()
				.collect(Collectors.joining(", "));
	}
}
