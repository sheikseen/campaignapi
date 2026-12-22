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

	/** Admins, and managers, who run events and bookings. */
	public static boolean isStaff() {
		return hasAnyRole(Set.of("ROLE_ADMIN", "ROLE_MANAGER"));
	}

	private static boolean hasAnyRole(Set<String> roles) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null
				&& authentication.getAuthorities().stream().anyMatch(authority -> roles.contains(authority.getAuthority()));
	}

	public static void requireSelfOrAdmin(Integer ownerId) {
		requireSelfOr(isAdmin(), ownerId);
	}

	public static void requireSelfOrStaff(Integer ownerId) {
		requireSelfOr(isStaff(), ownerId);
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
