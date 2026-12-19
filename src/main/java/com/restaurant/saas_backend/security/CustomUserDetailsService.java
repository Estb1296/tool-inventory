package com.restaurant.saas_backend.security;

import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.service.UserService;
import lombok.Getter;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Primary
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserService userService;

    public CustomUserDetailsService(UserService userService) {
        this.userService = userService;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user;
        try {
            user = userService.getUserByEmail(email);
        } catch (ResourceNotFoundException e) {
            throw new UsernameNotFoundException("User not found with email: " + email);
        }

        if (!user.isActivated()) {
            throw new UsernameNotFoundException("User " + email + " is not activated");
        }

        // FIX: user.getRole().name() already starts with "ROLE_"
        String roleName = user.getRole().name();
        String authorityString = roleName.startsWith("ROLE_") ? roleName : "ROLE_" + roleName;

        List<GrantedAuthority> authorities = Collections.singletonList(
                new SimpleGrantedAuthority(authorityString)
        );

        // Safe null handling for Super Admin accounts without a restaurant binding
        Long restaurantId = (user.getRestaurant() != null) ? user.getRestaurant().getId() : null;

        return new CustomUserDetails(
                user.getId(),
                user.getEmail(),
                user.getPasswordHash(),
                restaurantId,
                authorities
        );
    }

    @Getter
    public static class CustomUserDetails extends org.springframework.security.core.userdetails.User {
        private final Long id;
        private final Long restaurantId;

        public CustomUserDetails(Long id, String username, String password, Long restaurantId,
                                 List<GrantedAuthority> authorities) {
            super(username, password, authorities);
            this.id = id;
            this.restaurantId = restaurantId;
        }
    }
}