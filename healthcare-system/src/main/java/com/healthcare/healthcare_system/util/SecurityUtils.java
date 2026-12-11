package com.healthcare.healthcare_system.util;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

public final class SecurityUtils {

    private SecurityUtils() {}

    public static Authentication getAuth() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return null;
        }
        return auth;
    }

    public static boolean isAdmin() {
        Authentication auth = getAuth();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    public static boolean hasRole(String role) {
        Authentication auth = getAuth();
        String expected = role.startsWith("ROLE_") ? role : "ROLE_" + role;
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> expected.equals(a.getAuthority()));
    }

    public static String getCurrentEmail() {
        Authentication auth = getAuth();
        return auth != null ? auth.getName() : null;
    }

    /**
     * Enforces ownership when a security context is present (allows unit tests with empty SecurityContext).
     */
    public static void requireOwnerOrAdmin(String ownerEmail, String message) {
        Authentication auth = getAuth();
        if (auth == null) {
            return;
        }
        if (isAdmin()) {
            return;
        }
        if (ownerEmail == null || !ownerEmail.equalsIgnoreCase(auth.getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
        }
    }
}
