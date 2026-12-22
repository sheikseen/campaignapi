package com.shiel.campaignapi.controller;

import java.util.Objects;
import java.util.stream.Stream;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.dto.SigninUserDto;
import com.shiel.campaignapi.dto.SignupUserDto;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.exception.UserBadRequest;
import com.shiel.campaignapi.response.SigninResponse;
import com.shiel.campaignapi.service.AuthenticationService;
import com.shiel.campaignapi.service.JwtService;

@RequestMapping("/auth")
@RestController
public class AuthenticationController {
	private final JwtService jwtService;
	private final AuthenticationService authenticationService;
	private final UserDetailsService userDetailsService;

	public AuthenticationController(JwtService jwtService, AuthenticationService authenticationService,
			UserDetailsService userDetailsService) {
		this.jwtService = jwtService;
		this.authenticationService = authenticationService;
		this.userDetailsService = userDetailsService;
	}

	@PostMapping("/signup")
	public ResponseEntity<?> register(@RequestBody SignupUserDto signupUserDto) {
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

		if (authenticationService.existsByPhone(signupUserDto.getPhone())) {
			  throw new UserBadRequest("Duplicate Phone Number", "Phone Number is already taken!", 400);
		}
		if (authenticationService.existsByEmail(signupUserDto.getEmail())) {
			  throw new UserBadRequest("Duplicate Email ID", "Email ID is already taken!", 400);
		}
		User registeredUser = authenticationService.signup(signupUserDto);

		return ResponseEntity.ok(registeredUser);
	}

	@PostMapping("/signin")
	public ResponseEntity<SigninResponse> authenticate(@RequestBody SigninUserDto signUserDto) {
		User authenticatedUser = authenticationService.authenticate(signUserDto);
		UserDetails userDetails = userDetailsService.loadUserByUsername(authenticatedUser.getEmail());
		String jwtToken = jwtService.generateToken(userDetails,authenticatedUser );

		SigninResponse loginResponse = new SigninResponse().setToken(jwtToken)
				.setExpiresIn(jwtService.getExpirationTime());

		return ResponseEntity.ok(loginResponse);
	}
}