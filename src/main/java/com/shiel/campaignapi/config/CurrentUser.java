package com.shiel.campaignapi.config;

import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.entity.User;

/** Access rules that depend on who is signed in, not only on the path. */
public final class CurrentUser {

	private CurrentUser() {
	}

	/** Null when nobody is signed in. */
	public static Integer id() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null && authentication.getPrincipal() instanceof User user ? user.getUserId() : null;
	}

	public static boolean isAdmin() {
		return hasAnyRole(Set.of("ROLE_ADMIN"));
	}

	/** Admins, and managers, who run events and bookings. Not the staff who only check people in. */
	public static boolean isManager() {
		return hasAnyRole(Set.of("ROLE_ADMIN", "ROLE_MANAGER"));
	}

	/** Everyone who does work for the ministry in the app. */
	public static boolean isTeam() {
		return hasAnyRole(Set.of("ROLE_ADMIN", "ROLE_MANAGER", "ROLE_STAFF"));
	}

	private static boolean hasAnyRole(Set<String> roles) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null
				&& authentication.getAuthorities().stream().anyMatch(authority -> roles.contains(authority.getAuthority()));
	}

	public static void requireSelfOrAdmin(Integer ownerId) {
		requireSelfOr(isAdmin(), ownerId);
	}

	public static void requireSelfOrManager(Integer ownerId) {
		requireSelfOr(isManager(), ownerId);
	}

	public static void requireSelfOrTeam(Integer ownerId) {
		requireSelfOr(isTeam(), ownerId);
	}

	private static void requireSelfOr(boolean allowed, Integer ownerId) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		boolean isOwner = authentication != null && authentication.getPrincipal() instanceof User user
				&& user.getUserId().equals(ownerId);
		if (!isOwner && !allowed) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only access your own account and bookings.");
		}
	}
}
