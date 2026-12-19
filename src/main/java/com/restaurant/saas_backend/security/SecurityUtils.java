package com.restaurant.saas_backend.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Optional;

public class SecurityUtils {

    private static final Logger LOG = LoggerFactory.getLogger(SecurityUtils.class);

    private SecurityUtils() {
    }

    /**
     * Get the email/username of the current user.
     */
    public static Optional<String> getCurrentUsername() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null) {
            LOG.debug("no authentication context found");
            return Optional.empty();
        }

        String username = null;
        if (authentication.getPrincipal() instanceof UserDetails springSecurityUser) {
            username = springSecurityUser.getUsername();
        } else if (authentication.getPrincipal() instanceof String stringPrincipal) {
            username = stringPrincipal;
        }

        LOG.debug("found username '{}' in context", username);
        return Optional.ofNullable(username);
    }

    /**
     * Get the restaurant (tenant) ID of the current authenticated user.
     */
    public static Optional<Long> getCurrentUserRestaurantId() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }

        if (authentication.getPrincipal() instanceof CustomUserDetailsService.CustomUserDetails customUserDetails) {
            return Optional.ofNullable(customUserDetails.getRestaurantId());
        }

        return Optional.empty();
    }
}