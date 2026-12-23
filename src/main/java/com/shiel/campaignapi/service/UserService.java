package com.shiel.campaignapi.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.shiel.campaignapi.config.CurrentUser;
import com.shiel.campaignapi.dto.CountryDto;
import com.shiel.campaignapi.dto.SignupUserDto;
import com.shiel.campaignapi.entity.Country;
import com.shiel.campaignapi.entity.PasswordResetToken;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.exception.UserBadCredential;
import com.shiel.campaignapi.exception.UserBadRequest;
import com.shiel.campaignapi.exception.UserIllegalArgumentException;
import com.shiel.campaignapi.exception.UserNotFoundException;
import com.shiel.campaignapi.repository.CountryRepository;
import com.shiel.campaignapi.repository.PasswordResetTokenRepository;
import com.shiel.campaignapi.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.security.SecureRandom;

@Service
public class UserService {
	private final UserRepository userRepository;
	private final CountryRepository countryRepository;
	private final PasswordResetTokenRepository passwordResetTokenRepository;
	private final PasswordEncoder passwordEncoder;
	private static final Logger logger = LoggerFactory.getLogger(UserService.class);
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final int CODE_MINUTES = 10;
	private static final int MOST_WRONG_CODES = 20;
	private int wrongCodes;
	private LocalDateTime countingSince = LocalDateTime.MIN;

	@Autowired
	private JavaMailSender mailSender;

