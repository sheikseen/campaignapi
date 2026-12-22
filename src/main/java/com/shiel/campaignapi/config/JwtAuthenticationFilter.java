package com.shiel.campaignapi.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import com.shiel.campaignapi.entity.Role;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.repository.UserRepository;
import com.shiel.campaignapi.service.JwtService;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
	private final HandlerExceptionResolver handlerExceptionResolver;

	private final JwtService jwtService;
	private final UserDetailsService userDetailsService;
	private final UserRepository userRepository;

	public JwtAuthenticationFilter(JwtService jwtService, UserDetailsService userDetailsService,
			HandlerExceptionResolver handlerExceptionResolver, UserRepository userRepository) {
		this.jwtService = jwtService;
		this.userDetailsService = userDetailsService;
		this.handlerExceptionResolver = handlerExceptionResolver;
		this.userRepository = userRepository;
	}

	@Override
	protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
			@NonNull FilterChain filterChain) throws ServletException, IOException {
		final String authHeader = request.getHeader("Authorization");

		if (authHeader == null || !authHeader.startsWith("Bearer ")) {
			filterChain.doFilter(request, response);
			return;
		}

		try {
			final String jwt = authHeader.substring(7);
			final Claims claims = jwtService.extractAllClaims(jwt);
			
			final Long userId = claims.get("userId", Long.class);
			final String fullName = claims.get("fullName", String.class);
			final String email = jwtService.extractUsername(jwt);

			Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

			if (email != null && authentication == null) {
				UserDetails userDetails = this.userDetailsService.loadUserByUsername(email);

				if (userDetails instanceof User user && user.getStatus() == User.UserStatus.DEACTIVATED) {
					throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "This account has been deactivated.");
				}

				if (jwtService.isTokenValid(jwt, userDetails)) {
					// The current role, not the one in the token: tokens last for months, and a role can be taken away.
					final String role = userDetails instanceof User user && !user.getRoles().isEmpty()
							? user.getRoles().get(0).getRoleName()
							: "ROLE_USER";
/*
					User user = userRepository.findByEmail(email)
							.orElseThrow(() -> new RuntimeException("User not found: " + email));
					List<String> roles = user.getRoles().stream().map(Role::getRoleName).collect(Collectors.toList());
					var authorities = roles.stream().map(SimpleGrantedAuthority::new).collect(Collectors.toList());
*/
					
					 List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority(role));

					UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(userDetails,
							null, authorities

					);
					authToken.setDetails(Map.of(
							"userId", userId,
							"fullName",fullName,
						    "role", role,
							 "requestDetails", new WebAuthenticationDetailsSource().buildDetails(request)));
					SecurityContextHolder.getContext().setAuthentication(authToken);
				}
			}

		} catch (JwtException | IllegalArgumentException | UsernameNotFoundException exception) {
			handlerExceptionResolver.resolveException(request, response, null,
					new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Your session is not valid. Please sign in again."));
			return;
		} catch (Exception exception) {
			handlerExceptionResolver.resolveException(request, response, null, exception);
			return;
		}

		// Outside the try: errors from controllers are not sign-in errors.
		filterChain.doFilter(request, response);
	}
}
