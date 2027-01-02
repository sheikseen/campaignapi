package com.shiel.campaignapi.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.Collections;

import org.springframework.security.core.authority.SimpleGrantedAuthority;

@Configuration
@EnableWebSecurity
public class SecurityConfiguration {
	private final JwtAuthenticationFilter jwtAuthenticationFilter;
	private final HandlerExceptionResolver handlerExceptionResolver;

	public SecurityConfiguration(JwtAuthenticationFilter jwtAuthenticationFilter,
			HandlerExceptionResolver handlerExceptionResolver) {
		this.jwtAuthenticationFilter = jwtAuthenticationFilter;
		this.handlerExceptionResolver = handlerExceptionResolver;
	}

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
		 
		.csrf(csrf -> csrf.disable())
				// Uses the CORS rules in WebConfig, and lets preflight requests through.
				.cors(Customizer.withDefaults())
				.exceptionHandling(handling -> handling
						.authenticationEntryPoint((request, response, ex) -> handlerExceptionResolver.resolveException(request,
								response, null, new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in to continue.")))
						.accessDeniedHandler((request, response, ex) -> handlerExceptionResolver.resolveException(request,
								response, null, new ResponseStatusException(HttpStatus.FORBIDDEN,
										"You do not have permission to do this."))))
				.authorizeHttpRequests()
				.requestMatchers("/auth/**", "/users/forgot-password", "/users/reset-password", "otp/generate",
						"/push/save-token")
				.permitAll()
				// Reading only: "/events/{eventId}" also matches "/events/add".
				.requestMatchers(HttpMethod.GET, "/events/all", "/meetings/all", "/meetings/{meetingId}", "/books/all",
						"/books/{bookId}", "/medias/{mediaId}", "/events/{eventId}", "/zoom-meetings/all",
						"/zoom-meetings/{meetingId}", "/country/all", "/books/types", "/events/status",
						"/push/get-all-tokens", "/images/*", "/social-links/all", "/videos",
						"/videos/playlists", "/articles", "/articles/*",
						"/prayer-requests", "/questions")
				.permitAll()
				// Staff check people in at a camp, book for people who come without a booking, and mark who came to a
				// meeting, and nothing else.
				.requestMatchers("/booking/*/check-in", "/booking/*/undo-check-in", "/booking/*/payment",
						"/admin/events/*/attendance-report", "/admin/bookings/members",
						"/admin/meetings/attendance", "/admin/meetings/people", "/admin/meetings/*/people",
						"/admin/meetings/*/visits", "/admin/meetings/*/children", "/admin/meetings/*/visitors",
						"/admin/meetings/visitors/*")
				.hasAnyRole("ADMIN", "MANAGER", "STAFF")
				.requestMatchers(HttpMethod.POST, "/admin/bookings")
				.hasAnyRole("ADMIN", "MANAGER", "STAFF")
				// Managers run events, bookings, videos, articles, prayer requests and questions, and join the people
				// of a meeting to their accounts. Deleting a date of attendance, changing meetings, deleting events, users,
				// roles and the rest stay with admins.
				.requestMatchers("/events/add", "/events/update/*", "/booking/all", "/booking/event/{eventId}",
						"/booking/event/*/attendance", "/booking/update/*", "/booking/restore/*",
						"/booking/download/{eventId}", "/booking/download-pdf", "/admin/events/**", "/admin/bookings/**",
						"/admin/images", "/admin/videos/**", "/admin/video-playlists/**", "/admin/youtube-channels/**",
						"/admin/meetings/visitors/*/join", "/admin/meetings/visitors/*/apart",
						"/admin/articles/**", "/admin/prayer-requests/**", "/admin/questions/**", "/admin/waiting")
				.hasAnyRole("ADMIN", "MANAGER")
				.requestMatchers("/events/delete/*", "/books/add", "/books/update/*", "/books/delete/*", "/meetings/add",
						"/meetings/update/*", "/meetings/delete/*", "/users/all", "/zoom-meetings/add",
						"/zoom-meetings/delete/*", "/zoom-meetings/update/{meetingId}", "/roles/**", "/country/add",
						"/medias/add", "/medias/update/*", "/medias/delete/*", "/admin/**", "/push/send-token",
						"/push/send-to-user", "/push/manual-trigger", "/push/progress")
				.hasRole("ADMIN")

				.requestMatchers("/prayer-requests/**", "/questions/**", "/booking/add", "/booking/{bookingId}", "/booking/user/{userId}",
						"/users/update/*", "/users/{userId}", "/users/delete/*", "/booking/isUserBooked",
						"/booking/delete/{bookingId}", "/dependent/update/{dependentId}", "/dependent/delete/**",
						"/actuator/quartz/jobs", "/actuator/quartz/jobs/DEFAULT/**")
				.hasAnyRole("USER", "STAFF", "MANAGER", "ADMIN").and()

				.anonymous(anonymous -> anonymous
						.authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_APPLICATION"))))
				.sessionManagement(management -> management.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}

}
