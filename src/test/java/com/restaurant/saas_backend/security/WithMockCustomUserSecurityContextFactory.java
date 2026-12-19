package com.restaurant.saas_backend.security;

import com.restaurant.saas_backend.security.CustomUserDetailsService.CustomUserDetails;
import org.jspecify.annotations.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithSecurityContextFactory;

import java.util.List;

public class WithMockCustomUserSecurityContextFactory implements WithSecurityContextFactory<WithMockCustomUser> {

    @Override
    public SecurityContext createSecurityContext(WithMockCustomUser annotation) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();

        // Safely format role to prevent double 'ROLE_ROLE_' prefixes
        CustomUserDetails principal = getCustomUserDetails(annotation);

        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        context.setAuthentication(auth);
        return context;
    }

    private static @NonNull CustomUserDetails getCustomUserDetails(WithMockCustomUser annotation) {
        String role = annotation.role();
        if (!role.startsWith("ROLE_")) {
            role = "ROLE_" + role;
        }

        // Construct CustomUserDetails matching your UserDetails implementation
        return new CustomUserDetails(
                1L, // User ID
                annotation.username(),
                "password",
                annotation.restaurantId(), // Tenant ID matched in TenantAuthorizationFilter
                List.of(new SimpleGrantedAuthority(role))
        );
    }
}