	public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder,
			PasswordResetTokenRepository passwordResetTokenRepository, CountryRepository countryRepository) {
		this.userRepository = userRepository;
		this.passwordResetTokenRepository = passwordResetTokenRepository;
		this.passwordEncoder = passwordEncoder;
		this.countryRepository = countryRepository;
	}

	public List<SignupUserDto> allUsers() {
		logger.info("Fetching all users");
		try {
			List<User> users = new ArrayList<>();
			userRepository.findAll().forEach(users::add);
			List<SignupUserDto> userDtoList = new ArrayList<>();

			for (User user : users) {
				SignupUserDto signupDto = new SignupUserDto();
				signupDto.setFullName(user.getFullName());

				Country country = user.getCountryId();
				if (country != null) {
					CountryDto countryDto = new CountryDto();
					countryDto.setCountryId(country.getCountryId());
					countryDto.setCountryCode(country.getCountryCode());
					countryDto.setCountry(country.getCountry());
					signupDto.setCountry(countryDto);
				}
				signupDto.setPhone(user.getPhone());
				signupDto.setAge(user.getAge());
				signupDto.setEmail(user.getEmail());
				signupDto.setGender(user.getGender());
				signupDto.setPlace(user.getPlace());
				signupDto.setRoles(user.getRoles());
				signupDto.setUserId(user.getUserId());
				signupDto.setStatus(user.getStatus());
				userDtoList.add(signupDto);
			}

			return userDtoList;
		} catch (Exception e) {
			logger.error("Error occurred while fetching all users", e);
			throw new RuntimeException("Failed to fetch users", e);
		}

	}

	public User updateUser(SignupUserDto userDto) {
		logger.info("Updating user with ID: {}", userDto.getUserId());

		Optional<User> optionalUser = userRepository.findById(userDto.getUserId());

		if (optionalUser.isEmpty()) {
			throw new UserNotFoundException("No user found with ID: " + userDto.getUserId(), "User not found", 404);
		}
		User user = optionalUser.get();

		if (userDto.getAge() % 1 != 0) {
			throw new UserBadCredential("Decimal values are not allowed", "Check the age given", 400);
		}

		if (userRepository.existsByEmail(userDto.getEmail()) && !user.getEmail().equals(userDto.getEmail())) {
			throw new UserBadRequest("Email already in use", "Try a different email", 400);
		}

		if (userRepository.existsByPhone(userDto.getPhone()) && !user.getPhone().equals(userDto.getPhone())) {
			throw new UserBadCredential("Phone number already in use", "Try a different phone number", 400);
		}
		user.setPlace(userDto.getPlace());
		user.setEmail(userDto.getEmail());
		user.setFullName(userDto.getFullName());
		user.setPhone(userDto.getPhone());
		user.setAge(userDto.getAge());
		user.setGender(userDto.getGender());

		if (userDto.getCountryId() != null) {
			Country country = countryRepository.findById(userDto.getCountryId().toString())
					.orElseThrow(() -> new IllegalArgumentException("Country not found with ID: " + userDto.getCountryId()));
			user.setCountryId(country);
		}

		if (userDto.getPassword() != null) {
			user.setPassword(passwordEncoder.encode(userDto.getPassword()));
		}

		if (userDto.getRoles() != null && CurrentUser.isAdmin()) {
			user.setRoles(userDto.getRoles());
		}

		return userRepository.save(user);

	}

	public SignupUserDto findUserById(Integer userId) {
		User user = userRepository.findById(userId).orElseThrow(
				() -> new UserNotFoundException("No user found with ID: " + userId, "Please register to login", 400));

		return mapUserToDto(user);
	}

	public SignupUserDto mapUserToDto(User user) {
		SignupUserDto dto = new SignupUserDto();
		dto.setUserId(user.getUserId());
		dto.setFullName(user.getFullName());
		dto.setEmail(user.getEmail());

		Country country = user.getCountryId();
		if (country != null) {
			CountryDto countryDto = new CountryDto();
			countryDto.setCountryId(country.getCountryId());
			countryDto.setCountryCode(country.getCountryCode());
			countryDto.setCountry(country.getCountry());
			dto.setCountry(countryDto);
		}
		dto.setPhone(user.getPhone());
		dto.setAge(user.getAge());
		dto.setGender(user.getGender());
		dto.setPlace(user.getPlace());
		dto.setRoles(user.getRoles());
		dto.setStatus(user.getStatus());
		return dto;
	}

	public PasswordResetToken createPasswordResetToken(String email) {

		if (email == null || email.isEmpty()) {
			throw new UserIllegalArgumentException("Email must be provided", " Fill the field ", 400);
		}
		Optional<User> userOpt = userRepository.findByEmail(email);

		if (userOpt.isEmpty()) {
			throw new UserBadCredential("Invalid email address provided", "Verify the given data", 401);
		}

		User user = userOpt.get();
		// Only the newest code works, so asking again and again does not make guessing easier.
		passwordResetTokenRepository.deleteOld(user, LocalDateTime.now());
		String otp = generateOtp();
		LocalDateTime expiryDate = LocalDateTime.now().plusMinutes(CODE_MINUTES);
		PasswordResetToken resetToken = new PasswordResetToken(otp, user, expiryDate);
		passwordResetTokenRepository.save(resetToken);
		return resetToken;
	}

	public String generateOtp() {
		int otp = 100000 + RANDOM.nextInt(900000);
		return String.valueOf(otp);
	}

	public void sendUpdateEmail(String recipientEmail, String fullName, String updateType) {
		String subject = "Account Update Notification";
		String message = String.format("Dear %s,\n\n" + "Your account information has been successfully updated.\n"
				+ "Update Type: %s\n" + "Date and Time: %s\n\n"
				+ "If you did not request this update, please contact our support team immediately.\n\n"
				+ "Best Regards,\n" + "Shiel Bible Home", fullName, updateType, LocalDateTime.now());

		SimpleMailMessage email = new SimpleMailMessage();
		email.setTo(recipientEmail);
		email.setSubject(subject);
		email.setText(message);

		mailSender.send(email);
	}

	/**
	 * The mobile app sends only the code, not whose code it is, so a wrong code cannot be counted per member. After too
	 * many wrong ones from anybody, every open code stops working.
	 */
	public synchronized PasswordResetToken validatePasswordResetToken(String otp) {
		LocalDateTime now = LocalDateTime.now();
		Optional<PasswordResetToken> found = passwordResetTokenRepository.findByToken(otp)
				.filter(t -> t.getExpiryDate().isAfter(now));
		if (found.isPresent()) {
			return found.get();
		}
		if (countingSince.isBefore(now.minusMinutes(CODE_MINUTES))) {
			countingSince = now;
			wrongCodes = 0;
		}
		if (++wrongCodes >= MOST_WRONG_CODES) {
			logger.warn("{} wrong password reset codes, all open codes are cancelled", wrongCodes);
			passwordResetTokenRepository.deleteAllInBatch();
			wrongCodes = 0;
		}
		throw new UserBadCredential("This code is wrong or too old. Check it, or ask for a new code.", "Incorrect code",
				400);
	}

	public void invalidatePasswordResetToken(PasswordResetToken token) {
		passwordResetTokenRepository.delete(token);
	}

}
