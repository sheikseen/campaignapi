package com.shiel.campaignapi.controller;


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
		authenticationService.checkSignup(signupUserDto);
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