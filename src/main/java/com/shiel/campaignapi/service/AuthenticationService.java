package com.shiel.campaignapi.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.shiel.campaignapi.dto.NewMemberRequest;
import com.shiel.campaignapi.dto.SigninUserDto;
import com.shiel.campaignapi.dto.SignupUserDto;
import com.shiel.campaignapi.entity.Country;
import com.shiel.campaignapi.entity.Role;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.exception.UserBadCredential;
import com.shiel.campaignapi.exception.UserBadRequest;
import com.shiel.campaignapi.exception.UserIllegalArgumentException;
import com.shiel.campaignapi.exception.UserNotFoundException;
import com.shiel.campaignapi.repository.CountryRepository;
import com.shiel.campaignapi.repository.RoleRepository;
import com.shiel.campaignapi.repository.UserRepository;

@Service
public class AuthenticationService {
	private static final Logger logger = LoggerFactory.getLogger(AuthenticationService.class);

	private final UserRepository userRepository;
	private final CountryRepository countryRepository;
	private final RoleRepository roleRepository;
	private final PasswordEncoder passwordEncoder;
	private final AuthenticationManager authenticationManager;

	public AuthenticationService(UserRepository userRepository, AuthenticationManager authenticationManager,
			PasswordEncoder passwordEncoder, RoleRepository roleRepository, CountryRepository countryRepository) {
		this.authenticationManager = authenticationManager;
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.roleRepository = roleRepository;
		this.countryRepository = countryRepository;

		logger.info("AuthenticationService initialized.");
	}

	/** Refuses details that are missing, not valid or already in use. */
	public void checkSignup(SignupUserDto signupUserDto) {
		if (Stream.of(signupUserDto.getFullName(), signupUserDto.getEmail(), signupUserDto.getPassword(),
				signupUserDto.getPhone(), signupUserDto.getPlace(), signupUserDto.getGender(), signupUserDto.getAge(),
				signupUserDto.getCountryId()).anyMatch(Objects::isNull)) {
			throw new UserBadRequest("Please fill in all the fields.", "Missing details", 400);
		}

		try {
			int age = signupUserDto.getAge();
			if (age < 15 || age > 100) {
				 throw new UserBadRequest("Invalid Age", "Age must be between 15 and 100!", 400);
			}
		} catch (NumberFormatException e) {
			 throw new UserBadRequest("Invalid Age Format", "Invalid age format!", 400);
		}

		if (!signupUserDto.getPhone().matches("^\\+?[1-9]\\d{8,11}$")) {
			  throw new UserBadRequest("Invalid Phone Number", "Invalid phone number", 400);
		}

		if (existsByPhone(signupUserDto.getPhone())) {
			  throw new UserBadRequest("Duplicate Phone Number", "Phone Number is already taken!", 400);
		}
		if (existsByEmail(signupUserDto.getEmail())) {
			  throw new UserBadRequest("Duplicate Email ID", "Email ID is already taken!", 400);
		}
	}

	/**
	 * An account for someone who books without the app. Nobody knows its password. To use the app, the member needs a
	 * real email on the account and then "Forgot password".
	 */
	public User addMember(NewMemberRequest member) {
		boolean hasEmail = member.email() != null && !member.email().isBlank();
		if (hasEmail && !isEmail(member.email())) {
			throw new IllegalArgumentException("Enter a valid email or leave it empty");
		}
		SignupUserDto account = new SignupUserDto();
		account.setFullName(member.fullName());
		account.setPhone(member.phone());
		account.setAge(member.age());
		account.setGender(member.gender());
		account.setPlace(member.place());
		// The column is required and unique. Mail to .local addresses goes nowhere.
		account.setEmail(hasEmail || member.phone() == null ? member.email()
				: placeholderEmail(member.phone()));
		account.setPassword(UUID.randomUUID().toString());
		account.setCountryId(countryRepository.findByCountryCode("+91")
				.orElseThrow(() -> new IllegalStateException("India is missing in the country table")).getCountryId());
		checkSignup(account);
		return signup(account);
	}

	static String placeholderEmail(String phone) {
		return phone.replaceAll("\\D", "") + "@no-email.local";
	}

