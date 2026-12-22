package com.shiel.campaignapi.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.Collections;

import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfiguration {
	private final JwtAuthenticationFilter jwtAuthenticationFilter;

	public SecurityConfiguration(JwtAuthenticationFilter jwtAuthenticationFilter) {
		this.jwtAuthenticationFilter = jwtAuthenticationFilter;
	}

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
		 
		.csrf(csrf -> csrf.disable()).authorizeHttpRequests()
				.requestMatchers("/auth/**", "/events/all", "/meetings/all", "/meetings/{meetingId}", "/books/all",
						"/books/{bookId}", "/medias/{mediaId}", "/events/{eventId}", "/zoom-meetings/all",
						"/zoom-meetings/{meetingId}", "/users/forgot-password", "/users/reset-password", "/country/all",
						"otp/generate", "/push/save-token", "/push/send-token", "/push/send-to-user","/books/types","/events/status",
						"/push/get-all-tokens")
				.permitAll()
				.requestMatchers("/events/add", "/events/update/*", "/events/delete/*", "/books/add", "/books/update/*",
						"/books/delete/*", "/meetings/add", "/meetings/update/*", "/meetings/delete/*", "/booking/all",
						"/users/all", "/booking/event/{eventId}", "/zoom-meetings/add", "/zoom-meetings/delete/*",
						"/zoom-meetings/update/{meetingId}", "/roles/**", "/country/add", "/booking/download/{eventId}",
						"/medias/add", "/medias/update/*", "/medias/delete/*")
				.hasRole("ADMIN")

				.requestMatchers("/booking/add", "/booking/{bookingId}", "/booking/user/{userId}", "/booking/update/*",
						"/users/update/*", "/users/{userId}", "/users/delete/*", "/booking/isUserBooked",
						"/booking/delete/{bookingId}", "/dependent/update/{dependentId}", "/dependent/delete/**",
						"/actuator/quartz/jobs", "/actuator/quartz/jobs/DEFAULT/**", "/push/manual-trigger")
				.hasAnyRole("USER", "ADMIN").and()

				.anonymous(anonymous -> anonymous
						.authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_APPLICATION"))))
				.sessionManagement(management -> management.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}

	@Bean
	CorsConfigurationSource corsConfigurationSource() {
	    CorsConfiguration configuration = new CorsConfiguration();

	    configuration.setAllowedOriginPatterns(List.of("http://localhost:5173"));
	    configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
	    configuration.setAllowedHeaders(List.of("*")); 
	    configuration.setAllowCredentials(true);

	    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
	    source.registerCorsConfiguration("/**", configuration);

	    return source;
	}

}