	public User signup(SignupUserDto signupUserDto) {
		logger.info("Starting signup process for email: {}", signupUserDto.getEmail());

		 Country country = countryRepository.findById(signupUserDto.getCountryId().toString())
		            .orElseThrow(() -> new IllegalArgumentException("Invalid phone extension: " + signupUserDto.getCountryId()));

		    var user = new User()
		            .setFullName(signupUserDto.getFullName())
		            .setEmail(signupUserDto.getEmail())
		            .setPassword(passwordEncoder.encode(signupUserDto.getPassword()))
		            .setAge(signupUserDto.getAge())
		            .setGender(signupUserDto.getGender())
		            .setPhone(signupUserDto.getPhone())
		            .setPlace(signupUserDto.getPlace())
		            .setCountryId(country) 
		            .setStatus(User.UserStatus.ACTIVE);

		List<Role> roles = new ArrayList<>();

		// Signup is public, so a role sent in the request is ignored.
		Role defaultRole = roleRepository.findByRoleName("ROLE_USER").orElseThrow(() -> {
			logger.error("Default role 'USER' not found in the database.");
			return new RuntimeException("Default role 'USER' not found");
		});
		roles.add(defaultRole);

		user.setRoles(roles);
		user = userRepository.save(user);
		logger.info("User successfully signed up with email: {}", user.getEmail());
		return user;
	}

	public User authenticate(SigninUserDto signinUserDto) {
		String identifier = signinUserDto.getIdentifier();
		String password = signinUserDto.getPassword();

		if (identifier == null || signinUserDto.getPassword() == null) {
			logger.warn("Email/Phone or password is null.");
			throw new UserIllegalArgumentException("Email/Phone number or password cannot be null", "Fill all Fields",
					400);
		}

		logger.info("Attempting authentication for identifier: {}", identifier);
		Optional<User> optionalUser;

		if (isPhone(identifier)) {
			logger.debug("Identifier '{}' is a phone number.", identifier);
			optionalUser = userRepository.findByPhone(identifier);
		} else if (isEmail(identifier)) {
			logger.debug("Identifier '{}' is an email address.", identifier);
			optionalUser = userRepository.findByEmail(identifier);
		} else {
			logger.error("Invalid format: {}", identifier);
			throw new UserIllegalArgumentException("Must be a valid email or phone number", "Check The Format", 400);
		}

		User user = optionalUser
				.orElseThrow(() -> new UserNotFoundException("Please register to login", "User not found", 404));

		try {
			logger.debug("Authenticating user with email: {}", user.getEmail());
			
			authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(user.getEmail(), password));
			
			logger.info("Authentication successful for user with email: {}", user.getEmail());
		} catch (Exception  ex) {
			
			logger.error("Incorrect email/phone or password user with email: {}", user.getEmail());
			
			throw new UserBadCredential("Incorrect email/phone or password", "Verify the given data", 401);
		}

		// Checked after the password, so a stranger cannot find out which accounts are deactivated.
		if (user.getStatus() == User.UserStatus.DEACTIVATED) {
			throw new UserBadCredential("This account has been deactivated. Please contact the administrator.",
					"Account deactivated", 403);
		}

		return user;
	}

	public List<User> allUsers() {
		logger.info("Fetching all users.");
		List<User> users = new ArrayList<>();
		userRepository.findAll().forEach(users::add);
		logger.info("Found {} users.", users.size());
		return users;
	}

	public boolean existsByPhone(String phone) {
		logger.debug("Checking if user exists with phone: {}", phone);
		return userRepository.existsByPhone(phone);
	}
	public boolean existsByEmail(String email) {
		logger.debug("Checking if user exists with phone: {}", email);
		return userRepository.existsByEmail(email);
	}

	private boolean isEmail(String input) {
		boolean result = input.matches("^[\\w.%+-]+@[\\w.-]+\\.[a-zA-Z]{2,6}$");
		logger.debug("Input '{}' is {}a valid email.", input, result ? "" : "not ");
		return result;
	}

	private boolean isPhone(String input) {
		boolean result = input.matches("^\\+?[1-9]\\d{1,14}$");
		logger.debug("Input '{}' is {}a valid phone number.", input, result ? "" : "not ");
		return result;
	}

}
